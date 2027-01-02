package app.clearsms.ui.rules

import androidx.lifecycle.SavedStateHandle
import app.clearsms.data.repository.RuleChanges
import app.clearsms.data.rules.RuleAction
import app.clearsms.data.rules.RuleDefinition
import app.clearsms.data.rules.RuleMatch
import app.clearsms.data.rules.RuleSources
import app.clearsms.data.rules.RuleThen
import app.clearsms.data.rules.toDefinition
import app.clearsms.data.rules.toEntity
import app.clearsms.domain.rules.ReadyRules
import app.clearsms.testing.FakeMessageRepository
import app.clearsms.testing.FakeRuleRepository
import app.clearsms.testing.FakeSettingsRepository
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Before
import org.junit.Test

/** The one page a rule is made and changed on. */
@OptIn(ExperimentalCoroutinesApi::class)
class RuleEditorViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val json = Json { ignoreUnknownKeys = true }

    /** Everything a rule could hold before this page existed, none of which the page shows in full. */
    private val oldRule =
        RuleDefinition(
            id = "user_old",
            name = "My HDFC rule",
            priority = 1234,
            match =
                RuleMatch(
                    senderPattern = ".*HDFCBK.*",
                    bodyPattern = "debited\\s+(?:INR|Rs\\.?)\\s*([\\d,]+).*",
                    bodyMustContain = listOf("debited"),
                    bodyMustNotContain = listOf("reversed"),
                    guardsNone = listOf("otp_mention"),
                    regions = listOf("IN"),
                ),
            action =
                RuleAction(
                    category = "important",
                    subCategory = "transaction",
                    extract = mapOf("amount" to "$1"),
                    extractTypes = mapOf("amount" to "AMOUNT"),
                    notification = "default",
                ),
            createdAt = "2026-01-01T00:00:00Z",
        )
    private val bundled = oldRule.copy(id = "hdfc-debit", name = "HDFC debit", priority = 500, contributedBy = "community")

    private lateinit var rules: FakeRuleRepository
    private val messages = FakeMessageRepository()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        rules = FakeRuleRepository(listOf(oldRule.toEntity(json, RuleSources.USER), bundled.toEntity(json, RuleSources.BUILTIN)))
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(vararg args: Pair<String, Any>) =
        RuleEditorViewModel(
            savedStateHandle = SavedStateHandle(mapOf(*args)),
            ruleRepository = rules,
            messageRepository = messages,
            changes = RuleChanges(rules, messages, {}, json),
            settings = FakeSettingsRepository(),
            senderNames = { it },
            json = json,
            ioDispatcher = dispatcher,
            appScope = CoroutineScope(dispatcher),
        )

    private fun stored(id: String) =
        rules.rules.value
            .single { it.id == id }
            .toDefinition(json)!!

    private fun made() =
        rules.rules.value
            .single { it.id !in setOf("user_old", "hdfc-debit") }
            .toDefinition(json)!!

    @Test
    fun `saving an old rule untouched keeps every part of it`() =
        runTest(dispatcher) {
            val vm = viewModel("ruleId" to "user_old")
            advanceUntilIdle()
            assertThat(vm.uiState.value.problem).isNull()
            vm.save()
            advanceUntilIdle()
            assertThat(stored("user_old")).isEqualTo(oldRule.copy(createdAt = stored("user_old").createdAt))
        }

    @Test
    fun `changing one thing in an old rule changes only that`() =
        runTest(dispatcher) {
            val vm = viewModel("ruleId" to "user_old")
            advanceUntilIdle()
            vm.setThen(
                vm.uiState.value.then
                    .copy(star = true),
            )
            vm.save()
            advanceUntilIdle()
            val now = stored("user_old")
            assertThat(now).isEqualTo(
                oldRule.copy(createdAt = now.createdAt, action = oldRule.action.copy(then = RuleThen(star = true))),
            )
        }

    @Test
    fun `a copy of a built-in rule is a new rule of the user's`() =
        runTest(dispatcher) {
            val before = rules.rules.value.single { it.id == "hdfc-debit" }
            val vm = viewModel("ruleId" to "hdfc-debit", "duplicate" to true)
            advanceUntilIdle()
            vm.save()
            advanceUntilIdle()
            assertThat(rules.rules.value.single { it.id == "hdfc-debit" }).isEqualTo(before)
            assertThat(made().name).isEqualTo("HDFC debit (copy)")
            assertThat(made().match).isEqualTo(bundled.match)
            assertThat(made().action).isEqualTo(bundled.action)
            assertThat(made().priority).isGreaterThan(1000)
        }

    @Test
    fun `from Add to Due one tap on Save is enough`() =
        runTest(dispatcher) {
            val vm = viewModel("sender" to "VM-GRNSCH-S", "body" to "Your class is on 12 January", "due" to true)
            advanceUntilIdle()
            vm.save()
            advanceUntilIdle()
            assertThat(vm.uiState.value.saved).isTrue()
            assertThat(made().match.senderPattern).isEqualTo("(?i)GRNSCH")
            assertThat(made().action).isEqualTo(RuleAction(category = RuleAction.KEEP, then = RuleThen(addToDue = true)))
            assertThat(messages.resortedFor).hasSize(1)
        }

    @Test
    fun `a rule about everything, or one that does nothing, is not saved`() =
        runTest(dispatcher) {
            val vm = viewModel()
            advanceUntilIdle()
            vm.save()
            assertThat(vm.uiState.value.problem).isEqualTo(RuleProblem.NO_CONDITION)
            assertThat(vm.uiState.value.saveTried).isTrue()
            vm.setWords("yoga, class")
            assertThat(vm.uiState.value.problem).isEqualTo(RuleProblem.NO_ACTION)
            vm.setCategory("spam")
            assertThat(vm.uiState.value.problem).isNull()
            vm.save()
            advanceUntilIdle()
            assertThat(made().match.bodyMustContain).containsExactly("yoga", "class").inOrder()
        }

    @Test
    fun `tapping a word twice takes it out again`() =
        runTest(dispatcher) {
            val vm = viewModel("sender" to "VM-GRNSCH-S", "body" to "Your Class is on")
            advanceUntilIdle()
            vm.toggleWord("Class")
            assertThat(vm.uiState.value.words).containsExactly("Class")
            vm.toggleWord("class")
            assertThat(vm.uiState.value.words).isEmpty()
        }

    @Test
    fun `a pattern that does not read or catches everything is refused`() =
        runTest(dispatcher) {
            val vm = viewModel("sender" to "VM-GRNSCH-S", "due" to true)
            advanceUntilIdle()
            vm.setBodyPattern("(")
            assertThat(vm.uiState.value.problem).isEqualTo(RuleProblem.BAD_PATTERN)
            vm.setBodyPattern(".*class")
            assertThat(vm.uiState.value.problem).isEqualTo(RuleProblem.CATCH_ALL)
            vm.setBodyPattern("(a+)+b")
            assertThat(vm.uiState.value.problem).isEqualTo(RuleProblem.BAD_PATTERN)
        }

    @Test
    fun `timed delete counts from now, and keeps that moment when the rule is changed`() =
        runTest(dispatcher) {
            val vm = viewModel("sender" to "VM-GRNSCH-S")
            advanceUntilIdle()
            vm.setThen(RuleThen(deleteAfterDays = 7))
            vm.save()
            advanceUntilIdle()
            val from = made().action.then?.deleteFrom
            assertThat(from).isGreaterThan(0L)

            val again = viewModel("ruleId" to made().id)
            advanceUntilIdle()
            again.setThen(
                again.uiState.value.then
                    .copy(star = true),
            )
            again.save()
            advanceUntilIdle()
            assertThat(made().action.then?.deleteFrom).isEqualTo(from)
        }

    @Test
    fun `a ready-made rule opens before it was ever switched on, and saves under its own id`() =
        runTest(dispatcher) {
            val vm = viewModel("ruleId" to ReadyRules.OLD_SPAM)
            advanceUntilIdle()
            assertThat(vm.uiState.value.groups).containsExactly("spam")
            vm.setThen(
                vm.uiState.value.then
                    .copy(deleteAfterDays = 7),
            )
            vm.save()
            advanceUntilIdle()
            assertThat(made().id).isEqualTo(ReadyRules.OLD_SPAM)
            assertThat(made().action.then?.deleteAfterDays).isEqualTo(7)
            assertThat(made().action.then?.deleteFrom).isGreaterThan(0L)
        }

    @Test
    fun `a rule about a group does not sort`() =
        runTest(dispatcher) {
            val vm = viewModel()
            advanceUntilIdle()
            vm.setCategory("spam")
            vm.toggleGroup("promotional")
            assertThat(vm.uiState.value.category).isEqualTo(RuleAction.KEEP)
            assertThat(vm.uiState.value.problem).isEqualTo(RuleProblem.NO_ACTION)
        }
}
