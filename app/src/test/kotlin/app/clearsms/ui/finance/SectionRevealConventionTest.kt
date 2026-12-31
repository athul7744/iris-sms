package app.clearsms.ui.finance

import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import java.io.File

/**
 * Source-level invariants for the de-cramped Finance rows (in the spirit of
 * BalancePrivacyConventionTest):
 *
 * 1. The reveal control is SCREEN-level - one labelled eye floating at the
 *    bottom ([app.clearsms.ui.components.BalanceRevealEye]) - never one per row,
 *    and none on the account detail. The reveal state machine itself is
 *    unchanged (see BalancePrivacyViewModelTest); this pins that every row
 *    reads the same shared (gated, revealed) pair.
 * 2. No per-row open-in-new icon: the card itself navigates, and the source
 *    message moved to long-press with a proper accessibility label.
 * 3. Names get the room: two-line max with ellipsis via
 *    [FinanceRowLayout.MAX_NAME_LINES].
 */
class SectionRevealConventionTest {
    private fun source(path: String): String {
        val file = File("src/main/kotlin/app/clearsms/$path")
        assertWithMessage("expected source file $path").that(file.isFile).isTrue()
        return file.readText()
    }

    @Test
    fun `the money and cash screens each have one reveal eye, never over the amounts`() {
        for (path in listOf("ui/finance/FinanceScreen.kt", "ui/finance/CashScreen.kt")) {
            val screen = source(path)
            assertWithMessage("$path must host the reveal eye exactly once")
                .that(Regex("BalanceRevealEye\\(").findAll(screen).count())
                .isEqualTo(1)
            assertWithMessage("$path must not float it over the list, where it would cover an amount")
                .that(screen)
                .doesNotContain("floatingActionButton")
        }
        val text = source("ui/finance/FinanceScreen.kt")
        assertWithMessage("Money keeps it on the bottom card, within the thumb's reach")
            .that(text.substringAfter("private fun FinanceDock(").substringBefore("internal fun FinanceTab.displayName"))
            .contains("BalanceRevealEye(")
        assertWithMessage("rows must use the eye-free MaskedAmountText")
            .that(text)
            .contains("MaskedAmountText(")
    }

    @Test
    fun `account detail has no eye of its own`() {
        val text = source("ui/finance/AccountDetailScreen.kt")
        // Account detail deliberately has NO reveal eye: its main content is the
        // transaction list (never masked), and the balance follows the
        // app-wide reveal set on the Money tab (shared session state).
        assertWithMessage("AccountDetailScreen must not host its own reveal eye")
            .that(Regex("BalanceReveal(Eye|Fab|Action)\\(").findAll(text).count())
            .isEqualTo(0)
    }

    @Test
    fun `the summary keeps its expand tap`() {
        val text = source("ui/finance/FinanceScreen.kt")
        val card = text.substringAfter("private fun MonthSummarySection").substringBefore("private fun MonthBars")
        assertWithMessage("the summary's own expand tap (with its click label) must survive")
            .that(card)
            .contains(".clickable(onClickLabel = clickLabel, onClick = onToggle)")
        assertWithMessage("the expand chevron must survive")
            .that(card)
            .contains("TurningArrow(expanded)")
    }

    @Test
    fun `no per-row open-in-new button - source message moved to long-press`() {
        val text = source("ui/finance/FinanceScreen.kt")
        assertWithMessage("the open-in-new icon button must not return")
            .that(text)
            .doesNotContain("OpenInNew")
        assertWithMessage("long-press must open the source message with a label")
            .that(text)
            .contains("onLongClickLabel = stringResource(R.string.finance_open_source_sms)")
        assertWithMessage("tap must keep opening the account detail with a label")
            .that(text)
            .contains("onClickLabel = stringResource(R.string.finance_open_account_detail)")
    }

    @Test
    fun `row names are capped at two lines with ellipsis`() {
        val text = source("ui/finance/FinanceScreen.kt")
        assertWithMessage("account and card names must use the shared line cap")
            .that(Regex("maxLines = FinanceRowLayout\\.MAX_NAME_LINES").findAll(text).count())
            .isAtLeast(2)
        assertWithMessage("the cap is two lines")
            .that(FinanceRowLayout.MAX_NAME_LINES)
            .isEqualTo(2)
    }
}
