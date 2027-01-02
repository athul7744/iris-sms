package app.clearsms.ui.alerts

import app.clearsms.data.db.ReminderEntity
import app.clearsms.domain.model.ReminderType
import app.clearsms.domain.parser.DueKind
import app.clearsms.domain.parser.DueReader

/** The words of one card; every null part is simply left out. */
internal data class AlertText(
    val title: String,
    /** The kind of reminder, when [title] does not already say it. */
    val type: String? = null,
    val detail: String? = null,
    /** A parcel's order or tracking number. */
    val reference: String? = null,
    val last4: String? = null,
)

/** Titles the card with the most telling thing the message gave, else with [typeName], the kind in the app's language. */
internal fun alertText(
    reminder: ReminderEntity,
    typeName: String,
    kind: DueKind = DueReader.kindOf(reminder.type, reminder.label),
): AlertText {
    val label = reminder.label?.trim()?.takeIf { it.isNotEmpty() }
    // A bare sender code ("ACTALT") says nothing the title does not.
    val from = reminder.bankName?.trim()?.takeIf { it.isNotEmpty() && !SENDER_CODE.matches(it) }
    if (reminder.addedByUser && label != null) {
        return AlertText(
            title = label,
            detail = from?.takeIf { !label.contains(it, ignoreCase = true) },
            last4 = reminder.accountLast4?.takeIf { it !in label },
        )
    }
    return when (reminder.type) {
        ReminderType.DELIVERY -> {
            AlertText(title = from ?: typeName, type = typeName.takeIf { from != null }, reference = label)
        }

        // "Train 12345 \u00b7 DNR-BXR \u00b7 dep 11:58"
        ReminderType.TRAVEL -> {
            val journey = DueReader.readLabel(label)
            AlertText(
                title = listOfNotNull(typeName, journey.vehicle).joinToString(" "),
                detail = (journey.rest + listOfNotNull(from)).joinToString(", ").ifEmpty { null },
            )
        }

        else -> {
            val title = label ?: typeName
            AlertText(
                title = title,
                // A labelled bill reads as one without the word "Bill".
                type =
                    typeName.takeIf {
                        label != null && reminder.type != ReminderType.EVENT && kind != DueKind.BILL &&
                            !title.contains(it, ignoreCase = true)
                    },
                detail = from?.takeIf { !title.contains(it, ignoreCase = true) },
                last4 = reminder.accountLast4?.takeIf { it !in title },
            )
        }
    }
}

private val SENDER_CODE = Regex("[A-Z]{6}")
