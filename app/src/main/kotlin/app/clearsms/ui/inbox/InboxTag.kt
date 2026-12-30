package app.clearsms.ui.inbox

import app.clearsms.data.db.MessageEntity
import app.clearsms.domain.model.CurrencyCatalog
import app.clearsms.domain.model.MoneyFormat
import app.clearsms.domain.model.SubCategory
import app.clearsms.domain.parser.DeliveryParser
import app.clearsms.ui.components.AmountKind
import app.clearsms.ui.components.amountKindOf
import app.clearsms.ui.components.isBillDetails
import app.clearsms.ui.components.parsedAmount
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The one fact an inbox row shows under its preview, or null when the message holds none. */
sealed interface InboxTag {
    /** A bill still to be paid. */
    data class Bill(
        val amount: String?,
        val dueDate: String,
    ) : InboxTag

    /** Money that moved. A balance is never a tag. */
    data class Money(
        val amount: String,
        val kind: AmountKind,
    ) : InboxTag

    /** A parcel due today ([date] null) or on a later day. */
    data class Arriving(
        val date: String?,
    ) : InboxTag

    data object Scam : InboxTag
}

private val deliveryParser = DeliveryParser()

/**
 * Picks the tag from what the app already extracted. Dates that have passed
 * give no tag: an old bill or parcel is no longer news.
 */
internal fun inboxTagFor(
    message: MessageEntity,
    details: Map<String, String>,
    locale: Locale,
    today: LocalDate = LocalDate.now(),
    zone: ZoneId = ZoneId.systemDefault(),
): InboxTag? {
    if (message.isOutgoing) return null
    if (message.subCategory == SubCategory.SCAM) return InboxTag.Scam

    fun day(date: LocalDate) = date.format(DateTimeFormatter.ofPattern("d MMM", locale))
    val currency = details["currency"] ?: CurrencyCatalog.INR_CODE

    if (isBillDetails(details)) {
        val due = details["due_date"]?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        if (due == null || due.isBefore(today)) return null
        val amount = (details["total_due"] ?: details["amount"])?.let { parsedAmount(it, currency) }
        return InboxTag.Bill(amount?.let { MoneyFormat.format(it, currency) }, day(due))
    }
    val amount = details["amount"]?.let { parsedAmount(it, currency) }
    val kind = amountKindOf(details)
    if (amount != null && (kind == AmountKind.DEBIT || kind == AmountKind.CREDIT)) {
        return InboxTag.Money(MoneyFormat.signed(amount, positive = kind == AmountKind.CREDIT, currencyCode = currency), kind)
    }
    if (message.subCategory == SubCategory.DELIVERY) {
        val sent = Instant.ofEpochMilli(message.timestamp).atZone(zone).toLocalDate()
        val expected = deliveryParser.parse(message.sender, message.body)?.expectedDate(sent)
        if (expected == null || expected.isBefore(today)) return null
        return InboxTag.Arriving(if (expected == today) null else day(expected))
    }
    return null
}
