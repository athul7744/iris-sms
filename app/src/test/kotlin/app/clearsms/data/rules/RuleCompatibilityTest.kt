package app.clearsms.data.rules

import app.clearsms.domain.model.Category
import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.json.Json
import org.junit.Test

/** Rules stored or exported before rules could do more than sort read and act as they did. */
class RuleCompatibilityTest {
    private val json =
        Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

    private val storedAction =
        """{"category":"important","sub_category":"bill","extract":{"due_date":"$1"},"extract_types":{},"notification":null}"""

    @Test
    fun `an old stored action only sorts`() {
        val action = json.decodeFromString(RuleAction.serializer(), storedAction)
        assertThat(action.then).isNull()
        assertThat(json.decodeFromString(RuleMatch.serializer(), """{"sender_pattern":"(?i)GRNSCH","regions":[]}""").groups).isEmpty()
        assertThat(action.sorts).isTrue()
        assertThat(action.category).isEqualTo("important")
        assertThat(action.extract).containsExactly("due_date", "$1")
    }

    @Test
    fun `an old rule does nothing besides sorting`() {
        val rule =
            RuleDefinition(
                id = "user_old",
                name = "Old",
                priority = 1001,
                match = RuleMatch(senderPattern = "(?i)GRNSCH"),
                action = json.decodeFromString(RuleAction.serializer(), storedAction),
            )
        val engine = RuleEngine()
        assertThat(engine.then(listOf(rule), "VM-GRNSCH-S", "Fee due", Category.IMPORTANT)).isNull()
        assertThat(engine.evaluate(listOf(rule), "VM-GRNSCH-S", "Fee due")?.category).isEqualTo(Category.IMPORTANT)
    }

    @Test
    fun `where two rules disagree the first one wins`() {
        val first = RuleThen(notify = RuleThen.NOTIFY_NEVER, deleteAfterDays = 7, deleteFrom = 1L)
        val second = RuleThen(notify = RuleThen.NOTIFY_ALWAYS, star = true, deleteAfterDays = 1, deleteFrom = 2L, dueTitle = "Yoga")
        assertThat(first + second)
            .isEqualTo(RuleThen(notify = RuleThen.NOTIFY_NEVER, star = true, deleteAfterDays = 7, deleteFrom = 1L, dueTitle = "Yoga"))
    }
}
