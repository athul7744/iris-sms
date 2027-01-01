package app.clearsms.ui.components

import app.clearsms.R
import app.clearsms.domain.model.Category
import app.clearsms.domain.model.InboxPill
import app.clearsms.domain.model.SubCategory
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * The label mappings are exhaustive `when`s over string RESOURCES (the
 * compiler guards exhaustiveness; `UserVisibleLabelConventionTest` guards
 * that no branch regresses to a literal). This test locks what the compiler
 * cannot: every category and sub-category has its own resource, the three
 * group pills have names of their own, and any other pill shows exactly its
 * category's label.
 */
class CategoryLabelsTest {
    @Test
    fun `every category has its own label resource`() {
        val ids = Category.entries.map { it.labelRes() }
        assertThat(ids).containsNoDuplicates()
        assertThat(ids).doesNotContain(0)
        assertThat(Category.OTP.labelRes()).isEqualTo(R.string.category_otp)
        assertThat(Category.SPAM.labelRes()).isEqualTo(R.string.category_spam)
    }

    @Test
    fun `a message is named after the inbox tab it shows under`() {
        val tabs = listOf(InboxPill.PERSONAL, InboxPill.TRANSACTIONAL, InboxPill.PROMOTIONAL, InboxPill.SPAM)
        for (category in Category.entries - Category.OTP) {
            for ((sender, fromPhone) in listOf("VM-SAMPLE" to false, "+910000000000" to true)) {
                val tab = tabs.single { it.shows(category, fromPhone) }
                assertThat(category.labelRes(sender)).isEqualTo(tab.labelRes())
            }
        }
        assertThat(Category.OTP.labelRes("VM-SAMPLE")).isEqualTo(R.string.category_otp)
    }

    @Test
    fun `every sub-category has its own label resource`() {
        val ids = SubCategory.entries.map { it.labelRes() }
        assertThat(ids).containsNoDuplicates()
        assertThat(ids).doesNotContain(0)
        assertThat(SubCategory.BANK_ALERT.labelRes()).isEqualTo(R.string.subcategory_bank_alert)
    }

    @Test
    fun `the three groups have their own names, any other pill its category's`() {
        assertThat(InboxPill.PERSONAL.labelRes()).isEqualTo(R.string.inbox_pill_people)
        assertThat(InboxPill.TRANSACTIONAL.labelRes()).isEqualTo(R.string.inbox_pill_transactional)
        assertThat(InboxPill.PROMOTIONAL.labelRes()).isEqualTo(R.string.inbox_pill_offers)
        val groups = setOf(InboxPill.PERSONAL, InboxPill.TRANSACTIONAL, InboxPill.PROMOTIONAL)
        assertThat(InboxPill.IMPORTANT.labelRes()).isEqualTo(R.string.category_important)
        for (pill in InboxPill.entries - groups - InboxPill.IMPORTANT) {
            assertThat(pill.labelRes()).isEqualTo(pill.category!!.labelRes())
        }
    }
}
