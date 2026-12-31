package app.clearsms.ui.onboarding

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.clearsms.R
import app.clearsms.domain.model.ThemeMode
import app.clearsms.sms.DefaultSmsAppHelper
import app.clearsms.ui.components.PageIcon
import app.clearsms.ui.components.WIDE_PRESS
import app.clearsms.ui.components.pressScale
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberMultiplePermissionsState

/** Onboarding flow: welcome → default SMS app → import → theme.
 *
 * No step asks for permissions up front. Being the default SMS app brings the
 * ones for messages; without it, the import asks to read them when the user
 * starts it. The rest are asked for where they are used. */
@Composable
fun OnboardingScreen(viewModel: OnboardingViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold { padding ->
        AnimatedContent(
            targetState = state.step,
            label = "onboarding_step",
            modifier = Modifier.fillMaxSize().padding(padding),
        ) { step ->
            when (step) {
                OnboardingStep.WELCOME -> {
                    WelcomeStep(onNext = viewModel::next)
                }

                OnboardingStep.DEFAULT_SMS -> {
                    DefaultSmsStep(onNext = viewModel::next)
                }

                OnboardingStep.SYNC -> {
                    SyncStep(
                        imported = state.syncImported,
                        total = state.syncTotal,
                        onStart = viewModel::startImport,
                        onSkip = viewModel::next,
                    )
                }

                OnboardingStep.THEME -> {
                    ThemeStep(
                        selected = state.theme,
                        onPick = viewModel::pickTheme,
                        onFinish = viewModel::finish,
                    )
                }
            }
        }
    }
}

@Composable
private fun StepScaffold(
    icon: ImageVector,
    title: String,
    body: String,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    Column(
        // Scrolls when large text makes a step taller than the screen.
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        PageIcon(icon)
        Spacer(Modifier.height(24.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(32.dp))
        content()
    }
}

/** The one main action of a step. */
@Composable
private fun StepButton(
    label: String,
    onClick: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        interactionSource = source,
        modifier = Modifier.fillMaxWidth().pressScale(source, WIDE_PRESS).heightIn(min = 52.dp),
        shape = MaterialTheme.shapes.small,
    ) {
        Text(label)
    }
}

@Composable
private fun WelcomeStep(onNext: () -> Unit) {
    StepScaffold(
        icon = Icons.Outlined.Lock,
        title = stringResource(R.string.onboarding_welcome_title),
        body = stringResource(R.string.onboarding_welcome_body),
    ) {
        StepButton(stringResource(R.string.onboarding_get_started), onNext)
    }
}

@Composable
private fun DefaultSmsStep(onNext: () -> Unit) {
    val context = LocalContext.current
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            if (DefaultSmsAppHelper.isDefaultSmsApp(context)) onNext()
        }

    LaunchedEffect(Unit) {
        if (DefaultSmsAppHelper.isDefaultSmsApp(context)) onNext()
    }

    StepScaffold(
        icon = Icons.Outlined.ChatBubbleOutline,
        title = stringResource(R.string.onboarding_default_sms_title),
        body = stringResource(R.string.onboarding_default_sms_body),
    ) {
        StepButton(
            label = stringResource(R.string.onboarding_set_default),
            onClick = { launcher.launch(DefaultSmsAppHelper.createRequestIntent(context)) },
        )
        TextButton(onClick = onNext) {
            Text(stringResource(R.string.onboarding_skip))
        }
    }
}

@OptIn(ExperimentalPermissionsApi::class)
@Composable
private fun SyncStep(
    imported: Int,
    total: Int,
    onStart: () -> Unit,
    onSkip: () -> Unit,
) {
    val messages = rememberMultiplePermissionsState(listOf(Manifest.permission.READ_SMS, Manifest.permission.RECEIVE_SMS))
    val canRead =
        messages.permissions
            .first()
            .status.isGranted
    LaunchedEffect(canRead) { if (canRead) onStart() }
    if (!canRead) {
        StepScaffold(
            icon = Icons.Outlined.Sync,
            title = stringResource(R.string.onboarding_read_title),
            body = stringResource(R.string.onboarding_read_body),
        ) {
            StepButton(stringResource(R.string.onboarding_read_action), messages::launchMultiplePermissionRequest)
            TextButton(onClick = onSkip) {
                Text(stringResource(R.string.onboarding_skip))
            }
        }
        return
    }

    // The import runs in a WorkManager worker enqueued by the ViewModel when
    // it may read messages; this UI only renders the worker's progress and
    // onboarding advances automatically when the work finishes. Leaving the
    // screen (or the app) never interrupts the import.
    StepScaffold(
        icon = Icons.Outlined.Sync,
        title = stringResource(R.string.onboarding_sync_title),
        body = stringResource(R.string.onboarding_sync_body),
    ) {
        if (total > 0) {
            LinearProgressIndicator(
                progress = { imported.toFloat() / total },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.sync_progress, imported, total),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            CircularProgressIndicator()
        }
        Spacer(Modifier.height(16.dp))
        TextButton(onClick = onSkip) {
            Text(stringResource(R.string.onboarding_skip))
        }
    }
}

@Composable
private fun ThemeStep(
    selected: ThemeMode,
    onPick: (ThemeMode) -> Unit,
    onFinish: () -> Unit,
) {
    StepScaffold(
        icon = Icons.Outlined.Palette,
        title = stringResource(R.string.onboarding_theme_title),
        body = stringResource(R.string.onboarding_theme_body),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column {
                ThemeMode.entries.forEach { mode ->
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .selectable(
                                    selected = selected == mode,
                                    onClick = { onPick(mode) },
                                    role = Role.RadioButton,
                                ).padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = selected == mode, onClick = null)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text =
                                when (mode) {
                                    ThemeMode.SYSTEM -> stringResource(R.string.theme_system)
                                    ThemeMode.LIGHT -> stringResource(R.string.theme_light)
                                    ThemeMode.DARK -> stringResource(R.string.theme_dark)
                                },
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        StepButton(stringResource(R.string.onboarding_done), onFinish)
    }
}
