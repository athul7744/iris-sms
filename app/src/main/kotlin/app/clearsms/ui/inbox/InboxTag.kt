package app.clearsms.ui.inbox

import app.clearsms.data.db.MessageEntity
import app.clearsms.domain.model.CurrencyCatalog
import app.clearsms.domain.model.MoneyFormat
import app.clearsms.domain.model.SubCategory
import app.clearsms.domain.parser.DeliveryParser
import app.clearsms.ui.components.AmountKind
import app.clearsms.ui.components.amountKindOf
import app.clearsms.ui.components.isBillDetails
import app.clearsms.ui.components.isBooking
import app.clearsms.ui.components.parsedAmount
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The one fact an inbox row shows beside its preview, or null when the message holds none. */
sealed interface InboxTag {
    /** A bill still to be paid; the preview states its amount. */
    data class Bill(
        val dueDate: String,
    ) : InboxTag

    /** The day of a trip or an appointment; [date] is null for today. */
    data class Booked(
        val date: String?,
    ) : InboxTag

    /** Money that moved, with "+" when it came in. A balance is never a tag. */
    data class Money(
        val amount: String,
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

    if (isBillDetails(details)) {
        val due = details["due_date"]?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        if (due == null || due.isBefore(today)) return null
        if (isBooking(details)) return InboxTag.Booked(if (due == today) null else day(due))
        return InboxTag.Bill(day(due))
    }
    val currency = details["currency"] ?: CurrencyCatalog.INR_CODE
    val amount = details["amount"]?.let { parsedAmount(it, currency) }
    val kind = amountKindOf(details)
    if (amount != null && kind == AmountKind.CREDIT) {
        return InboxTag.Money(MoneyFormat.signed(amount, positive = true, currencyCode = currency))
    }
    if (amount != null && kind == AmountKind.DEBIT) return InboxTag.Money(MoneyFormat.format(amount, currency))
    if (message.subCategory == SubCategory.DELIVERY) {
        val sent = Instant.ofEpochMilli(message.timestamp).atZone(zone).toLocalDate()
        val expected = deliveryParser.parse(message.sender, message.body)?.expectedDate(sent)
        if (expected == null || expected.isBefore(today)) return null
        return InboxTag.Arriving(if (expected == today) null else day(expected))
    }
    return null
}
