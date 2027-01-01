package app.clearsms.data.repository

import android.app.AlarmManager
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.clearsms.data.backup.RestoreIssues
import app.clearsms.data.backup.toBackup
import app.clearsms.data.backup.toEntity
import app.clearsms.data.db.ClearSmsDatabase
import app.clearsms.data.rules.BundledRuleLoader
import app.clearsms.data.rules.RuleEngine
import app.clearsms.domain.categorizer.ContactLookup
import app.clearsms.domain.categorizer.MessageCategorizer
import app.clearsms.domain.categorizer.SenderIdLookup
import app.clearsms.domain.model.ReminderType
import app.clearsms.domain.parser.DueKind
import app.clearsms.testing.FakeSettingsRepository
import app.clearsms.ui.alerts.alertText
import app.clearsms.ui.finance.MessageLookup
import app.clearsms.work.ReminderAlarmScheduler
import app.clearsms.work.dueInfo
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Entries the user puts in Due or corrects (all messages are made up). */
@RunWith(RobolectricTestRunner::class)
class DueEditorTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var db: ClearSmsDatabase
    private lateinit var repository: MessageRepositoryImpl
    private lateinit var editor: DueEditor
    private val messages = MessageLookup { db.messageDao().getById(it) }
    private val json = Json { ignoreUnknownKeys = true }
    private val today = LocalDate.now()
    private val visit = today.plusDays(6)
    private val now = System.currentTimeMillis()

    private object NoopStore : DataStore<Preferences> {
        override val data: Flow<Preferences> = flowOf(emptyPreferences())

        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences = emptyPreferences()
    }

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(context, ClearSmsDatabase::class.java).allowMainThreadQueries().build()
        repository =
            MessageRepositoryImpl(
                database = db,
                categorizer = MessageCategorizer(RuleEngine(), SenderIdLookup { null }, ContactLookup { false }),
                bundledRuleLoader = BundledRuleLoader(context, db.ruleDao(), json, NoopStore),
                json = json,
            )
        editor =
            DueEditor(
                reminderDao = db.reminderDao(),
                messages = messages,
                alarms = ReminderAlarmScheduler(context, db.reminderDao(), FakeSettingsRepository(), messages),
            )
    }

    @After
    fun tearDown() = db.close()

    private suspend fun receive(
        body: String,
        sender: String = "+12025550143",
    ): Long {
        repository.insertIncoming(sender, body, now)
        return db.messageDao().getAll().maxOf { it.id }
    }

    private fun dated(pattern: String) = visit.format(DateTimeFormatter.ofPattern(pattern, java.util.Locale.ENGLISH))

    private suspend fun only() = db.reminderDao().getAll().single()

    @Test
    fun `a missed message opens with what its text says`() =
        runBlocking {
            val draft = editor.draft(receive("Pay Rs. 1,250.50 for the trip by ${dated("dd-MM-yyyy")} at 6 PM"))!!

            assertThat(draft.inDue).isFalse()
            assertThat(draft.date).isEqualTo(visit)
            assertThat(draft.time).isEqualTo(LocalTime.of(18, 0))
            assertThat(draft.amount).isEqualTo(1250.5)
        }

    @Test
    fun `a title comes from the words before the day`() =
        runBlocking {
            val picnic = editor.draft(receive("Picnic by the lake on ${dated("d MMMM")} at 4 pm? Bring Rs 300 for the boat"))!!
            assertThat(picnic.title).isEqualTo("Picnic by the lake")
            assertThat(picnic.date).isEqualTo(visit)
            assertThat(picnic.time).isEqualTo(LocalTime.of(16, 0))

            val weekday = editor.draft(receive("Hi! Football practice this Sunday at 7 AM"))!!
            assertThat(weekday.title).isEqualTo("Football practice")
            assertThat(weekday.date).isEqualTo(
                today.with(
                    java.time.temporal.TemporalAdjusters
                        .next(java.time.DayOfWeek.SUNDAY),
                ),
            )
            // Nothing before the day to go by: the form uses who sent it.
            assertThat(editor.draft(receive("Tomorrow at 5 PM works"))!!.title).isNull()
        }

    @Test
    fun `tomorrow is read, and a message with no date leaves it to the user`() =
        runBlocking {
            assertThat(editor.draft(receive("Dinner tomorrow at 8 PM?"))!!.date).isEqualTo(today.plusDays(1))
            assertThat(editor.draft(receive("Bring the blue folder"))!!.date).isNull()
            assertThat(editor.draft(receive("We met on 04-03-2021"))!!.date).isNull()
        }

    @Test
    fun `a picnic with an amount is no bill, and a bill still is`() =
        runBlocking {
            val picnic = receive("Picnic by the lake on ${dated("d MMMM")} at 4 pm? Bring Rs 300 for the boat")
            editor.save(picnic, "Picnic", visit, LocalTime.of(16, 0), amount = 300.0)
            repository.recategorizeAll()
            val event = only()
            assertThat(event.type).isEqualTo(ReminderType.EVENT)
            assertThat(event.dueInfo(messages).kind).isEqualTo(DueKind.OTHER_DATE)
            // Gone by, it asks for no payment.
            val after =
                visit
                    .plusDays(2)
                    .atStartOfDay(ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli()
            assertThat(ReminderBucketing.isOverdue(event, after)).isFalse()
            db.reminderDao().deleteByIds(listOf(event.id))

            val bill = receive("Your electricity bill is ready. Ask at the office for the amount", "VM-TATAPR-S")
            editor.save(bill, "Power", visit, time = null, amount = 900.0)
            assertThat(only().type).isEqualTo(ReminderType.OTHER)
            assertThat(only().dueInfo(messages).kind).isEqualTo(DueKind.BILL)
        }

    @Test
    fun `a saved entry survives sorting again`() =
        runBlocking {
            val id = receive("Bring the blue folder")
            editor.save(id, " Parents' evening ", visit, LocalTime.of(17, 30), amount = null)

            repository.recategorizeAll()

            val entry = only()
            assertThat(entry.label).isEqualTo("Parents' evening")
            assertThat(entry.dueMinutes).isEqualTo(17 * 60 + 30)
            assertThat(entry.dueInfo(messages).details.time).isEqualTo(LocalTime.of(17, 30))
            assertThat(alertText(entry, "Reminder", DueKind.OTHER_DATE).title).isEqualTo("Parents' evening")
        }

    @Test
    fun `a correction replaces what Iris read and survives sorting again`() =
        runBlocking {
            val id =
                receive(
                    "Your appointment with Dr. Asha Verma at Sunrise Dental is confirmed for ${dated("dd MMM yyyy")} at 10:30 AM.",
                    "VM-CLINIC",
                )
            val read = only()
            val draft = editor.draft(id)!!
            assertThat(draft.inDue).isTrue()
            assertThat(draft.kind).isEqualTo(DueKind.APPOINTMENT)
            assertThat(draft.date).isEqualTo(visit)
            assertThat(draft.time).isEqualTo(LocalTime.of(10, 30))

            editor.save(id, "Dentist", visit.plusDays(1), time = null, amount = null)
            repository.recategorizeAll()

            val entry = only()
            assertThat(entry.id).isEqualTo(read.id)
            assertThat(entry.type).isEqualTo(ReminderType.TRAVEL)
            assertThat(entry.label).isEqualTo("Dentist")
            // The message still says 10:30; the user took the time out.
            assertThat(entry.dueInfo(messages).details.time).isNull()
            assertThat(editor.draft(id)!!.title).isEqualTo("Dentist")
            assertThat(editor.draft(id)!!.date).isEqualTo(visit.plusDays(1))
        }

    @Test
    fun `the user's entry is shown in place of a second message about the same bill`() {
        val mine =
            app.clearsms.data.db.ReminderEntity(
                id = 1,
                type = ReminderType.CREDIT_CARD,
                dueDate = now,
                totalDue = 900.0,
                accountLast4 = "4321",
                label = "My card",
                rawSmsId = 1,
                createdAt = 10,
                addedByUser = true,
            )
        val later = mine.copy(id = 2, totalDue = 1_000.0, label = null, rawSmsId = 2, createdAt = 20, addedByUser = false)

        assertThat(ReminderDeduplication.dedupe(listOf(later, mine))).containsExactly(mine)
    }

    @Test
    fun `the alarm moves with a correction and goes when it is too late`() =
        runBlocking {
            val alarms = shadowOf(context.getSystemService(AlarmManager::class.java))
            val id = receive("Bring the blue folder")
            editor.save(id, "School", visit, LocalTime.of(17, 30), amount = null)

            fun set() =
                alarms.scheduledAlarms.map { Instant.ofEpochMilli(it.triggerAtTime).atZone(ZoneId.systemDefault()).toLocalDateTime() }
            assertThat(set()).containsExactly(visit.atTime(16, 30))

            editor.save(id, "School", visit.plusDays(2), time = null, amount = null)
            assertThat(set()).containsExactly(visit.plusDays(1).atTime(9, 0))

            editor.save(id, "School", today, LocalTime.MIDNIGHT, amount = null)
            assertThat(set()).isEmpty()
        }

    @Test
    fun `a backup keeps the title, the time and whose entry it is`() =
        runBlocking {
            editor.save(receive("Bring the blue folder"), "School", visit, LocalTime.of(17, 30), amount = 200.0)

            assertThat(only().toBackup().toEntity(RestoreIssues())).isEqualTo(only())
        }
}
