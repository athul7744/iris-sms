package app.clearsms.data.repository

import app.clearsms.data.db.MessageEntity
import java.time.LocalDate

/** What a rule would act on, among the messages already here. */
data class RulePreview(
    val count: Int,
    /** The last few of them. */
    val newest: List<Sample>,
) {
    /** One message, and what it would put into Due. */
    data class Sample(
        val message: MessageEntity,
        val dueDate: LocalDate?,
        val dueTitle: String?,
        val dueAmount: Double?,
    )
}
