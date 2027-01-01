package app.clearsms.ui.components

import app.clearsms.domain.model.CurrencyCatalog
import app.clearsms.domain.parser.AmountParser
import app.clearsms.domain.parser.DueReader

/**
 * Semantic meaning of a rendered amount, mapped to a fixed color
 * ([app.clearsms.ui.theme.SemanticAmountColors] - never the dynamic
 * Material palette).
 */
enum class AmountKind {
    /** Money left an account - plain ink, no sign. */
    DEBIT,

    /** Money arrived - always green, with a plus. */
    CREDIT,

    /** A balance report with no movement - plain ink. */
    BALANCE,
}

/**
 * Detail-map keys written only for bill/payment reminders (due date, total
 * due, minimum due). Their presence means the amount is informational - a
 * bill to be paid, not money that moved - so it must never render as a
 * debit.
 */
private val BILL_MARKER_KEYS = setOf("due_date", "total_due", "min_due")

/** A stored figure as a number. It is kept as the message wrote it, so it may hold separators ("1,20,000.75"). */
fun parsedAmount(
    raw: String,
    currency: String,
): Double? = AmountParser.parse(raw, CurrencyCatalog.of(currency))

/** True when the extraction map describes a bill/payment reminder. */
fun isBillDetails(details: Map<String, String>): Boolean = BILL_MARKER_KEYS.any { it in details }

/** A trip, a stay, a show or an appointment: its date is when it happens, not when it falls due. */
fun isBooking(details: Map<String, String>): Boolean = DueReader.readLabel(details["label"]).kind != null

/**
 * Derives the [AmountKind] from a message's parsed extraction map
 * ([app.clearsms.data.db.MessageEntity.extractedDataJson] decoded).
 *
 * Bill/reminder-derived amounts win first: a bill is informational (nothing
 * moved yet), so it always gets the [AmountKind.BALANCE]
 * treatment - even if a parser also stamped a debit `type` on
 * the same message. Otherwise an explicit `type` wins; a parsed `balance`
 * with no transaction type is a balance-only message; anything else has no
 * semantic amount.
 */
fun amountKindOf(details: Map<String, String>): AmountKind? =
    when {
        isBillDetails(details) -> AmountKind.BALANCE
        details["type"]?.lowercase() == "debit" -> AmountKind.DEBIT
        details["type"]?.lowercase() == "credit" -> AmountKind.CREDIT
        "balance" in details -> AmountKind.BALANCE
        else -> null
    }
