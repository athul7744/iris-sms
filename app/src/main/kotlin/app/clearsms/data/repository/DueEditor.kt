package app.clearsms.data.repository

import app.clearsms.data.db.ReminderDao
import app.clearsms.data.db.ReminderEntity
import app.clearsms.domain.model.ReminderType
import app.clearsms.domain.parser.DueKind
import app.clearsms.ui.finance.MessageLookup
import app.clearsms.work.ReminderAlarmScheduler
import app.clearsms.work.dueInfo
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject

/** What the form opens with: the message's entry in Due, or what its text says. */
data class DueDraft(
    /** The entry's own title; null to make one from [kind] and [about]. */
    val title: String? = null,
    /** Null when the message says nothing of a trip, a visit or a bill. */
    val kind: DueKind? = null,
    /** "Hosur to Salem", "Sunrise Dental", "Axis Bank". */
    val about: String? = null,
    val date: LocalDate? = null,
    val time: LocalTime? = null,
    val amount: Double? = null,
    /** Due already has this message, so saving corrects it. */
    val inDue: Boolean = false,
)

/** Puts a message into Due by hand, or corrects what Iris read from it. */
class DueEditor
    @Inject
    constructor(
        private val reminderDao: ReminderDao,
        private val messages: MessageLookup,
        private val alarms: ReminderAlarmScheduler,
    ) {
        suspend fun draft(
            messageId: Long,
            today: LocalDate = LocalDate.now(),
        ): DueDraft? {
            val message = messages.byId(messageId) ?: return null
            val entry = reminderDao.findByRawSmsId(messageId) ?: return DueText.read(message.sender, message.body, message.timestamp, today)
            val info = entry.dueInfo(messages)
            return DueDraft(
                title =
                    entry.label?.takeIf {
                        entry.addedByUser || (entry.type != ReminderType.TRAVEL && entry.type != ReminderType.DELIVERY)
                    },
                kind = info.kind,
                about = DueText.about(info.details) ?: entry.bankName,
                date = entry.dueDate?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate() },
                time = info.details.time,
                amount = entry.totalDue,
                inDue = true,
            )
        }

        suspend fun save(
            messageId: Long,
            title: String,
            date: LocalDate,
            time: LocalTime?,
            amount: Double?,
            nowMs: Long = System.currentTimeMillis(),
        ) {
            val message = messages.byId(messageId) ?: return
            val before = reminderDao.findByRawSmsId(messageId)
            reminderDao.replaceForMessage(
                ReminderEntity(
                    // Its alarm is set under the id.
                    id = before?.id ?: 0L,
                    type = before?.type ?: DueText.typeOf(message.sender, message.body),
                    dueDate =
                        date
                            .atStartOfDay(ZoneId.systemDefault())
                            .toInstant()
                            .toEpochMilli(),
                    totalDue = amount,
                    // A least amount above the whole would be nonsense.
                    minDue = before?.minDue?.takeIf { amount != null && it <= amount },
                    accountLast4 = before?.accountLast4,
                    bankName = before?.bankName,
                    label = title.trim(),
                    rawSmsId = messageId,
                    createdAt = nowMs,
                    addedByUser = true,
                    dueMinutes = time?.let { it.hour * 60 + it.minute },
                ),
            )
            alarms.scheduleForMessage(messageId)
        }
    }
