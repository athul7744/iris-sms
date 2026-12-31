package app.clearsms.ui.conversation

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** Only a message that arrives while the conversation is open rises in, and only once. */
class NewMessagesTest {
    private val messages = NewMessages()

    @Test
    fun `nothing rises when the conversation opens`() {
        messages.onNewest(id = 10, nowMs = 0)
        assertThat(messages.take(id = 10, nowMs = 0)).isFalse()
        assertThat(messages.take(id = 9, nowMs = 0)).isFalse()
    }

    @Test
    fun `an arrival rises once, not again when scrolled back to`() {
        messages.onNewest(id = 10, nowMs = 0)
        messages.onNewest(id = 11, nowMs = 1_000)
        assertThat(messages.take(id = 11, nowMs = 1_010)).isTrue()
        assertThat(messages.take(id = 11, nowMs = 1_020)).isFalse()
    }

    @Test
    fun `an arrival first seen by scrolling later does not rise`() {
        messages.onNewest(id = 10, nowMs = 0)
        messages.onNewest(id = 11, nowMs = 1_000)
        assertThat(messages.take(id = 11, nowMs = 1_000 + NewMessages.MOMENT_MS + 1)).isFalse()
    }

    @Test
    fun `deleting the newest and undoing it moves nothing`() {
        messages.onNewest(id = 10, nowMs = 0)
        messages.onNewest(id = 9, nowMs = 1_000)
        assertThat(messages.take(id = 9, nowMs = 1_000)).isFalse()
        messages.onNewest(id = 10, nowMs = 2_000)
        assertThat(messages.take(id = 10, nowMs = 2_000)).isFalse()
    }
}
