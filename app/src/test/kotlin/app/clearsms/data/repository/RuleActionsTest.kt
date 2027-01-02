package app.clearsms.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.clearsms.data.db.ClearSmsDatabase
import app.clearsms.data.db.ReminderEntity
import app.clearsms.data.db.RuleEntity
import app.clearsms.data.rules.BundledRuleLoader
import app.clearsms.data.rules.RuleAction
import app.clearsms.data.rules.RuleDefinition
import app.clearsms.data.rules.RuleDocument
import app.clearsms.data.rules.RuleEngine
import app.clearsms.data.rules.RuleExporter
import app.clearsms.data.rules.RuleImporter
import app.clearsms.data.rules.RuleMatch
import app.clearsms.data.rules.RuleThen
import app.clearsms.domain.categorizer.ContactLookup
import app.clearsms.domain.categorizer.MessageCategorizer
import app.clearsms.domain.categorizer.SenderIdLookup
import app.clearsms.domain.model.Category
import app.clearsms.domain.model.MerchantCategory
import app.clearsms.domain.model.ReminderType
import app.clearsms.domain.model.SenderInfo
import app.clearsms.domain.rules.ReadyRules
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
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/** What a user's rule does besides sorting, from the message coming in to the rule being deleted again. */
@RunWith(RobolectricTestRunner::class)
class RuleActionsTest {
    private val json = Json { ignoreUnknownKeys = true }
    private lateinit var db: ClearSmsDatabase
    private lateinit var messages: MessageRepositoryImpl
    private lateinit var changes: RuleChanges
    private var archiving = true

    /** What the sender directory says about everyone; on a phone nearly every sender is in it, as promotional. */
    private var directory: SenderInfo? = null
    private val promotional = SenderInfo("Green School", Category.PROMOTIONAL, null)
    private var refreshed = 0
    private val at =
        LocalDate
            .of(2027, 1, 4)
            .atTime(10, 0)
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()

    private object NoopStore : DataStore<Preferences> {
        override val data: Flow<Preferences> = flowOf(emptyPreferences())

        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences = emptyPreferences()
    }

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, ClearSmsDatabase::class.java).allowMainThreadQueries().build()
        val loader = BundledRuleLoader(context, db.ruleDao(), json, NoopStore)
        messages =
            MessageRepositoryImpl(
                database = db,
                categorizer = MessageCategorizer(RuleEngine(), SenderIdLookup { directory }, ContactLookup { false }),
                bundledRuleLoader = loader,
                json = json,
                archivingEnabled = { archiving },
            )
        val rules = RuleRepositoryImpl(db.ruleDao(), loader, RuleImporter(json), RuleExporter(json), json)
        changes = RuleChanges(rules, messages, { refreshed++ }, json)
    }

    @After
    fun tearDown() = db.close()

    private fun rule(
        words: List<String> = emptyList(),
        then: RuleThen? = null,
        category: String = RuleAction.KEEP,
        sender: String? = null,
        id: String = "user_a",
    ) = RuleDefinition(
        id = id,
        name = "My rule",
        priority = 1001,
        match = RuleMatch(senderPattern = sender, bodyMustContain = words),
        action = RuleAction(category = category, then = then),
    )

    private fun millis(day: LocalDate) = day.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private suspend fun receive(
        body: String,
        sender: String = "VM-GRNSCH-S",
        time: Long = at,
    ) = messages.insertIncoming(sender, body, time)

    private suspend fun dueOf(id: Long): ReminderEntity? = db.reminderDao().findByRawSmsId(id)

    @Test
    fun `a class notice goes into Due by itself, with its day, time and title`() =
        runBlocking<Unit> {
            changes.save(rule(listOf("class"), RuleThen(addToDue = true)))

            val due = dueOf(receive("Your yoga class is on 12 January at 6:30 PM. Bring a mat.").id)

            assertThat(due?.dueDate).isEqualTo(millis(LocalDate.of(2027, 1, 12)))
            assertThat(due?.dueMinutes).isEqualTo(18 * 60 + 30)
            assertThat(due?.label).isNotEmpty()
            assertThat(due?.addedByUser).isFalse()
        }

    @Test
    fun `messages already here go into Due when the rule is saved, and leave when it is deleted`() =
        runBlocking<Unit> {
            val old = receive("Your yoga class is on 12 January at 6:30 PM. Bring a mat.")
            val other = receive("The library is closed on 12 January.")
            assertThat(dueOf(old.id)).isNull()

            changes.save(rule(listOf("class"), RuleThen(addToDue = true, dueTitle = "Yoga")))
            assertThat(dueOf(old.id)?.label).isEqualTo("Yoga")
            assertThat(dueOf(other.id)).isNull()
            assertThat(refreshed).isEqualTo(1)

            changes.delete("user_a")
            assertThat(dueOf(old.id)).isNull()
        }

    @Test
    fun `what the user added by hand survives the rule coming and going`() =
        runBlocking<Unit> {
            val message = receive("Your yoga class is on 12 January at 6:30 PM.")
            db.reminderDao().insert(
                ReminderEntity(
                    type = ReminderType.EVENT,
                    dueDate = millis(LocalDate.of(2027, 1, 13)),
                    rawSmsId = message.id,
                    createdAt = at,
                    label = "Mine",
                    addedByUser = true,
                ),
            )

            changes.save(rule(listOf("class"), RuleThen(addToDue = true)))
            changes.delete("user_a")

            assertThat(dueOf(message.id)?.label).isEqualTo("Mine")
            assertThat(dueOf(message.id)?.dueDate).isEqualTo(millis(LocalDate.of(2027, 1, 13)))
        }

    @Test
    fun `a message that names no day adds nothing to Due`() =
        runBlocking<Unit> {
            changes.save(rule(listOf("class"), RuleThen(addToDue = true)))
            assertThat(dueOf(receive("Your yoga class was lovely, thank you.").id)).isNull()
        }

    @Test
    fun `star, read and archive act on new messages and not on old ones`() =
        runBlocking<Unit> {
            val old = receive("Your parcel note one")
            changes.save(rule(listOf("parcel note"), RuleThen(star = true, markRead = true, archive = true)))

            val before = db.messageDao().getById(old.id)!!
            assertThat(listOf(before.starred, before.isRead, before.isArchived)).containsExactly(false, false, false)
            val fresh = receive("Your parcel note two")
            assertThat(listOf(fresh.starred, fresh.isRead, fresh.isArchived)).containsExactly(true, true, true)
        }

    @Test
    fun `nothing is archived while archiving is off`() =
        runBlocking<Unit> {
            archiving = false
            changes.save(rule(listOf("parcel note"), RuleThen(archive = true)))
            assertThat(receive("Your parcel note").isArchived).isFalse()
        }

    @Test
    fun `a code is never marked read or archived by a rule`() =
        runBlocking<Unit> {
            changes.save(rule(sender = "(?i)GRNSCH", then = RuleThen(markRead = true, archive = true)))
            val code = receive("123456 is your OTP to log in. Do not share it with anyone.")
            assertThat(code.category).isEqualTo(Category.OTP)
            assertThat(code.isRead).isFalse()
            assertThat(code.isArchived).isFalse()
        }

    @Test
    fun `a payment is not counted, and the balance is still kept`() =
        runBlocking<Unit> {
            val body = "Rs.500.00 debited from your HDFC Bank A/c XX1177 on 01-01-26. Avl bal Rs.9100.00"
            val message = receive(body, "VM-HDFCBK-S")
            assertThat(db.transactionDao().findByRawSmsId(message.id)).isNotNull()

            changes.save(rule(listOf("debited"), RuleThen(notCounted = true)))
            assertThat(db.transactionDao().findByRawSmsId(message.id)).isNull()
            assertThat(db.accountDao().getAll().map { it.lastKnownBalance }).contains(9100.0)

            changes.delete("user_a")
            assertThat(db.transactionDao().findByRawSmsId(message.id)).isNotNull()
        }

    @Test
    fun `a payment counts under the kind the rule names`() =
        runBlocking<Unit> {
            changes.save(rule(listOf("debited"), RuleThen(spendCategory = MerchantCategory.FOOD.name)))
            val message = receive("Rs.500.00 debited from your HDFC Bank A/c XX1177 on 01-01-26.", "VM-HDFCBK-S")
            assertThat(db.transactionDao().findByRawSmsId(message.id)?.category).isEqualTo(MerchantCategory.FOOD)
        }

    @Test
    fun `every matching rule acts, whichever sorts`() =
        runBlocking<Unit> {
            changes.save(rule(listOf("class"), RuleThen(addToDue = true), id = "user_a"))
            changes.save(rule(listOf("yoga"), RuleThen(star = true), category = "promotional", id = "user_b"))

            val message = receive("Your yoga class is on 12 January.")

            assertThat(message.category).isEqualTo(Category.PROMOTIONAL)
            assertThat(message.starred).isTrue()
            assertThat(dueOf(message.id)).isNotNull()
        }

    @Test
    fun `a rule with a word in it keeps a payment in Money`() =
        runBlocking<Unit> {
            changes.save(rule(listOf("debited"), category = "personal"))
            val message = receive("Rs.500.00 debited from your HDFC Bank A/c XX1177 on 01-01-26.", "VM-HDFCBK-S")
            assertThat(message.category).isEqualTo(Category.PERSONAL)
            assertThat(db.transactionDao().findByRawSmsId(message.id)?.amount).isEqualTo(500.0)
        }

    @Test
    fun `money still to be paid is no payment`() =
        runBlocking<Unit> {
            val message = receive("Maintenance for January is Rs 3,500. It must be paid by 10 Jan.")
            assertThat(db.transactionDao().findByRawSmsId(message.id)).isNull()
        }

    @Test
    fun `a deleted rule takes its sorting with it, and undo brings both back`() =
        runBlocking<Unit> {
            val message = receive("Your yoga class is on 12 January.")
            val before = message.category
            changes.save(rule(listOf("yoga"), category = "spam"))
            assertThat(db.messageDao().getById(message.id)?.category).isEqualTo(Category.SPAM)

            val gone = mutableListOf<RuleEntity>()
            changes.delete("user_a") { gone += it }
            assertThat(db.messageDao().getById(message.id)?.category).isEqualTo(before)

            changes.restore(gone.single())
            assertThat(db.messageDao().getById(message.id)?.category).isEqualTo(Category.SPAM)

            changes.setEnabled("user_a", false)
            assertThat(db.messageDao().getById(message.id)?.category).isEqualTo(before)
        }

    @Test
    fun `timed delete takes only matching, unstarred messages that came after the rule`() =
        runBlocking<Unit> {
            val day = TimeUnit.DAYS.toMillis(1)
            changes.save(rule(listOf("yoga"), RuleThen(deleteAfterDays = 7, deleteFrom = at)))
            val older = receive("yoga notice one", time = at - day)
            val due = receive("yoga notice two", time = at + 1)
            val other = receive("library notice", time = at + 2)
            val starred = receive("yoga notice three", time = at + 3)
            messages.setStarred(listOf(starred.id), true)
            val recent = receive("yoga notice four", time = at + 6 * day)

            assertThat(messages.deleteByRules(at + 8 * day)).isEqualTo(1)

            val left =
                listOf(older, due, other, starred, recent).filter {
                    db.messageDao().getById(it.id)?.deletedAt == null &&
                        db.messageDao().getById(it.id) != null
                }
            assertThat(left.map { it.id }).containsExactly(older.id, other.id, starred.id, recent.id)
        }

    @Test
    fun `an imported rule deletes nothing that is here already`() {
        val rule = rule(listOf("yoga"), RuleThen(deleteAfterDays = 1, deleteFrom = 5L))
        val text =
            json.encodeToString(
                RuleDocument
                    .serializer(),
                app.clearsms.data.rules
                    .RuleDocument(version = "1.0", rules = listOf(rule)),
            )
        val imported = RuleImporter(json).import(text, nowMs = 99L).single()
        assertThat(imported.actionJson).contains("\"delete_from\":99")
    }

    @Test
    fun `the preview counts matching messages and shows what Due would get`() =
        runBlocking<Unit> {
            receive("Your yoga class is on 12 January.")
            receive("Your yoga class was lovely.", time = at + 5)
            receive("Something else")

            val preview = messages.previewRule(rule(listOf("yoga"), RuleThen(addToDue = true, dueTitle = "Yoga")))

            assertThat(preview.count).isEqualTo(2)
            assertThat(preview.newest.map { it.dueDate }).containsExactly(null, LocalDate.of(2027, 1, 12)).inOrder()
            assertThat(preview.newest.last().dueTitle).isEqualTo("Yoga")
        }

    @Test
    fun `a ready-made rule deletes old offers and nothing else`() =
        runBlocking<Unit> {
            val day = TimeUnit.DAYS.toMillis(1)
            val ready = ReadyRules.byId(ReadyRules.OLD_OFFERS)!!
            changes.save(ready.copy(action = ready.action.copy(then = ready.action.then?.copy(deleteFrom = at))))
            changes.save(rule(listOf("yoga"), category = "promotional"))
            val offer = receive("yoga sale this week", "VM-GRNSCH-P", at + 1)
            val person = receive("see you at the library", time = at + 2)
            assertThat(offer.category).isEqualTo(Category.PROMOTIONAL)

            assertThat(messages.deleteByRules(at + 20 * day)).isEqualTo(0)
            assertThat(messages.deleteByRules(at + 31 * day)).isEqualTo(1)
            assertThat(db.messageDao().getById(person.id)?.deletedAt).isNull()
        }

    @Test
    fun `a rule about a group follows the message when it is sorted elsewhere`() =
        runBlocking<Unit> {
            val groupRule = rule(then = RuleThen(addToDue = true), id = "user_g")
            changes.save(groupRule.copy(match = RuleMatch(groups = listOf("promotional"))))
            val message = receive("Your yoga class is on 12 January.")
            assertThat(dueOf(message.id)).isNull()

            changes.save(rule(listOf("yoga"), category = "promotional"))
            assertThat(dueOf(message.id)).isNotNull()
        }

    @Test
    fun `switching a timed delete off and on again spares what came in between`() =
        runBlocking<Unit> {
            changes.save(rule(listOf("yoga"), RuleThen(deleteAfterDays = 1, deleteFrom = at)))
            val between = receive("yoga notice", time = at + 1)
            changes.setEnabled("user_a", false)
            assertThat(messages.deleteByRules(at + TimeUnit.DAYS.toMillis(9))).isEqualTo(0)
            changes.setEnabled("user_a", true)
            val rule = db.ruleDao().getById("user_a")!!
            assertThat(rule.enabled).isTrue()
            assertThat(rule.actionJson).doesNotContain("\"delete_from\":$at")
            assertThat(db.messageDao().getById(between.id)).isNotNull()
        }

    @Test
    fun `everyday messages go into Due on the right day, time and amount, and the rest stay out`() =
        runBlocking<Unit> {
            // A word in the rule, so the sender of an offer is no reason to leave it out.
            changes.save(
                rule().copy(match = RuleMatch(bodyPattern = "\\S"), action = RuleAction(RuleAction.KEEP, then = RuleThen(addToDue = true))),
            )
            val lines =
                javaClass
                    .getResource("/rules/due_messages.txt")!!
                    .readText()
                    .lines()
                    .filter { it.isNotBlank() && it[0] != '#' }
            val wrong =
                lines.mapNotNull { line ->
                    val (sender, day, time, amount, body) = line.split("|", limit = 5)
                    val due = dueOf(receive(body, sender).id)
                    val gotDay =
                        due?.dueDate?.let {
                            Instant
                                .ofEpochMilli(it)
                                .atZone(ZoneId.systemDefault())
                                .toLocalDate()
                                .toString()
                        } ?: "-"
                    val gotTime = due?.dueMinutes?.let { "%02d:%02d".format(it / 60, it % 60) } ?: "-"
                    val gotAmount = due?.totalDue?.toInt()?.toString() ?: "-"
                    val timeWrong = gotTime != time && due?.type != ReminderType.TRAVEL
                    "$gotDay $gotTime $gotAmount, not $day $time $amount: $body".takeIf {
                        gotDay != day || timeWrong || gotAmount != amount
                    }
                }
            assertThat(wrong).isEmpty()
            assertThat(lines.size).isAtLeast(119)
        }

    @Test
    fun `a rule from the page finds words where they start, an old one anywhere`() =
        runBlocking<Unit> {
            val old = rule(listOf("fee"), RuleThen(star = true))
            changes.save(old.copy(match = old.match.copy(wordStarts = true)))
            assertThat(receive("Term fees are open").starred).isTrue()
            assertThat(receive("Coffee with the principal").starred).isFalse()
            assertThat(receive("Coffee, and the fee list").starred).isTrue()
            changes.save(old)
            assertThat(receive("Coffee with the teachers").starred).isTrue()
        }

    @Test
    fun `a rule for a sender takes its notices into Due and not its offers`() =
        runBlocking<Unit> {
            changes.save(rule(sender = "(?i)GYMFIT", then = RuleThen(addToDue = true)))
            assertThat(dueOf(receive("Your membership expires on 18 Jan", "VM-GYMFIT-S").id)).isNotNull()
            assertThat(dueOf(receive("Annual plans open till 31 Jan", "VM-GYMFIT-P").id)).isNull()
            assertThat(dueOf(receive("Flat 50% OFF. Offer valid till 31 Jan", "VM-GYMFIT-S").id)).isNull()
        }

    @Test
    fun `a school the directory files under offers still gets into Due`() =
        runBlocking<Unit> {
            directory = promotional
            changes.save(rule(sender = "(?i)GRNSCH", then = RuleThen(addToDue = true)))
            val notice = receive("PTM for Class 4B is on 12 January at 6:30 PM in the school hall.")
            assertThat(notice.category).isEqualTo(Category.IMPORTANT)
            assertThat(dueOf(notice.id)).isNotNull()
            // A renewal may well name a discount; it is still about the user's own membership.
            assertThat(dueOf(receive("Your membership expires on 18 Jan. Renew now and save 20%.").id)).isNotNull()
            assertThat(dueOf(receive("Flat 20% OFF on admission. Offer valid till 31 Jan.").id)).isNull()
        }

    @Test
    fun `deleting old offers spares a school the directory files under offers`() =
        runBlocking<Unit> {
            directory = promotional
            val ready = ReadyRules.byId(ReadyRules.OLD_OFFERS)!!
            changes.save(ready.copy(action = ready.action.copy(then = ready.action.then?.copy(deleteFrom = at))))
            val school = receive("School will remain closed on 26 January.", "VM-GRNSCH-S", at + 1)
            val offer = receive("Flat 50% OFF on annual plans.", "VM-GYMFIT-P", at + 2)
            // Under offers for the discount it names, and still not from a sender registered for them.
            val mixed = receive("Your gym membership expires on 18 Jan. Renew now and save 20%.", "VM-GRNSCH-S", at + 3)
            assertThat(listOf(school, offer, mixed).map { it.category })
                .containsExactly(Category.IMPORTANT, Category.PROMOTIONAL, Category.PROMOTIONAL)
                .inOrder()

            assertThat(messages.deleteByRules(at + TimeUnit.DAYS.toMillis(31))).isEqualTo(1)
            assertThat(db.messageDao().getById(mixed.id)?.deletedAt).isNull()
        }

    @Test
    fun `everyday messages go into Due the same when every sender is called promotional`() {
        directory = promotional
        `everyday messages go into Due on the right day, time and amount, and the rest stay out`()
    }

    @Test
    fun `the title says what it is, without the amount and the day`() =
        runBlocking<Unit> {
            changes.save(rule(sender = "(?i)GRNSCH", then = RuleThen(addToDue = true)))
            val titles =
                mapOf(
                    "Maintenance of Rs 3,500 for Jan-2027 is pending. Kindly pay by 10 Jan to avoid late fee." to "Maintenance",
                    "AGM will be held on Sunday 17 Jan 2027 at 11 AM." to "AGM will be held on Sunday 17 Jan 2027…",
                    "Meeting on 12 January at 6 pm" to "Meeting",
                    "Dear Parent, PTM for Class 4B is scheduled on 12 January at 6:30 PM." to "PTM for Class 4B",
                    "Your yoga class is booked for Wed, 6 Jan at 7:00 AM." to "Your yoga class",
                    "See you Saturday at 5 pm for your haircut! Reply C to cancel." to "See you Saturday at 5 pm for your…",
                )
            assertThat(titles.keys.associateWith { dueOf(receive(it).id)?.label }).isEqualTo(titles)
        }

    @Test
    fun `a rule for a bank takes bills into Due and not what is paid already`() =
        runBlocking<Unit> {
            changes.save(rule(sender = "(?i)HDFCBK", then = RuleThen(addToDue = true)))
            for (paid in listOf(
                "Sent Rs.285.00 From HDFC Bank A/C *1177 To SWIGGY On 04/01/27 Ref 120120271234. Not You? Call 18002586161",
                "Spent Rs.450 On HDFC Bank Card 1177 At SAMPLE CAFE On 2027-01-04:09:12:33.",
                "Rs.500.00 debited from HDFC Bank A/c XX1177 on 04-01-27 to VPA a@upi.",
                "INR 9,000.00 deposited in HDFC Bank A/c XX1177 on 04-JAN-27 for NEFT Cr.",
                "You have logged in to HDFC Bank NetBanking at 09:12 am on 04-Jan-2027. Not you? Call us.",
                "HDFC Bank: Rs 70.00 credited to a/c XX1177 on 04-01-27 by a/c linked to VPA b@upi.",
            )) {
                assertThat(dueOf(receive(paid, "VM-HDFCBK-S").id)).isNull()
            }
            val today = receive("Your HDFC Bank locker rent is due on 04-01-2027.", "VM-HDFCBK-S")
            assertThat(dueOf(today.id)?.dueDate).isEqualTo(millis(LocalDate.of(2027, 1, 4)))
            val coming = receive("Rs.5,000 will be debited from HDFC Bank A/c XX1177 on 07/01/2027 for your SIP.", "VM-HDFCBK-S")
            assertThat(dueOf(coming.id)?.dueDate).isEqualTo(millis(LocalDate.of(2027, 1, 7)))
        }
}
