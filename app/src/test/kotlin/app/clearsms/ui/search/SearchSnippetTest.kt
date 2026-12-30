package app.clearsms.ui.search

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SearchSnippetTest {
    private val long = "Rs 1,240.00 debited from A/c xx4321 at Green Grocer on 30 Dec. Not you? Call the bank at once."

    @Test
    fun `an early match keeps the message from its start`() {
        assertThat(snippetAround(long, "debited")).isEqualTo(long)
        assertThat(snippetAround(long, "zebra")).isEqualTo(long)
        // Any word near the start is reason enough to stay there.
        assertThat(snippetAround(long, "bank debited")).isEqualTo(long)
    }

    @Test
    fun `a deep match starts the snippet a few words before it`() {
        assertThat(snippetAround(long, "BANK")).isEqualTo("\u2026Not you? Call the bank at once.")
    }

    @Test
    fun `text without spaces starts at the match`() {
        assertThat(snippetAround("x".repeat(80) + "bank", "bank")).isEqualTo("\u2026bank")
    }
}
