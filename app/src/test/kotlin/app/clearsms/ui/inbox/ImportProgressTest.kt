package app.clearsms.ui.inbox

import androidx.work.Data
import androidx.work.WorkInfo
import app.clearsms.work.InitialSyncWorker
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.util.UUID

class ImportProgressTest {
    private fun run(
        state: WorkInfo.State,
        imported: Int = 0,
        total: Int = 0,
        large: Boolean = true,
    ) = listOf(
        WorkInfo(
            id = UUID.randomUUID(),
            state = state,
            tags = emptySet(),
            progress =
                Data
                    .Builder()
                    .putInt(InitialSyncWorker.PROGRESS_IMPORTED, imported)
                    .putInt(InitialSyncWorker.PROGRESS_TOTAL, total)
                    .putBoolean(InitialSyncWorker.PROGRESS_LARGE, large)
                    .build(),
        ),
    )

    @Test
    fun `a large import takes the inbox's place until every text is in`() {
        assertThat(ImportProgress.select(run(WorkInfo.State.RUNNING, 50, 9_000))).isEqualTo(ImportProgress(50, 9_000))
        assertThat(ImportProgress.select(run(WorkInfo.State.RUNNING, 9_000, 9_000))).isNull()
        assertThat(ImportProgress.select(run(WorkInfo.State.SUCCEEDED, 50, 9_000))).isNull()
        assertThat(ImportProgress.select(emptyList())).isNull()
    }

    @Test
    fun `a small catch-up leaves the inbox alone`() {
        assertThat(ImportProgress.select(run(WorkInfo.State.RUNNING, 9_000, 9_003, large = false))).isNull()
    }
}
