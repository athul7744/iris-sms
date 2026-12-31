package app.clearsms.ui.conversation

/**
 * Picks out the message that just arrived in the open conversation, so it
 * alone rises in. What was there when the conversation opened never does,
 * nor does a message that scrolls into view later: an arrival counts once,
 * and only for a moment.
 */
internal class NewMessages {
    private var newestSeen: Long? = null
    private var arriving: Long? = null
    private var arrivedAt = 0L

    /** [id] is the newest message now. The first one told of is what the conversation opened on. */
    fun onNewest(
        id: Long,
        nowMs: Long,
    ) {
        val before = newestSeen
        // Deleting the newest brings an older one down, and Undo brings it back: neither is new.
        if (before != null && id <= before) return
        newestSeen = id
        if (before != null) {
            arriving = id
            arrivedAt = nowMs
        }
    }

    /** Whether the row of message [id], shown for the first time, should rise in. */
    fun take(
        id: Long,
        nowMs: Long,
    ): Boolean {
        if (id != arriving) return false
        arriving = null
        return nowMs - arrivedAt <= MOMENT_MS
    }

    companion object {
        const val MOMENT_MS = 600L
    }
}
