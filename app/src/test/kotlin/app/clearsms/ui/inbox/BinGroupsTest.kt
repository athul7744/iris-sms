package app.clearsms.ui.inbox

import app.clearsms.data.db.MessageEntity
import app.clearsms.domain.model.Category
import app.clearsms.ui.components.BrandGlyph
import app.clearsms.ui.components.SenderDisplay
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.util.concurrent.TimeUnit

class BinGroupsTest {
    private val now = 1_800_000_000_000L

    private fun item(
        id: Long,
        deletedAgoMs: Long,
    ) = InboxItem(
        message =
            MessageEntity(
                id = id,
                threadId = id,
                sender = "VM-SHOP",
                normalizedSender = "SHOP",
                body = "text",
                timestamp = 1,
                category = Category.PROMOTIONAL,
                deletedAt = now - deletedAgoMs,
            ),
        display = SenderDisplay(name = "Shop", photoUri = null, isKnownSender = false),
        glyph = BrandGlyph.NONE,
        timeLabel = "",
    )

    @Test
    fun `rows are grouped by days left, the soonest first`() {
        val day = TimeUnit.DAYS.toMillis(1)
        val groups =
            binGroups(
                listOf(
                    item(1, 0),
                    item(2, 60_000),
                    item(3, 27 * day),
                    item(4, 27 * day + 60_000),
                    item(5, 30 * day - 1),
                    item(6, 31 * day),
                ),
                now,
            )
        assertThat(groups.map { group -> group.daysLeft to group.items.map { it.message.id } })
            .containsExactly(0 to listOf(6L), 1 to listOf(5L), 3 to listOf(3L, 4L), 30 to listOf(1L, 2L))
            .inOrder()
    }
}
