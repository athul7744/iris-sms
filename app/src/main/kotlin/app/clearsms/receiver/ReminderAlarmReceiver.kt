package app.clearsms.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.clearsms.data.db.ReminderDao
import app.clearsms.data.prefs.SettingsRepository
import app.clearsms.di.ApplicationScope
import app.clearsms.domain.model.ReminderType
import app.clearsms.notification.ReminderNotifier
import app.clearsms.ui.alerts.dueDay
import app.clearsms.ui.finance.MessageLookup
import app.clearsms.work.dueInfo
import app.clearsms.work.goesByItsTitle
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/**
 * Fires one day before a bill's due date (scheduled by
 * [app.clearsms.work.ReminderAlarmScheduler]) and shows the bill-due
 * notification.
 */
@AndroidEntryPoint
class ReminderAlarmReceiver : BroadcastReceiver() {
    @Inject
    lateinit var reminderNotifier: ReminderNotifier

    @Inject
    lateinit var reminderDao: ReminderDao

    @Inject
    lateinit var messageLookup: MessageLookup

    @Inject
    lateinit var settings: SettingsRepository

    @Inject
    @ApplicationScope
    lateinit var applicationScope: CoroutineScope

    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        if (intent.action != ACTION_BILL_DUE) return
        val reminderId = intent.getLongExtra(EXTRA_REMINDER_ID, 0L)
        // The notifier is suspend (it consults the Alerts section gate, so a
        // stale alarm registered before the section was disabled stays
        // silent); bridge the broadcast like SmsReceiver does.
        val pendingResult = goAsync()
        applicationScope.launch {
            try {
                // Read now, not when the alarm was set: a bill paid, dismissed
                // or deleted since then stays silent.
                val reminder = reminderDao.getById(reminderId)?.takeIf { it.dismissedAt == null } ?: return@launch
                val today = reminder.dueDay() == LocalDate.now()
                val info = reminder.dueInfo(messageLookup)
                val named = reminder.goesByItsTitle(info.kind)
                if (named || reminder.type == ReminderType.TRAVEL || reminder.type == ReminderType.DELIVERY) {
                    reminderNotifier.notifyDated(
                        reminderId = reminderId,
                        info = info,
                        timeFormat = settings.timeFormat.first(),
                        today = today,
                        title = reminder.label.takeIf { named },
                        amount = reminder.totalDue.takeIf { named },
                    )
                } else {
                    reminderNotifier.notifyBillDue(reminderId, reminder.bankName, reminder.accountLast4, reminder.totalDue, today)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_BILL_DUE = "app.clearsms.action.BILL_DUE"
        const val EXTRA_REMINDER_ID = "reminder_id"
    }
}
