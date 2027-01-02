package app.clearsms.domain.rules

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class RulePatternsTest {
    @Test
    fun `catch-all wrapper detector flags dangerous edges`() {
        for (pattern in listOf(".*debited.*", "(?i).*debited", """[\s\S]*OTP""", """debited[\s\S]+""")) {
            assertThat(RulePatterns.hasCatchAllWrapper(pattern)).isTrue()
        }
        assertThat(RulePatterns.hasCatchAllWrapper("""visit a\.*""")).isFalse()
        assertThat(RulePatterns.hasCatchAllWrapper("debited.*from")).isFalse()
    }

    @Test
    fun `an escaped literal matches itself and nothing else`() {
        val text = "A.B+C (D) [E]"
        val pattern = Regex(RulePatterns.escapeLiteral(text))
        assertThat(pattern.matches(text)).isTrue()
        assertThat(pattern.matches("AxB+C (D) [E]")).isFalse()
    }
}
