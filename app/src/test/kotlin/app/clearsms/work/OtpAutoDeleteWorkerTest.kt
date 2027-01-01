package app.clearsms.work

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import app.clearsms.data.db.ClearSmsDatabase
import app.clearsms.data.db.MessageEntity
import app.clearsms.data.repository.MessageRepositoryImpl
import app.clearsms.data.rules.BundledRuleLoader
import app.clearsms.data.rules.RuleEngine
import app.clearsms.domain.categorizer.ContactLookup
import app.clearsms.domain.categorizer.MessageCategorizer
import app.clearsms.domain.categorizer.SenderIdLookup
import app.clearsms.domain.model.Category
import app.clearsms.domain.model.OtpAutoDeletePolicy
import app.clearsms.testing.FakeSettingsRepository
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The automatic clean-up deletes old codes, but never a starred one. */
@RunWith(RobolectricTestRunner::class)
class OtpAutoDeleteWorkerTest {
    private lateinit var context: Context
    private lateinit var db: ClearSmsDatabase
    private lateinit var repository: MessageRepositoryImpl
    private val deletedFromPhone = mutableListOf<Long>()
    private val settings = FakeSettingsRepository()

    private object NoopStore : DataStore<Preferences> {
        override val data: Flow<Preferences> = flowOf(emptyPreferences())

        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences = emptyPreferences()
    }

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db =
            Room
                .inMemoryDatabaseBuilder(context, ClearSmsDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        val json = Json { ignoreUnknownKeys = true }
        repository =
            MessageRepositoryImpl(
                database = db,
                categorizer = MessageCategorizer(RuleEngine(), SenderIdLookup { null }, ContactLookup { false }),
                bundledRuleLoader = BundledRuleLoader(context, db.ruleDao(), json, NoopStore),
                json = json,
                systemSmsDeleter = { ids ->
                    deletedFromPhone += ids
                    ids.size
                },
            )
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun code(
        id: Long,
        timestamp: Long,
        starred: Boolean = false,
    ) = MessageEntity(
        id = id,
        threadId = id,
        sender = "SYNTH$id",
        normalizedSender = "SYNTH$id",
        body = "body $id",
        timestamp = timestamp,
        category = Category.OTP,
        starred = starred,
        systemSmsId = id + 100,
    )

    private fun worker(): OtpAutoDeleteWorker =
        TestListenableWorkerBuilder<OtpAutoDeleteWorker>(context)
            .setWorkerFactory(
                object : WorkerFactory() {
                    override fun createWorker(
                        appContext: Context,
                        workerClassName: String,
                        workerParameters: WorkerParameters,
                    ): ListenableWorker = OtpAutoDeleteWorker(appContext, workerParameters, repository, settings)
                },
            ).build()

    @Test
    fun `an old starred code stays while other old codes go`() =
        runBlocking<Unit> {
            settings.otpAutoDeletePolicy.value = OtpAutoDeletePolicy.DAYS_7
            db.messageDao().insertAll(
                listOf(
                    code(1, timestamp = 1_000),
                    code(2, timestamp = 1_000, starred = true),
                    code(3, timestamp = System.currentTimeMillis()),
                ),
            )

            assertThat(worker().doWork()).isEqualTo(ListenableWorker.Result.success())

            assertThat(db.messageDao().getAll().map { it.id }).containsExactly(2L, 3L)
            // The phone's own copy goes too, or the next import would bring it back.
            assertThat(deletedFromPhone).containsExactly(101L)
        }
}
