package app.clearsms.domain.parser

import app.clearsms.domain.model.ParsedReminder
import app.clearsms.domain.model.ReminderType
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Finds a dated booking the bundled rules do not cover: a bus ticket, an
 * appointment, a film, a hotel stay, a cab, or a train or flight from a
 * booking site. Stored as [ReminderType.TRAVEL], which already behaves right
 * for them: never late, never a payment, gone to Older the day after.
 *
 * It needs three things at once: words that say something IS booked, one
 * clear [DueKind], and a date tied to the booking. Offers, codes, cancelled
 * or moved bookings and past dates never pass.
 */
class BookingParser {
    /** [anchor] is the day the message came: a booking is on that day or after it. */
    fun parse(
        sender: String,
        body: String,
        anchor: LocalDate,
    ): ParsedReminder? {
        // A person writing about plans is not a ticket.
        if (PHONE_NUMBER.matches(sender)) return null
        val text = BookingText.withoutLinks(body.take(MAX_BODY)).replace(ADVICE, " ")
        if (NOT_A_BOOKING.containsMatchIn(text)) return null
        if (VETOES.any { GuardLibrary.matches(it, text) }) return null
        val kind = BookingText.kindOf(sender, text) ?: return null
        if (!BOOKED.containsMatchIn(text) && (kind !in ARRANGED_KINDS || !ARRANGED.containsMatchIn(text))) return null
        val date = bookingDate(kind, text, anchor) ?: return null
        return ParsedReminder(type = ReminderType.TRAVEL, dueDate = date, label = label(kind, BookingText.read(kind, text)))
    }

    /** The first date written anywhere in [text], and where it stands. */
    internal fun firstDate(
        text: String,
        anchor: LocalDate,
    ): Pair<IntRange, LocalDate>? = datesIn(text, anchor).firstOrNull()

    /** Every date written in [text], in order, and where each stands. */
    internal fun datesIn(
        text: String,
        anchor: LocalDate,
    ): Sequence<Pair<IntRange, LocalDate>> =
        ANY_DATE.findAll(text).mapNotNull { match ->
            dates.parseDate(plainDate(match.groupValues[1]), anchor)?.let { match.range to it }
        }

    private fun bookingDate(
        kind: DueKind,
        text: String,
        anchor: LocalDate,
    ): LocalDate? {
        val anchors =
            when (kind) {
                DueKind.HOTEL -> CHECK_IN_DATES + DATES
                DueKind.EVENT -> DATES + SHOW_DATES
                else -> DATES
            }
        val raw =
            anchors.firstNotNullOfOrNull { pattern ->
                pattern
                    .findAll(text)
                    .mapNotNull { it.groups[1] }
                    .firstOrNull {
                        val lead = text.substring(0, it.range.first).takeLast(LEAD)
                        // "Your slot is booked on 12 Jan" is the day itself; a ticket's is the day it was bought.
                        !OTHER_DATE_LEAD.containsMatchIn(lead) && (kind == DueKind.APPOINTMENT || !BOUGHT_LEAD.containsMatchIn(lead))
                    }?.value
            }
        if (raw == null) {
            if (kind != DueKind.APPOINTMENT) return null
            val day = APPOINTMENT_DAY.find(text)?.groupValues?.get(1) ?: return null
            return if (day.equals("tomorrow", ignoreCase = true)) anchor.plusDays(1) else anchor
        }
        val plain = plainDate(raw)
        val date = dates.parseDate(plain, anchor) ?: return null
        val days = ChronoUnit.DAYS.between(anchor, date)
        // Without a year, a day just gone reads as next year's.
        val furthest = if (YEARLESS.matches(plain)) FURTHEST_YEARLESS else FURTHEST
        return date.takeIf { days in 0..furthest }
    }

    /** "Sat, 16th January 2027" as "16 Jan 2027", which [ReminderParser.parseDate] reads. */
    private fun plainDate(raw: String): String =
        raw
            .replace(ORDINAL, "$1")
            .replace(MONTH) { it.value.take(3) }
            .replace(DAY_MONTH, "$1 $2")
            .replace(YEAR_MARK, " ")
            .replace(SPACES, " ")
            .trim()

    private fun label(
        kind: DueKind,
        read: DueDetails,
    ): String {
        val route = if (read.from != null && read.to != null) "${read.from} to ${read.to}" else null
        return listOfNotNull(
            listOfNotNull(kind.word, read.vehicle).joinToString(" "),
            route,
            read.name,
            read.person,
            read.place,
            read.time?.let { if (kind.isJourney) "dep $it" else it.toString() },
        ).joinToString(DueReader.LABEL_JOIN)
    }

    private companion object {
        const val MAX_BODY = 2_000
        const val FURTHEST = 366L
        const val FURTHEST_YEARLESS = 180L

        /** Characters looked at before a date to see what it is the date of. */
        const val LEAD = 32

        val dates = ReminderParser()

        val VETOES = listOf(GuardId.MARKETING_PITCH, GuardId.VOUCHER, GuardId.SALES_OFFER)

        val PHONE_NUMBER = Regex("\\+?[\\d\\s-]{8,}")

        val BOOKED =
            Regex(
                "(?i)\\b(?:confirmed|booked|reserved|pnr|[em]-?ticket|" +
                    "ticket\\s*(?:no|id|number)|booking\\s*(?:id|no|number)|boarding\\s+point)\\b",
            )

        /** Enough for a visit or a ride. "Bus strike scheduled for 12 Jan" is not a ticket. */
        val ARRANGED =
            Regex(
                "(?i)\\b(?:scheduled|registered|your\\s+appointment|have\\s+an\\s+appointment|" +
                    "appointment\\s+(?:date|time|is|on|at|for)|reporting\\s+time)\\b",
            )
        val ARRANGED_KINDS = setOf(DueKind.APPOINTMENT, DueKind.CAB, DueKind.HOTEL)

        val NOT_A_BOOKING =
            Regex(
                "(?i)\\b(?:otp|one[- ]time\\s+pass\\w*|verification\\s+code|cancell?ed|rescheduled|postponed|refund(?:ed)?|" +
                    "not\\s+(?:been\\s+)?(?:confirmed|booked)|failed|unsuccessful|missed|feedback|debited|credited|spent|" +
                    "offers?|discount|cashback|coupon|promo|sale|voucher|maintenance|outage|shutdown)\\b|\\d\\s?%\\s?off|" +
                    "\\bbook\\s+(?:your|now|an?|at|today|bus|flight|train|tickets?)\\b",
            )

        /** "Can be rescheduled" and "never share your OTP" say nothing of this booking. The month May is not "may". */
        val ADVICE =
            Regex(
                "(?i)\\b(?:" +
                    "(?:can|(?<!\\d[ -])may(?!\\s*\\d)|cannot|could|if)\\b[^.\\n]{0,50}?\\b(?:cancell?ed|rescheduled|postponed|missed)" +
                    "(?:\\s*(?:or|and|/|,)\\s*\\w+)*|" +
                    "(?:never|not|don'?t)\\s+(?:share|disclose)\\b[^.\\n]{0,40})",
            )

        const val MONTHS = "(?:jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]{0,6}"

        /** The last part keeps "12 Jan 10:30" and "12 Jan 10 AM" from reading as the year 2010. */
        const val DATE =
            "(?:(?:mon|tue|wed|thu|fri|sat|sun)[a-z]{0,6}[,.]?\\s+)?((?<!\\d)(?:" +
                "\\d{1,2}[-/]\\d{1,2}[-/]\\d{2}(?:\\d{2})?(?!\\d)|" +
                "\\d{4}-\\d{2}-\\d{2}(?!\\d)|" +
                "\\d{1,2}(?:st|nd|rd|th)?[-/ ]?$MONTHS\\b(?:[-/ ,']{1,2}(?:\\d{4}|\\d{2})(?!\\d|[:.]\\d|\\s?[ap]\\.?m))?|" +
                "$MONTHS \\d{1,2},? \\d{4}(?!\\d)))"

        const val TIME = "\\d{1,2}(?:[:.]\\d{2})?\\s?(?:[ap]\\.?m\\.?|hrs)?"

        val ANY_DATE = Regex("(?i)$DATE")

        val CHECK_IN_DATES =
            listOf(
                Regex("(?i)\\bcheck-?\\s?in(?:\\s+date)?\\s*(?:is|on|from|:|-)?\\s*$DATE"),
                Regex("(?i)\\b(?:confirmed|booked|reserved)\\s+from\\s+$DATE"),
            )

        /** A film ticket sets the date beside the time with no word before it. */
        val SHOW_DATES = listOf(Regex("(?i)$DATE\\s*(?:,|at|@|\\|)?\\s*\\d{1,2}(?:[:.]\\d{2}|\\s?[ap]\\.?m)"))

        val DATES =
            listOf(
                "\\b(?:doj|dt|date\\s+of\\s+(?:journey|travel)|(?:journey|travel|departure|appointment|show|event)\\s+date|date)" +
                    "\\s*(?:is|on|:|-)*\\s*$DATE",
                "\\b(?:confirmed|scheduled|fixed|registered|booked|reserved)\\s+for\\s+(?:$TIME\\s*(?:,|on)?\\s+)?$DATE",
                "\\bslot\\s+(?:is\\s+|has\\s+been\\s+)?booked\\s+on\\s+$DATE",
                "\\b(?:confirmed|scheduled|fixed)\\s+(?:on|at)\\s+(?:$TIME\\s*(?:,|on)?\\s+)?$DATE",
                "\\b(?:appointment|slot|visit|interview|departs|departing|leaves|leaving)\\b[^\\n]{0,80}?\\b(?:on|for)\\s+$DATE",
                "\\bon\\s+$DATE\\s*(?:,|at|@|\\|)?\\s*\\d{1,2}(?:[:.]\\d{2}|\\s?[ap]\\.?m)",
                "\\d{1,2}(?:[:.]\\d{2}|\\s?[ap]\\.?m\\b)(?:\\s?[ap]\\.?m)?\\s*(?:,|on|,\\s*on)\\s+$DATE",
                "\\b[A-Z]{3}\\s?-\\s?[A-Z]{3}\\b[,\\s]+$DATE",
            ).map { Regex("(?i)$it") }

        /** The date a ticket was bought, runs out or opens for check-in is not the day itself. */
        val OTHER_DATE_LEAD =
            Regex(
                "(?i)\\b(?:(?:booking|issue|issued|order|payment|expiry|due|return|check-?\\s?out)\\s+date|issued\\s+on|" +
                    "paid\\s+on|created\\s+on|registered\\s+on|valid|validity|expir\\w*|till|until|before|by|opens?|closes?|" +
                    "check-?\\s?out|" +
                    "web\\s+check-?\\s?in)\\b[^.\\n]{0,14}$",
            )

        val BOUGHT_LEAD = Regex("(?i)\\bbooked\\s+on\\b[^.\\n]{0,14}$")

        val APPOINTMENT_DAY =
            Regex("(?i)\\bappointment\\b[^.\\n]{0,80}?\\b(?:is|scheduled|confirmed)\\s+(?:for\\s+|on\\s+)?(today|tomorrow)\\b")

        val MONTH = Regex("(?i)\\b$MONTHS|(?<=\\d)$MONTHS")
        val ORDINAL = Regex("(?i)(\\d)(?:st|nd|rd|th)\\b")
        val DAY_MONTH = Regex("(?i)(\\d{1,2})[-/ ]?([a-z]{3})")
        val YEAR_MARK = Regex("(?<=[A-Za-z])[-/,' ]+(?=\\d)")
        val YEARLESS = Regex("\\d{1,2} [A-Za-z]{3}")
        val SPACES = Regex("\\s+")
    }
}
