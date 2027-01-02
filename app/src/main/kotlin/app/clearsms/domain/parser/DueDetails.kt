package app.clearsms.domain.parser

import app.clearsms.domain.model.ReminderType
import java.time.LocalTime

/**
 * What a Due card is about. Worked out when the card is shown, never stored:
 * the database keeps only the broader [ReminderType], and an older version
 * of the app could not read a new one.
 *
 * [word] opens the stored label of a dated booking ("Bus \u00b7 Hosur to Salem").
 */
enum class DueKind(
    val word: String? = null,
) {
    FLIGHT("Flight"),
    TRAIN("Train"),
    BUS("Bus"),
    CAB("Cab"),

    /** A journey the message does not name the vehicle of. */
    TRIP,
    HOTEL("Hotel"),

    /** A film, a show or another ticketed event. */
    EVENT("Booking"),
    APPOINTMENT("Appointment"),
    DELIVERY,
    CARD_BILL,
    BILL,
    RECHARGE,
    SUBSCRIPTION,
    POLICY,
    EMI,
    DEPOSIT,

    /** A date to keep that no bill wording explains. */
    OTHER_DATE,
    ;

    val isJourney: Boolean get() = this == FLIGHT || this == TRAIN || this == BUS || this == CAB || this == TRIP
}

/** How far a parcel has got, in order. */
enum class DeliveryStep { ORDERED, SHIPPED, OUT_FOR_DELIVERY, DELIVERED }

/** What the SMS says beyond the stored card. A null part was not in the message, or was not clear. */
data class DueDetails(
    val from: String? = null,
    val to: String? = null,
    val time: LocalTime? = null,
    /** "12345" for a train, "6E 1234" for a flight. */
    val vehicle: String? = null,
    val coach: String? = null,
    val seat: String? = null,
    /** The last four characters only; the whole PNR stays in the message. */
    val pnrTail: String? = null,
    val operator: String? = null,
    val boarding: String? = null,
    /** A film or show. */
    val name: String? = null,
    /** A doctor. */
    val person: String? = null,
    val place: String? = null,
    val item: String? = null,
    val step: DeliveryStep? = null,
)

data class DueInfo(
    val kind: DueKind,
    val details: DueDetails = DueDetails(),
)

/** A stored label taken apart again: "Train 12345 \u00b7 DNR-BXR \u00b7 dep 11:58". */
data class DueLabel(
    val kind: DueKind?,
    val vehicle: String?,
    /** Everything after the kind, as stored. */
    val rest: List<String>,
)

/** Works out the [DueInfo] of a reminder. Pure, and quiet when unsure: a plain card beats a wrong one. */
object DueReader {
    private const val MAX_BODY = 2_000

    private val classifier = ReminderTypeClassifier()

    /** Kinds whose card says all there is to say without the message. */
    fun needsMessage(type: ReminderType): Boolean =
        when (type) {
            ReminderType.CREDIT_CARD, ReminderType.EMI, ReminderType.DEPOSIT, ReminderType.INSURANCE, ReminderType.EVENT -> false
            ReminderType.SUBSCRIPTION, ReminderType.DELIVERY, ReminderType.TRAVEL, ReminderType.OTHER -> true
        }

    /** [sender] and [body] are null when the message was deleted, or for an old card. */
    fun read(
        type: ReminderType,
        label: String?,
        amountDue: Double? = null,
        sender: String? = null,
        body: String? = null,
    ): DueInfo {
        val text = body?.take(MAX_BODY)
        val kind = kindOf(type, label, amountDue, sender.orEmpty(), text)
        val details =
            when (type) {
                ReminderType.TRAVEL -> booking(kind, readLabel(label), text)
                ReminderType.DELIVERY -> text?.let(ParcelText::read) ?: DueDetails()
                else -> DueDetails()
            }
        return DueInfo(kind, details)
    }

    fun kindOf(
        type: ReminderType,
        label: String?,
        amountDue: Double? = null,
        sender: String = "",
        body: String? = null,
    ): DueKind =
        when (type) {
            ReminderType.CREDIT_CARD -> {
                DueKind.CARD_BILL
            }

            ReminderType.EMI -> {
                DueKind.EMI
            }

            ReminderType.DEPOSIT -> {
                DueKind.DEPOSIT
            }

            ReminderType.INSURANCE -> {
                DueKind.POLICY
            }

            ReminderType.DELIVERY -> {
                DueKind.DELIVERY
            }

            ReminderType.SUBSCRIPTION -> {
                if (isRecharge(body)) DueKind.RECHARGE else DueKind.SUBSCRIPTION
            }

            ReminderType.TRAVEL -> {
                readLabel(label).kind ?: body?.let { BookingText.kindOf(sender, it) } ?: DueKind.TRIP
            }

            ReminderType.EVENT -> {
                DueKind.OTHER_DATE
            }

            ReminderType.OTHER -> {
                when {
                    isRecharge(body) -> DueKind.RECHARGE
                    amountDue == null && body != null && classifier.classify(sender, body) == null -> DueKind.OTHER_DATE
                    else -> DueKind.BILL
                }
            }
        }

    fun readLabel(label: String?): DueLabel {
        val parts =
            label
                ?.split(LABEL_JOIN)
                ?.map(String::trim)
                ?.filter { it.isNotEmpty() }
                .orEmpty()
        val first = parts.firstOrNull() ?: return DueLabel(null, null, emptyList())
        val kind =
            DueKind.entries.firstOrNull { kind ->
                val word = kind.word ?: return@firstOrNull false
                first == word || (kind.isJourney && first.startsWith("$word "))
            } ?: return DueLabel(null, null, parts)
        return DueLabel(kind, first.removePrefix(kind.word.orEmpty()).trim().ifEmpty { null }, parts.drop(1))
    }

    /** The label wins: the rule that wrote it matched this message's exact shape. */
    private fun booking(
        kind: DueKind,
        label: DueLabel,
        body: String?,
    ): DueDetails {
        val read = body?.let { BookingText.read(kind, it) } ?: DueDetails()
        val route = if (kind.isJourney) label.rest.firstNotNullOfOrNull(BookingText::splitRoute) else null
        val time = label.rest.firstNotNullOfOrNull { BookingText.clock(it.removePrefix("dep ")) }
        val pnr = label.rest.firstNotNullOfOrNull { PNR_TAIL.matchEntire(it)?.groupValues?.get(1) }
        return read.copy(
            from = route?.first ?: read.from,
            to = route?.second ?: read.to,
            time = time ?: read.time,
            vehicle = label.vehicle ?: read.vehicle,
            pnrTail = pnr ?: read.pnrTail,
        )
    }

    private fun isRecharge(body: String?): Boolean = body != null && PLAN_ENDS.containsMatchIn(body) && RECHARGE.containsMatchIn(body)

    const val LABEL_JOIN = " \u00b7 "

    private val PNR_TAIL = Regex("PNR xx([A-Z0-9]{4})")
    private val PLAN_ENDS = Regex("(?i)\\b(?:plan|pack|validity)\\b[^\\n]{0,60}?\\bexpir")
    private val RECHARGE = Regex("(?i)\\brecharge\\b")
}

/** How far a parcel has got and what is in it, only as far as the SMS says. */
internal object ParcelText {
    fun read(body: String): DueDetails {
        val text = BookingText.withoutLinks(body)
        return DueDetails(step = step(text), item = item(text))
    }

    private fun step(text: String): DeliveryStep? {
        // A failed attempt sits on no step of the line.
        if (FAILED.containsMatchIn(text)) return null
        return STEPS
            .firstOrNull { (_, pattern) ->
                pattern.findAll(text).any { !NOT_YET.containsMatchIn(text.substring(0, it.range.first).takeLast(40)) }
            }?.first
    }

    private fun item(text: String): String? =
        ITEM
            .find(text)
            ?.groupValues
            ?.get(1)
            ?.trim()
            ?.takeIf { !NOT_AN_ITEM.containsMatchIn(it) }
            ?: PASSPORT.find(text)?.let { "Passport" }

    /** The passport office leaves "has been" out: "Passport dispatched vide Speed Post". */
    const val PASSPORT_SENT = "\\bpassport\\b(?:(?!\\b(?:will|shall|not|yet|once|when|to\\s+be)\\b)[^!?\\n]){0,80}?\\bd[ie]spatched\\b"
    private val PASSPORT = Regex("(?i)(?=$PASSPORT_SENT)(passport)")

    private val FAILED =
        Regex(
            "(?i)\\bundelivered\\b|\\bnot\\s+(?:be(?:en)?\\s+)?deliver(?:ed)?\\b|\\bunable\\s+to\\s+deliver|" +
                "\\b(?:could|can)\\s?(?:not|n't)\\s+deliver|\\bdelivery\\s+(?:attempt\\s+)?(?:has\\s+)?(?:failed|unsuccessful)|" +
                "\\bcancell?ed\\b|\\breturn(?:ed|\\s+pick)",
        )

    /** "Will be shipped", "once delivered": still to come. */
    private val NOT_YET = Regex("(?i)\\b(?:will|shall|once|when|after|until|till|before|if|not|yet|to\\s+be|expected|soon)\\b[^.!\\n]*$")

    /** The furthest step first. */
    private val STEPS =
        listOf(
            DeliveryStep.DELIVERED to
                Regex(
                    "(?i)\\b(?:has|have)\\s+been\\s+(?:successfully\\s+)?delivered\\b|\\b(?:was|is|successfully)\\s+delivered\\b|" +
                        "\\bhave\\s+delivered\\b|^\\s*delivered\\b|\\bdelivered\\s+(?:on|at|to)\\b|" +
                        "\\bdelivery\\b[^.\\n]{0,70}?\\b(?:is|was|has\\s+been)\\s+(?:successful|completed?)\\b",
                ),
            DeliveryStep.OUT_FOR_DELIVERY to Regex("(?i)\\bout\\s+for\\s+delivery\\b"),
            DeliveryStep.SHIPPED to
                Regex(
                    "(?i)\\b(?:is|was|has\\s+been|have\\s+been)\\s+(?:shipped|d[ie]spatched)\\b|^\\s*(?:shipped|d[ie]spatched)\\b|" +
                        "$PASSPORT_SENT|" +
                        "\\b(?:is|now)\\s+in\\s+transit\\b",
                ),
            DeliveryStep.ORDERED to
                Regex("(?i)\\border\\b[^.\\n]{0,50}?\\b(?:is|was|has\\s+been)\\s+(?:successfully\\s+)?(?:placed|confirmed)\\b"),
        )

    private val ITEM =
        Regex(
            "(?i)\\b(?:order|package|parcel|shipment)\\s+(?:of|containing)\\s+([A-Za-z][^,.;:\\n]{2,39}?)" +
                "(?=\\s+(?:is|has|will|was|from|with|worth|via)\\b|\\s*[,.;:\\n]|\\s*$)",
        )
    private val NOT_AN_ITEM = Regex("(?i)\\b(?:rs|inr|your|order|awb)\\b|\\d{4}")
}
