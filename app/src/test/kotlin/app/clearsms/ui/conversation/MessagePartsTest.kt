package app.clearsms.ui.conversation

import app.clearsms.ui.conversation.MessagePart.Kind.AMOUNT
import app.clearsms.ui.conversation.MessagePart.Kind.CODE
import app.clearsms.ui.conversation.MessagePart.Kind.EMAIL
import app.clearsms.ui.conversation.MessagePart.Kind.LINK
import app.clearsms.ui.conversation.MessagePart.Kind.NUMBER
import app.clearsms.ui.conversation.MessagePart.Kind.PHONE
import app.clearsms.ui.conversation.MessagePart.Kind.UPI
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** What "Copy part" offers (all messages are made up). */
@RunWith(RobolectricTestRunner::class)
class MessagePartsTest {
    private fun parts(
        body: String,
        code: String? = null,
    ) = MessageParts.find(body, code)

    private fun texts(body: String) = parts(body).map { it.text }

    @Test
    fun `a payment gives the amount ready to paste, the account, the UPI ID and the number to call`() {
        assertThat(
            parts(
                "Rs.1,240.00 debited from A/c XX4321 on 01-01-27 to VPA lakeside@ybl via UPI Ref No 600012345678. " +
                    "Not you? Call +91 98765 43210",
            ),
        ).containsExactly(
            MessagePart("1240.00", AMOUNT),
            MessagePart("XX4321", NUMBER, "A/c"),
            MessagePart("lakeside@ybl", UPI),
            MessagePart("600012345678", NUMBER, "Ref No"),
            MessagePart("+91 98765 43210", PHONE),
        ).inOrder()
    }

    @Test
    fun `a ticket and a parcel give their references under the message's own words`() {
        assertThat(parts("Booking confirmed. PNR: AUR0RA, 03 Feb 2027, 04:25")).containsExactly(MessagePart("AUR0RA", NUMBER, "PNR"))
        assertThat(parts("Shipment with AWB 60000218845 will reach you by 02-01-27. Track on bluedart.com"))
            .containsExactly(MessagePart("60000218845", NUMBER, "AWB"), MessagePart("bluedart.com", LINK))
            .inOrder()
        // A number shaped like a mobile, but named as a reference.
        assertThat(parts("Order ID 9876543210 is packed")).containsExactly(MessagePart("9876543210", NUMBER, "Order ID"))
    }

    @Test
    fun `a code comes first and only once`() {
        assertThat(parts("Use 482913 to log in to order 77120045. Code 482913 is valid for 10 minutes", code = "482913"))
            .containsExactly(MessagePart("482913", CODE), MessagePart("77120045", NUMBER, "Order"))
            .inOrder()
    }

    @Test
    fun `an offer code needs no digits, and an address is not a UPI ID`() {
        assertThat(parts("Use code BOGO today. Write to help@example.com"))
            .containsExactly(MessagePart("BOGO", NUMBER, "Code"), MessagePart("help@example.com", EMAIL))
            .inOrder()
    }

    @Test
    fun `references without a name are found by their shape`() {
        assertThat(texts("Quote SR2026AB77 or 20-0000000000 at the desk")).containsExactly("SR2026AB77", "20-0000000000").inOrder()
    }

    @Test
    fun `dates, times, years, percentages and plain words are left out`() {
        assertThat(texts("See you on 3 January 2027 at 10:30 AM, or 04/01/2027. Open 24x7 since 1998")).isEmpty()
        assertThat(texts("Flat 50-80% off on 5000+ styles, 100mbps for 30 days. Order now, card customers")).isEmpty()
        assertThat(texts("Fed. Bread on Sunday")).isEmpty()
        assertThat(parts("")).isEmpty()
    }
}
