package app.clearsms.ui.inbox

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.progressSemantics
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.work.WorkInfo
import app.clearsms.R
import app.clearsms.ui.onboarding.IrisMark
import app.clearsms.work.InitialSyncWorker

/**
 * How far a large import has got: the first one, or the catch-up after a long
 * time with another SMS app. While there is one the inbox shows it in place of
 * the conversations, which then appear all together.
 */
data class ImportProgress(
    val imported: Int,
    val total: Int,
) {
    companion object {
        /**
         * Null when no large import is running. Picture messages follow the
         * texts and don't hold the inbox back.
         */
        fun select(infos: List<WorkInfo>): ImportProgress? {
            val run = infos.firstOrNull { it.state == WorkInfo.State.RUNNING } ?: return null
            if (!run.progress.getBoolean(InitialSyncWorker.PROGRESS_LARGE, false)) return null
            val progress =
                ImportProgress(
                    imported = run.progress.getInt(InitialSyncWorker.PROGRESS_IMPORTED, 0),
                    total = run.progress.getInt(InitialSyncWorker.PROGRESS_TOTAL, 0),
                )
            return progress.takeIf { it.imported < it.total }
        }
    }
}

@Composable
internal fun ImportProgressPanel(
    progress: ImportProgress,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val done by animateFloatAsState(progress.imported.toFloat() / progress.total, label = "import")
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        // The rainbow fills as the messages come in, as it does while setting up.
        IrisMark(filled = done, width = 168.dp, modifier = Modifier.progressSemantics(done))
        Spacer(Modifier.height(32.dp))
        Text(stringResource(R.string.onboarding_sync_title), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.onboarding_sync_body),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
        Text(
            text = stringResource(R.string.sync_progress, progress.imported, progress.total),
            style = MaterialTheme.typography.titleMedium,
            color = colors.primary,
        )
    }
}
