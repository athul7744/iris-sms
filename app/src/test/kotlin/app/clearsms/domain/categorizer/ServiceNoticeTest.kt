package app.clearsms.domain.categorizer

import app.clearsms.data.rules.RuleEngine
import app.clearsms.domain.model.Category
import app.clearsms.domain.model.SenderInfo
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ServiceNoticeTest {
    /** The directory files every shop under offers. */
    private val categorizer =
        MessageCategorizer(
            ruleEngine = RuleEngine(),
            senderIdLookup = SenderIdLookup { SenderInfo(name = "Sample Shop", category = Category.PROMOTIONAL, sub = null) },
            contactLookup = ContactLookup { false },
        )

    private fun category(
        sender: String,
        body: String,
    ) = categorizer.categorize(sender, body, emptyList(), emptyList()).category

    @Test
    fun `news of your own order is an update`() {
        assertThat(category("VM-SAMPLE-S", "Your Sample order is on its way and will reach you soon.")).isEqualTo(Category.IMPORTANT)
        assertThat(category("VM-SAMPLE-S", "Your Sample order has been packed.")).isEqualTo(Category.IMPORTANT)
        assertThat(category("VM-SAMPLE-T", "Your trip receipt is ready in the app.")).isEqualTo(Category.IMPORTANT)
    }

    @Test
    fun `an offer stays an offer, whatever its header says`() {
        assertThat(category("VM-SAMPLE-S", "Your order is ready for 50% off. Order now!")).isEqualTo(Category.PROMOTIONAL)
        assertThat(category("VM-SAMPLE-S", "Your favourites are back. Shop the new range today")).isEqualTo(Category.PROMOTIONAL)
        assertThat(category("VM-SAMPLE-P", "Your Sample order has been packed.")).isEqualTo(Category.PROMOTIONAL)
    }

    @Test
    fun `a notice is an update and an advert an offer, from the same sender`() {
        val lines =
            javaClass
                .getResource("/rules/adverts_and_notices.txt")!!
                .readText()
                .lines()
                .filter { it.isNotBlank() && it[0] != '#' }
        val wrong =
            lines.filter { line ->
                val offer = category("VM-SAMPLE-S", line.substring(2)) == Category.PROMOTIONAL
                offer != line.startsWith("A|")
            }
        assertThat(wrong).isEmpty()
        assertThat(lines.size).isAtLeast(170)
    }

    @Test
    fun `a header for offers and a bare short code stay under offers`() {
        val notice = "School will remain closed on 26 January."
        assertThat(category("VM-SAMPLE-S", notice)).isEqualTo(Category.IMPORTANT)
        assertThat(category("VM-SAMPLE", notice)).isEqualTo(Category.IMPORTANT)
        assertThat(category("VM-SAMPLE-P", notice)).isEqualTo(Category.PROMOTIONAL)
        assertThat(category("56161", notice)).isEqualTo(Category.PROMOTIONAL)
    }
}
