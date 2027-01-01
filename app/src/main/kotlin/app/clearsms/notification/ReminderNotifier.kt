package app.clearsms.notification

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.core.os.ConfigurationCompat
import app.clearsms.R
import app.clearsms.domain.model.CurrencyCatalog
import app.clearsms.domain.model.MoneyFormat
import app.clearsms.domain.model.StartDestination
import app.clearsms.domain.model.TimeFormat
import app.clearsms.domain.parser.DueInfo
import app.clearsms.ui.alerts.labelRes
import app.clearsms.ui.common.ClockFormat
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/** Bill-due reminder notification fired by the reminder alarm. */
@Singleton
class ReminderNotifier
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val sectionGate: NotificationSectionGate,
        private val textPrivacy: NotificationTextPrivacy = NotificationTextPrivacy { false },
    ) {
        /**
         * The bill-due reminder is the Alerts section's voice, so it follows
         * the Alerts flag. Alarms are not even scheduled while Alerts is off
         * (see [app.clearsms.work.ReminderAlarmScheduler]); this check
         * covers an alarm registered BEFORE the section was disabled.
         */
        suspend fun notifyBillDue(
            reminderId: Long,
            bankName: String?,
            accountLast4: String?,
            totalDue: Double?,
            today: Boolean = false,
        ) {
            post(reminderId) { hide -> build(reminderId, bankName, accountLast4, totalDue, hideDetails = hide, today = today) }
        }

        /**
         * A journey, a booking, an appointment or a parcel: a date to keep.
         * One the user added brings its own [title] and maybe an [amount].
         */
        suspend fun notifyDated(
            reminderId: Long,
            info: DueInfo,
            timeFormat: TimeFormat,
            today: Boolean = false,
            title: String? = null,
            amount: Double? = null,
        ) = post(reminderId) { hide -> buildDated(reminderId, info, timeFormat, hide, today, title, amount) }

        private suspend fun post(
            reminderId: Long,
            build: (hideDetails: Boolean) -> android.app.Notification,
        ) {
            if (!sectionGate.allows(StartDestination.ALERTS)) return
            Channels.ensureCreated(context)
            val notification = build(textPrivacy.hideMessageText())
            try {
                NotificationManagerCompat.from(context).notify(REMINDER_NOTIFICATION_ID_BASE + (reminderId % 1000).toInt(), notification)
            } catch (_: SecurityException) {
                // POST_NOTIFICATIONS not granted; the inbox offers to turn them on.
            }
        }

        /**
         * Builds the reminder; internal so tests can inspect it. With
         * [hideDetails] (Hide message text in notifications, GitHub #192)
         * only the title shows: the bank, card digits and amount come from
         * a message, so they stay inside the locked app.
         */
        internal fun build(
            reminderId: Long,
            bankName: String?,
            accountLast4: String?,
            totalDue: Double?,
            hideDetails: Boolean = false,
            today: Boolean = false,
        ): android.app.Notification {
            val title = context.getString(if (today) R.string.bill_due_title_today else R.string.bill_due_title)
            val source =
                listOfNotNull(
                    bankName,
                    accountLast4?.let { context.getString(R.string.bill_due_account, it) },
                ).joinToString(" ")
            val text =
                if (totalDue != null) {
                    context.getString(if (today) R.string.bill_due_text_amount_today else R.string.bill_due_text_amount, source, totalDue)
                } else {
                    context.getString(if (today) R.string.bill_due_text_today else R.string.bill_due_text, source)
                }
            return base(reminderId, title, text.takeUnless { hideDetails })
        }

        /** "Appointment at 10:15", or "Delivery tomorrow" when the message gives no time. */
        internal fun buildDated(
            reminderId: Long,
            info: DueInfo,
            timeFormat: TimeFormat = TimeFormat.SYSTEM,
            hideDetails: Boolean = false,
            today: Boolean = false,
            ownTitle: String? = null,
            amount: Double? = null,
        ): android.app.Notification {
            val kind = context.getString(info.kind.labelRes())
            val name = ownTitle ?: kind
            val details = info.details
            val time =
                details.time?.let {
                    val locale = ConfigurationCompat.getLocales(context.resources.configuration)[0] ?: Locale.getDefault()
                    ClockFormat.clock(it, ClockFormat.is24Hour(context, timeFormat), locale)
                }
            val title =
                when {
                    hideDetails -> kind
                    time != null -> context.getString(R.string.dated_due_at, name, time)
                    today -> context.getString(R.string.dated_due_today, name)
                    else -> context.getString(R.string.dated_due_tomorrow, name)
                }
            val route = if (details.from != null && details.to != null) "${details.from} \u2192 ${details.to}" else null
            val text =
                listOfNotNull(
                    // Reminder amounts are always rupees (see ReminderParser).
                    amount?.let { MoneyFormat.format(it, CurrencyCatalog.INR_CODE) },
                    route,
                    details.vehicle,
                    details.name,
                    details.person?.takeUnless { it in name },
                    details.place?.takeUnless { it in name },
                    details.boarding,
                    details.seat,
                ).joinToString(" \u00b7 ")
                    .ifEmpty { null }
            return base(reminderId, title, text.takeUnless { hideDetails })
        }

        private fun base(
            reminderId: Long,
            title: String,
            text: String?,
        ): android.app.Notification {
            val contentIntent =
                PendingIntent.getActivity(
                    context,
                    reminderId.toInt(),
                    Intent(Intent.ACTION_VIEW, "irissms://alerts".toUri())
                        .setClassName(context, "app.clearsms.MainActivity")
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
            return NotificationCompat
                .Builder(context, Channels.SUMMARY)
                .setSmallIcon(R.drawable.ic_notification)
                .setColor(ContextCompat.getColor(context, R.color.notif_accent_due))
                .setContentTitle(title)
                .setContentText(text)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setContentIntent(contentIntent)
                .setAutoCancel(true)
                .build()
        }

        private companion object {
            const val REMINDER_NOTIFICATION_ID_BASE = 60_000
        }
    }
