package app.clearsms.domain.model

import java.time.LocalDate

/** Raw fields extracted from a bill / payment reminder SMS. */
data class ParsedReminder(
    val type: ReminderType,
    val dueDate: LocalDate? = null,
    val totalDue: Double? = null,
    val minDue: Double? = null,
    val accountLast4: String? = null,
    val bankName: String? = null,
    /** Short human description of what the reminder is for (<=40 chars). */
    val label: String? = null,
    /** The time of day a rule of the user's read from the message, in minutes. */
    val dueMinutes: Int? = null,
)
