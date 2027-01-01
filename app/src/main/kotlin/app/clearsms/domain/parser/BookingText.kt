package app.clearsms.domain.parser

import java.time.LocalTime

/**
 * Reads tickets and appointments: which kind it is, and each field the SMS
 * names. Every pattern is tied to its own keyword ("Seat No", "Boarding"), so
 * a stray number is never read as a seat.
 */
internal object BookingText {
    /** The kind the message names. Null when it names none, or more than one. */
    fun kindOf(
        sender: String,
        body: String,
    ): DueKind? {
        val text = withoutLinks(body)
        val named = WORDS.filter { (_, pattern) -> pattern.containsMatchIn(text) }.map { it.first }
        val upper = sender.uppercase()
        val from = SENDERS.firstOrNull { (_, keys) -> keys.any { it in upper } }?.first
        return when {
            from != null -> from.takeIf { named.isEmpty() || it in named }
            else -> named.singleOrNull()
        }
    }

    fun read(
        kind: DueKind,
        body: String,
    ): DueDetails {
        val text = withoutLinks(body)
        val route = if (kind.isJourney) route(text) else null
        val berths = if (kind == DueKind.TRAIN) berths(text) else emptyList()
        val coach = berths.map { it.first }.distinct().singleOrNull()
        return DueDetails(
            from = route?.first,
            to = route?.second,
            time = time(text),
            vehicle = vehicle(kind, text),
            coach = coach,
            seat =
                when {
                    coach != null -> berths.joinToString(", ") { it.second }
                    berths.isNotEmpty() -> berths.joinToString(", ") { "${it.first} ${it.second}" }
                    kind == DueKind.TRAIN || kind == DueKind.HOTEL || kind == DueKind.APPOINTMENT -> null
                    else -> first(SEATS, text)?.replace(SPACES, " ")
                },
            pnrTail = if (kind.isJourney) pnrTail(text) else null,
            operator = if (kind == DueKind.BUS) first(OPERATOR, text)?.let(::tidy) ?: first(TRAVELS, text)?.let(::tidy) else null,
            boarding = if (kind == DueKind.BUS || kind == DueKind.TRAIN) first(BOARDING, text)?.let(::tidy) else null,
            name = if (kind == DueKind.EVENT) (first(SHOW, text) ?: first(TICKET_FOR, text))?.trim() else null,
            person =
                if (kind == DueKind.APPOINTMENT) {
                    DOCTOR
                        .find(text)
                        ?.groupValues
                        ?.get(1)
                        ?.let { "Dr $it" }
                } else {
                    null
                },
            place =
                when (kind) {
                    DueKind.HOTEL -> (first(HOTEL, text) ?: first(PLACE, text))?.trim()
                    DueKind.EVENT, DueKind.APPOINTMENT -> first(PLACE, text)?.trim()
                    else -> null
                },
        )
    }

    /** "DNR-BXR" or "Hosur to Salem". */
    fun splitRoute(text: String): Pair<String, String>? {
        val ends = if (TO.containsMatchIn(text)) text.split(TO) else text.split('-')
        if (ends.size != 2) return null
        val (from, to) = ends.map { tidy(it) }
        return (from to to).takeIf { from != to && from.isPlace() && to.isPlace() }
    }

    /** "18:25", "18.25", "1825", "6:25 pm" or "7 PM". */
    fun clock(text: String): LocalTime? {
        val match = CLOCK.matchEntire(text.trim()) ?: return null
        val (hourMinute, minute, hourOnly, joined, half) = match.destructured
        val hour = (hourMinute + hourOnly + joined.take(2)).toIntOrNull() ?: return null
        val min = (minute + joined.drop(2)).ifEmpty { "0" }.toInt()
        val hour24 =
            when {
                half.isEmpty() -> hour

                hour !in 1..23 -> return null

                // "18:25 PM" turns up in real tickets.
                hour > 12 -> hour

                half.startsWith("p", ignoreCase = true) -> hour % 12 + 12

                else -> hour % 12
            }
        return if (hour24 in 0..23 && min in 0..59) LocalTime.of(hour24, min) else null
    }

    /** [body] without links, and with "10:15:00" as "10:15". */
    fun withoutLinks(body: String): String = body.replace(LINK, " ").replace(BLANKS, " ").replace(SECONDS, "$1")

    private fun time(text: String): LocalTime? =
        TIMES.firstNotNullOfOrNull { pattern ->
            pattern
                .find(text)
                ?.groupValues
                ?.get(1)
                ?.let(::clock)
        }

    private fun vehicle(
        kind: DueKind,
        text: String,
    ): String? =
        when (kind) {
            DueKind.TRAIN -> only(TRAIN_NUMBER.findAll(text).map { it.groupValues[1] })
            DueKind.FLIGHT -> only(FLIGHT_NUMBER.findAll(text).map { "${it.groupValues[1]} ${it.groupValues[2]}" })
            else -> null
        }

    private fun route(text: String): Pair<String, String>? {
        val named = NAMED_ROUTE.findAll(text).mapNotNull { splitRoute("${it.groupValues[1]} to ${it.groupValues[2]}") }.toList()
        if (named.isNotEmpty()) return only(named.asSequence())
        return only(
            CODE_ROUTE
                .findAll(text)
                .filter { it.groupValues[1] !in NOT_A_PLACE && it.groupValues[2] !in NOT_A_PLACE }
                .map { it.groupValues[1] to it.groupValues[2] },
        )
    }

    /** Two flights or two routes in one message: naming either could be wrong. */
    private fun <T> only(found: Sequence<T>): T? = found.distinct().toList().singleOrNull()

    private fun berths(text: String): List<Pair<String, String>> =
        BERTH
            .findAll(text)
            .map { it.groupValues[1] to it.groupValues[2] }
            .distinct()
            .toList()

    private fun pnrTail(text: String): String? =
        PNR
            .findAll(text)
            .map { it.groupValues[1] }
            .firstOrNull { pnr -> pnr.any(Char::isDigit) || (pnr.length == 6 && pnr != "STATUS" && pnr != "NUMBER") }
            ?.takeLast(4)

    private fun first(
        pattern: Regex,
        text: String,
    ): String? =
        pattern
            .find(text)
            ?.groupValues
            ?.get(1)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }

    /** "BENGALURU" reads as "Bengaluru"; station codes stay as they are. */
    private fun tidy(name: String): String =
        name
            .trim()
            .split(SPACES)
            .joinToString(" ") { word ->
                if (word.length > 5 && word.all(Char::isUpperCase)) word.take(1) + word.drop(1).lowercase() else word
            }

    private fun String.isPlace(): Boolean = length in 2..30 && first().isLetter()

    private const val TIME = "(\\d{1,2}[:.]\\d{2}(?!\\d|[:.]\\d)(?:\\s?[ap]\\.?m\\b)?|\\d{1,2}\\s?[ap]\\.?m\\b)"

    /** A name ends at punctuation or at the word that opens the next field. */
    private const val NAME_END =
        "(?=\\s*(?:[,.;|\\n(]|$)|\\s+(?:on|is|has|for|with|at|by|to|from|via|and|" +
            "confirmed|scheduled|booked|dep|doj|cls|class|pnr|seat|seats|time|date|trip)\\b|\\s+\\d)"

    private val LINK = Regex("(?i)\\bhttps?://\\S+")
    private val SECONDS = Regex("(?<![\\d:])(\\d{1,2}:\\d{2}):\\d{2}(?![\\d:])")
    private val BLANKS = Regex("[ \\t\\r\\u00a0]+")
    private val SPACES = Regex("\\s+")
    private val TO = Regex("(?i)\\s+to\\s+")

    private val CLOCK = Regex("(?i)(?:(\\d{1,2})[:.](\\d{2})|(\\d{1,2})(?=\\s?[ap])|(\\d{4}))\\s?(?:([ap])\\.?m\\.?|hrs?)?")

    private val SENDERS =
        listOf(
            DueKind.TRAIN to listOf("IRCTC", "IRSMSA"),
            DueKind.FLIGHT to listOf("INDIGO", "AKASA", "GOFRST", "SPICEJ", "AIRIND", "AIRVIS", "VSTARA"),
            DueKind.BUS to
                listOf(
                    "REDBUS",
                    "ABHIBS",
                    "ABHIBUS",
                    "KSRTC",
                    "TNSTC",
                    "MSRTC",
                    "APSRTC",
                    "TGSRTC",
                    "TSRTC",
                    "UPSRTC",
                    "RSRTC",
                    "GSRTC",
                    "HRTC",
                ),
        )

    private val WORDS =
        listOf(
            DueKind.FLIGHT to Regex("(?i)\\bflight\\b"),
            DueKind.TRAIN to Regex("(?i)\\btrain\\b|\\btrn\\s*[:.-]?\\s*(?:no\\.?\\s*)?\\d{4,5}\\b|\\birctc\\b"),
            DueKind.BUS to Regex("(?i)\\bbus\\b|\\bredbus\\b|\\babhibus\\b|\\b(?:ks|tns|ms|aps|tgs|ts|ups|rs|gs)rtc\\b|\\btnstc\\b"),
            DueKind.CAB to Regex("(?i)\\b(?:cab|taxi)\\b"),
            DueKind.HOTEL to Regex("(?i)\\b(?:hotel|resort|homestay)\\b"),
            DueKind.EVENT to
                Regex(
                    "(?i)\\b(?:movie|film|cinema|concert|bookmyshow|webinar|workshop)\\b|\\bshow\\s*(?:time|:)|\\btable\\s+(?:for|is|at)\\b",
                ),
            DueKind.APPOINTMENT to
                Regex(
                    "(?i)\\bappointment\\b|\\bpassport\\s+seva\\b|\\binterview\\b|\\btest\\s+drive\\b|" +
                        "\\b(?:home|sample)\\s+collection\\b|\\b(?:hall\\s+ticket|admit\\s+card)\\b|" +
                        "\\bslot\\s+(?:is\\s+|has\\s+been\\s+)?(?:booked|confirmed|scheduled)\\b",
                ),
        )

    private val TIMES =
        listOf(
            "\\bdp\\s*[:-]?\\s*$TIME",
            "\\bdep(?:arts?|arture)?\\.?(?:\\s*time)?\\s*(?:at|is|:|-)?\\s*$TIME",
            "\\bleaves\\s+at\\s+$TIME",
            "(?<![\\d:.])$TIME\\s*dep",
            "\\b(?:show|appointment|pick-?\\s?up|slot|reporting)?\\s*time\\s*(?:is|:|-)?\\s*$TIME",
            "\\bcheck-?\\s?in\\b[^\\n]{0,30}?(?<![\\d:.-])$TIME",
            // Right after a date, or right before one.
            "\\d(?:st|nd|rd|th)?[-/ ]?(?:[A-Za-z]{3,9}|\\d{1,2})[-/ ,']{0,2}\\d{0,4}\\s*(?:,|at|@|\\|)?\\s*(?<![\\d:.-])$TIME",
            "(?<![\\d:.])$TIME\\s*(?:,|on)",
            "\\bat\\s+$TIME",
        ).map { Regex("(?i)$it") }

    private val TRAIN_NUMBER = Regex("(?i)\\btr(?:ai)?n\\s*(?:no\\.?|number)?\\s*[:.-]?\\s*(\\d{5})\\b")
    private val FLIGHT_NUMBER = Regex("\\b(6E|AI|IX|UK|SG|QP|G8|I5|9I|S5|EK|EY|QR|SQ|TK|LH|BA)[ -]?(\\d{2,4})\\b")

    /** A coach and its berth: "B4 27", "P1-B2,15", "CNF/S5/42". P1 and P2 are passengers. */
    private val BERTH = Regex("\\b((?!P\\d)[A-Z]{1,2}\\d{1,2})[ ,/-]{1,2}(\\d{1,2})\\b(?![:.]\\d)")

    private val PNR = Regex("\\b(?i:pnr)\\s*(?i:no\\.?|number)?\\s*(?i:is\\s)?[\\s:.-]{0,4}([A-Z0-9]{5,12})\\b")

    private val NAMED_ROUTE =
        Regex(
            "(?i)\\bfro?m\\s*[:-]?\\s*([A-Z][A-Z .()]{1,28}?)[\\s,]*\\bto\\s*[:-]?\\s*([A-Z][A-Z ()]{1,28}?)$NAME_END",
        )
    private val CODE_ROUTE = Regex("(?<![A-Za-z0-9-])([A-Z]{2,5})(?:\\(T?\\d\\))?\\s?-\\s?([A-Z]{2,5})(?:\\(T?\\d\\))?(?![A-Za-z0-9-])")
    private val NOT_A_PLACE =
        "PNR TRN TKT IRCTC IR CRIS CNF WL RAC PG SMS ID REF DOJ NO TIN AC OTP".split(' ').toSet()

    private val SEATS =
        Regex(
            "(?i)\\bseats?\\b\\s*(?:nos?\\b\\.?|numbers?\\b)?\\s*(?:\\(s\\))?\\s*[.:#-]*\\s*" +
                "((?:[A-Z]{1,8}-)?[A-Z]{0,2}\\d{1,3}[A-Z]{0,2}(?:\\s?,\\s?(?:[A-Z]{1,8}-)?[A-Z]{0,2}\\d{1,3}[A-Z]{0,2})*)(?![A-Z0-9/:])",
        )
    private val OPERATOR = Regex("(?i)\\b(?:operator|travels|corporation)\\s*:\\s*([A-Z][A-Z0-9 &'-]{1,30}?)$NAME_END")
    private val TRAVELS = Regex("\\b([A-Z][A-Za-z]{2,15}(?: [A-Z][A-Za-z]{2,15})? Travels)\\b")
    private val BOARDING =
        Regex(
            "(?i)\\bboarding\\s*(?:point|from|at)?\\s*[:-]?\\s*(?!pass\\b|gate\\b|time\\b|closes\\b|point\\b|from\\b|at\\b|is\\b|will\\b)" +
                "([A-Z][A-Z0-9 &'-]{1,34}?)(?=\\s+only\\b|$NAME_END)",
        )

    private val DOCTOR = Regex("\\bD[rR]\\.?\\s+([A-Z][A-Za-z]*\\.?(?:\\s[A-Z][A-Za-z]+){0,2})")
    private val PLACE =
        Regex(
            "\\b(?i:at|from|venue\\s*:)\\s+([A-Z][A-Za-z0-9&' -]{2,40}?)" +
                "(?=\\s*(?:[,.;|\\n(]|$)|\\s+(?i:on|is|has|for|with|at|confirmed|scheduled|booked)\\b)",
        )
    private val HOTEL =
        Regex(
            "\\b((?:Hotel|Resort)\\s[A-Z][A-Za-z0-9&' ]{1,30}?|[A-Z][A-Za-z0-9&' ]{1,30}?\\s(?:Hotel|Resort|Homestay))" +
                "(?=\\s*(?:[,.;:|\\n(]|$)|\\s+(?i:on|is|has|for|from|confirmed|booked)\\b)",
        )
    private val SHOW =
        Regex("(?i)\\b(?:movie|film|show|event)\\s*:\\s*([A-Z0-9][^,.|\\n(]{1,40}?)(?=\\s*(?:[,.|\\n(]|$)|\\s+(?:on|at)\\b)")
    private val TICKET_FOR =
        Regex("\\b(?i:tickets?|booking)\\s+(?i:for)\\s+([A-Z][^,.|\\n(]{1,40}?)(?=\\s*(?:[,.|\\n(]|$)|\\s+(?i:on|at|is|are|has)\\b)")
}
