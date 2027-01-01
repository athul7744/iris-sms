package app.clearsms.data.db

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.clearsms.domain.model.Category
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Starred messages: listed newest first, without the recycle bin, through the star's own index. */
@RunWith(RobolectricTestRunner::class)
class StarredMessagesDaoTest {
    private lateinit var db: ClearSmsDatabase
    private lateinit var dao: MessageDao

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db =
            Room
                .inMemoryDatabaseBuilder(context, ClearSmsDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        dao = db.messageDao()
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun message(
        id: Long,
        timestamp: Long = id,
        starred: Boolean = false,
    ) = MessageEntity(
        id = id,
        threadId = 1,
        sender = "SYNTH",
        normalizedSender = "SYNTH",
        body = "body $id",
        timestamp = timestamp,
        category = Category.PERSONAL,
        starred = starred,
    )

    private suspend fun starredIds() = dao.observeStarred().first().map { it.id }

    @Test
    fun `starred messages come newest first`() =
        runBlocking<Unit> {
            dao.insertAll(listOf(message(1, timestamp = 300), message(2, timestamp = 100), message(3, timestamp = 200), message(4)))

            dao.setStarred(listOf(1L, 2L, 3L), starred = true)

            assertThat(starredIds()).containsExactly(1L, 3L, 2L).inOrder()
        }

    @Test
    fun `removing a star takes the message off the list`() =
        runBlocking<Unit> {
            dao.insertAll(listOf(message(1, starred = true), message(2, starred = true)))

            dao.setStarred(listOf(1L), starred = false)

            assertThat(starredIds()).containsExactly(2L)
        }

    @Test
    fun `a message in the recycle bin is left out and comes back with its star`() =
        runBlocking<Unit> {
            dao.insertAll(listOf(message(1, starred = true), message(2, starred = true)))

            dao.stageDelete(listOf(1L), deletedAt = 5_000)
            assertThat(starredIds()).containsExactly(2L)

            dao.restoreRow(1L, systemSmsId = null)
            assertThat(starredIds()).containsExactly(2L, 1L).inOrder()
        }

    @Test
    fun `a re-sort writes its own columns and nothing else`() =
        runBlocking<Unit> {
            dao.insert(message(1))
            // The star and the read mark land after the re-sort read the row.
            dao.setStarred(listOf(1L), starred = true)
            dao.markRead(1L, read = true)

            dao.setClassification(
                ClassificationUpdate(
                    id = 1,
                    category = Category.OTP,
                    subCategory = null,
                    extractedOtp = "123456",
                    extractedDataJson = null,
                ),
            )

            assertThat(dao.getById(1L))
                .isEqualTo(message(1, starred = true).copy(isRead = true, category = Category.OTP, extractedOtp = "123456"))
        }

    @Test
    fun `the list reads the star's index, already in order`() {
        val plan = mutableListOf<String>()
        db.openHelper.readableDatabase
            .query(
                "EXPLAIN QUERY PLAN SELECT * FROM messages WHERE starred = 1 AND deletedAt IS NULL ORDER BY timestamp DESC, id DESC",
            ).use { cursor ->
                val detail = cursor.getColumnIndex("detail")
                while (cursor.moveToNext()) plan += cursor.getString(detail)
            }

        assertThat(plan).hasSize(1)
        assertThat(plan.single()).contains("USING INDEX index_messages_starred_timestamp")
    }
}
