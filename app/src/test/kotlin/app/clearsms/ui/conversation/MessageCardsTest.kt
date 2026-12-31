package app.clearsms.ui.conversation

import app.clearsms.data.db.DeliveryStatus
import app.clearsms.ui.components.AmountKind
import app.clearsms.ui.components.OtpCodeFit
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.util.Locale

class MessageCardsTest {
    @Test
    fun `a payment shows amount, merchant, account and balance, and leaves the rest`() {
        val details =
            mapOf(
                "amount" to "1249",
                "type" to "debit",
                "merchant" to "Green Grocer",
                "account_last4" to "4321",
                "balance" to "58320.15",
                "reference" to "R1",
            )
        val card = MoneyCard.from(details)!!
        assertThat(card.amount).isEqualTo(1249.0)
        assertThat(card.kind).isEqualTo(AmountKind.DEBIT)
        assertThat(card.currency).isEqualTo("INR")
        assertThat(card.title).isEqualTo("merchant" to "Green Grocer")
        assertThat(card.facts).containsExactly("account_last4" to "4321", "balance" to "58320.15").inOrder()
        assertThat(details - card.shownKeys).containsExactly("reference", "R1")
    }

    @Test
    fun `a bill shows the total due, unsigned`() {
        val card =
            MoneyCard.from(
                mapOf(
                    "amount" to "421",
                    "total_due" to "8420",
                    "min_due" to "421",
                    "due_date" to "2027-01-05",
                    "type" to "debit",
                ),
            )!!
        assertThat(card.amount).isEqualTo(8420.0)
        assertThat(card.kind).isEqualTo(AmountKind.BALANCE)
        assertThat(card.title).isNull()
        assertThat(card.facts.map { it.first }).containsExactly("due_date", "min_due").inOrder()
    }

    @Test
    fun `no card without a known amount`() {
        assertThat(MoneyCard.from(emptyMap())).isNull()
        assertThat(MoneyCard.from(mapOf("balance" to "10"))).isNull()
        assertThat(MoneyCard.from(mapOf("amount" to "10"))).isNull()
        assertThat(MoneyCard.from(mapOf("amount" to "ten", "type" to "debit"))).isNull()
    }

    private fun fact(vararg details: Pair<String, String>) = MessageFact.from(mapOf(*details), Locale.ENGLISH)

    @Test
    fun `the tag names the amount and the payee, with a plus only for money in`() {
        assertThat(fact("amount" to "1840", "type" to "debit", "merchant" to "Green Grocer"))
            .isEqualTo(MessageFact.Money("₹1,840, Green Grocer"))
        assertThat(fact("amount" to "84000", "type" to "credit")).isEqualTo(MessageFact.Money("+₹84,000"))
        assertThat(fact("balance" to "10")).isNull()
        assertThat(fact()).isNull()
    }

    @Test
    fun `a due date wins over the amount, an unreadable one does not`() {
        assertThat(fact("total_due" to "8420", "due_date" to "2027-01-05")).isEqualTo(MessageFact.Due("5 Jan"))
        assertThat(fact("total_due" to "8420", "due_date" to "soon")).isEqualTo(MessageFact.Money("₹8,420"))
    }

    private fun item(
        at: Long,
        outgoing: Boolean = true,
        status: DeliveryStatus? = DeliveryStatus.SENT,
    ) = ConversationItem(id = at, body = "x", timestamp = at, outgoing = outgoing, deliveryStatus = status)

    @Test
    fun `bubbles share a time line only within a minute, a side and a settled status`() {
        assertThat(BubbleGrouping.continues(item(60_000), item(119_999))).isTrue()
        assertThat(BubbleGrouping.continues(item(60_000), item(120_000))).isFalse()
        assertThat(BubbleGrouping.continues(item(60_000), null)).isFalse()
        assertThat(BubbleGrouping.continues(item(60_000), item(61_000, outgoing = false))).isFalse()
        assertThat(BubbleGrouping.continues(item(60_000), item(61_000, status = DeliveryStatus.DELIVERED))).isFalse()
        for (own in listOf(DeliveryStatus.SENDING, DeliveryStatus.FAILED, DeliveryStatus.SCHEDULED)) {
            assertThat(BubbleGrouping.continues(item(60_000, status = own), item(61_000, status = own))).isFalse()
        }
    }

    @Test
    fun `codes of an even length are drawn in two halves`() {
        assertThat(OtpCodeFit.grouped("482913")).isEqualTo("482 913")
        assertThat(OtpCodeFit.grouped("12345678")).isEqualTo("1234 5678")
        assertThat(OtpCodeFit.grouped("4829")).isEqualTo("4829")
        assertThat(OtpCodeFit.grouped("1234567")).isEqualTo("1234567")
    }
}
