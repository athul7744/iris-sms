package app.clearsms.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.clearsms.data.db.ClearSmsDatabase
import app.clearsms.data.db.ReminderEntity
import app.clearsms.data.rules.BundledRuleLoader
import app.clearsms.data.rules.RuleEngine
import app.clearsms.domain.categorizer.ContactLookup
import app.clearsms.domain.categorizer.MessageCategorizer
import app.clearsms.domain.categorizer.SenderIdLookup
import app.clearsms.domain.model.Category
import app.clearsms.domain.model.ReminderType
import app.clearsms.domain.model.SenderInfo
import app.clearsms.domain.parser.ReminderParser
import app.clearsms.domain.parser.ScamDetector
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** A parcel closes itself once a message says it came (all messages are made up). */
@RunWith(RobolectricTestRunner::class)
class DeliveryDueSettlerTest {
    private lateinit var db: ClearSmsDatabase
    private lateinit var repository: MessageRepositoryImpl
    private val json = Json { ignoreUnknownKeys = true }

    private object NoopStore : DataStore<Preferences> {
        override val data: Flow<Preferences> = flowOf(emptyPreferences())

        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences = emptyPreferences()
    }

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db =
            Room
                .inMemoryDatabaseBuilder(context, ClearSmsDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        repository =
            MessageRepositoryImpl(
                database = db,
                categorizer =
                    MessageCategorizer(
                        ruleEngine = RuleEngine(),
                        senderIdLookup = SenderIdLookup { SenderInfo("Sample", Category.PROMOTIONAL, null) },
                        contactLookup = ContactLookup { false },
                    ),
                bundledRuleLoader = BundledRuleLoader(context, db.ruleDao(), json, NoopStore),
                json = json,
            )
    }

    @After
    fun tearDown() {
        db.close()
    }

    private val settler get() = DeliveryDueSettler(db.reminderDao(), db.messageDao())
    private var clock = Instant.parse("2027-01-02T04:00:00Z").toEpochMilli()

    private suspend fun receive(
        body: String,
        sender: String = "AD-INPOST-G",
    ): Long {
        clock += 3_600_000L
        val id = repository.insertIncoming(sender, body, clock).id
        settler.onMessage(body)
        return id
    }

    private suspend fun open() =
        db
            .reminderDao()
            .getAll()
            .filter {
                it.type == ReminderType.DELIVERY && it.dismissedAt == null
            }.map { it.label }

    private val out = "Item: PP123456789IN is out for delivery. Delivery will be attempted by - RAVI - on 2027-01-02 - IndiaPost"

    @Test
    fun `a parcel leaves Due when the post says it came, in either wording`() =
        runBlocking {
            for (came in listOf(
                "Delivery attempt for SP_INLAND_DOC No: PP123456789IN is Successful on 02-01-2027 11:12:13 - IndiaPost",
                "Article PP123456789IN delivered on 2027-01-02 to sample .Please share delivery feedback at https://ex.am/besu?q=12yD - INPOST",
            )) {
                db.clearAllTables()
                receive(out)
                assertThat(open()).containsExactly("PP123456789IN")
                receive(came)
                assertWithMessage(came).that(open()).isEmpty()
            }
        }

    @Test
    fun `another parcel stays, and so does one that did not come`() =
        runBlocking {
            receive(out)
            for (other in listOf(
                "Article PP987654321IN delivered on 2027-01-02 to sample - INPOST",
                "Delivery attempt for SP_INLAND_DOC No: PP123456789IN is Unsuccessful on 02-01-2027 - IndiaPost",
                "Item PP123456789IN could not be delivered on 02-01-2027. Door locked - IndiaPost",
                "Your item PP123456789IN will be delivered on 03-01-2027 - IndiaPost",
            )) {
                receive(other)
                assertWithMessage(other).that(open()).contains("PP123456789IN")
            }
        }

    @Test
    fun `without a number, only the one parcel on its way from that sender closes`() =
        runBlocking {
            val shipped = "Your package with Sample Shop is out for delivery today."
            receive(shipped, "VM-SAMPLE-S")
            assertThat(open()).hasSize(1)
            receive("Your package has been delivered. Enjoy!", "VM-OTHERS-S")
            assertThat(open()).hasSize(1)
            receive("Your package has been delivered. Enjoy!", "VM-SAMPLE-S")
            assertThat(open()).isEmpty()
        }

    @Test
    fun `sorting again closes one that came before this was known`() =
        runBlocking {
            repository.insertIncoming("AD-INPOST-G", out, clock)
            repository.insertIncoming("AD-INPOST-G", "Article PP123456789IN delivered on 2027-01-02 to sample - INPOST", clock + 1_000L)
            assertThat(open()).hasSize(1)
            settler.settle()
            assertThat(open()).isEmpty()
        }
}
