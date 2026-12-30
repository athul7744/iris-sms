package app.clearsms.ui.alerts

import app.clearsms.data.db.ReminderEntity
import app.clearsms.domain.model.ReminderType

/** The words of one alert card; every null part is simply left out. */
internal data class AlertText(
    val title: String,
    /** The kind of alert, when [title] does not already say it. */
    val type: String? = null,
    val detail: String? = null,
    /** A parcel's order or tracking number. */
    val reference: String? = null,
    val last4: String? = null,
)

/** Titles the card with the most telling thing the message gave, else with [typeName]. */
internal fun alertText(
    reminder: ReminderEntity,
    typeName: String,
): AlertText {
    val label = reminder.label?.trim()?.takeIf { it.isNotEmpty() }
    val from = reminder.bankName?.trim()?.takeIf { it.isNotEmpty() }
    return when (reminder.type) {
        ReminderType.DELIVERY -> {
            AlertText(title = from ?: typeName, type = typeName.takeIf { from != null }, reference = label)
        }

        // "Train 12345 \u00b7 DNR-BXR \u00b7 dep 11:58"
        ReminderType.TRAVEL -> {
            val parts = label?.split(" \u00b7 ").orEmpty()
            AlertText(
                title = parts.firstOrNull() ?: typeName,
                detail = (parts.drop(1) + listOfNotNull(from)).joinToString(", ").ifEmpty { null },
            )
        }

        else -> {
            val title = label ?: typeName
            AlertText(
                title = title,
                // A labelled bill reads as one without the word "Bill".
                type = typeName.takeIf { label != null && reminder.type != ReminderType.OTHER && !title.contains(it, ignoreCase = true) },
                detail = from?.takeIf { !title.contains(it, ignoreCase = true) },
                last4 = reminder.accountLast4?.takeIf { it !in title },
            )
        }
    }
}
