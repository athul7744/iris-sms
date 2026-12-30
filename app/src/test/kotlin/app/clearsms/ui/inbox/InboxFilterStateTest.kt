package app.clearsms.ui.inbox

import app.clearsms.domain.model.InboxPill
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class InboxFilterStateTest {
    @Test
    fun `unread toggle composes with a selected category`() {
        val state =
            InboxFilterState()
                .selectPill(InboxPill.IMPORTANT)
                .toggleUnread()
        assertThat(state.pill).isEqualTo(InboxPill.IMPORTANT)
        assertThat(state.unreadOnly).isTrue()
    }

    @Test
    fun `changing category keeps the unread toggle`() {
        val state =
            InboxFilterState(pill = InboxPill.IMPORTANT, unreadOnly = true)
                .selectPill(InboxPill.PROMOTIONAL)
        assertThat(state.pill).isEqualTo(InboxPill.PROMOTIONAL)
        assertThat(state.unreadOnly).isTrue()
    }

    @Test
    fun `re-selecting the active category clears it but keeps unread`() {
        val state =
            InboxFilterState(pill = InboxPill.OTP, unreadOnly = true)
                .selectPill(InboxPill.OTP)
        assertThat(state.pill).isNull()
        assertThat(state.unreadOnly).isTrue()
    }

    @Test
    fun `unread toggles off independently of the category`() {
        val state =
            InboxFilterState(pill = InboxPill.PERSONAL, unreadOnly = true)
                .toggleUnread()
        assertThat(state.pill).isEqualTo(InboxPill.PERSONAL)
        assertThat(state.unreadOnly).isFalse()
    }

    @Test
    fun `default state is all categories and all read states`() {
        val state = InboxFilterState()
        assertThat(state.pill).isNull()
        assertThat(state.unreadOnly).isFalse()
    }

    @Test
    fun `the spam pill is a single-category pill like every other`() {
        val state = InboxFilterState(pill = InboxPill.SPAM)
        assertThat(state.pill).isEqualTo(InboxPill.SPAM)
    }

    @Test
    fun `clearing the active pill returns to every category`() {
        val state = InboxFilterState(pill = InboxPill.IMPORTANT).selectPill(InboxPill.IMPORTANT)
        assertThat(state.pill).isNull()
    }
}
