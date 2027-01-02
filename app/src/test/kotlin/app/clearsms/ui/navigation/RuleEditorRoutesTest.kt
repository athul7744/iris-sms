package app.clearsms.ui.navigation

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The rule-editor routes: edit carries the tapped rule's id (save updates
 * in place), duplicate flags the copy mode, and the plain create route
 * stays id-free.
 */
@RunWith(RobolectricTestRunner::class)
class RuleEditorRoutesTest {
    @Test
    fun `edit route carries the rule id without the duplicate flag`() {
        assertThat(Routes.ruleEdit("user_abc123"))
            .isEqualTo("ruleEditor?sender=&body=&ruleId=user_abc123&duplicate=false")
    }

    @Test
    fun `duplicate route carries the rule id with the duplicate flag`() {
        assertThat(Routes.ruleDuplicate("hdfc-debit"))
            .isEqualTo("ruleEditor?sender=&body=&ruleId=hdfc-debit&duplicate=true")
    }

    @Test
    fun `create route has no rule id`() {
        assertThat(Routes.ruleEditor()).contains("ruleId=&duplicate=false")
        assertThat(Routes.ruleEditor("HDFCBK", "hello")).contains("sender=HDFCBK")
        assertThat(Routes.ruleEditor("HDFCBK", "hello")).endsWith("due=false")
        assertThat(Routes.ruleEditor("HDFCBK", "hello", due = true)).endsWith("due=true")
    }

    @Test
    fun `rule ids are uri encoded`() {
        assertThat(Routes.ruleEdit("user:my rule")).contains("ruleId=user%3Amy%20rule")
    }
}
