package app.clearsms.ui.rules

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.clearsms.data.prefs.SettingsRepository
import app.clearsms.data.repository.MessageRepository
import app.clearsms.data.repository.RuleChanges
import app.clearsms.data.repository.RulePreview
import app.clearsms.data.repository.RuleRepository
import app.clearsms.data.rules.RuleAction
import app.clearsms.data.rules.RuleDefinition
import app.clearsms.data.rules.RuleMatch
import app.clearsms.data.rules.RuleThen
import app.clearsms.data.rules.toDefinition
import app.clearsms.di.ApplicationScope
import app.clearsms.di.IoDispatcher
import app.clearsms.domain.model.Category
import app.clearsms.domain.model.MerchantCategory
import app.clearsms.domain.parser.GuardLibrary
import app.clearsms.domain.rules.ReadyRules
import app.clearsms.domain.rules.RulePatterns
import app.clearsms.domain.rules.SenderRule
import app.clearsms.ui.components.SenderNames
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.util.UUID
import javax.inject.Inject

/** Why the rule cannot be saved yet. */
enum class RuleProblem {
    /** It would be about every message. */
    NO_CONDITION,

    /** It would do nothing. */
    NO_ACTION,

    /** The pattern under More options does not read as one. */
    BAD_PATTERN,

    /** The pattern starts or ends with a catch-all, which is slow and adds nothing. */
    CATCH_ALL,
}

/** A sender the user has messages from, by the name the inbox shows. */
data class SenderChoice(
    val core: String,
    val name: String,
)

data class RuleEditorUiState(
    /** The rule being changed; null for a new one. */
    val editingId: String? = null,
    /** False while an existing rule is read. */
    val ready: Boolean = true,
    /** What the sender's address must contain. */
    val sender: String = "",
    val senderName: String? = null,
    val fromSender: Boolean = false,
    val senderChoices: List<SenderChoice> = emptyList(),
    /** The message the rule is made from; empty when there is none. */
    val sample: String = "",
    val words: List<String> = emptyList(),
    val notWords: String = "",
    /** The groups the message must have been sorted into; empty for any. */
    val groups: List<String> = emptyList(),
    val category: String = RuleAction.KEEP,
    val then: RuleThen = RuleThen(),
    val name: String = "",
    /** A sender pattern that is more than plain text, from a rule written elsewhere. */
    val senderPattern: String? = null,
    val bodyPattern: String = "",
    /** The rule reads values of its own from the message; this page leaves them be. */
    val readsValues: Boolean = false,
    val dueShown: Boolean = true,
    val moneyShown: Boolean = true,
    val archivingEnabled: Boolean = true,
    /** Null while there is nothing to look for. */
    val preview: RulePreview? = null,
    val problem: RuleProblem? = null,
    /** Set once Save was tapped too early: [problem] then shows at the top. */
    val saveTried: Boolean = false,
    val saved: Boolean = false,
)

/** The one page a rule is made and changed on: when a message is like this, then do that. */
@HiltViewModel
class RuleEditorViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val ruleRepository: RuleRepository,
        private val messageRepository: MessageRepository,
        private val changes: RuleChanges,
        private val settings: SettingsRepository,
        private val senderNames: SenderNames,
        private val json: Json,
        @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
        @ApplicationScope private val appScope: CoroutineScope,
    ) : ViewModel() {
        private val sender = savedStateHandle.get<String>("sender").orEmpty()
        private val ruleId = savedStateHandle.get<String>("ruleId").orEmpty()
        private val duplicate = savedStateHandle.get<Boolean>("duplicate") ?: false

        private val state =
            MutableStateFlow(
                RuleEditorUiState(
                    ready = ruleId.isBlank(),
                    sender = if (sender.isBlank()) "" else SenderRule.senderCore(sender),
                    fromSender = sender.isNotBlank(),
                    sample = savedStateHandle.get<String>("body").orEmpty(),
                    then = RuleThen(addToDue = savedStateHandle.get<Boolean>("due") ?: false),
                ),
            )
        val uiState: StateFlow<RuleEditorUiState> = state.asStateFlow()

        /** The rule as it was stored: whatever this page does not show is saved back untouched. */
        private var stored: RuleDefinition? = null
        private var allSenders: List<SenderChoice> = emptyList()
        private var previewJob: Job? = null

        init {
            viewModelScope.launch {
                val sections = settings.enabledSections.first()
                val archiving = settings.archivingEnabled.first()
                change { it.copy(dueShown = sections.alerts, moneyShown = sections.finance, archivingEnabled = archiving) }
                if (ruleId.isNotBlank()) load()
                allSenders =
                    withContext(ioDispatcher) {
                        messageRepository
                            .distinctSenders()
                            .map { SenderChoice(SenderRule.senderCore(it), senderNames.nameOf(it)) }
                            .filter { it.core.isNotBlank() }
                            .distinctBy { it.core }
                            .sortedBy { it.name.lowercase() }
                    }
                change { it }
            }
        }

        private suspend fun load() {
            val entity = ruleRepository.observeRules().first().firstOrNull { it.id == ruleId }
            val rule = entity?.toDefinition(json) ?: ReadyRules.byId(ruleId)
            if (rule == null) {
                change { it.copy(ready = true) }
                return
            }
            stored = rule
            val literal = RulesUiStateBuilder.literalOf(rule.match.senderPattern)
            val title = rule.name ?: rule.id
            change {
                it.copy(
                    ready = true,
                    editingId = if (duplicate) null else rule.id,
                    sender = literal.orEmpty(),
                    fromSender = literal != null,
                    senderPattern = rule.match.senderPattern.takeIf { literal == null },
                    bodyPattern = rule.match.bodyPattern.orEmpty(),
                    words = rule.match.bodyMustContain,
                    notWords = rule.match.bodyMustNotContain.joinToString(", "),
                    groups = rule.match.groups,
                    category = rule.action.category,
                    then = rule.action.then ?: RuleThen(),
                    readsValues = rule.action.extract.isNotEmpty(),
                    name = if (duplicate) "$title (copy)" else title.takeUnless { name -> name == ReadyRules.UNNAMED }.orEmpty(),
                )
            }
        }

        fun setFromSender(on: Boolean) = change { it.copy(fromSender = on) }

        fun setSender(text: String) = change { it.copy(sender = text, fromSender = text.isNotBlank(), senderPattern = null) }

        fun toggleWord(word: String) =
            change { s ->
                val without = s.words.filterNot { it.equals(word, ignoreCase = true) }
                s.copy(words = if (without.size == s.words.size) s.words + word else without)
            }

        /** Words typed by hand, separated by commas. */
        fun setWords(text: String) = change { it.copy(words = wordsIn(text)) }

        fun setNotWords(text: String) = change { it.copy(notWords = text) }

        /** A rule about a whole group leaves the sorting alone: it starts from where the message is. */
        fun toggleGroup(group: String) =
            change { s ->
                val groups = if (group in s.groups) s.groups - group else s.groups + group
                s.copy(groups = groups, category = if (groups.isEmpty()) s.category else RuleAction.KEEP)
            }

        fun anyGroup() = change { it.copy(groups = emptyList()) }

        fun setCategory(category: String) = change { it.copy(category = category) }

        fun setThen(then: RuleThen) = change { it.copy(then = then) }

        fun setName(name: String) = change { it.copy(name = name) }

        fun setSenderPattern(pattern: String) = change { it.copy(senderPattern = pattern) }

        fun setBodyPattern(pattern: String) = change { it.copy(bodyPattern = pattern) }

        fun save() {
            val current = state.value
            if (!current.ready || current.saved) return
            if (current.problem != null) {
                state.update { it.copy(saveTried = true) }
                return
            }
            state.update { it.copy(saved = true) }
            // In the app's scope: the page closes at once, and sorting must still finish.
            appScope.launch(ioDispatcher) { changes.save(definition(current, priorityFor(current))) }
        }

        /** Recomputes what follows from the choices, and looks for messages like these. */
        private fun change(transform: (RuleEditorUiState) -> RuleEditorUiState) {
            state.update { old ->
                val s = transform(old)
                val problem = problemOf(s)
                s.copy(
                    senderName = allSenders.firstOrNull { it.core.equals(s.sender, ignoreCase = true) }?.name,
                    senderChoices = choicesFor(s),
                    problem = problem,
                    saveTried = s.saveTried && problem != null,
                )
            }
            previewJob?.cancel()
            val now = state.value
            if (!now.ready || (now.problem != null && now.problem != RuleProblem.NO_ACTION)) {
                state.update { it.copy(preview = null) }
                return
            }
            previewJob =
                viewModelScope.launch(ioDispatcher) {
                    delay(PREVIEW_PAUSE_MS)
                    val found = messageRepository.previewRule(definition(now, SenderRule.USER_BAND_PRIORITY))
                    state.update { it.copy(preview = found) }
                }
        }

        private fun choicesFor(s: RuleEditorUiState): List<SenderChoice> {
            val typed = s.sender.trim()
            if (typed.length < 2 || allSenders.any { it.core.equals(typed, ignoreCase = true) }) return emptyList()
            return allSenders
                .filter { it.name.contains(typed, ignoreCase = true) || it.core.contains(typed, ignoreCase = true) }
                .take(MAX_CHOICES)
        }

        private fun problemOf(s: RuleEditorUiState): RuleProblem? {
            for (pattern in listOfNotNull(s.senderPattern, s.bodyPattern).filter { it.isNotBlank() }) {
                if (runCatching { Regex(pattern) }.isFailure) return RuleProblem.BAD_PATTERN
            }
            // One that is stored already works, and must not keep the rest from being changed.
            if (s.bodyPattern.isNotBlank() && s.bodyPattern != stored?.match?.bodyPattern) {
                if (RulePatterns.hasCatchAllWrapper(s.bodyPattern)) return RuleProblem.CATCH_ALL
                // Such a pattern can take minutes on one message.
                if (GuardLibrary.validate(s.bodyPattern) != null) return RuleProblem.BAD_PATTERN
            }
            val match = matchOf(s)
            val patterns = listOfNotNull(match.senderPattern, match.bodyPattern)
            val anyMessage = (patterns + match.bodyMustContain + match.groups).isEmpty()
            return when {
                anyMessage -> RuleProblem.NO_CONDITION
                s.category == RuleAction.KEEP && s.then.isEmpty -> RuleProblem.NO_ACTION
                else -> null
            }
        }

        private fun matchOf(s: RuleEditorUiState): RuleMatch {
            val before = stored?.match
            return (before ?: RuleMatch()).copy(
                senderPattern =
                    s.senderPattern?.takeIf { it.isNotBlank() }
                        ?: s.sender.trim().takeIf { s.fromSender && it.isNotEmpty() }?.let { text ->
                            // A sender left as it was keeps its pattern to the letter.
                            before?.senderPattern?.takeIf { RulesUiStateBuilder.literalOf(it) == text } ?: SenderRule.pattern(text)
                        },
                bodyPattern = s.bodyPattern.takeIf { it.isNotBlank() },
                bodyMustContain = s.words,
                bodyMustNotContain = wordsIn(s.notWords),
                groups = s.groups,
                // An old rule goes on finding its words as it did.
                wordStarts = before?.wordStarts ?: s.words.plus(wordsIn(s.notWords)).isNotEmpty(),
            )
        }

        private fun definition(
            s: RuleEditorUiState,
            priority: Int,
        ): RuleDefinition {
            val action = stored?.action ?: RuleAction(category = s.category)
            val then =
                s.then.copy(
                    dueTitle =
                        s.then.dueTitle
                            ?.trim()
                            ?.takeIf { it.isNotEmpty() && s.then.addToDue },
                    // Nothing that is here already is deleted: it counts from when the user asked.
                    deleteFrom = s.then.deleteAfterDays?.let { s.then.deleteFrom ?: System.currentTimeMillis() },
                )
            return RuleDefinition(
                id = s.editingId ?: ("user_" + UUID.randomUUID().toString().take(8)),
                name = s.name.trim().ifBlank { ReadyRules.UNNAMED },
                priority = priority,
                match = matchOf(s),
                action = action.copy(category = s.category, then = then.takeUnless { it.isEmpty }),
            )
        }

        /**
         * A rule keeps its place. A new one that sorts by words goes before the
         * user's others, or "Always sort as" for the same sender would hide it.
         */
        private suspend fun priorityFor(s: RuleEditorUiState): Int {
            stored?.takeIf { s.editingId != null }?.let { return it.priority }
            if (s.category == RuleAction.KEEP || s.words.isEmpty()) return SenderRule.USER_BAND_PRIORITY
            val top =
                ruleRepository
                    .observeRules()
                    .first()
                    .filter { it.isUserDefined }
                    .maxOfOrNull { it.priority }
                    ?: return SenderRule.USER_BAND_PRIORITY
            return maxOf(SenderRule.USER_BAND_PRIORITY, top + 1)
        }

        companion object {
            private const val PREVIEW_PAUSE_MS = 250L
            private const val MAX_CHOICES = 5

            /** The groups a rule can sort into, in the order of the inbox. */
            val CATEGORIES = listOf(RuleAction.KEEP) + SenderRule.CATEGORIES

            /** The groups a rule can be about: those, and codes. */
            val GROUPS = SenderRule.CATEGORIES + Category.OTP.name.lowercase()

            val DELETE_DAYS = listOf(1, 7, 30, 90)

            /** What a payment can be counted under. */
            val SPEND = MerchantCategory.entries.filter { it != MerchantCategory.OTHER } + MerchantCategory.OTHER

            internal fun wordsIn(text: String): List<String> =
                text.split(',').map(String::trim).filter(String::isNotEmpty).distinctBy {
                    it.lowercase()
                }
        }
    }
