package app.clearsms.ui.conversation

import app.clearsms.ui.components.BodyLinkFinder
import app.clearsms.ui.components.BodyLinkKind

/** One thing in a message worth copying on its own. */
data class MessagePart(
    /** What the sheet shows and what is copied: always the same. */
    val text: String,
    val kind: Kind,
    /** The message's own word for it ("PNR", "Order ID"), when it has one. */
    val name: String? = null,
) {
    enum class Kind { CODE, LINK, EMAIL, PHONE, UPI, AMOUNT, NUMBER }
}

/**
 * Finds what "Copy part" offers: the code, links, phone numbers, UPI IDs,
 * amounts, and anything that looks like a reference. Dates, times, years,
 * percentages and short numbers are left out; selecting text covers those.
 */
object MessageParts {
    private const val MAX_BODY = 2_000
    private const val MIN_NUMBER = 4
    private const val MIN_JOINED_NUMBER = 6
    private const val MIN_MIXED = 3

    private const val TOKEN = "[A-Za-z0-9](?:[A-Za-z0-9/_*-]|(?<=\\d)[.,](?=\\d))*(?<=[A-Za-z0-9])"

    private val upi = Regex("(?<![\\w.-])[A-Za-z0-9][\\w.-]+@[A-Za-z][A-Za-z0-9]+(?![\\w.-]*\\.[A-Za-z])")
    private val amount = Regex("(?i)(?:\\b(?:Rs\\.?|INR|USD|EUR|GBP|AED)|[\u20b9$\u20ac\u00a3])\\s*(\\d[\\d,]*(?:\\.\\d{1,2})?)")
    private val dateOrTime =
        Regex(
            "(?i)\\b(?:\\d{1,2}([-/.])\\d{1,2}\\1\\d{2,4}|\\d{4}-\\d{2}-\\d{2}|\\d{1,2}:\\d{2}(?::\\d{2})?|" +
                "\\d{1,2}(?:st|nd|rd|th)?[-\\s]?(?:jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*(?:[-\\s,']*\\d{2,4})?)\\b",
        )

    /** A word that names what follows it. The value is only looked at, so a later name still gets its turn. */
    private val named =
        Regex(
            "(?i)\\b(PNR|AWB|UTR|RRN|ARN|IFSC|" +
                "(?:ref(?:erence)?|txn|transaction|order|booking|invoice|policy|ticket|tracking|consumer|customer|application|" +
                "complaint|request|registration|folio|card|a/c|account|acct|docket|consignment|challan)(?:\\s*(?:no|number|id)\\b)?|" +
                "(?:(?:promo|coupon)\\s+)?code)\\b[\\s.:#-]*(?:is\\b[\\s:]*)?(?=($TOKEN))",
        )
    private val loose = Regex("(?<![A-Za-z0-9])$TOKEN(?![A-Za-z0-9%+])")
    private val year = Regex("(?:19|20)\\d{2}")

    fun find(
        body: String,
        code: String? = null,
    ): List<MessagePart> {
        val text = body.take(MAX_BODY)
        val taken = BooleanArray(text.length)
        val found = ArrayList<Pair<Int, MessagePart>>()

        fun free(range: IntRange) = range.none { taken[it] }

        fun take(range: IntRange) = range.forEach { taken[it] = true }

        fun add(
            range: IntRange,
            part: MessagePart,
        ) {
            if (!free(range)) return
            take(range)
            found += range.first to part
        }

        if (!code.isNullOrBlank()) {
            val at = text.indexOf(code)
            if (at >= 0) take(at until at + code.length)
            found += -1 to MessagePart(code, MessagePart.Kind.CODE)
        }
        for (link in BodyLinkFinder.find(text)) {
            val kind =
                when (link.kind) {
                    BodyLinkKind.WEB, BodyLinkKind.PAYMENT -> MessagePart.Kind.LINK
                    BodyLinkKind.EMAIL -> MessagePart.Kind.EMAIL
                    BodyLinkKind.PHONE -> MessagePart.Kind.PHONE
                }
            add(link.start until link.end, MessagePart(link.text, kind))
        }
        upi.findAll(text).forEach { add(it.range, MessagePart(it.value, MessagePart.Kind.UPI)) }
        // Without the symbol and the commas, so it pastes into a payment.
        amount.findAll(text).forEach {
            add(it.range, MessagePart(it.groupValues[1].replace(",", ""), MessagePart.Kind.AMOUNT))
        }
        dateOrTime.findAll(text).forEach { if (free(it.range)) take(it.range) }
        named.findAll(text).forEach { match ->
            val value = match.groups[2] ?: return@forEach
            if (!isNamedValue(match.groupValues[1], value.value)) return@forEach
            val name = match.groupValues[1].replaceFirstChar(Char::uppercaseChar)
            add(value.range, MessagePart(value.value, MessagePart.Kind.NUMBER, name))
        }
        loose.findAll(text).forEach {
            if (isReference(it.value)) add(it.range, MessagePart(it.value, MessagePart.Kind.NUMBER))
        }
        return found.sortedBy { it.first }.map { it.second }.distinctBy { it.text }
    }

    /** "AUR0RA" after PNR; "BOGO" after code, which needs no digit. */
    private fun isNamedValue(
        name: String,
        value: String,
    ): Boolean =
        value.length >= MIN_NUMBER &&
            (value.any(Char::isDigit) || (name.endsWith("code", ignoreCase = true) && value.all { it in 'A'..'Z' }))

    private fun isReference(value: String): Boolean {
        val digits = value.count(Char::isDigit)
        return when {
            // "24x7" and "100mbps" have only small letters; references have capitals.
            value.any(Char::isLetter) -> digits >= MIN_MIXED && value.any { it in 'A'..'Z' }

            value.any { it == '-' || it == '/' } -> digits >= MIN_JOINED_NUMBER

            else -> digits >= MIN_NUMBER && !year.matches(value)
        }
    }
}
