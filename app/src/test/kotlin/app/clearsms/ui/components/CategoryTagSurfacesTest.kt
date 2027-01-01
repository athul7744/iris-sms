package app.clearsms.ui.components

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.io.File

/**
 * Tag-visibility contract across list surfaces. Search results and the
 * archived list mix categories, so their rows keep the category tag
 * unconditionally; an inbox row shows an extracted fact instead (see
 * `InboxTag`). These are source-level contracts (the repo has no
 * Compose UI test infrastructure) in the same file-reading style as
 * `StringFormatResourcesTest`: they fail if someone reuses the inbox
 * visibility flag - or any other condition - around these badges.
 */
class CategoryTagSurfacesTest {
    private fun source(path: String) = File("src/main/kotlin/app/clearsms/$path").readText()

    @Test
    fun `search results always carry the category tag`() {
        val search = source("ui/search/SearchScreen.kt")
        // The badge leads the row's overline unconditionally; the
        // sender-match label that can sit beside it is conditional, the
        // badge itself must never be - and the inbox-only visibility flag
        // may not leak in.
        val lines = search.lines()
        val badgeIndex = lines.indexOfFirst { "CategoryBadge(category = message.category, sender = message.sender)" in it }
        assertThat(badgeIndex).isAtLeast(1)
        assertThat(lines[badgeIndex - 1].trim()).doesNotContain("if ")
        assertThat(search).doesNotContain("showsCategoryTags")
    }

    @Test
    fun `archived rows always carry the category tag`() {
        assertThat(source("ui/inbox/ArchivedScreen.kt")).contains("StoredRow(")
        val archived = source("ui/inbox/StoredRow.kt")
        assertThat(archived).contains("CategoryBadge(category = message.category, sender = message.sender)")
        // Archived has no category pills, so nothing may gate its badge.
        assertThat(archived).doesNotContain("showsCategoryTags")
    }

    @Test
    fun `inbox rows show an extracted fact in place of the category`() {
        assertThat(source("ui/inbox/InboxRow.kt")).contains("item.tag?.let { InboxTagLabel(")
        assertThat(source("ui/inbox/InboxRow.kt")).doesNotContain("CategoryBadge(")
    }
}
