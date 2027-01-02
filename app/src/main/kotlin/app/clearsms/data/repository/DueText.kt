package app.clearsms.data.repository

import app.clearsms.domain.model.ReminderType
import app.clearsms.domain.parser.BookingParser
import app.clearsms.domain.parser.BookingText
import app.clearsms.domain.parser.DueDetails
import app.clearsms.domain.parser.DueKind
import app.clearsms.domain.parser.DueReader
import app.clearsms.domain.parser.ReminderTypeClassifier
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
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
        val text = BookingText.withoutLinks(body.take(MAX_BODY))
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
        val day = dayIn(text, sent)
        return DueDraft(
            title = day?.first?.let { titleBefore(text, it) }?.takeIf { kind == null },
            kind = kind,
            about = about(details).takeIf { booking != null },
            date = day?.second?.takeIf { it >= from },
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

    fun about(details: DueDetails): String? =
        details.name
            ?: if (details.from != null &&
                details.to != null
            ) {
                "${details.from} \u2192 ${details.to}"
            } else {
                details.person ?: details.place
            }

    /** The start of the message, for an entry nothing better names. */
    fun opening(body: String): String? {
        val line =
            body
                .trim()
                .split(SENTENCE_END)
                .firstOrNull { it.count(Char::isLetter) >= TITLE_LENGTH.first }
                ?.trim() ?: return null
        if (line.length <= OPENING) return line
        return line.take(OPENING).substringBeforeLast(' ').trimEnd(' ', ',', ':', '-') + "\u2026"
    }

    private const val OPENING = 40
    private const val MAX_BODY = 2_000
    private val TITLE_LENGTH = 4..50
    private val parser = BookingParser()
    private val classifier = ReminderTypeClassifier()
    private val DAY = Regex("(?i)\\b(?:tomorrow|today|tonight|(?:mon|tues|wednes|thurs|fri|satur|sun)day)\\b")
    private val SENTENCE_END = Regex("[.!?]\\s+|\\n")
    private val LEAD_IN = Regex("(?i)(?:\\s+(?:is|are|on|at|by|for|this|next|from|due|back|moved|to|the|before))+\\s*$")
    private val AMOUNT = Regex("(?i)(?:\\brs\\.?|\\binr|\u20b9)\\s*(\\d[\\d,]*(?:\\.\\d{1,2})?)")
}
