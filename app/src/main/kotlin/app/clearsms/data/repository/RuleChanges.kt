package app.clearsms.data.repository

import app.clearsms.data.db.RuleEntity
import app.clearsms.data.rules.RuleDefinition
import app.clearsms.data.rules.toDefinition
import app.clearsms.work.DueUpkeep
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Every change to a rule, with what follows from it: the messages it was or
 * is about are sorted afresh, so nothing stays where a rule that is gone put
 * it, and the alarms of Due follow. One change at a time: an undo must not
 * finish before the delete it undoes.
 */
@Singleton
class RuleChanges
    @Inject
    constructor(
        private val rules: RuleRepository,
        private val messages: MessageRepository,
        private val dueUpkeep: DueUpkeep,
        private val json: Json,
    ) {
        private val one = Mutex()

        suspend fun save(definition: RuleDefinition): Int =
            one.withLock {
                val before = byId(definition.id)?.toDefinition(json)
                rules.addUserRule(definition)
                settle(listOfNotNull(before, definition))
            }

        suspend fun setEnabled(
            id: String,
            enabled: Boolean,
        ) = one.withLock {
            val rule = byId(id)?.toDefinition(json)
            val then = rule?.action?.then
            if (enabled && then?.deleteAfterDays != null && byId(id)?.isUserDefined == true) {
                // What came while it was off is not for it to delete.
                rules.addUserRule(rule.copy(action = rule.action.copy(then = then.copy(deleteFrom = System.currentTimeMillis()))))
            } else {
                rules.setRuleEnabled(id, enabled)
            }
            settle(listOfNotNull(rule))
            Unit
        }

        /** [onGone] gets the rule for [restore] as soon as it is deleted; not called for one that cannot be read back. */
        suspend fun delete(
            id: String,
            onGone: suspend (RuleEntity) -> Unit = {},
        ) = one.withLock {
            val entity = byId(id)
            val definition = entity?.toDefinition(json)
            rules.deleteRule(id)
            if (entity != null && definition != null) onGone(entity)
            settle(listOfNotNull(definition))
            Unit
        }

        suspend fun restore(entity: RuleEntity) =
            one.withLock {
                val definition = entity.toDefinition(json) ?: return@withLock
                rules.restoreParkedRule(definition, entity.source, entity.enabled)
                settle(listOf(definition))
                Unit
            }

        /** [onDone] is called once the rules are in, before the messages are sorted. Throws for a file that is no rules. */
        suspend fun import(
            text: String,
            onDone: suspend () -> Unit = {},
        ) = one.withLock {
            val before = rules.observeRules().first().associateBy { it.id }
            rules.importRules(text)
            onDone()
            val changed = rules.observeRules().first().filter { before[it.id] != it }
            settle(changed.mapNotNull { it.toDefinition(json) } + changed.mapNotNull { before[it.id]?.toDefinition(json) })
            Unit
        }

        private suspend fun byId(id: String): RuleEntity? = rules.observeRules().first().firstOrNull { it.id == id }

        private suspend fun settle(changed: List<RuleDefinition>): Int {
            val count = messages.recategorizeMatching(changed)
            if (count > 0) dueUpkeep.refresh()
            return count
        }
    }
