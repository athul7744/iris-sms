package app.clearsms.ui.inbox

import androidx.annotation.StringRes
import app.clearsms.R
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * The group a conversation sits in. The list is sorted pinned first, then
 * newest first, so each group is one run of rows. A title is drawn inside
 * the first row of its run, never as a list item: an item of its own would
 * shift the paged rows' indices.
 */
enum class InboxSection(
    @StringRes val titleRes: Int,
) {
    PINNED(R.string.inbox_pinned),
    TODAY(R.string.date_today),
    YESTERDAY(R.string.date_yesterday),
    EARLIER(R.string.inbox_section_earlier),
    ;

    companion object {
        /** [timestampMs] is the time the list is sorted by; a time ahead of the clock counts as today. */
        fun of(
            pinned: Boolean,
            timestampMs: Long,
            zone: ZoneId = ZoneId.systemDefault(),
            today: LocalDate = LocalDate.now(zone),
        ): InboxSection {
            if (pinned) return PINNED
            val day = Instant.ofEpochMilli(timestampMs).atZone(zone).toLocalDate()
            return when {
                !day.isBefore(today) -> TODAY
                day == today.minusDays(1) -> YESTERDAY
                else -> EARLIER
            }
        }
    }
}
