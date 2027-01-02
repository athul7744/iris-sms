package app.clearsms.data.repository

import app.clearsms.domain.model.ReminderType
import app.clearsms.domain.parser.BookingParser
import app.clearsms.domain.parser.BookingText
import app.clearsms.domain.parser.DueDetails
import app.clearsms.domain.parser.DueKind
import app.clearsms.domain.parser.DueReader
import app.clearsms.domain.parser.ReminderTypeClassifier
import app.clearsms.domain.parser.TransactionParser
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/** Reads what any message could add to Due: its day, time, amount and a title. For the form, and for a rule that adds by itself. */
object DueText {
    fun typeOf(
        sender: String,
        body: String,
    ): ReminderType =
        when {
            bookingKind(sender, body) != null -> ReminderType.TRAVEL
            classifier.classify(sender, body.take(MAX_BODY)) != null -> ReminderType.OTHER
            else -> ReminderType.EVENT
        }

    private fun bookingKind(
        sender: String,
        body: String,
    ): DueKind? = BookingText.kindOf(sender, body.take(MAX_BODY))

    /** What the message says; a day before [from] is left out, being no use in Due. */
    fun read(
        sender: String,
        body: String,
        timestampMs: Long,
        from: LocalDate,
    ): DueDraft {
        // What was paid that day is done with; a payment still to come names a later one.
        val paid = transactions.parse(sender, body.take(MAX_BODY)) != null
        val text = plain(BookingText.withoutLinks(body.take(MAX_BODY)))
        val sent = Instant.ofEpochMilli(timestampMs).atZone(ZoneId.systemDefault()).toLocalDate()
        val booking = bookingKind(sender, body)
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
        val kind = booking ?: DueReader.kindOf(ReminderType.OTHER, null, null, sender, text).takeIf { it != DueKind.OTHER_DATE }
        val day = dayIn(text, sent)?.takeIf { (_, date) -> !paid || date > sent }
        return DueDraft(
            title = day?.first?.let { titleBefore(text, it) }?.takeIf { kind == null },
            kind = kind,
            about = about(details).takeIf { booking != null },
            date = day?.second?.takeIf { it >= from },
            time = details.time ?: day?.first?.let { timeAfter(text, it) },
            // A ticket's price is paid already.
            amount = amount.takeIf { booking == null },
        )
    }

    /**
     * The day the message names and where the words for it start: the first
     * one still to come when it was sent. The day something was bought, paid
     * or delivered is not it. "Sunday" is the next one after it was sent.
     */
    private fun dayIn(
        text: String,
        sent: LocalDate,
    ): Pair<Int, LocalDate>? {
        parser
            .datesIn(text, sent)
            .firstOrNull { (range, date) ->
                // Without a year, a day just gone reads as next year's.
                val rolledOver = text.substring(range).count(Char::isDigit) <= 2 && date.minusYears(1) >= sent.minusDays(JUST_GONE)
                date >= sent && !rolledOver && !isPast(text, range.first) && (date > sent || isAhead(text, range.first))
            }?.let { (range, date) -> return range.first to date }
        val word = DAY.findAll(text).firstOrNull { !isPast(text, it.range.first) } ?: return null
        val date =
            when (val name = word.value.lowercase()) {
                "tomorrow" -> sent.plusDays(1)
                "today", "tonight" -> sent
                else -> sent.with(TemporalAdjusters.next(DayOfWeek.entries.first { it.name.startsWith(name.take(3).uppercase()) }))
            }
        return word.range.first to date
    }

    /** "Paid on" or "delivered" right before a day says it is over, "to be paid on" that it is not. */
    private fun isPast(
        text: String,
        dayAt: Int,
    ): Boolean {
        val lead = text.substring(0, dayAt).takeLast(LEAD)
        return MOVED_FROM.containsMatchIn(lead) || (DONE.containsMatchIn(lead) && !TO_BE_DONE.containsMatchIn(lead))
    }

    /**
     * Whether the very day the message was sent, written as a date, is still to be met: "due on 4 January".
     * Most such dates only stamp what happened: "you logged in at 9:12 am on 4 January".
     */
    private fun isAhead(
        text: String,
        dayAt: Int,
    ): Boolean {
        val before = text.take(dayAt).split(SENTENCE_END).last()
        return AHEAD.containsMatchIn(before) && (!RECEIPT.containsMatchIn(before) || TO_BE_DONE.containsMatchIn(before))
    }

    /** A time right after the day, for messages that put nothing between them: "Friday 8pm". */
    private fun timeAfter(
        text: String,
        dayAt: Int,
    ): LocalTime? {
        val (hour, minute, half) = TIME_AFTER_DAY.find(text.substring(dayAt).take(LEAD * 2))?.destructured ?: return null
        val clock = hour.toInt().takeIf { it in 1..12 } ?: return null
        val minutes = (minute.ifEmpty { "0" }).toInt().takeIf { it < 60 } ?: return null
        return LocalTime.of(clock % 12 + if (half.lowercase() == "p") 12 else 0, minutes)
    }

    /** Writes the less usual ways to put a date or a time the way the readers know them. */
    private fun plain(text: String): String {
        var out = text.map { if (it in '\u0966'..'\u096F') '0' + (it - '\u0966') else it }.joinToString("")
        HINDI_MONTHS.forEach { (word, month) -> out = out.replace(word, month) }
        return out
            .replace(DOTTED, "$1/$2/$3")
            .replace(DAY_OF_MONTH, "$1 $2")
            .replace(MONTH_FIRST) { "${it.groupValues[2]} ${it.groupValues[1]}" }
            .replace(ON_MONTH_FIRST) { "${it.groupValues[1]} ${it.groupValues[3]} ${it.groupValues[2]}" }
            .replace(DAY_RANGE, "$1 $2")
            .replace(TIME_RANGE) {
                val (from, to, half) = it.destructured
                // "11-1 pm" starts in the morning.
                val start = from.substringBefore(':').substringBefore('.').toInt()
                val end = to.substringBefore(':').substringBefore('.').toInt()
                val first = if (half.lowercase() == "p" && start != 12 && (start > end || end == 12)) "a" else half
                "$from ${first}m"
            }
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
            .replace(GREETING, "")
            .replace(LEAD_IN, "")
            .trim(' ', ',', ':', '-', '|')
            .takeIf { it.length in TITLE_LENGTH && it.count(Char::isLetter) >= TITLE_LENGTH.first }

    fun about(details: DueDetails): String? =
        details.name
            ?: if (details.from != null &&
                details.to != null
            ) {
                "${details.from} \u2192 ${details.to}"
            } else {
                details.person ?: details.place
            }

    /** What a rule calls its entry: the words before the day, or the start of the message when they are too few to tell. */
    fun titleFor(
        draft: DueDraft,
        body: String,
    ): String? = draft.title?.let(::withoutMoney)?.takeIf { !VAGUE.containsMatchIn(it) } ?: opening(body) ?: draft.title

    /** "Maintenance" from "Maintenance of Rs 3,500 for January": Due shows the amount and the day beside it. */
    private fun withoutMoney(title: String): String =
        title
            .replace(MONEY_ON, "")
            .replace(LEAD_IN, "")
            .trim(' ', ',', ':', '-')
            .takeIf { it.count(Char::isLetter) >= TITLE_LENGTH.first } ?: title

    /** The start of the message, for an entry nothing better names. */
    fun opening(body: String): String? {
        val line =
            body
                .trim()
                .split(SENTENCE_END)
                .firstOrNull { it.count(Char::isLetter) >= TITLE_LENGTH.first }
                ?.trim() ?: return null
        val short = withoutMoney(line)
        if (short.length <= OPENING) return short
        return short.take(OPENING).substringBeforeLast(' ').trimEnd(' ', ',', ':', '-') + "\u2026"
    }

    private const val OPENING = 40
    private val MONEY_ON = Regex("(?i)\\s+(?:of\\s+|for\\s+|is\\s+)?(?:rs\\.?|inr|\u20b9)\\s*\\d.*$")
    private val VAGUE = Regex("(?i)^(?:see you|thank you|thanks|please|kindly|(?:bhai|register|reminder|notice|update|valid|expires)$)")
    private const val MAX_BODY = 2_000
    private val TITLE_LENGTH = 4..50
    private val parser = BookingParser()
    private val classifier = ReminderTypeClassifier()
    private val transactions = TransactionParser()
    private val DAY =
        Regex(
            "(?i)\\b(?:tomorrow|today|tonight|(?:mon|tues|wednes|thurs|fri|satur|sun)day|" +
                // "sat 3pm": a short name could be a word, so a time must follow.
                "(?:mon|tue|tues|wed|thu|thurs|fri|sat|sun)(?=,?\\s+(?:at\\s+)?\\d{1,2}(?:[:.]\\d{2})?\\s?[ap]\\.?m\\b))\\b",
        )
    private val SENTENCE_END = Regex("[.!?]\\s+|\\n")
    private val LEAD_IN =
        Regex(
            "(?i)(?:\\s+(?:is|are|on|at|by|for|this|next|from|due|back|moved|to|the|before|will|be|been|has|now|" +
                "scheduled|booked|confirmed|listed|held|till|until|upto))+\\s*$",
        )
    private val GREETING =
        Regex(
            "(?i)^\\s*(?:(?:dear|hi|hello|hey)\\b[^,!:\\n]{0,30}[,!:]|greetings[,!:]|reminder\\s*:|(?:gentle|kind)\\s+reminder\\s*:?)\\s*",
        )

    /** How much before or after a day is read with it. */
    private const val LEAD = 32
    private const val JUST_GONE = 60L
    private val DONE =
        Regex(
            "(?i)\\b(?:made|purchased|bought|placed|issued|received|paid|delivered|debited" +
                "|credited|dated|dt|registered|generated|created|" +
                "ordered|visited|visiting us|visit|sent|last|since|expired)\\.?\\s*(?:on|:|-)?\\s*" +
                "(?:(?:mon|tue|wed|thu|fri|sat|sun)[a-z]*,?\\s*)?$",
        )
    private val TO_BE_DONE =
        Regex("(?i)\\b(?:be|to|please|kindly|next|your)\\s+(?:made|paid|delivered|debited|credited|issued|sent|visit|received)\\b")
    private val MOVED_FROM = Regex("(?i)\\b(?:moved|shifted|changed|rescheduled|postponed|preponed|advanced)\\s+from\\s*$")
    private val AHEAD =
        Regex(
            "(?i)\\b(?:due|by|before|till|until|expir\\w+|last\\s+date|scheduled|appointment|interview|meeting|reminder|will|" +
                "is\\s+on|arriving|valid|starts?|ends?)\\b",
        )
    private val RECEIPT =
        Regex(
            "(?i)\\b(?:paid|received|debited|credited|delivered|purchased|ordered|spent|sent|used|transferred|deposited|withdrawn|done|txn|transaction)\\b",
        )
    private val TIME_AFTER_DAY = Regex("(?i)^[^.\\n]{0,36}?(?<![\\d:.])(\\d{1,2})(?:[:.](\\d{2}))?\\s?([ap])\\.?m\\b")
    private const val MONTHS = "(?:jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*"
    private val DOTTED = Regex("(?<![\\d.])(\\d{2})\\.(\\d{2})\\.(20\\d{2})(?![\\d.]*\\d)")
    private val DAY_OF_MONTH = Regex("(?i)\\b(\\d{1,2}(?:st|nd|rd|th)?)\\s+of\\s+($MONTHS)\\b")
    private val MONTH_FIRST = Regex("(?i)\\b($MONTHS)\\s+(\\d{1,2})(?:st|nd|rd|th)\\b")
    private val ON_MONTH_FIRST = Regex("(?i)\\b(on|by|before|till|until)\\s+($MONTHS)\\s+(\\d{1,2})\\b(?!,?\\s*20\\d{2})")
    private val DAY_RANGE = Regex("(?i)(?<![\\d/.-])(\\d{1,2})\\s?(?:-|\u2013|&|to|and)\\s?\\d{1,2}(?:st|nd|rd|th)?\\s+($MONTHS)\\b")
    private val TIME_RANGE =
        Regex("(?i)(?<![\\d:./-])(\\d{1,2}(?:[:.]\\d{2})?)\\s?(?:-|\u2013|to)\\s?(\\d{1,2}(?:[:.]\\d{2})?)\\s?([ap])\\.?m\\b")
    private val HINDI_MONTHS =
        mapOf(
            "\u091C\u0928\u0935\u0930\u0940" to "Jan",
            "\u092B\u093C\u0930\u0935\u0930\u0940" to "Feb",
            "\u092B\u0930\u0935\u0930\u0940" to "Feb",
            "\u092E\u093E\u0930\u094D\u091A" to "Mar",
            "\u0905\u092A\u094D\u0930\u0948\u0932" to "Apr",
            "\u091C\u0942\u0928" to "Jun",
            "\u091C\u0941\u0932\u093E\u0908" to "Jul",
            "\u0905\u0917\u0938\u094D\u0924" to "Aug",
            "\u0938\u093F\u0924\u0902\u092C\u0930" to "Sep",
            "\u0905\u0915\u094D\u091F\u0942\u092C\u0930" to "Oct",
            "\u0928\u0935\u0902\u092C\u0930" to "Nov",
            "\u0926\u093F\u0938\u0902\u092C\u0930" to "Dec",
        )
    private val AMOUNT = Regex("(?i)(?:\\brs\\.?|\\binr|\u20b9)\\s*(\\d[\\d,]*(?:\\.\\d{1,2})?)")
}
