package app.clearsms.work

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import app.clearsms.data.db.ClearSmsDatabase
import app.clearsms.data.db.MessageEntity
import app.clearsms.domain.model.Category
import app.clearsms.domain.model.OtpAutoDeletePolicy
import app.clearsms.testing.FakeSettingsRepository
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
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
    private val settings = FakeSettingsRepository()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db =
            Room
                .inMemoryDatabaseBuilder(context, ClearSmsDatabase::class.java)
                .allowMainThreadQueries()
                .build()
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
    )

    private fun worker(): OtpAutoDeleteWorker =
        TestListenableWorkerBuilder<OtpAutoDeleteWorker>(context)
            .setWorkerFactory(
                object : WorkerFactory() {
                    override fun createWorker(
                        appContext: Context,
                        workerClassName: String,
                        workerParameters: WorkerParameters,
                    ): ListenableWorker = OtpAutoDeleteWorker(appContext, workerParameters, db.messageDao(), settings)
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
        }
}
