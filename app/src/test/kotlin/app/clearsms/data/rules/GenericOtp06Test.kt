package app.clearsms.data.rules

import app.clearsms.domain.categorizer.ContactLookup
import app.clearsms.domain.categorizer.MessageCategorizer
import app.clearsms.domain.categorizer.SenderIdLookup
import app.clearsms.domain.model.Category
import app.clearsms.domain.model.SubCategory
import app.clearsms.domain.parser.RuleGuards
import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.json.Json
import org.junit.Test
import java.io.File

/**
 * `generic-otp-06` reads an English code that no other rule knows ("Your OTP
 * for login: 4821"). Every message and number here is synthetic.
 */
class GenericOtp06Test {
    private val json = Json { ignoreUnknownKeys = true }

    private fun bundledRules(): List<RuleDefinition> =
        json
            .decodeFromString(
                RuleDocument.serializer(),
                listOf(File("src/main/assets/default_rules.json"), File("app/src/main/assets/default_rules.json"))
                    .first { it.exists() }
                    .readText(),
            ).rules

    private val categorizer =
        MessageCategorizer(
            ruleEngine = RuleEngine(),
            senderIdLookup = SenderIdLookup { null },
            contactLookup = ContactLookup { false },
        )

    private fun categorize(
        sender: String,
        body: String,
        rules: List<RuleDefinition> = bundledRules(),
    ) = categorizer.categorize(sender, body, emptyList(), rules)

    private fun rule(id: String) = bundledRules().single { it.id == id }

    @Test
    fun `an English OTP is read by generic-otp-06`() {
        val result = categorize("AX-UNKBNK-S", "Your OTP for login: 4821. Do not share.")
        assertThat(result.category).isEqualTo(Category.OTP)
        assertThat(result.extracted["otp_code"]).isEqualTo("4821")
        assertThat(result.matchedRuleId).isEqualTo("generic-otp-06")
    }

    @Test
    fun `without generic-otp-06 that OTP loses its code`() {
        val result =
            categorize("AX-UNKBNK-S", "Your OTP for login: 4821. Do not share.", bundledRules().filter { it.id != "generic-otp-06" })
        assertThat(result.extracted["otp_code"]).isNull()
        assertThat(result.category).isNotEqualTo(Category.OTP)
    }

    @Test
    fun `it runs for everyone and stands down on a completed money movement`() {
        val otp06 = rule("generic-otp-06")
        assertThat(otp06.match.regions).isEmpty()
        assertThat(otp06.match.senderPattern).isNull()
        assertThat(otp06.match.guardsNone).containsExactly("completed_money_movement")
        assertThat(otp06.match.guardsNone.all(RuleGuards::isKnown)).isTrue()
        assertThat(otp06.action.category).isEqualTo("otp")
        assertThat(otp06.action.extract).containsExactly("otp_code", "$1")
    }

    @Test
    fun `it does not read a helpline, a balance or a long reference as a code`() {
        val bodies =
            listOf(
                "Your Debit Card XX1234 is blocked as requested. Never share your OTP with anyone. Helpline: 18002586",
                "Never share OTP.Call: 18002586",
                "Never share OTP with anyone. Avl bal in A/c XX1234: 5000.00 on 03-12-26",
                "Bhai OTP aaya kya? Call me at: 1830",
                "Your OTP for login: 482913456",
                "Rs.500 debited from a/c XX1234 OTP not needed. Avl Bal: 12000",
                // An abbreviation's period lets the gap through only before a number or a masked account.
                "Bhai OTP aaya ya no. Call me at: 1830",
                "Your Debit Card XX1234 is blocked as requested, never share your OTP, Helpline No.: 18002586",
                "Never share OTP, Txn Ref. No: 48291345",
                "Bhai OTP aaya ya no. Xerox shop se call: 1830",
                // A word that merely ends in "no" or "rs" is no abbreviation, even before a number.
                "OTP at techno. 24x7 Call: 1830",
                "Never share OTP with others. 1800 Helpline: 18002586",
            )
        val otp06 = listOf(rule("generic-otp-06"))
        for (body in bodies) {
            assertThat(RuleEngine().evaluate(otp06, "AX-UNKBNK-S", body)).isNull()
        }
    }

    /** No sentence end between "OTP" and the colon: only the guard keeps this debit's balance from becoming a code. */
    @Test
    fun `the completed money movement guard alone stands it down`() {
        val otp06 = rule("generic-otp-06")
        val body = "A/c XX1234 Rs.500 debited on 03-12-26, never share OTP, Avl Bal: 12000"
        assertThat(RuleEngine().evaluate(listOf(otp06), "AX-UNKBNK-S", body)).isNull()
        val unguarded = otp06.copy(match = otp06.match.copy(guardsNone = emptyList()))
        assertThat(RuleEngine().evaluate(listOf(unguarded), "AX-UNKBNK-S", body)?.extracted?.get("otp_code")).isEqualTo("12000")
        val result = categorize("AX-UNKBNK-S", body)
        assertThat(result.subCategory).isEqualTo(SubCategory.TRANSACTION)
        assertThat(result.extracted["otp_code"]).isNull()
    }

    @Test
    fun `an Indian OTP with an abbreviation before the colon keeps its code`() {
        for (body in listOf(
            "Your OTP for txn of Rs. 618.00 at SHOPCO: 4821",
            "OTP for a/c no. 1234: 4821",
            "OTP for Ref. 12345: 4821",
            "OTP for Ref. No. 12345: 4821",
        )) {
            val result = categorize("AX-UNKBNK-S", body)
            assertThat(result.matchedRuleId).isEqualTo("generic-otp-06")
            assertThat(result.extracted["otp_code"]).isEqualTo("4821")
        }
    }

    /**
     * Accepted trade: any other period between "OTP" and the colon ends the
     * sentence, so a short code behind a domain name or an unlisted
     * abbreviation is not read. Pinned so the trade is visible.
     */
    @Test
    fun `an unlisted period before the colon stops the rule`() {
        for (body in listOf(
            "Your OTP for shopco.com login: 4821",
            "OTP for ShopCo Pvt. Ltd. login: 4821",
            "OTP for A/c No. ending 1234: 4821",
        )) {
            val result = categorize("AX-UNKBNK-S", body)
            assertThat(result.matchedRuleId).isNull()
            assertThat(result.extracted["otp_code"]).isNull()
        }
    }

    @Test
    fun `an Indian debit that warns about OTPs stays a transaction`() {
        val result = categorize("AX-UNKBNK-S", "Rs.500.00 debited from A/c XX1234 on 03-12-26. Never share OTP/PIN. Avl Bal: 12000.00")
        assertThat(result.category).isEqualTo(Category.IMPORTANT)
        assertThat(result.subCategory).isEqualTo(SubCategory.TRANSACTION)
        assertThat(result.extracted["otp_code"]).isNull()
    }
}
