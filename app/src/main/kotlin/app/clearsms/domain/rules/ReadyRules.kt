package app.clearsms.domain.rules

import app.clearsms.data.rules.RuleAction
import app.clearsms.data.rules.RuleDefinition
import app.clearsms.data.rules.RuleMatch
import app.clearsms.data.rules.RuleThen
import app.clearsms.domain.model.Category

/**
 * Rules many people want, ready to switch on. Each is off until then, and an
 * ordinary rule of the user's from then on: it can be changed like any other.
 */
object ReadyRules {
    const val OLD_OFFERS = "user_ready_old_offers"
    const val OLD_SPAM = "user_ready_old_spam"

    private const val DAYS = 30

    val ALL: List<RuleDefinition> =
        listOf(
            // Only from senders registered for offers: others land in that group too, a school or a clinic among them.
            deleteOld(OLD_OFFERS, Category.PROMOTIONAL, sender = "(?i)-P$"),
            deleteOld(OLD_SPAM, Category.SPAM),
        )

    fun byId(id: String): RuleDefinition? = ALL.firstOrNull { it.id == id }

    private fun deleteOld(
        id: String,
        group: Category,
        sender: String? = null,
    ) = RuleDefinition(
        id = id,
        name = UNNAMED,
        priority = SenderRule.USER_BAND_PRIORITY,
        match = RuleMatch(senderPattern = sender, groups = listOf(group.name.lowercase())),
        action = RuleAction(category = RuleAction.KEEP, then = RuleThen(deleteAfterDays = DAYS)),
    )

    /** The name of a rule nobody named; lists show what it does instead. */
    const val UNNAMED = "My rule"
}
