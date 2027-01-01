package app.clearsms.ui.conversation

import app.clearsms.ui.navigation.PillConfig

/**
 * Actions reachable from the conversation multi-select bar. DECLARATION
 * ORDER IS THE DEFAULT ORDER (issue #61): the first
 * [ConversationSelectionBarLayout.INLINE_SLOTS] that apply to the current
 * selection sit in the bar, the rest go under "More options": by default
 * Copy, Star and Delete are in the bar, and "Copy part" comes first in
 * the menu. The user can rearrange all of this from Settings > Messages >
 * Selection bar. The menu on a held message keeps groups of its own
 * ([ConversationSelectionBarLayout.menuGroups]).
 *
 * The stored preference holds these NAMES, so renaming an entry is a
 * migration; adding one is not (it is appended in declaration order).
 */
enum class MessageSelectionAction {
    COPY,

    /** Stars the selected messages; removes the star when all of them have one. */
    STAR,
    DELETE,

    /** One number, link or code of a message, or any words the user selects. */
    COPY_PART,
    MORE_DETAILS,

    /** Put the message in Due with a date of the user's own, or correct what Iris read. */
    ADD_TO_DUE,
    FORWARD,
    SHARE,
    SELECT_ALL,
    COPY_OTP,
    ADD_RULE,

    /** Save the selected message's MMS attachment(s) to a folder of the user's choice (issue #151). */
    SAVE_ATTACHMENT,
    ;

    /**
     * Whether this action applies to the current selection. Copy OTP, add
     * rule and more details act on ONE message - details of several
     * messages at once has no sensible rendering - so they exist only for a
     * single selection, Copy OTP only when that message carries an OTP, and
     * Save attachment only when it carries an MMS attachment (one picker per
     * part; a plain SMS has nothing to save). Add to Due goes with the Due
     * tab: with the tab off nothing would show it or remind of it. An action that does not apply
     * is HIDDEN, not disabled, and the next applicable action in the user's
     * order takes its slot, so the bar never shows a hole (see
     * [ConversationSelectionBarLayout.resolve]).
     */
    fun appliesTo(
        singleMessage: Boolean,
        hasOtp: Boolean,
        hasAttachment: Boolean,
        dueShown: Boolean = true,
        hasText: Boolean = true,
    ): Boolean =
        when (this) {
            COPY, STAR, DELETE, FORWARD, SHARE, SELECT_ALL -> true
            COPY_PART -> singleMessage && hasText
            MORE_DETAILS, ADD_RULE -> singleMessage
            ADD_TO_DUE -> singleMessage && dueShown
            COPY_OTP -> singleMessage && hasOtp
            SAVE_ATTACHMENT -> singleMessage && hasAttachment
        }
}

/** The bar's actions for one selection: what sits inline and what is under "More options". */
data class SelectionBarActions(
    val inline: List<MessageSelectionAction>,
    val overflow: List<MessageSelectionAction>,
)

/**
 * Pure layout rules for the conversation selection bar: the user's ORDER
 * of [MessageSelectionAction] (a preference, Settings > Messages) resolved
 * against the current selection into inline and overflow lists.
 *
 * - The order is resolved through the shared [PillConfig] - the same
 *   mechanism the Inbox, Finance and Alerts pill rows use (and the same
 *   [app.clearsms.ui.settings.PillOrderDialog] edits it), so a stale
 *   stored name is dropped and a newly added action is appended, never
 *   lost. ORDER ONLY, no hiding: every action stays reachable at worst
 *   one tap away in the overflow, so hiding would buy nothing and could
 *   trap a user (hide Delete and Select all and a bulk delete is gone).
 * - Actions that do not apply to the selection ([MessageSelectionAction.appliesTo])
 *   are removed BEFORE the split, so a single-message action placed first
 *   leaves no empty slot during a multi-select: the next applicable action
 *   moves up.
 * - [INLINE_SLOTS] is a LAYOUT constraint, not a preference: at most three
 *   inline icons (plus Close and More options) keep a six-digit "999999
 *   selected" title unwrapped on a 411dp-wide display - the same standard
 *   as the inbox bar ([app.clearsms.ui.inbox.SelectionBarLayout]). The
 *   count is capped by `take`, so however long the action list grows the
 *   bar cannot overflow on a narrow screen or at a large font scale.
 * - Six actions apply to EVERY selection and only three fit, so the
 *   overflow is never empty and the More button is always meaningful.
 *
 * The inbox selection bar is deliberately NOT covered: its action set
 * ([app.clearsms.ui.inbox.SelectionAction]) is a different vocabulary with
 * a different most-used trio, the request (issue #61) was about the
 * conversation bar, and one preference ordering two unrelated lists would
 * be meaningless. The inbox keeps its fixed layout.
 */
object ConversationSelectionBarLayout {
    /** How many icon actions fit beside the title. Never more than three. */
    const val INLINE_SLOTS = 3

    /** The out-of-the-box order (issue #61): Copy, Star, Delete inline. */
    val defaultOrder: List<MessageSelectionAction> = MessageSelectionAction.entries.toList()

    /**
     * Every action in the user's display order, resolved leniently through
     * [PillConfig]: unknown entries cannot be present (the repository
     * already decodes names), duplicates collapse and missing actions are
     * appended in declaration order. This is what the Settings dialog lists.
     */
    fun ordered(order: List<MessageSelectionAction>): List<MessageSelectionAction> =
        PillConfig(MessageSelectionAction.entries.toList(), order).ordered

    /**
     * The bar for one selection: the applicable actions in the user's
     * [order], the first [INLINE_SLOTS] inline and the rest in the
     * overflow. Nothing is ever dropped - every applicable action is in
     * exactly one of the two lists.
     */
    fun resolve(
        order: List<MessageSelectionAction>,
        singleMessage: Boolean,
        hasOtp: Boolean,
        hasAttachment: Boolean,
        dueShown: Boolean = true,
        hasText: Boolean = true,
    ): SelectionBarActions {
        val applicable = ordered(order).filter { it.appliesTo(singleMessage, hasOtp, hasAttachment, dueShown, hasText) }
        return SelectionBarActions(
            inline = applicable.take(INLINE_SLOTS),
            overflow = applicable.drop(INLINE_SLOTS),
        )
    }

    /**
     * The menu on a held message: the same actions, grouped by purpose so
     * the eye finds the group first. Copy, keep, send, look into, and last
     * the way to select more and Delete. The user's order is for the bar.
     */
    private val MENU_GROUPS =
        listOf(
            listOf(MessageSelectionAction.COPY_OTP, MessageSelectionAction.COPY, MessageSelectionAction.COPY_PART),
            listOf(MessageSelectionAction.STAR, MessageSelectionAction.ADD_TO_DUE),
            listOf(MessageSelectionAction.FORWARD, MessageSelectionAction.SHARE, MessageSelectionAction.SAVE_ATTACHMENT),
            listOf(MessageSelectionAction.MORE_DETAILS, MessageSelectionAction.ADD_RULE),
            listOf(MessageSelectionAction.SELECT_ALL, MessageSelectionAction.DELETE),
        )

    /** [actions] in the menu's groups; a group with nothing to offer is left out. */
    fun menuGroups(actions: SelectionBarActions): List<List<MessageSelectionAction>> {
        val offered = actions.inline + actions.overflow
        return MENU_GROUPS.map { group -> group.filter { it in offered } }.filter { it.isNotEmpty() }
    }

    /** The default bar for one selection - what a fresh install shows. */
    fun resolveDefault(
        singleMessage: Boolean,
        hasOtp: Boolean,
        hasAttachment: Boolean,
    ): SelectionBarActions = resolve(defaultOrder, singleMessage, hasOtp, hasAttachment)
}
