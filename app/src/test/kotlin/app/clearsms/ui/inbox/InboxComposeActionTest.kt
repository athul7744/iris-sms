package app.clearsms.ui.inbox

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.io.File

/**
 * New message is always one tap away and never covers the list: it sits in
 * the bottom bar, and in the inbox's app bar when a single tab leaves no
 * bottom bar.
 */
class InboxComposeActionTest {
    private val inbox = File("src/main/kotlin/app/clearsms/ui/inbox/InboxScreen.kt").readText()

    @Test
    fun `nothing floats over the list`() {
        assertThat(inbox).doesNotContain("floatingActionButton")
        assertThat(inbox).contains("PaddingValues(bottom = 8.dp + padding.calculateBottomPadding())")
        assertThat(inbox).contains("contentPadding = listClearance")
    }

    @Test
    fun `without a bottom bar New message is in the app bar, first`() {
        val action = inbox.indexOf("if (!LocalBottomBarShown.current) {")
        assertThat(action).isGreaterThan(-1)
        val button = inbox.indexOf("label = stringResource(R.string.action_compose),", action)
        assertThat(button).isGreaterThan(action)
        assertThat(inbox.substring(action, button)).contains("TooltipIconButton(")
        assertThat(inbox.substring(button, button + 200)).contains("onClick = onCompose,")
        val shared = inbox.indexOf("SearchSettingsActions(onSearch = onSearch, onSettings = onSettings)")
        assertThat(shared).isGreaterThan(button)
    }

    @Test
    fun `with a bottom bar New message is in it`() {
        val bar = File("src/main/kotlin/app/clearsms/ui/navigation/FloatingBottomBar.kt").readText()
        assertThat(bar).contains("onClick = onCompose,")
        assertThat(bar).contains("contentDescription = stringResource(R.string.action_compose)")
    }

    @Test
    fun `no screen decides its layout by orientation`() {
        // "Landscape" is a proxy that is wrong on tablets and in split-screen.
        val uiSources =
            File("src/main/kotlin/app/clearsms/ui").walkTopDown().filter { it.extension == "kt" }.joinToString("\n") { it.readText() }
        assertThat(uiSources).doesNotContain("ORIENTATION_LANDSCAPE")
        assertThat(uiSources).doesNotContain("ORIENTATION_PORTRAIT")
        assertThat(uiSources).doesNotContain("LocalConfiguration.current.orientation")
    }
}
