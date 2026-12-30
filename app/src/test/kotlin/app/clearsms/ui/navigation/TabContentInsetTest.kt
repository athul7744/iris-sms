package app.clearsms.ui.navigation

import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import java.io.File

/**
 * Issue #47: scroll the inbox to its end, open a conversation, come back -
 * the last row sat under the bottom bar, because the bar's animated height
 * resized the list twice on the way.
 *
 * The bar now floats and never resizes a tab. Each tab reserves a FIXED
 * space for it, so the list measures the same in every frame and its last
 * row can still be scrolled clear.
 */
class TabContentInsetTest {
    private fun source(path: String) = File("src/main/kotlin/app/clearsms/ui/$path").readText()

    private val tabs = listOf("inbox/InboxScreen.kt", "finance/FinanceScreen.kt", "alerts/AlertsScreen.kt")

    @Test
    fun `every tab reserves the floating bar's space`() {
        assertThat(Routes.topLevel).hasSize(tabs.size)
        tabs.forEach { path ->
            assertWithMessage(path).that(source(path)).contains("bottomBar = { BottomBarSpace() }")
        }
    }

    @Test
    fun `every tab scrolls its last row clear of the bar, and draws behind it`() {
        tabs.forEach { path ->
            val text = source(path)
            assertWithMessage(path).that(text).contains("+ padding.calculateBottomPadding())")
            assertWithMessage(path).that(text).contains(".padding(top = padding.calculateTopPadding())")
        }
    }

    @Test
    fun `the reserved space is fixed, and there is none without a bar`() {
        assertThat(FloatingBar.Reserved).isEqualTo(68.dp)
        val bar = source("navigation/FloatingBottomBar.kt")
        assertThat(bar).contains("if (LocalBottomBarShown.current) {")
        assertThat(bar).contains("Spacer(Modifier.navigationBarsPadding().height(FloatingBar.Reserved))")
        assertThat(source("navigation/ClearSmsApp.kt"))
            .contains("LocalBottomBarShown provides state.sections.showBottomBar")
    }
}
