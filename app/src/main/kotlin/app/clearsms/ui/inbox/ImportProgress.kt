package app.clearsms.ui.inbox

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.work.WorkInfo
import app.clearsms.R
import app.clearsms.work.InitialSyncWorker

/**
 * How far the first import has got. While there is one the inbox shows it in
 * place of the conversations, which then appear all together.
 */
data class ImportProgress(
    val imported: Int,
    /** 0 until the messages have been counted. */
    val total: Int,
) {
    companion object {
        /**
         * Null when no first import is running. [everSorted] tells it from a
         * later catch-up, which adds a few messages to a full inbox. Picture
         * messages follow the texts and don't hold the inbox back.
         */
        fun select(
            infos: List<WorkInfo>,
            everSorted: Boolean,
        ): ImportProgress? {
            if (everSorted) return null
            val run = infos.firstOrNull { it.state == WorkInfo.State.RUNNING } ?: return null
            val progress =
                ImportProgress(
                    imported = run.progress.getInt(InitialSyncWorker.PROGRESS_IMPORTED, 0),
                    total = run.progress.getInt(InitialSyncWorker.PROGRESS_TOTAL, 0),
                )
            return progress.takeUnless { it.total > 0 && it.imported >= it.total }
        }
    }
}

@Composable
internal fun ImportProgressPanel(
    progress: ImportProgress,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(Icons.Outlined.Sync, contentDescription = null, tint = colors.primary, modifier = Modifier.size(40.dp))
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.onboarding_sync_title), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.onboarding_sync_body),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        if (progress.total > 0) {
            LinearProgressIndicator(progress = { progress.imported.toFloat() / progress.total }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.sync_progress, progress.imported, progress.total),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
        } else {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
    }
}
