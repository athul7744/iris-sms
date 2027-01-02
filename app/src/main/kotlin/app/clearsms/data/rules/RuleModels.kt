package app.clearsms.data.rules

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Top-level rules document: `{"version": "1.0", "rules": [...]}`. */
@Serializable
data class RuleDocument(
    val version: String,
    val rules: List<RuleDefinition> = emptyList(),
)

/** A single categorization rule as found in bundled or user rules JSON. */
@Serializable
data class RuleDefinition(
    val id: String,
    val name: String? = null,
    val priority: Int = 0,
    val match: RuleMatch = RuleMatch(),
    val action: RuleAction,
    @SerialName("contributed_by") val contributedBy: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
)

/** Matching conditions; all present conditions must hold for the rule to fire. */
@Serializable
data class RuleMatch(
    @SerialName("sender_pattern") val senderPattern: String? = null,
    @SerialName("body_pattern") val bodyPattern: String? = null,
    @SerialName("body_must_contain") val bodyMustContain: List<String> = emptyList(),
    @SerialName("body_must_not_contain") val bodyMustNotContain: List<String> = emptyList(),
    /**
     * Ids of named guards (guard library or rule-guard extensions) that must
     * ALL be absent from the body: the rule does not apply if any listed
     * guard matches. A rule referencing an unknown guard id is skipped and
     * logged at evaluation - applying it without its veto would be worse.
     */
    @SerialName("guards_none") val guardsNone: List<String> = emptyList(),
    /**
     * ISO 3166-1 alpha-2 codes of the countries the rule is written for
     * (`["PK"]`). Empty - the default, and what every rule without the
     * field gets - means the rule runs for everyone, exactly as before the
     * field existed. A non-empty list scopes the rule: it is skipped for a
     * message whose SENDER shows it comes from another country (an Indian
     * `XX-ABCDEF` header, or an international `+`/`00` number) - see
     * [SenderCountry]. A sender that shows no country runs every rule, and
     * a rule that files Spam or flags a scam is never skipped.
     */
    val regions: List<String> = emptyList(),
    /**
     * The groups the message was sorted into ("promotional"); empty for any. Known only once it
     * is sorted, so a rule with one cannot sort, only do what its [RuleAction.then] says.
     */
    val groups: List<String> = emptyList(),
    /**
     * The words count only where a word starts, so "fee" finds "fees" and not "coffee". False for
     * rules from before 1.4.0, which find them anywhere.
     */
    @SerialName("word_starts") val wordStarts: Boolean = false,
)

/** Effect of a matching rule: target category and values to extract. */
@Serializable
data class RuleAction(
    val category: String,
    @SerialName("sub_category") val subCategory: String? = null,
    /** Values to extract; `$N` placeholders refer to `body_pattern` capture groups. */
    val extract: Map<String, String> = emptyMap(),
    /**
     * Explicit extract types, overriding the type inferred from the extract
     * key (see [RuleEngine]'s inference table). Values are one of `amount`,
     * `date`, `merchant`, `transaction_type`, `text`. Only needed where
     * inference is wrong or ambiguous - well-known keys such as `amount` or
     * `due_date` type themselves.
     */
    @SerialName("extract_types") val extractTypes: Map<String, String> = emptyMap(),
    val notification: String? = null,
    /** What else happens to the message; null for a rule that only sorts, as every rule before 1.4.0 did. */
    val then: RuleThen? = null,
) {
    /** False for a rule that leaves the message in the group it would be in anyway. */
    val sorts: Boolean get() = category != KEEP

    companion object {
        /** The [category] of a rule that does not sort. */
        const val KEEP = "keep"
    }
}

/**
 * Whether the rule puts a message it is about into Due. One that names only a sender means that
 * sender's notices, not its offers, which name days too: "valid till 31 January". The group does
 * not tell them apart: the sender directory files most schools and clinics under offers.
 */
fun RuleDefinition.addsToDue(
    sender: String,
    body: String,
): Boolean {
    if (action.then?.addToDue != true) return false
    if (match.bodyPattern != null || match.bodyMustContain.isNotEmpty() || match.groups.isNotEmpty()) return true
    return !PROMOTIONAL_HEADER.containsMatchIn(sender.trim()) && !OFFER.containsMatchIn(body)
}

/** The ending a sender must register to send offers in India. */
private val PROMOTIONAL_HEADER = Regex("(?i)-P$")
private val OFFER = Regex("(?i)\\d\\s?%\\s?off\\b|\\boffer\\s+(?:is\\s+)?(?:valid|ends)\\b|\\b(?:cashback|hurry|buy now)\\b")

/**
 * What a user's rule does besides sorting. Several rules can match one
 * message: each adds its own, and where two disagree the first one wins.
 */
@Serializable
data class RuleThen(
    /** Puts the day the message names into Due. */
    @SerialName("add_to_due") val addToDue: Boolean = false,
    /** The entry's title; null takes it from the message. */
    @SerialName("due_title") val dueTitle: String? = null,
    /** [NOTIFY_ALWAYS] or [NOTIFY_NEVER]; null leaves it to the message's group. */
    val notify: String? = null,
    val star: Boolean = false,
    @SerialName("mark_read") val markRead: Boolean = false,
    val archive: Boolean = false,
    @SerialName("delete_after_days") val deleteAfterDays: Int? = null,
    /** Only messages from this moment on are deleted: when the user asked for it. */
    @SerialName("delete_from") val deleteFrom: Long? = null,
    /** The name of a [app.clearsms.domain.model.MerchantCategory] its payment is counted under. */
    @SerialName("spend_category") val spendCategory: String? = null,
    /** Its payment is no spending or income of the user's. */
    @SerialName("not_counted") val notCounted: Boolean = false,
) {
    /** Nothing but sorting is asked for. */
    val isEmpty: Boolean get() = this.copy(dueTitle = null, deleteFrom = null) == RuleThen()

    /** Both rules' doings; this one's where they disagree. */
    operator fun plus(lower: RuleThen): RuleThen =
        RuleThen(
            addToDue = addToDue || lower.addToDue,
            dueTitle = dueTitle ?: lower.dueTitle,
            notify = notify ?: lower.notify,
            star = star || lower.star,
            markRead = markRead || lower.markRead,
            archive = archive || lower.archive,
            deleteAfterDays = deleteAfterDays ?: lower.deleteAfterDays,
            deleteFrom = if (deleteAfterDays != null) deleteFrom else lower.deleteFrom,
            spendCategory = spendCategory ?: lower.spendCategory,
            notCounted = notCounted || lower.notCounted,
        )

    companion object {
        const val NOTIFY_ALWAYS = "always"
        const val NOTIFY_NEVER = "never"
    }
}
