package app.clearsms.data.repository

import app.clearsms.data.db.MessageEntity
import app.clearsms.data.db.ReminderDao
import app.clearsms.data.db.ReminderEntity
import app.clearsms.domain.model.ReminderType
import app.clearsms.domain.parser.BookingParser
import app.clearsms.domain.parser.BookingText
import app.clearsms.domain.parser.DueDetails
import app.clearsms.domain.parser.DueKind
import app.clearsms.domain.parser.DueReader
import app.clearsms.domain.parser.ReminderTypeClassifier
import app.clearsms.ui.finance.MessageLookup
import app.clearsms.work.ReminderAlarmScheduler
import app.clearsms.work.dueInfo
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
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
            val entry = reminderDao.findByRawSmsId(messageId) ?: return fromText(message, today)
            val info = entry.dueInfo(messages)
            return DueDraft(
                title =
                    entry.label?.takeIf {
                        entry.addedByUser || (entry.type != ReminderType.TRAVEL && entry.type != ReminderType.DELIVERY)
                    },
                kind = info.kind,
                about = about(info.details) ?: entry.bankName,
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
                    type = before?.type ?: typeOf(message),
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

        private fun typeOf(message: MessageEntity): ReminderType =
            when {
                bookingKind(message) != null -> ReminderType.TRAVEL
                classifier.classify(message.sender, message.body.take(MAX_BODY)) != null -> ReminderType.OTHER
                else -> ReminderType.EVENT
            }

        private fun bookingKind(message: MessageEntity): DueKind? = BookingText.kindOf(message.sender, message.body.take(MAX_BODY))

        private fun fromText(
            message: MessageEntity,
            today: LocalDate,
        ): DueDraft {
            val text = BookingText.withoutLinks(message.body.take(MAX_BODY))
            val sent = Instant.ofEpochMilli(message.timestamp).atZone(ZoneId.systemDefault()).toLocalDate()
            val booking = bookingKind(message)
            // An appointment's times and places are written like anyone's.
            val details = BookingText.read(booking ?: DueKind.APPOINTMENT, text)
            val amount =
                AMOUNT
                    .find(text)
                    ?.groupValues
                    ?.get(1)
                    ?.replace(",", "")
                    ?.toDoubleOrNull()
                    ?.takeIf { it > 0.0 }
            val kind = booking ?: DueReader.kindOf(ReminderType.OTHER, null, null, message.sender, text).takeIf { it != DueKind.OTHER_DATE }
            val day = dayIn(text, sent)
            return DueDraft(
                title = day?.first?.let { titleBefore(text, it) }?.takeIf { kind == null },
                kind = kind,
                about = about(details).takeIf { booking != null },
                date = day?.second?.takeIf { it >= today },
                time = details.time,
                // A ticket's price is paid already.
                amount = amount.takeIf { booking == null },
            )
        }

        /** The day the message names and where the words for it start. "Sunday" is the next one after it was sent. */
        private fun dayIn(
            text: String,
            sent: LocalDate,
        ): Pair<Int, LocalDate>? {
            parser.firstDate(text, sent)?.let { (range, date) -> return range.first to date }
            val word = DAY.find(text) ?: return null
            val date =
                when (val name = word.value.lowercase()) {
                    "tomorrow" -> sent.plusDays(1)
                    "today", "tonight" -> sent
                    else -> sent.with(TemporalAdjusters.next(DayOfWeek.valueOf(name.uppercase())))
                }
            return word.range.first to date
        }

        /** "Picnic by the lake" from "Picnic by the lake on 3 January". Null when that is no short phrase. */
        private fun titleBefore(
            text: String,
            dayAt: Int,
        ): String? =
            text
                .take(dayAt)
                .split(SENTENCE_END)
                .last()
                .replace(LEAD_IN, "")
                .trim(' ', ',', ':', '-')
                .takeIf { it.length in TITLE_LENGTH && it.count(Char::isLetter) >= TITLE_LENGTH.first }

        private fun about(details: DueDetails): String? =
            details.name
                ?: if (details.from != null &&
                    details.to != null
                ) {
                    "${details.from} \u2192 ${details.to}"
                } else {
                    details.person ?: details.place
                }

        private companion object {
            const val MAX_BODY = 2_000
            val TITLE_LENGTH = 4..50
            val parser = BookingParser()
            val classifier = ReminderTypeClassifier()
            val DAY = Regex("(?i)\\b(?:tomorrow|today|tonight|(?:mon|tues|wednes|thurs|fri|satur|sun)day)\\b")
            val SENTENCE_END = Regex("[.!?]\\s+|\\n")
            val LEAD_IN = Regex("(?i)(?:\\s+(?:is|are|on|at|by|for|this|next|from|due|the|before))+\\s*$")
            val AMOUNT = Regex("(?i)(?:\\brs\\.?|\\binr|\u20b9)\\s*(\\d[\\d,]*(?:\\.\\d{1,2})?)")
        }
    }
