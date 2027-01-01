package app.clearsms.ui.conversation

import app.clearsms.ui.conversation.MessageSelectionAction.ADD_RULE
import app.clearsms.ui.conversation.MessageSelectionAction.ADD_TO_DUE
import app.clearsms.ui.conversation.MessageSelectionAction.COPY
import app.clearsms.ui.conversation.MessageSelectionAction.COPY_OTP
import app.clearsms.ui.conversation.MessageSelectionAction.COPY_PART
import app.clearsms.ui.conversation.MessageSelectionAction.DELETE
import app.clearsms.ui.conversation.MessageSelectionAction.FORWARD
import app.clearsms.ui.conversation.MessageSelectionAction.MORE_DETAILS
import app.clearsms.ui.conversation.MessageSelectionAction.SAVE_ATTACHMENT
import app.clearsms.ui.conversation.MessageSelectionAction.SELECT_ALL
import app.clearsms.ui.conversation.MessageSelectionAction.SHARE
import app.clearsms.ui.conversation.MessageSelectionAction.STAR
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * The conversation selection bar's layout as pure logic (issue #61): the
 * default order (Copy, Star and Delete in the bar), the
 * three-inline-plus-overflow cap that keeps the count unwrapped, user
 * orders resolved against every kind of selection, and the invariant that
 * no applicable action is ever lost between the two lists.
 */
class ConversationSelectionBarLayoutTest {
    private val layout = ConversationSelectionBarLayout
    private val all = MessageSelectionAction.entries.toList()

    @Test
    fun `default - copy, star and delete inline for a single message, copy part first in the overflow`() {
        val single = layout.resolveDefault(singleMessage = true, hasOtp = false, hasAttachment = false)
        assertThat(single.inline).containsExactly(COPY, STAR, DELETE).inOrder()
        assertThat(single.overflow).containsExactly(COPY_PART, MORE_DETAILS, ADD_TO_DUE, FORWARD, SHARE, SELECT_ALL, ADD_RULE).inOrder()
    }

    @Test
    fun `default - several messages keep copy, star and delete, without more details`() {
        val multi = layout.resolveDefault(singleMessage = false, hasOtp = false, hasAttachment = false)
        assertThat(multi.inline).hasSize(ConversationSelectionBarLayout.INLINE_SLOTS)
        assertThat(multi.inline).containsExactly(COPY, STAR, DELETE).inOrder()
        assertThat(multi.overflow).containsExactly(FORWARD, SHARE, SELECT_ALL).inOrder()
        assertThat(multi.overflow).doesNotContain(MORE_DETAILS)
    }

    @Test
    fun `default - copy OTP appears only for a single OTP message, after share and select-all`() {
        val otp = layout.resolveDefault(singleMessage = true, hasOtp = true, hasAttachment = false)
        assertThat(
            otp.overflow,
        ).containsExactly(COPY_PART, MORE_DETAILS, ADD_TO_DUE, FORWARD, SHARE, SELECT_ALL, COPY_OTP, ADD_RULE).inOrder()
        assertThat(layout.resolveDefault(singleMessage = true, hasOtp = false, hasAttachment = false).overflow).doesNotContain(COPY_OTP)
        // An OTP flag on a multi-selection means nothing: still no Copy OTP.
        assertThat(layout.resolveDefault(singleMessage = false, hasOtp = true, hasAttachment = false).overflow).doesNotContain(COPY_OTP)
    }

    @Test
    fun `the default order is the enum's declaration order`() {
        assertThat(layout.defaultOrder).isEqualTo(all)
        assertThat(layout.defaultOrder.take(5)).containsExactly(COPY, STAR, DELETE, COPY_PART, MORE_DETAILS).inOrder()
        assertThat(layout.defaultOrder.indexOf(FORWARD)).isGreaterThan(layout.defaultOrder.indexOf(MORE_DETAILS))
    }

    @Test
    fun `a custom order moves its first three applicable actions inline`() {
        val order = listOf(FORWARD, SHARE, SELECT_ALL, COPY, DELETE, MORE_DETAILS, COPY_OTP, ADD_RULE, SAVE_ATTACHMENT)
        val bar = layout.resolve(order, singleMessage = true, hasOtp = true, hasAttachment = false)
        assertThat(bar.inline).containsExactly(FORWARD, SHARE, SELECT_ALL).inOrder()
        // STAR, COPY_PART and ADD_TO_DUE are missing from that order, so they come last.
        assertThat(bar.overflow).containsExactly(COPY, DELETE, MORE_DETAILS, COPY_OTP, ADD_RULE, STAR, COPY_PART, ADD_TO_DUE).inOrder()
    }

    @Test
    fun `a gated action placed first is skipped when it does not apply and the next one moves up`() {
        val order = listOf(COPY_OTP, MORE_DETAILS, ADD_RULE, COPY, DELETE, FORWARD, SHARE, SELECT_ALL, SAVE_ATTACHMENT)
        // Single OTP message: all three gated actions apply and fill the bar.
        val otp = layout.resolve(order, singleMessage = true, hasOtp = true, hasAttachment = false)
        assertThat(otp.inline).containsExactly(COPY_OTP, MORE_DETAILS, ADD_RULE).inOrder()
        assertThat(otp.overflow).containsExactly(COPY, DELETE, FORWARD, SHARE, SELECT_ALL, STAR, COPY_PART, ADD_TO_DUE).inOrder()
        // Single non-OTP message: Copy OTP is gone, Copy steps into the third slot.
        val plain = layout.resolve(order, singleMessage = true, hasOtp = false, hasAttachment = false)
        assertThat(plain.inline).containsExactly(MORE_DETAILS, ADD_RULE, COPY).inOrder()
        assertThat(plain.inline).hasSize(ConversationSelectionBarLayout.INLINE_SLOTS)
        // Multi-select: none of the gated trio applies; the bar is still full.
        val multi = layout.resolve(order, singleMessage = false, hasOtp = true, hasAttachment = false)
        assertThat(multi.inline).containsExactly(COPY, DELETE, FORWARD).inOrder()
        assertThat(multi.overflow).containsExactly(SHARE, SELECT_ALL, STAR).inOrder()
        assertThat(multi.inline + multi.overflow).containsNoneOf(COPY_OTP, MORE_DETAILS, ADD_RULE)
    }

    @Test
    fun `the inline count is a layout cap - never exceeded by any order or selection`() {
        assertThat(ConversationSelectionBarLayout.INLINE_SLOTS).isEqualTo(3)
        for (order in listOf(all, all.reversed(), all.shuffled(kotlin.random.Random(61)))) {
            for (single in listOf(true, false)) {
                for (otp in listOf(true, false)) {
                    val bar = layout.resolve(order, single, otp, hasAttachment = false)
                    assertThat(bar.inline.size).isAtMost(ConversationSelectionBarLayout.INLINE_SLOTS)
                    // Six actions apply to every selection and three fit, so the
                    // bar is always full and the overflow is never empty.
                    assertThat(bar.inline).hasSize(ConversationSelectionBarLayout.INLINE_SLOTS)
                    assertThat(bar.overflow).isNotEmpty()
                }
            }
        }
        val alwaysApplicable = all.filter { it.appliesTo(singleMessage = false, hasOtp = false, hasAttachment = false) }
        assertThat(alwaysApplicable.size).isGreaterThan(ConversationSelectionBarLayout.INLINE_SLOTS)
    }

    @Test
    fun `nothing is lost - every applicable action is in exactly one of the two lists`() {
        for (order in listOf(all, all.reversed(), listOf(ADD_RULE, SELECT_ALL), listOf(SAVE_ATTACHMENT))) {
            for (single in listOf(true, false)) {
                for (otp in listOf(true, false)) {
                    for (attachment in listOf(true, false)) {
                        val bar = layout.resolve(order, single, otp, attachment)
                        val applicable = all.filter { it.appliesTo(single, otp, attachment) }
                        assertThat(bar.inline + bar.overflow).containsExactlyElementsIn(applicable)
                        assertThat(bar.inline).containsNoneIn(bar.overflow)
                    }
                }
            }
        }
    }

    @Test
    fun `a partial or duplicated order resolves through the shared mechanism - missing actions appended`() {
        // A stored order from a build that had fewer actions, with a repeat.
        val partial = listOf(FORWARD, COPY, FORWARD)
        assertThat(layout.ordered(partial))
            .containsExactly(
                FORWARD,
                COPY,
                STAR,
                DELETE,
                COPY_PART,
                MORE_DETAILS,
                ADD_TO_DUE,
                SHARE,
                SELECT_ALL,
                COPY_OTP,
                ADD_RULE,
                SAVE_ATTACHMENT,
            ).inOrder()
        assertThat(layout.ordered(emptyList())).isEqualTo(all)
        // A newly added action is simply the last row: no migration needed.
        val withoutDetails = all - MORE_DETAILS
        assertThat(layout.ordered(withoutDetails).last()).isEqualTo(MORE_DETAILS)
        assertThat(
            layout.resolve(withoutDetails, singleMessage = true, hasOtp = false, hasAttachment = false).overflow,
        ).contains(MORE_DETAILS)
    }

    @Test
    fun `save attachment - only for a single message that carries an MMS attachment, last by default`() {
        // Issue #151: a plain SMS has nothing to save, and saving the parts of
        // several messages would mean a blind run of pickers - so the action
        // exists for exactly one attachment-bearing message, in the overflow.
        val saveable = layout.resolveDefault(singleMessage = true, hasOtp = false, hasAttachment = true)
        assertThat(saveable.inline).containsExactly(COPY, STAR, DELETE).inOrder()
        assertThat(
            saveable.overflow,
        ).containsExactly(COPY_PART, MORE_DETAILS, ADD_TO_DUE, FORWARD, SHARE, SELECT_ALL, ADD_RULE, SAVE_ATTACHMENT).inOrder()
        assertThat(layout.resolveDefault(singleMessage = true, hasOtp = false, hasAttachment = false).overflow)
            .doesNotContain(SAVE_ATTACHMENT)
        // An attachment flag on a multi-selection means nothing: still no Save.
        val multi = layout.resolveDefault(singleMessage = false, hasOtp = false, hasAttachment = true)
        assertThat(multi.inline + multi.overflow).doesNotContain(SAVE_ATTACHMENT)
        assertThat(SAVE_ATTACHMENT.appliesTo(singleMessage = true, hasOtp = true, hasAttachment = true)).isTrue()
        assertThat(SAVE_ATTACHMENT.appliesTo(singleMessage = false, hasOtp = true, hasAttachment = true)).isFalse()
        // The user may promote it: placed first it takes the first slot when it applies, and steps aside when not.
        val first = listOf(SAVE_ATTACHMENT) + (all - SAVE_ATTACHMENT)
        assertThat(layout.resolve(first, singleMessage = true, hasOtp = false, hasAttachment = true).inline)
            .containsExactly(SAVE_ATTACHMENT, COPY, STAR)
            .inOrder()
        assertThat(layout.resolve(first, singleMessage = true, hasOtp = false, hasAttachment = false).inline)
            .containsExactly(COPY, STAR, DELETE)
            .inOrder()
    }

    @Test
    fun `an order saved before newer actions existed still resolves - they are appended, never lost`() {
        // Exactly what a 0.25.x install stored (the eight actions of that build).
        val stored = listOf(COPY, DELETE, MORE_DETAILS, FORWARD, SHARE, SELECT_ALL, COPY_OTP, ADD_RULE)
        assertThat(layout.ordered(stored)).isEqualTo(stored + STAR + COPY_PART + ADD_TO_DUE + SAVE_ATTACHMENT)
        val bar = layout.resolve(stored, singleMessage = true, hasOtp = false, hasAttachment = true)
        assertThat(bar.inline).containsExactly(COPY, DELETE, MORE_DETAILS).inOrder()
        assertThat(bar.overflow.last()).isEqualTo(SAVE_ATTACHMENT)
        // And the user's own arrangement is untouched by the append.
        val custom = listOf(FORWARD, SHARE, COPY, DELETE, MORE_DETAILS, SELECT_ALL, COPY_OTP, ADD_RULE)
        assertThat(layout.ordered(custom).dropLast(4)).isEqualTo(custom)
    }

    @Test
    fun `star applies to every selection, and an order saved without it still offers it`() {
        for (single in listOf(true, false)) {
            assertThat(STAR.appliesTo(single, hasOtp = false, hasAttachment = false)).isTrue()
        }
        val stored = listOf(COPY, DELETE, MORE_DETAILS, FORWARD, SHARE, SELECT_ALL, COPY_OTP, ADD_RULE, SAVE_ATTACHMENT)
        assertThat(layout.ordered(stored)).isEqualTo(stored + STAR + COPY_PART + ADD_TO_DUE)
        assertThat(layout.resolve(stored, singleMessage = true, hasOtp = false, hasAttachment = false).overflow).contains(STAR)
    }

    @Test
    fun `add to due is for one message, and only while the Due tab is on`() {
        assertThat(ADD_TO_DUE.appliesTo(singleMessage = true, hasOtp = false, hasAttachment = false, dueShown = true)).isTrue()
        assertThat(ADD_TO_DUE.appliesTo(singleMessage = true, hasOtp = false, hasAttachment = false, dueShown = false)).isFalse()
        assertThat(ADD_TO_DUE.appliesTo(singleMessage = false, hasOtp = false, hasAttachment = false, dueShown = true)).isFalse()
    }

    @Test
    fun `copy part is for one message that has text`() {
        assertThat(COPY_PART.appliesTo(singleMessage = true, hasOtp = false, hasAttachment = false)).isTrue()
        assertThat(COPY_PART.appliesTo(singleMessage = true, hasOtp = false, hasAttachment = true, hasText = false)).isFalse()
        assertThat(COPY_PART.appliesTo(singleMessage = false, hasOtp = false, hasAttachment = false)).isFalse()
    }

    @Test
    fun `share is never dropped - it applies to every selection`() {
        for (single in listOf(true, false)) {
            for (otp in listOf(true, false)) {
                val bar = layout.resolveDefault(single, otp, hasAttachment = false)
                assertThat(bar.inline + bar.overflow).contains(SHARE)
            }
        }
    }

    @Test
    fun `the menu groups every action by purpose, with Delete last, whatever the bar's order`() {
        val actions =
            ConversationSelectionBarLayout.resolve(
                order = ConversationSelectionBarLayout.defaultOrder.reversed(),
                singleMessage = true,
                hasOtp = true,
                hasAttachment = true,
            )
        val groups = ConversationSelectionBarLayout.menuGroups(actions)
        assertThat(groups.flatten()).containsExactlyElementsIn(MessageSelectionAction.entries)
        assertThat(groups.first())
            .containsExactly(MessageSelectionAction.COPY_OTP, MessageSelectionAction.COPY, MessageSelectionAction.COPY_PART)
            .inOrder()
        assertThat(groups.last().last()).isEqualTo(MessageSelectionAction.DELETE)
    }

    @Test
    fun `the menu for several messages leaves out a group with nothing to offer`() {
        val actions = ConversationSelectionBarLayout.resolveDefault(singleMessage = false, hasOtp = false, hasAttachment = false)
        val groups = ConversationSelectionBarLayout.menuGroups(actions)
        assertThat(groups).hasSize(4)
        assertThat(groups.flatten()).containsExactlyElementsIn(actions.inline + actions.overflow)
    }
}
