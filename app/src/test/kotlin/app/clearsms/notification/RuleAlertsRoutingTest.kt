package app.clearsms.notification

import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.clearsms.data.db.MessageEntity
import app.clearsms.data.rules.RuleThen
import app.clearsms.domain.categorizer.SenderIdLookup
import app.clearsms.domain.model.Category
import app.clearsms.domain.model.SubCategory
import app.clearsms.testing.FakeSettingsRepository
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/** What a rule of the user's does to a message's notification. */
@RunWith(RobolectricTestRunner::class)
class RuleAlertsRoutingTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val settings = FakeSettingsRepository()
    private val gate = NotificationSectionGate(settings)
    private val mutedGate = MutedSenderGate(settings)
    private val iconFactory = SenderIconFactory(context)

    private val rawResolver =
        object : NotificationSenderResolver(
            context,
            app.clearsms.sms.ContactsSource(context),
            SenderIdLookup { null },
        ) {
            override fun resolve(sender: String) = NotificationSender(name = sender, monogram = "X")
        }

    private val messageNotifier = MessageNotifier(context, rawResolver, iconFactory, gate, mutedGate)
    private val otpNotifier = OtpNotifier(context, rawResolver, iconFactory, gate, mutedGate)
    private val transactionNotifier =
        TransactionNotifier(context, Json { ignoreUnknownKeys = true }, rawResolver, iconFactory, gate, mutedGate)

    private var then: RuleThen? = null

    private val router =
        IncomingMessageRouter(
            context = context,
            settingsRepository = settings,
            otpNotifier = otpNotifier,
            messageNotifier = messageNotifier,
            transactionNotifier = transactionNotifier,
            mutedSenderGate = mutedGate,
            ruleAlerts = { _, _, _ -> then },
            applicationScope = CoroutineScope(Dispatchers.Unconfined + SupervisorJob()),
        )

    private fun shade() = shadowOf(context.getSystemService(NotificationManager::class.java))

    private fun message(
        id: Long,
        category: Category,
        subCategory: SubCategory? = null,
        otp: String? = null,
    ) = MessageEntity(
        id = id,
        threadId = id,
        sender = "JUNKCO",
        normalizedSender = "JUNKCO",
        body = "Mega sale this weekend! Flat 70% off on everything.",
        timestamp = 1_000L,
        category = category,
        subCategory = subCategory,
        extractedOtp = otp,
    )

    private fun posted(id: Long) = shade().getNotification(NotificationIds.messageThread(id))

    @Test
    fun `a silent rule keeps the message quiet`() =
        runBlocking<Unit> {
            then = RuleThen(notify = RuleThen.NOTIFY_NEVER)
            router.route(message(1, Category.PERSONAL))
            assertThat(shade().size()).isEqualTo(0)
        }

    @Test
    fun `a scam warning comes through a silent rule`() =
        runBlocking<Unit> {
            then = RuleThen(notify = RuleThen.NOTIFY_NEVER)
            router.route(message(2, Category.SPAM, subCategory = SubCategory.SCAM))
            assertThat(shade().getNotification(NotificationIds.scam(2))).isNotNull()
        }

    @Test
    fun `a code comes through a silent rule`() =
        runBlocking<Unit> {
            then = RuleThen(notify = RuleThen.NOTIFY_NEVER)
            router.route(message(3, Category.OTP, otp = "123456"))
            assertThat(shade().size()).isEqualTo(1)
        }

    @Test
    fun `an offer the user wants to hear about uses the channel that is heard`() =
        runBlocking<Unit> {
            then = RuleThen(notify = RuleThen.NOTIFY_ALWAYS)
            router.route(message(4, Category.PROMOTIONAL))
            assertThat(posted(4).channelId).isEqualTo(Channels.MESSAGES)
        }

    @Test
    fun `a message a rule has read or archived needs no notification, unless the user asks for one`() =
        runBlocking<Unit> {
            then = RuleThen(markRead = true)
            router.route(message(5, Category.PERSONAL).copy(isRead = true))
            assertThat(posted(5)).isNull()

            then = RuleThen(markRead = true, notify = RuleThen.NOTIFY_ALWAYS)
            router.route(message(6, Category.PERSONAL).copy(isRead = true))
            assertThat(posted(6)).isNotNull()
        }
}
