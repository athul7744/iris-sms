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
}
