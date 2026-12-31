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
                    .build(),
        ),
    )

    @Test
    fun `the first import takes the inbox's place until every text is in`() {
        assertThat(ImportProgress.select(run(WorkInfo.State.RUNNING), everSorted = false)).isEqualTo(ImportProgress(0, 0))
        assertThat(ImportProgress.select(run(WorkInfo.State.RUNNING, 50, 9_000), everSorted = false)).isEqualTo(ImportProgress(50, 9_000))
        assertThat(ImportProgress.select(run(WorkInfo.State.RUNNING, 9_000, 9_000), everSorted = false)).isNull()
        assertThat(ImportProgress.select(run(WorkInfo.State.SUCCEEDED, 9_000, 9_000), everSorted = false)).isNull()
        assertThat(ImportProgress.select(emptyList(), everSorted = false)).isNull()
    }

    @Test
    fun `a later catch-up leaves the inbox alone`() {
        assertThat(ImportProgress.select(run(WorkInfo.State.RUNNING, 9_000, 9_003), everSorted = true)).isNull()
    }
}
