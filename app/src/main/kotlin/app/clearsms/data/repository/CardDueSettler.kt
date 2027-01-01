package app.clearsms.data.repository

import app.clearsms.data.db.CreditMessage
import app.clearsms.data.db.ReminderDao
import app.clearsms.data.db.ReminderEntity
import app.clearsms.data.db.TransactionDao
import app.clearsms.domain.model.ReminderType
import app.clearsms.domain.parser.SenderNameResolver
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Closes a credit card bill once the messages say it was paid. A closed bill
 * rests in Older, as if the user had marked it paid, and can be restored.
 */
@Singleton
class CardDueSettler
    @Inject
    constructor(
        private val reminderDao: ReminderDao,
        private val transactionDao: TransactionDao,
    ) {
        /** Call when [body] has just been stored; only a card payment does any work. */
        suspend fun onMessage(body: String) {
            if (isCardBillPayment(body)) settle()
        }

        /** Checks every open card bill, after an import or a re-sort. */
        suspend fun settle() {
            val bills = reminderDao.getAll().filter { it.type == ReminderType.CREDIT_CARD }
            val since = bills.filter { it.dismissedAt == null }.minOfOrNull { it.createdAt } ?: return
            val payments = transactionDao.creditsSince(since).filter { isCardBillPayment(it.body) }
            if (payments.isEmpty()) return
            for ((paidAt, ids) in paid(bills, payments)) reminderDao.setDismissed(ids, paidAt)
        }

        companion object {
            /** Rupees a payment may fall short by: bills are paid to the nearest rupee. */
            private const val ROUNDING = 1.0

            private val CARD = Regex("(?i)\\bcredit\\s*card\\b|\\bcard\\b|\\bcc\\b")

            /** "Card ending 1005", for a payment stored without its card. */
            private val CARD_TAIL = Regex("(?i)\\bcard\\b\\D{0,24}(\\d{4})(?!\\d)")
            private val PAID =
                Regex(
                    "(?i)\\bpayment\\b[^\\n]{0,120}?\\b(?:received|credited|successful|processed|made|posted)\\b|" +
                        "\\breceived\\s+(?:your\\s+|a\\s+)?payment\\b|\\bthank\\s+you\\s+for\\s+(?:your\\s+|the\\s+|making\\s+(?:a\\s+|the\\s+)?)?payment\\b",
                )
            private val NOT_A_PAYMENT = Regex("(?i)\\b(?:refund\\w*|revers\\w*|cashback|failed|declined|unsuccessful|is\\s+due)\\b")

            fun isCardBillPayment(body: String): Boolean =
                CARD.containsMatchIn(body) && PAID.containsMatchIn(body) && !NOT_A_PAYMENT.containsMatchIn(body)

            /**
             * The open bills [payments] (oldest first) cover, as the day each
             * was paid to the rows that hold it. Part payments add up; a bill
             * with something left to pay stays open.
             */
            internal fun paid(
                bills: List<ReminderEntity>,
                payments: List<CreditMessage>,
            ): List<Pair<Long, List<Long>>> {
                val open =
                    bills
                        .groupBy { ReminderDeduplication.identityOf(it) }
                        .values
                        .filter { rows -> rows.none { it.dismissedAt != null } }
                return open.mapNotNull { rows ->
                    val newest = rows.sortedByDescending { it.createdAt }
                    val owed =
                        newest.firstNotNullOfOrNull { it.totalDue }
                            ?: newest.firstNotNullOfOrNull { it.minDue }
                            ?: 0.0
                    val billedAt = rows.minOf { it.createdAt }
                    var sum = 0.0
                    payments
                        .filter { it.timestamp >= billedAt && pays(it, newest.first(), bills) }
                        .firstOrNull {
                            sum += it.amount
                            sum + ROUNDING > owed
                        }?.let { it.timestamp to rows.map(ReminderEntity::id) }
                }
            }

            /** The same card: its last four digits, or its bank when that is all the two share. */
            private fun pays(
                payment: CreditMessage,
                bill: ReminderEntity,
                bills: List<ReminderEntity>,
            ): Boolean {
                val bank = bank(bill.bankName)
                val payingBank = bank(payment.bankName)
                val sameBank = bank != null && bank == payingBank
                val card = bill.accountLast4?.ifBlank { null }
                val paidCard = payment.accountNumber.ifBlank { CARD_TAIL.find(payment.body)?.groupValues?.get(1) }
                if (card != null && paidCard != null) return card == paidCard && (sameBank || bank == null || payingBank == null)
                // With two cards from one bank, a payment that names neither says nothing.
                return sameBank &&
                    bills
                        .filter { bank(it.bankName) == bank }
                        .mapNotNull { it.accountLast4?.ifBlank { null } }
                        .distinct()
                        .size <= 1
            }

            private fun bank(name: String?): String? = SenderNameResolver.canonicalize(name)?.lowercase()?.ifBlank { null }
        }
    }
