package app.clearsms.data.db

import app.clearsms.domain.model.Category
import app.clearsms.domain.model.SubCategory

/**
 * Partial-entity payload for [MessageDao.setClassification]: what a re-sort
 * may change on a message. Room writes only these columns, so a star set
 * or a message read while the re-sort runs is kept.
 */
data class ClassificationUpdate(
    val id: Long,
    val category: Category,
    val subCategory: SubCategory?,
    val extractedOtp: String?,
    val extractedDataJson: String?,
)
