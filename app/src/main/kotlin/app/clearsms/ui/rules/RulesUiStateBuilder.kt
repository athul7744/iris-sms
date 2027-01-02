package app.clearsms.ui.rules

import app.clearsms.data.db.RuleEntity
import app.clearsms.data.rules.RuleAction
import app.clearsms.data.rules.RuleDefinition
import app.clearsms.data.rules.RuleMatch
import app.clearsms.data.rules.RuleSources
import app.clearsms.domain.rules.ReadyRules
import kotlinx.serialization.json.Json

/**
 * Pure builder for the rules page state - the one place the list is
 * assembled, kept free of coroutines so the invariants that keep the page
 * from crashing are unit-testable.
 *
 * Invariants (issue #43 - the page crashed on open for a user who had
 * created a rule, until they wiped app data):
 *
 * - **One item per rule id.** The `LazyColumn` keys rows on `user_<id>` /
 *   `builtin_<id>`, and Compose throws `IllegalArgumentException: Key was
 *   already used` for a duplicate - the page cannot open, so the user can
 *   never reach the delete button. A rule can legitimately be present twice
 *   in the inputs: the legacy disable path parked a rule in preferences AND
 *   deleted its row in two separate writes, so a process death between them
 *   (or a bundled reseed re-inserting a parked builtin) leaves it both in
 *   the table and in the parked set. The table row wins - it is what the
 *   engine evaluates - and every duplicate is dropped, whichever store it
 *   came from.
 * - **A malformed row still renders.** Nothing here decodes a rule's
 *   category, pattern or extracts in a way that can throw: an undecodable
 *   JSON blob only sets [RuleItem.malformed], so the row appears in a
 *   degraded form with its delete button, instead of taking the page down.
 * - **Unreadable parked entries are counted, not thrown.** A parked entry
 *   that no longer decodes is skipped and reported via
 *   [RulesUiState.unreadable] so its existence is visible.
 */
object RulesUiStateBuilder {
    fun build(
        rules: List<RuleEntity>,
        parked: Set<String>,
        json: Json,
    ): RulesUiState {
        val items = LinkedHashMap<String, RuleItem>()
        for (rule in rules) {
            val decoded = decode(rule, json)
            // Primary keys make table ids unique, but never trust a single
            // source: the map is what guarantees the LazyColumn key set.
            items.putIfAbsent(
                rule.id,
                RuleItem(
                    id = rule.id,
                    name = rule.name,
                    isUserDefined = rule.isUserDefined,
                    enabled = rule.enabled,
                    malformed = decoded == null,
                    category = decoded?.second?.category,
                    condition = decoded?.takeIf { rule.isUserDefined }?.let { (match, action) -> condition(rule.name, match, action) },
                    then = decoded?.second?.then?.takeIf { rule.isUserDefined },
                ),
            )
        }
        var unreadable = 0
        for (entry in parked) {
            val item = parkedToItem(entry, json)
            if (item == null) {
                unreadable++
                continue
            }
            // A table row with the same id shadows the parked copy: the
            // engine evaluates the row, so the row's state is the truth.
            items.putIfAbsent(item.id, item)
        }
        val all = items.values
        return RulesUiState(
            builtinRules = all.filter { !it.isUserDefined }.sortedBy { it.name },
            userRules = all.filter { it.isUserDefined && ReadyRules.byId(it.id) == null }.sortedBy { it.name },
            readyRules = ReadyRules.ALL.map { ready(it, items[it.id]) },
            loaded = true,
            unreadable = unreadable,
        )
    }

    /** Whether both JSON halves of [rule] decode; false marks the row degraded. */
    fun isDecodable(
        rule: RuleEntity,
        json: Json,
    ): Boolean = decode(rule, json) != null

    private fun decode(
        rule: RuleEntity,
        json: Json,
    ): Pair<RuleMatch, RuleAction>? =
        try {
            json.decodeFromString(RuleMatch.serializer(), rule.matchJson) to
                json.decodeFromString(RuleAction.serializer(), rule.actionJson)
        } catch (_: Exception) {
            null
        }

    private fun ready(
        rule: RuleDefinition,
        item: RuleItem?,
    ) = ReadyRule(
        id = rule.id,
        group = rule.match.groups.single(),
        days = item?.then?.deleteAfterDays ?: rule.action.then?.deleteAfterDays ?: 0,
        item = item,
    )

    private fun condition(
        name: String,
        match: RuleMatch,
        action: RuleAction,
    ): RuleCondition {
        val sender = literalOf(match.senderPattern)
        return RuleCondition(
            sender = sender,
            words = match.bodyMustContain,
            simple =
                (match.senderPattern == null || sender != null) &&
                    match.bodyPattern == null &&
                    match.bodyMustNotContain.isEmpty() &&
                    match.guardsNone.isEmpty(),
            // The names SenderRule and the rule page give a rule nobody named.
            ownName = name.takeUnless { it.isBlank() || it == ReadyRules.UNNAMED || it.startsWith("Always ${action.category}: ") },
            groups = match.groups,
        )
    }

    /** The plain text a sender pattern built by the app stands for; null for a pattern that is more than text. */
    fun literalOf(pattern: String?): String? {
        val source = pattern?.removePrefix("(?i)")
        if (source.isNullOrBlank()) return null
        val text = StringBuilder()
        var i = 0
        while (i < source.length) {
            if (source[i] == '\\') {
                i++
                // A backslash before a letter or digit is a class such as \d, not an escaped sign.
                if (i == source.length || source[i].isLetterOrDigit()) return null
            } else if (source[i] in "[](){}.*+?^$|") {
                return null
            }
            text.append(source[i])
            i++
        }
        return text.toString()
    }

    /** Decodes a legacy `source|definitionJson` parked entry; null when unreadable. */
    fun parkedDefinition(
        entry: String,
        json: Json,
    ): Pair<String, RuleDefinition>? {
        val source = entry.substringBefore('|')
        if (source.isEmpty() || !entry.contains('|')) return null
        val definition =
            try {
                json.decodeFromString(RuleDefinition.serializer(), entry.substringAfter('|'))
            } catch (_: Exception) {
                return null
            }
        return source to definition
    }

    private fun parkedToItem(
        entry: String,
        json: Json,
    ): RuleItem? {
        val (source, definition) = parkedDefinition(entry, json) ?: return null
        return RuleItem(
            id = definition.id,
            name = definition.name ?: definition.id,
            isUserDefined = source == RuleSources.USER,
            enabled = false,
            parkedEntry = entry,
            category = definition.action.category,
            condition =
                definition
                    .takeIf { source == RuleSources.USER }
                    ?.let { condition(it.name ?: it.id, it.match, it.action) },
        )
    }
}
