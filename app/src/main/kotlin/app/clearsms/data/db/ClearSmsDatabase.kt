package app.clearsms.data.db

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

/** Room database holding messages, finance data and categorization rules. */
@Database(
    entities = [
        MessageEntity::class,
        MessageFtsEntity::class,
        AccountEntity::class,
        TransactionEntity::class,
        RuleEntity::class,
        ReminderEntity::class,
        DraftEntity::class,
        ThreadPinEntity::class,
        AttachmentEntity::class,
        CashEntryEntity::class,
    ],
    version = 28,
    exportSchema = true,
    // 1.0.0 shipped version 26, so nothing older exists.
    autoMigrations = [
        // v26 -> v27 (1.1.0): widens the deletedAt index (see [MessageEntity]).
        AutoMigration(from = 26, to = 27),
        // v27 -> v28 (1.2.0): adds the star, and the user's own entries in Due.
        AutoMigration(from = 27, to = 28),
    ],
)
@TypeConverters(Converters::class)
abstract class ClearSmsDatabase : RoomDatabase() {
    abstract fun messageDao(): MessageDao

    abstract fun accountDao(): AccountDao

    abstract fun transactionDao(): TransactionDao

    abstract fun ruleDao(): RuleDao

    abstract fun reminderDao(): ReminderDao

    abstract fun draftDao(): DraftDao

    abstract fun threadPinDao(): ThreadPinDao

    abstract fun attachmentDao(): AttachmentDao

    abstract fun cashEntryDao(): CashEntryDao

    companion object {
        const val NAME = "clearsms.db"
    }
}
