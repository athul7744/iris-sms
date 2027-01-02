package app.clearsms.data.db

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/**
 * An update from any published version must keep every message. Each old
 * database is built from its exported schema and opened by the app's own,
 * which fails when a table does not come out as it should.
 */
@RunWith(RobolectricTestRunner::class)
class DatabaseMigrationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `an update from every published version keeps messages and dues`() =
        runBlocking {
            for (version in PUBLISHED.keys) {
                createOld(version)
                val db = Room.databaseBuilder(context, ClearSmsDatabase::class.java, TEST_DB).allowMainThreadQueries().build()
                try {
                    val message = db.messageDao().getAll().single()
                    assertWithMessage("from $version").that(message.body).isEqualTo("hello")
                    assertThat(message.starred).isFalse()
                    val due = db.reminderDao().getAll().single()
                    assertWithMessage("from $version").that(due.totalDue).isEqualTo(900.0)
                    assertThat(due.addedByUser).isFalse()
                    assertThat(due.dueMinutes).isNull()
                } finally {
                    db.close()
                    context.deleteDatabase(TEST_DB)
                }
            }
        }

    /** Phones hold these databases. A new column needs a new version, never a change to one of these. */
    @Test
    fun `published versions stay as they were`() {
        for ((version, hash) in PUBLISHED) {
            assertWithMessage("schema $version").that(text(schema(version), "identityHash")).isEqualTo(hash)
        }
    }

    private fun schema(version: Int): JsonObject =
        Json
            .parseToJsonElement(File("schemas/${ClearSmsDatabase::class.java.name}/$version.json").readText())
            .jsonObject
            .getValue("database")
            .jsonObject

    private fun text(
        from: JsonObject,
        key: String,
    ) = from.getValue(key).jsonPrimitive.content

    private fun createOld(version: Int) {
        val schema = schema(version)
        val file = context.getDatabasePath(TEST_DB).apply { parentFile?.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            for (entity in schema.getValue("entities").jsonArray.map { it.jsonObject }) {
                val table = text(entity, "tableName")
                db.execSQL(text(entity, "createSql").replace(TABLE, table))
                entity["indices"]?.jsonArray?.forEach { db.execSQL(text(it.jsonObject, "createSql").replace(TABLE, table)) }
                entity["contentSyncTriggers"]?.jsonArray?.forEach { db.execSQL(it.jsonPrimitive.content) }
            }
            schema.getValue("setupQueries").jsonArray.forEach { db.execSQL(it.jsonPrimitive.content) }
            db.execSQL(
                """
                INSERT INTO messages (threadId, sender, normalizedSender, body, timestamp,
                                      isRead, isArchived, category, isBlockedSender)
                VALUES (1, 'AX-TEST', 'TEST', 'hello', 1000, 0, 0, 'PERSONAL', 0)
                """.trimIndent(),
            )
            db.execSQL("INSERT INTO reminders (type, dueDate, totalDue, rawSmsId, createdAt) VALUES ('CREDIT_CARD', 2000, 900.0, 1, 1000)")
            db.version = version
        }
    }

    private companion object {
        const val TEST_DB = "migration-test.db"
        const val TABLE = "\${TABLE_NAME}"

        /** Database version to its fingerprint. Add a line with each release that has a new one. */
        val PUBLISHED =
            mapOf(
                // 1.0.0
                26 to "48079bda50a032234626ca8f6c9a8078",
                // 1.1.0
                27 to "50ccd19544cbd147f5b614d73b0c91f1",
                // 1.2.0, 1.3.0 and 1.4.0
                28 to "f59556c4e48c9fdaa72d08719e15df9f",
            )
    }
}
