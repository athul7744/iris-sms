package app.clearsms.ui.inbox

import app.clearsms.data.db.MessageEntity
import app.clearsms.domain.model.Category
import app.clearsms.domain.model.SubCategory
import app.clearsms.ui.components.AmountKind
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale

class InboxTagTest {
    private val today = LocalDate.of(2026, 12, 30)
    private val utc: ZoneId = ZoneOffset.UTC

    private fun message(
        body: String = "text",
        sub: SubCategory? = null,
        outgoing: Boolean = false,
        day: LocalDate = today,
    ) = MessageEntity(
        threadId = 1,
        sender = "VM-PARCEL",
        normalizedSender = "PARCEL",
        body = body,
        timestamp = day.atTime(9, 0).toInstant(ZoneOffset.UTC).toEpochMilli(),
        category = Category.IMPORTANT,
        subCategory = sub,
        isOutgoing = outgoing,
    )

    private fun tag(
        message: MessageEntity,
        vararg details: Pair<String, String>,
    ) = inboxTagFor(message, mapOf(*details), Locale.ENGLISH, today, utc)

    @Test
    fun `a bill shows its total and due day until the day has passed`() {
        val bill = arrayOf("amount" to "421", "total_due" to "8420", "type" to "debit")
        assertThat(tag(message(), *bill, "due_date" to "2027-01-05")).isEqualTo(InboxTag.Bill("₹8,420", "5 Jan"))
        assertThat(tag(message(), *bill, "due_date" to "2026-12-30")).isEqualTo(InboxTag.Bill("₹8,420", "30 Dec"))
        assertThat(tag(message(), *bill, "due_date" to "2026-12-29")).isNull()
        assertThat(tag(message(), *bill, "due_date" to "soon")).isNull()
    }

    @Test
    fun `money that moved shows a signed amount, a balance shows nothing`() {
        assertThat(tag(message(), "amount" to "1249", "type" to "debit", "balance" to "58320.15"))
            .isEqualTo(InboxTag.Money("−₹1,249", AmountKind.DEBIT))
        assertThat(tag(message(), "amount" to "87200", "type" to "credit"))
            .isEqualTo(InboxTag.Money("+₹87,200", AmountKind.CREDIT))
        // Stored as the message wrote it, separators included.
        assertThat(tag(message(), "amount" to "1,20,000.75", "type" to "credit"))
            .isEqualTo(InboxTag.Money("+₹1,20,000.75", AmountKind.CREDIT))
        assertThat(tag(message(), "balance" to "58320.15")).isNull()
        assertThat(tag(message(), "requested_amount" to "500")).isNull()
    }

    @Test
    fun `a parcel's day is counted from the message, not from now`() {
        val body = "Your package will be delivered today by 9 PM"
        assertThat(tag(message(body, SubCategory.DELIVERY))).isEqualTo(InboxTag.Arriving(null))
        assertThat(tag(message(body, SubCategory.DELIVERY, day = today.minusDays(1)))).isNull()
        assertThat(tag(message("Your package will be delivered tomorrow", SubCategory.DELIVERY))).isEqualTo(InboxTag.Arriving("31 Dec"))
        assertThat(tag(message(body))).isNull()
    }

    @Test
    fun `a scam warning wins, and your own messages carry no tag`() {
        val money = arrayOf("amount" to "10", "type" to "credit")
        assertThat(tag(message(sub = SubCategory.SCAM), *money)).isEqualTo(InboxTag.Scam)
        assertThat(tag(message(outgoing = true), *money)).isNull()
        assertThat(tag(message())).isNull()
    }
}
