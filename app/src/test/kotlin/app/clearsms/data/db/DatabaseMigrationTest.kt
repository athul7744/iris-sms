package app.clearsms.data.db

import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** An update from 1.0.0 (version 26) must keep every message. */
@RunWith(RobolectricTestRunner::class)
class DatabaseMigrationTest {
    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), ClearSmsDatabase::class.java)

    @Test
    fun `migrate 26 to 27 keeps messages`() {
        helper.createDatabase(TEST_DB, 26).apply {
            execSQL(
                """
                INSERT INTO messages (threadId, sender, normalizedSender, body, timestamp,
                                      isRead, isArchived, category, isBlockedSender)
                VALUES (1, 'AX-TEST', 'TEST', 'hello', 1000, 0, 0, 'PERSONAL', 0)
                """.trimIndent(),
            )
            close()
        }
        helper.runMigrationsAndValidate(TEST_DB, 27, true).query("SELECT body, starred FROM messages").use { cursor ->
            assertThat(cursor.moveToFirst()).isTrue()
            assertThat(cursor.getString(0)).isEqualTo("hello")
            assertThat(cursor.getInt(1)).isEqualTo(0)
        }
    }

    private companion object {
        const val TEST_DB = "migration-test.db"
    }
}
