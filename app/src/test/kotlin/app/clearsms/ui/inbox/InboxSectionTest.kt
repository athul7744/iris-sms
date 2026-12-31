package app.clearsms.ui.inbox

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset

class InboxSectionTest {
    private val today = LocalDate.of(2027, 1, 1)

    private fun section(
        at: LocalDateTime,
        pinned: Boolean = false,
    ) = InboxSection.of(pinned, at.toInstant(ZoneOffset.UTC).toEpochMilli(), ZoneOffset.UTC, today)

    @Test
    fun `a conversation sits under its calendar day`() {
        assertThat(section(today.atTime(0, 0))).isEqualTo(InboxSection.TODAY)
        assertThat(section(today.atStartOfDay().minusMinutes(1))).isEqualTo(InboxSection.YESTERDAY)
        assertThat(section(today.minusDays(1).atStartOfDay())).isEqualTo(InboxSection.YESTERDAY)
        assertThat(section(today.minusDays(1).atStartOfDay().minusMinutes(1))).isEqualTo(InboxSection.EARLIER)
        // A sender's clock can run ahead.
        assertThat(section(today.plusDays(2).atTime(9, 0))).isEqualTo(InboxSection.TODAY)
    }

    @Test
    fun `a pinned conversation sits under Pinned whatever its day`() {
        assertThat(section(today.atTime(9, 0), pinned = true)).isEqualTo(InboxSection.PINNED)
        assertThat(section(today.minusDays(40).atTime(9, 0), pinned = true)).isEqualTo(InboxSection.PINNED)
    }

    @Test
    fun `titles are drawn inside the rows, never as list items of their own`() {
        // An item of its own would shift the paged rows' indices, which the
        // saved scroll position and the Archived row's index rely on.
        val inbox = File("src/main/kotlin/app/clearsms/ui/inbox/InboxScreen.kt").readText()
        val rows = inbox.substringAfter("count = items.itemCount,")
        assertThat(rows).contains("GroupHeader(stringResource(item.section.titleRes)")
        assertThat(inbox.substringBefore("count = items.itemCount,")).doesNotContain("GroupHeader(")
        assertThat(inbox).doesNotContain("stickyHeader")
        // The mapping decides the group, on the time the list is sorted by.
        assertThat(File("src/main/kotlin/app/clearsms/ui/inbox/InboxViewModel.kt").readText())
            .contains("val section = InboxSection.of(pinned, sortedAt)")
    }
}
