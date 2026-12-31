package app.clearsms.ui.diagnostics

import android.content.ActivityNotFoundException
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.clearsms.R
import app.clearsms.diagnostics.ReportWindow
import app.clearsms.ui.components.FilterPill
import app.clearsms.ui.components.QuietButton
import app.clearsms.ui.components.WIDE_PRESS
import app.clearsms.ui.components.pressScale
import app.clearsms.ui.navigation.DetailTitle
import app.clearsms.ui.navigation.DetailTopBar
import kotlinx.coroutines.launch

/**
 * Settings → About → Share diagnostic logs.
 *
 * The screen IS the preview: the text shown here is byte-for-byte what the
 * share sheet sends (zipped), so a user who cannot judge a log line can at
 * least see there is no message text, number or name in it. The window
 * chips and the mask checkbox rebuild the preview immediately; Share only
 * fires from the bottom button; Back / Cancel leaves nothing behind.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DiagnosticsScreen(
    onBack: () -> Unit,
    viewModel: DiagnosticsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            DetailTopBar(title = { DetailTitle(stringResource(R.string.settings_share_logs)) }, onBack = onBack)
        },
        bottomBar = {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                QuietButton(onClick = onBack, modifier = Modifier.weight(1f).heightIn(min = 52.dp)) {
                    Text(stringResource(R.string.action_cancel))
                }
                val source = remember { MutableInteractionSource() }
                Button(
                    enabled = !state.loading,
                    interactionSource = source,
                    onClick = {
                        scope.launch {
                            val intent = viewModel.buildShareIntent() ?: return@launch
                            try {
                                context.startActivity(intent)
                            } catch (_: ActivityNotFoundException) {
                                // No app can take a zip: the failure text below covers it.
                            }
                        }
                    },
                    modifier = Modifier.weight(1f).pressScale(source, WIDE_PRESS).heightIn(min = 52.dp),
                    shape = MaterialTheme.shapes.small,
                ) {
                    Text(stringResource(R.string.diagnostics_share_button))
                }
            }
        },
    ) { padding ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(padding)) {
            // In large text or a short window the controls leave the preview no
            // room, so the page scrolls and the preview gets a height of its own.
            val roomy = maxHeight >= 560.dp * LocalDensity.current.fontScale
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .then(if (roomy) Modifier else Modifier.verticalScroll(rememberScrollState()))
                        .padding(start = 16.dp, end = 16.dp, top = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.diagnostics_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(stringResource(R.string.diagnostics_window), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReportWindow.entries.forEach { window ->
                        FilterPill(
                            selected = state.window == window,
                            onClick = { viewModel.setWindow(window) },
                            label = windowLabel(window),
                        )
                    }
                }
                // The whole row toggles (label tap included) and reads as one
                // checkbox to TalkBack; the Checkbox itself has no handler so a
                // tap is not counted twice.
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.large)
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .toggleable(
                                value = state.maskSenders,
                                onValueChange = viewModel::setMaskSenders,
                                role = Role.Checkbox,
                            ).padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = state.maskSenders, onCheckedChange = null)
                    Column(modifier = Modifier.padding(start = 12.dp)) {
                        Text(stringResource(R.string.diagnostics_mask_senders), style = MaterialTheme.typography.bodyLarge)
                        Text(
                            text =
                                stringResource(
                                    if (state.maskSenders) {
                                        R.string.diagnostics_mask_senders_on
                                    } else {
                                        R.string.diagnostics_mask_senders_off
                                    },
                                ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Text(
                    text =
                        if (state.loading) {
                            stringResource(R.string.diagnostics_loading)
                        } else {
                            stringResource(R.string.diagnostics_preview_heading, state.zipBytes / 1024 + 1)
                        },
                    style = MaterialTheme.typography.labelLarge,
                )
                if (state.shareFailed) {
                    Text(
                        text = stringResource(R.string.diagnostics_share_failed),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                // The exact shared text, scrollable both ways so long lines are
                // not wrapped into something that reads differently.
                Column(
                    modifier =
                        Modifier
                            .then(if (roomy) Modifier.weight(1f) else Modifier.height(320.dp))
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.large)
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .verticalScroll(rememberScrollState())
                            .horizontalScroll(rememberScrollState())
                            .padding(14.dp),
                ) {
                    Text(
                        text = state.preview,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun windowLabel(window: ReportWindow): String =
    when (window) {
        ReportWindow.LAST_5_MINUTES -> stringResource(R.string.diagnostics_window_minutes, 5)
        ReportWindow.LAST_15_MINUTES -> stringResource(R.string.diagnostics_window_minutes, 15)
        ReportWindow.LAST_HOUR -> stringResource(R.string.diagnostics_window_hour)
        ReportWindow.EVERYTHING -> stringResource(R.string.diagnostics_window_everything)
    }
