package app.clearsms.release

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.clearsms.di.IoDispatcher
import app.clearsms.diagnostics.Diag
import app.clearsms.ui.common.UiPrefs
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.IOException

/** Looks for a newer release once a day, unless the user has turned that off in Settings. */
@HiltWorker
class UpdateCheckWorker
    @AssistedInject
    constructor(
        @Assisted appContext: Context,
        @Assisted params: WorkerParameters,
        private val prefs: UiPrefs,
        @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    ) : CoroutineWorker(appContext, params) {
        override suspend fun doWork(): Result {
            if (!prefs.updateCheck.first()) return Result.success()
            return try {
                prefs.setLatestVersion(withContext(ioDispatcher) { AppUpdate.fetchLatest() })
                Result.success()
            } catch (e: IOException) {
                Diag.w(TAG, "update check failed", e)
                if (runAttemptCount < MAX_RETRIES) Result.retry() else Result.success()
            }
        }

        companion object {
            const val WORK_NAME = "update_check"
            private const val TAG = "UpdateCheck"
            private const val MAX_RETRIES = 2
        }
    }
