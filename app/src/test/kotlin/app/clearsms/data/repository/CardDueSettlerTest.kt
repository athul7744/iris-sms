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

/** A card bill closes itself once messages say it was paid (all messages are made up). */
@RunWith(RobolectricTestRunner::class)
class CardDueSettlerTest {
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
                        senderIdLookup = SenderIdLookup { if ("SAMPLE" in it) SenderInfo("Sample", Category.PROMOTIONAL, null) else null },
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

    private val settler get() = CardDueSettler(db.reminderDao(), db.transactionDao())

    private val bill =
        "Sample statement: Federal Bank Credit Card XX4321 Total amt due Rs 12,345.60 Min amt due Rs 617.00 pay by 08-08-27 to avoid charges."

    private suspend fun receive(
        body: String,
        at: Long,
        sender: String = "VD-FEDBNK-S",
    ) {
        repository.insertIncoming(sender, body, at)
        settler.onMessage(body)
    }

    private suspend fun paidAt() =
        db
            .reminderDao()
            .getAll()
            .single()
            .dismissedAt

    @Test
    fun `a payment for the whole bill closes it`() =
        runBlocking {
            for (
            (index, body) in
            listOf(
                "Payment of Rs 12,345.60 received for your Federal Bank credit card XX4321 on 05-08-27. Thank you.",
                "DEAR CARDMEMBER, PAYMENT OF Rs. 12345.60 RECEIVED TOWARDS YOUR CREDIT CARD ENDING WITH 4321 ON 5-8-2027.",
                "Payment of Rs.12,345.60 has been credited to your Federal Bank Credit Card xx4321.",
            ).withIndex()
            ) {
                db.clearAllTables()
                receive(bill, 1_000L)
                receive(body, 2_000L + index)
                assertWithMessage(body).that(paidAt()).isEqualTo(2_000L + index)
            }
        }

    @Test
    fun `an American Express thank-you closes its bill`() =
        runBlocking {
            db.reminderDao().insert(
                ReminderEntity(
                    type = ReminderType.CREDIT_CARD,
                    totalDue = 4_980.0,
                    accountLast4 = "1005",
                    bankName = "American Express",
                    rawSmsId = 99L,
                    createdAt = 1_000L,
                ),
            )
            receive(
                "Thank you for making a payment of INR 4,980.00 towards your Amex Card ending 1005. It will reflect in 24 hours.",
                2_000L,
                "AD-AMEXIN-S",
            )
            assertThat(paidAt()).isEqualTo(2_000L)
        }

    @Test
    fun `a payment reported by a payment app closes it`() =
        runBlocking {
            receive(bill, 1_000L)
            receive(
                "Hurray! Payment of Rs. 12,345.60 was received for your Federal Bank credit card XXXX-4321. - CRED",
                2_000L,
                "VA-CREDIN-S",
            )
            assertThat(paidAt()).isEqualTo(2_000L)
        }

    @Test
    fun `part payments close it only when they add up`() =
        runBlocking {
            receive(bill, 1_000L)
            receive("Payment of Rs 5,000.00 received for your Federal Bank credit card XX4321.", 2_000L)
            assertThat(paidAt()).isNull()
            receive("Payment of Rs 7,345.60 received for your Federal Bank credit card XX4321.", 90_000_000L)
            assertThat(paidAt()).isEqualTo(90_000_000L)
        }

    @Test
    fun `another card, an older payment and a refund leave it open`() =
        runBlocking {
            receive("Payment of Rs 12,345.60 received for your Federal Bank credit card XX4321.", 500L)
            receive(bill, 1_000L)
            receive("Payment of Rs 12,345.60 received for your Federal Bank credit card XX9999.", 2_000L)
            receive("Refund of Rs 12,345.60 credited to your Federal Bank Credit Card XX4321. Payment received from store.", 3_000L)
            assertThat(paidAt()).isNull()
        }

    @Test
    fun `an import finds payments whatever order the messages were read in`() =
        runBlocking {
            repository.insertIncoming("VD-FEDBNK-S", "Payment of Rs 12,345.60 received for your Federal Bank credit card XX4321.", 2_000L)
            repository.insertIncoming("VD-FEDBNK-S", bill, 1_000L)
            settler.settle()
            assertThat(paidAt()).isEqualTo(2_000L)
        }

    @Test
    fun `a ticket from a sender the list calls promotional is due, under Updates`() =
        runBlocking {
            val ticket = "Your bus ticket is booked. From: Hosur To: Salem, DOJ: 12-Jan-2027, Dep: 09:15 PM, Seat: L5"
            val at =
                LocalDate
                    .of(2027, 1, 4)
                    .atStartOfDay(ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli()
            val stored = repository.insertIncoming("VM-SAMPLE-P", ticket, at)
            assertThat(stored.category).isEqualTo(Category.IMPORTANT)
            assertThat(
                db
                    .reminderDao()
                    .getAll()
                    .single()
                    .type,
            ).isEqualTo(ReminderType.TRAVEL)
        }
}
