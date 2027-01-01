package app.clearsms.ui.navigation

import app.clearsms.testing.DefaultStrings
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import java.io.File

/**
 * Issue #46: tapping the title scrolls to the top on every top-level tab.
 *
 * Pure logic for the scroll target, plus source-level
 * contracts (the repo pattern: no Compose UI harness, no Robolectric
 * gestures) that pin the three tabs to the ONE shared implementation.
 */
class ScrollToTopTitleTest {
    private val srcRoot = File("src/main/kotlin/app/clearsms")

    private fun source(path: String): String {
        val file = File(srcRoot, path)
        assertWithMessage("expected source file $path").that(file.isFile).isTrue()
        return file.readText()
    }

    // ---- Item B: tap the title to scroll to top ----

    @Test
    fun `the tap always targets the first item`() {
        assertThat(ScrollToTop.TOP_INDEX).isEqualTo(0)
    }

    @Test
    fun `at the very top nothing needs scrolling, anywhere else does`() {
        assertThat(ScrollToTop.isAtTop(firstVisibleItemIndex = 0, firstVisibleItemScrollOffset = 0)).isTrue()
        // Partly scrolled past the first item still counts as "not at top".
        assertThat(ScrollToTop.isAtTop(firstVisibleItemIndex = 0, firstVisibleItemScrollOffset = 1)).isFalse()
        assertThat(ScrollToTop.isAtTop(firstVisibleItemIndex = 1, firstVisibleItemScrollOffset = 0)).isFalse()
        assertThat(ScrollToTop.isAtTop(firstVisibleItemIndex = 5_000, firstVisibleItemScrollOffset = 37)).isFalse()
    }

    @Test
    fun `scroll-to-top is a genuine animated scroll that also re-expands the bar`() {
        val title = source("ui/navigation/ScrollToTopTitle.kt")
        assertThat(title).contains("listState.animateScrollToItem(ScrollToTop.TOP_INDEX)")
        // A programmatic scroll bypasses the bar's nested-scroll connection,
        // so the bar is animated open explicitly - it must not stay collapsed.
        assertThat(title).contains("animate(initialValue = bar.heightOffset, targetValue = 0f)")
        assertThat(title).contains("bar.contentOffset = 0f")
    }

    @Test
    fun `the title tap is discoverable to a screen reader and only the text is clickable`() {
        val title = source("ui/navigation/ScrollToTopTitle.kt")
        assertThat(title).contains("onClickLabel = stringResource(R.string.action_scroll_to_top)")
        assertThat(title).contains("role = Role.Button")
        assertThat(title).contains(".minimumInteractiveComponentSize()")
        // Exactly one clickable, and it is on the Text - the surrounding Row
        // (which spans up to the action icons) never takes taps.
        assertThat(Regex("\\.clickable\\(").findAll(title).count()).isEqualTo(1)
        assertThat(title.indexOf(".clickable(")).isGreaterThan(title.indexOf("Text("))
        assertThat(title.indexOf(".clickable(")).isLessThan(title.indexOf("maxLines = 1"))
        val strings = DefaultStrings.ui
        assertThat(strings).contains("<string name=\"action_scroll_to_top\">Scroll to top</string>")
    }

    @Test
    fun `all three top-level tabs share the ONE title and hoist their list state to it`() {
        val tabs =
            listOf(
                "ui/inbox/InboxScreen.kt",
                "ui/finance/FinanceScreen.kt",
                "ui/alerts/AlertsScreen.kt",
            )
        tabs.forEach { path ->
            val text = source(path)
            assertWithMessage("$path renders the shared title")
                .that(text)
                .contains("ScrollToTopTitle(")
            assertWithMessage("$path hands the shared title its own bar and list")
                .that(text)
                .containsMatch("ScrollToTopTitle\\(\\s*scrollBehavior = scrollBehavior,\\s*listState = listState,")
            assertWithMessage("$path scrolls the list the title targets")
                .that(text)
                .contains("state = listState")
            assertWithMessage("$path has no title of its own")
                .that(text)
                .doesNotContainMatch("title = \\{ Text\\(stringResource\\(R\\.string\\.(inbox|finance|alerts)_title\\)\\) \\}")
        }
        // The per-tab title strings are gone: one string, one title.
        val strings = DefaultStrings.ui
        listOf("inbox_title", "finance_title", "alerts_title").forEach { name ->
            assertWithMessage("$name should no longer exist").that(strings).doesNotContain("name=\"$name\"")
        }
        val title = source("ui/navigation/ScrollToTopTitle.kt")
        assertThat(title).contains("text = label,")
    }

    @Test
    fun `nothing outside the shared title decides collapse visibility or scrolls to top`() {
        // Drift guard: if a tab grew its own copy of either decision the
        // three tabs could disagree again. (The conversation's reversed list
        // scrolls to ITS index 0 - the newest message - which is a different
        // feature and stays out of scope.)
        val tabDirs = setOf("inbox", "finance", "alerts")
        val offenders =
            File(srcRoot, "ui")
                .walkTopDown()
                .filter { it.extension == "kt" && it.name != "ScrollToTopTitle.kt" }
                .filter { file ->
                    val text = file.readText()
                    text.contains("collapsedFraction") ||
                        (file.parentFile.name in tabDirs && text.contains("animateScrollToItem("))
                }.map { it.relativeTo(srcRoot).invariantSeparatorsPath }
                .toList()
        assertThat(offenders).isEmpty()
    }
}
