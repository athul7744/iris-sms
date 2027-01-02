package app.clearsms.data.repository

import app.clearsms.data.db.MessageDao
import app.clearsms.data.db.MessageEntity
import app.clearsms.data.db.ReminderDao
import app.clearsms.data.db.ReminderEntity
import app.clearsms.domain.model.ReminderType
import app.clearsms.domain.parser.DeliveryParser
import app.clearsms.domain.parser.DeliveryStep
import app.clearsms.domain.parser.ParcelText
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/** Closes a parcel in Due once a message says it was delivered. It rests in Older and can be restored. */
@Singleton
class DeliveryDueSettler
    @Inject
    constructor(
        private val reminderDao: ReminderDao,
        private val messageDao: MessageDao,
    ) {
        /** Call when [body] has just been stored; only news of an arrival does any work. */
        suspend fun onMessage(body: String) {
            if (isDelivered(body)) settle()
        }

        /** Checks every open parcel, after an import or a re-sort. */
        suspend fun settle() {
            val open = reminderDao.getAll().filter { it.type == ReminderType.DELIVERY && it.dismissedAt == null }
            val since = open.minOfOrNull { it.createdAt } ?: return
            val arrivals = messageDao.aboutDeliverySince(since).filter { isDelivered(it.body) }
            if (arrivals.isEmpty()) return
            val senders = open.associate { it.id to messageDao.getById(it.rawSmsId)?.sender?.let(SenderNormalizer::normalize) }
            for (parcel in open) {
                val arrival = arrivals.firstOrNull { closes(it, parcel, open, senders) } ?: continue
                reminderDao.setDismissed(listOf(parcel.id), arrival.timestamp)
            }
        }

        private fun closes(
            arrival: MessageEntity,
            parcel: ReminderEntity,
            open: List<ReminderEntity>,
            senders: Map<Long, String?>,
        ): Boolean {
            if (arrival.id == parcel.rawSmsId) return true
            if (arrival.timestamp < parcel.createdAt) return false
            val number = parcel.label?.trim()?.takeIf { it.any(Char::isDigit) && !parcel.addedByUser }
            if (number != null && Regex("(?i)(?<![A-Z0-9])${Regex.escape(number)}(?![A-Z0-9])").containsMatchIn(arrival.body)) return true
            // Without a number on both sides, only the one parcel its sender has on the way can be meant.
            if (number != null && parser.parse(arrival.sender, arrival.body)?.reference != null) return false
            if (number != null && NUMBER.containsMatchIn(arrival.body)) return false
            val sender = senders[parcel.id] ?: return false
            return sender == SenderNormalizer.normalize(arrival.sender) &&
                arrival.timestamp - parcel.createdAt <= RECENT_MS &&
                open.none {
                    it.id != parcel.id && senders[it.id] == sender && it.createdAt <= arrival.timestamp && it.label != parcel.label
                }
        }

        companion object {
            private val RECENT_MS = TimeUnit.DAYS.toMillis(14)
            private val parser = DeliveryParser()

            /** Some parcel's or order's number. */
            private val NUMBER = Regex("(?i)(?<![A-Z0-9/=?-])(?=[A-Z0-9_-]*\\d{4})[A-Z0-9_-]{8,25}(?![A-Z0-9])")

            fun isDelivered(body: String): Boolean = ParcelText.read(body).step == DeliveryStep.DELIVERED
        }
    }
