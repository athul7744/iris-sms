package app.clearsms.domain.model

/**
 * The filter pills of the Inbox, in default display order. The inbox sorts
 * into three groups: [PERSONAL] (chats with people), [TRANSACTIONAL] (codes,
 * payments, alerts) and [PROMOTIONAL] (ads), with [SPAM] apart. The other
 * pills each show one [Category]: [OTP] starts hidden ([HIDDEN_BY_DEFAULT]),
 * and [IMPORTANT] and [UNKNOWN] are not offered, as the groups hold all they show.
 * Scam FLAGGING ([SubCategory.SCAM]) is deliberately not a pill: it is a
 * warning that rides on top of any category.
 *
 * Stored preferences (order, hidden set, default filter) persist these enum
 * NAMES, so renaming an entry is a data migration - add, never rename. A
 * stored name no pill carries is dropped.
 */
enum class InboxPill(
    /** The category this pill is named after; null for a group of several. */
    val category: Category?,
) {
    PERSONAL(Category.PERSONAL),
    TRANSACTIONAL(null),
    PROMOTIONAL(Category.PROMOTIONAL),
    SPAM(Category.SPAM),
    IMPORTANT(Category.IMPORTANT),
    OTP(Category.OTP),
    UNKNOWN(Category.UNKNOWN),
    ;

    /**
     * Whether the pill shows a conversation whose newest message is in
     * [messageCategory]. A message no rule could place goes by its sender:
     * a phone number ([fromPhone]) is a person, anything else a business.
     * `InboxPillSql` says the same in SQL.
     */
    fun shows(
        messageCategory: Category,
        fromPhone: Boolean,
    ): Boolean =
        messageCategory == category ||
            when (this) {
                PERSONAL -> {
                    messageCategory == Category.UNKNOWN && fromPhone
                }

                TRANSACTIONAL -> {
                    messageCategory == Category.IMPORTANT ||
                        messageCategory == Category.OTP ||
                        (messageCategory == Category.UNKNOWN && !fromPhone)
                }

                else -> {
                    false
                }
            }

    companion object {
        /** The tabs Search narrows to, and codes, which are worth finding on their own. */
        val SEARCHABLE: List<InboxPill> = listOf(PERSONAL, TRANSACTIONAL, PROMOTIONAL, OTP, SPAM)

        /** What the inbox and its settings offer, in default display order. */
        val OFFERED: List<InboxPill> = entries - setOf(IMPORTANT, UNKNOWN)

        /** Pills whose conversations the groups already show. */
        val HIDDEN_BY_DEFAULT: Set<InboxPill> = setOf(IMPORTANT, OTP, UNKNOWN)

        /** The pill named after [category]; every category has exactly one. */
        fun of(category: Category): InboxPill = entries.first { it.category == category }

        /** The pill to open on: [chosen], or the group that holds it while it is hidden or no longer offered. */
        fun startingWith(
            chosen: InboxPill?,
            hidden: Set<InboxPill>,
        ): InboxPill? =
            when (chosen) {
                IMPORTANT -> TRANSACTIONAL
                OTP -> if (OTP in hidden) TRANSACTIONAL else OTP
                UNKNOWN -> null
                else -> chosen
            }
    }
}
