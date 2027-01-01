package app.clearsms.data.db

import android.content.Context
import androidx.paging.PagingSource
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.clearsms.data.repository.SenderNormalizer
import app.clearsms.domain.model.Category
import app.clearsms.domain.model.InboxPill
import app.clearsms.ui.inbox.unreadPerPill
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Personal, Transactional and Promotional: the SQL, [InboxPill.shows] and the unread counts must agree. */
@RunWith(RobolectricTestRunner::class)
class InboxGroupQueryTest {
    private lateinit var db: ClearSmsDatabase
    private lateinit var dao: MessageDao

    private val senders = listOf("+91 98765 43210", "9876543210", "(555) 010-4477", "VM-HDFCBK", "57575", "AD-650025", "shop@example.com")
    private val rows =
        Category.entries.flatMap { category -> senders.map { category to it } }.mapIndexed { index, (category, sender) ->
            MessageEntity(
                id = index + 1L,
                threadId = index + 1L,
                sender = sender,
                normalizedSender = "$index",
                body = "text",
                timestamp = index + 1L,
                category = category,
                isRead = false,
            )
        }

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, ClearSmsDatabase::class.java).allowMainThreadQueries().build()
        dao = db.messageDao()
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun load(source: PagingSource<Int, InboxThreadRow>): List<Long> =
        (
            source.load(PagingSource.LoadParams.Refresh(key = null, loadSize = 100, placeholdersEnabled = false))
                as PagingSource.LoadResult.Page
        ).data.map { it.message.threadId }

    @Test
    fun `every pill lists exactly the threads it says it shows, and counts them`() =
        runBlocking<Unit> {
            dao.insertAll(rows)
            val counts = unreadPerPill(dao.observeUnreadCounts().first())
            for (pill in InboxPill.entries) {
                val expected =
                    rows.filter { pill.shows(it.category, SenderNormalizer.isPhoneNumber(it.sender)) }.map { it.threadId }
                assertWithMessage("$pill").that(expected).isNotEmpty()
                assertWithMessage("$pill").that(load(dao.pagingInbox(pill, false))).containsExactlyElementsIn(expected)
                assertWithMessage("$pill").that(load(dao.pagingInboxBySent(pill, false))).containsExactlyElementsIn(expected)
                assertWithMessage("$pill").that(dao.inboxThreadIds(pill, true)).containsExactlyElementsIn(expected)
                assertWithMessage("$pill").that(counts[pill]).isEqualTo(expected.size)
            }
            assertThat(load(dao.pagingInbox(null, false))).hasSize(rows.size)
        }

    @Test
    fun `the default pills hold every message exactly once`() {
        val shown = InboxPill.OFFERED - InboxPill.HIDDEN_BY_DEFAULT
        for (category in Category.entries) {
            for (fromPhone in listOf(true, false)) {
                assertWithMessage("$category $fromPhone").that(shown.count { it.shows(category, fromPhone) }).isEqualTo(1)
            }
        }
    }

    @Test
    fun `a chosen start pill that is now hidden opens its group`() {
        val hidden = InboxPill.HIDDEN_BY_DEFAULT
        assertThat(InboxPill.startingWith(InboxPill.IMPORTANT, hidden)).isEqualTo(InboxPill.TRANSACTIONAL)
        assertThat(InboxPill.startingWith(InboxPill.OTP, emptySet())).isEqualTo(InboxPill.OTP)
        // No longer offered, even to someone who had it showing.
        assertThat(InboxPill.startingWith(InboxPill.IMPORTANT, emptySet())).isEqualTo(InboxPill.TRANSACTIONAL)
        assertThat(InboxPill.startingWith(InboxPill.UNKNOWN, emptySet())).isNull()
        assertThat(InboxPill.startingWith(null, hidden)).isNull()
    }
}
