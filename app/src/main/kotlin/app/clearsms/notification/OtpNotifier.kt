package app.clearsms.notification

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.text.SpannableString
import android.text.Spanned
import android.text.style.TtsSpan
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.LayoutRes
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.clearsms.ConversationDeepLink
import app.clearsms.R
import app.clearsms.data.db.MessageEntity
import app.clearsms.domain.model.NotificationAction
import app.clearsms.domain.model.OtpDisplaySize
import app.clearsms.domain.model.StartDestination
import app.clearsms.ui.components.OtpCodeFit
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Heads-up notification for a received OTP.
 *
 * The code is rendered as spaced digits, sized according to the user's OTP
 * display-size setting, with the full message shown on expand. Copy is ALWAYS
 * available and Delete follows it; the last slot honors the user's
 * notification-action selection (see [NotificationActionPlanner.forOtp]).
 *
 * WHY A CUSTOM CONTENT VIEW: the setting used to be a `RelativeSizeSpan` on
 * the template title, which has no effect - since API 24
 * `Notification.safeCharSequence()` strips every RelativeSizeSpan and
 * AbsoluteSizeSpan from the title, text and bigText at set time (measured on
 * API 36: Option 1 and Option 5 both rendered 32 px digits, and a sized
 * bigText rendered at plain body size). The only template-friendly way to
 * size one line is [NotificationCompat.DecoratedCustomViewStyle] with a
 * small [RemoteViews] whose code TextView gets [RemoteViews.setTextViewTextSize]:
 * the system still draws the header, large icon, chevron, theming and action
 * buttons, so this stays Material You / OEM-skin friendly (the same pattern
 * [TransactionNotifier] uses for its colored amount). On API 23 androidx
 * renders the decoration from its own compat template and the size call is
 * API 16+, so the same code path applies there.
 *
 * It looks like the inbox's code card: the heading font in the messages
 * colour, on a tinted block once opened up.
 *
 * WHY THE PLAIN TEXT READS "482913 OTP from <sender>": what ignores custom
 * views shows it, wearables and Samsung's small pop-up among them. Samsung
 * puts a copy button there when it finds the unspaced code together with the
 * word OTP (tried on One UI 8: a spaced code, or a code alone, gets none).
 * [plainText] marks the code so TalkBack still reads it digit by digit.
 *
 * ONE COPY BUTTON IN EACH VIEW: the collapsed notification has its own small
 * one, and the opened one has Copy among its buttons, so the chip Android
 * adds there for a code it found is turned off.
 *
 * LOCKSCREEN: the OTP digits are in the text, so the notification is
 * [NotificationCompat.VISIBILITY_PRIVATE] with a digit-free public version
 * ("New OTP from <sender>"). This is the default with no setting - leaking
 * codes to anyone who can see the locked screen defeats the point of an OTP,
 * so private-by-default is the safer choice.
 */
@Singleton
class OtpNotifier
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val senderResolver: NotificationSenderResolver,
        private val iconFactory: SenderIconFactory,
        private val sectionGate: NotificationSectionGate,
        private val mutedSenderGate: MutedSenderGate,
        private val textPrivacy: NotificationTextPrivacy = NotificationTextPrivacy { false },
    ) {
        suspend fun notify(
            message: MessageEntity,
            otp: String,
            displaySize: OtpDisplaySize,
            selected: Set<NotificationAction> = MessageNotifier.DEFAULT_SELECTED,
        ) {
            // An OTP is a MESSAGE (OTP is an inbox category), so its
            // notification follows the Inbox flag - the operator's "any
            // incoming message notification" includes OTPs.
            if (!sectionGate.allows(StartDestination.INBOX)) return
            // A muted sender's OTP is quiet too - "mute means quiet" is the
            // predictable contract; the code stays visible and copyable
            // in-app (MutedSenderGate argues the trade-off).
            if (!mutedSenderGate.allows(message.sender)) return
            Channels.ensureCreated(context)
            try {
                NotificationManagerCompat
                    .from(context)
                    .notify(
                        notificationId(message.id),
                        build(message, otp, displaySize, selected, hideBody = textPrivacy.hideMessageText()),
                    )
            } catch (_: SecurityException) {
                // POST_NOTIFICATIONS not granted; the inbox offers to turn them on.
            }
        }

        /**
         * Builds the notification; internal so tests can inspect it without
         * posting. [hideBody] (Hide message text in notifications, GitHub
         * #192) leaves the message text out of the expanded view: the code
         * and the sender still show, the rest of the message (an amount, a
         * merchant) does not.
         */
        internal fun build(
            message: MessageEntity,
            otp: String,
            displaySize: OtpDisplaySize,
            selected: Set<NotificationAction>,
            hideBody: Boolean = false,
        ): Notification {
            // Same resolution chain as the UI (contact → directory → brand → raw).
            val resolved = senderResolver.resolve(message.sender)
            val senderName = resolved.name
            // Sender identity (logo/photo/tile) carries no digits, so it is
            // safe on the lockscreen public version too.
            val largeIcon = iconFactory.largeIconFor(resolved)
            val publicVersion =
                NotificationCompat
                    .Builder(context, Channels.OTP)
                    .setSmallIcon(R.drawable.ic_notification)
                    .setLargeIcon(largeIcon)
                    // Digit-free on purpose: no OTP on the lockscreen.
                    .setContentTitle(context.getString(R.string.otp_public_title, senderName))
                    .build()
            val builder =
                NotificationCompat
                    .Builder(context, Channels.OTP)
                    .setSmallIcon(R.drawable.ic_notification)
                    .setLargeIcon(largeIcon)
                    // Title/text stay set for accessibility services and
                    // surfaces that ignore custom views (e.g. wearables).
                    .setContentTitle(senderName)
                    .setContentText(plainText(otp, context.getString(R.string.otp_from, senderName)))
                    .setStyle(NotificationCompat.DecoratedCustomViewStyle())
                    .setColor(ContextCompat.getColor(context, R.color.notif_accent_messages))
                    .setAllowSystemGeneratedContextualActions(false)
                    .setCustomContentView(
                        codeView(R.layout.notification_otp, otp, senderName, notificationFontSp(displaySize)).apply {
                            setOnClickPendingIntent(R.id.otp_copy, otpAction(OtpActionReceiver.ACTION_COPY, message, otp))
                        },
                    ).setCustomBigContentView(
                        codeView(R.layout.notification_otp_big, otp, senderName, expandedFontSp(displaySize))
                            .apply {
                                if (hideBody) {
                                    setViewVisibility(R.id.otp_body, View.GONE)
                                } else {
                                    setTextViewText(R.id.otp_body, message.body)
                                }
                            },
                    ).setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                    .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                    .setPublicVersion(publicVersion)
                    // Tap opens the conversation at the OTP message - the same
                    // convention every other notifier follows (GitHub issue #8
                    // family: a notification whose tap does nothing reads as
                    // broken even when its actions work).
                    .setContentIntent(conversationIntent(message))
                    .setAutoCancel(true)
            // With the message text hidden, Delete is left to the app: the
            // code shows, but not the message being deleted.
            for (action in NotificationActionPlanner.forOtp(selected, deletable = !hideBody)) {
                when (action) {
                    NotificationAction.COPY_OTP -> {
                        builder.addAction(
                            0,
                            context.getString(R.string.action_copy),
                            otpAction(OtpActionReceiver.ACTION_COPY, message, otp),
                        )
                    }

                    NotificationAction.SHARE_OTP -> {
                        builder.addAction(
                            0,
                            context.getString(R.string.action_share),
                            otpAction(OtpActionReceiver.ACTION_SHARE, message, otp),
                        )
                    }

                    NotificationAction.DELETE -> {
                        builder.addAction(
                            0,
                            context.getString(R.string.action_delete),
                            otpAction(OtpActionReceiver.ACTION_DELETE, message, otp),
                        )
                    }

                    NotificationAction.MARK_READ -> {
                        MessageActionFactory
                            .build(context, message, notificationId(message.id), listOf(NotificationAction.MARK_READ))
                            .forEach(builder::addAction)
                    }

                    // Planner never emits REPLY, CALL or generic SHARE for OTP
                    // notifications (an OTP is a code to copy, not a person to
                    // answer or phone; OTP has its own SHARE_OTP action above).
                    NotificationAction.REPLY -> {
                        Unit
                    }

                    NotificationAction.CALL -> {
                        Unit
                    }

                    NotificationAction.SHARE -> {
                        Unit
                    }
                }
            }
            return builder.build()
        }

        /** Inflates one of the custom layouts with the code at the chosen size and the sender line. */
        private fun codeView(
            @LayoutRes layout: Int,
            otp: String,
            senderName: String,
            fontSp: Int,
        ): RemoteViews =
            RemoteViews(context.packageName, layout).apply {
                // Drawn in two groups like the inbox's card, read out digit by digit.
                setTextViewText(R.id.otp_code, OtpCodeFit.grouped(otp))
                setContentDescription(R.id.otp_code, buildTitle(otp))
                setTextViewTextSize(R.id.otp_code, TypedValue.COMPLEX_UNIT_SP, fontSp.toFloat())
                setTextViewText(R.id.otp_sender, context.getString(R.string.otp_from, senderName))
            }

        fun cancel(messageId: Long) {
            NotificationManagerCompat.from(context).cancel(notificationId(messageId))
        }

        private fun otpAction(
            action: String,
            message: MessageEntity,
            otp: String,
        ): PendingIntent {
            val intent =
                Intent(context, OtpActionReceiver::class.java)
                    .setAction(action)
                    .putExtra(OtpActionReceiver.EXTRA_MESSAGE_ID, message.id)
                    .putExtra(OtpActionReceiver.EXTRA_OTP, otp)
            val requestOffset =
                when (action) {
                    OtpActionReceiver.ACTION_COPY -> 0
                    OtpActionReceiver.ACTION_SHARE -> 1
                    else -> 2
                }
            return PendingIntent.getBroadcast(
                context,
                ((message.id % 100_000) * 4 + requestOffset).toInt(),
                intent,
                NotificationIntents.flags(),
            )
        }

        private fun notificationId(messageId: Long) = NotificationIds.otp(messageId)

        /**
         * Deep link into the conversation, scrolled to the OTP message -
         * mirrors [TransactionNotifier.contentIntent] (explicit component so
         * no other app claiming the scheme can intercept it).
         */
        private fun conversationIntent(message: MessageEntity): PendingIntent {
            val intent =
                ConversationDeepLink
                    .intent(context, message.threadId, message.id)
                    .putExtra(MessageNotifier.EXTRA_THREAD_ID, message.threadId)
                    .putExtra(MessageActionReceiver.EXTRA_MESSAGE_ID, message.id)
            return PendingIntent.getActivity(
                context,
                notificationId(message.id),
                intent,
                NotificationIntents.flags(),
            )
        }

        companion object {
            /** [otp] before [from], read out one character at a time. */
            internal fun plainText(
                otp: String,
                from: String,
            ): CharSequence =
                SpannableString("$otp $from").apply {
                    setSpan(TtsSpan.VerbatimBuilder(otp).build(), 0, otp.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }

            /**
             * "123456" → "1 2 3 4 5 6". Spacing the digits is what makes
             * TalkBack read them one at a time instead of as "one hundred
             * twenty-three thousand..."; the clipboard gets the unspaced
             * [otp] via [OtpActionReceiver], never this string.
             */
            fun buildTitle(otp: String): CharSequence = otp.toCharArray().joinToString(" ")

            /**
             * Code-line text size per option, in sp - strictly increasing,
             * and small enough that the code and its sender fit the 48dp a
             * collapsed notification gives its content.
             */
            internal fun notificationFontSp(displaySize: OtpDisplaySize): Int =
                when (displaySize) {
                    OtpDisplaySize.OPTION_1 -> 18
                    OtpDisplaySize.OPTION_2 -> 20
                    OtpDisplaySize.OPTION_3 -> 21
                    OtpDisplaySize.OPTION_4 -> 22
                    OtpDisplaySize.OPTION_5 -> 24
                }

            /** The code's size once the notification is opened up, where there is room. */
            internal fun expandedFontSp(displaySize: OtpDisplaySize): Int =
                when (displaySize) {
                    OtpDisplaySize.OPTION_1 -> 24
                    OtpDisplaySize.OPTION_2 -> 28
                    OtpDisplaySize.OPTION_3 -> 32
                    OtpDisplaySize.OPTION_4 -> 36
                    OtpDisplaySize.OPTION_5 -> 40
                }
        }
    }
