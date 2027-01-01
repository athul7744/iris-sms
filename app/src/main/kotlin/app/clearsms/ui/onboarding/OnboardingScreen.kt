package app.clearsms.ui.onboarding

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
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
import app.clearsms.ui.components.WIDE_PRESS
import app.clearsms.ui.components.pressScale
import app.clearsms.ui.theme.AppSection
import app.clearsms.ui.theme.SectionColors
import app.clearsms.ui.theme.SectionTheme
import app.clearsms.ui.theme.bubbleShape
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import kotlinx.coroutines.launch

/**
 * Setting up: a short look around, then default SMS app → import → look.
 *
 * No step asks for permissions up front. Being the default SMS app brings the
 * ones for messages; without it, the import asks to read them when the user
 * starts it. The rest are asked for where they are used.
 */
@Composable
fun OnboardingScreen(viewModel: OnboardingViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    AnimatedContent(
        targetState = state.step,
        label = "onboarding_step",
        modifier = Modifier.fillMaxSize(),
    ) { step ->
        when (step) {
            OnboardingStep.WELCOME -> {
                Walkthrough(onDone = viewModel::next)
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

/** One page of the walkthrough, in the colours of the tab it shows. */
private enum class WalkthroughPage(
    val section: AppSection,
    @param:StringRes val title: Int,
    @param:StringRes val body: Int,
    val picture: @Composable (arrived: Boolean) -> Unit,
) {
    WELCOME(
        AppSection.INBOX,
        R.string.onboarding_welcome_title,
        R.string.onboarding_welcome_body,
        { WelcomePicture(it) },
    ),
    INBOX(
        AppSection.INBOX,
        R.string.onboarding_inbox_title,
        R.string.onboarding_inbox_body,
        { InboxPicture(it) },
    ),
    MONEY(
        AppSection.FINANCE,
        R.string.onboarding_money_title,
        R.string.onboarding_money_body,
        { MoneyPicture(it) },
    ),
    DUE(
        AppSection.ALERTS,
        R.string.onboarding_due_title,
        R.string.onboarding_due_body,
        { DuePicture(it) },
    ),
}

@Composable
private fun Walkthrough(onDone: () -> Unit) {
    val pages = WalkthroughPage.entries
    val pager = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()
    val last = pager.currentPage == pages.lastIndex

    BackHandler(enabled = pager.currentPage > 0) {
        scope.launch { pager.animateScrollToPage(pager.currentPage - 1) }
    }
    SectionTheme(pages[pager.currentPage].section) {
        val ground by animateColorAsState(MaterialTheme.colorScheme.background, label = "ground")
        Scaffold(containerColor = ground) { padding ->
            Column(Modifier.fillMaxSize().padding(padding)) {
                HorizontalPager(state = pager, modifier = Modifier.weight(1f).fillMaxWidth()) { index ->
                    val page = pages[index]
                    SectionTheme(page.section) {
                        StepPage(title = stringResource(page.title), body = stringResource(page.body)) {
                            page.picture(rememberArrived(onScreen = pager.currentPage == index))
                        }
                    }
                }
                PageDots(count = pages.size, current = pager.currentPage)
                StepActions {
                    StepButton(
                        label =
                            stringResource(
                                when {
                                    last -> R.string.onboarding_get_started
                                    pager.currentPage == 0 -> R.string.onboarding_show_around
                                    else -> R.string.onboarding_next
                                },
                            ),
                        onClick = { if (last) onDone() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
                    )
                    // Keeps its place on the last page, so the button above does not move.
                    TextButton(onClick = onDone, enabled = !last, modifier = Modifier.alpha(if (last) 0f else 1f)) {
                        Text(stringResource(R.string.onboarding_skip_tour))
                    }
                }
            }
        }
    }
}

@Composable
private fun PageDots(
    count: Int,
    current: Int,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        repeat(count) { index ->
            val width by animateDpAsState(if (index == current) 24.dp else 8.dp, label = "dot")
            val color = if (index == current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
            Box(Modifier.size(width, 8.dp).background(color, CircleShape))
        }
    }
}

/** A picture over a title and a line of text, in the middle of the space it gets. */
@Composable
private fun StepPage(
    title: String,
    body: String,
    content: @Composable ColumnScope.() -> Unit = {},
    picture: @Composable () -> Unit,
) {
    Column(
        // Scrolls when large text makes a step taller than the screen.
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 28.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        picture()
        Spacer(Modifier.height(40.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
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
        content()
    }
}

/** What to do next, at the foot of the screen where a thumb reaches it. */
@Composable
private fun StepActions(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(start = 28.dp, end = 28.dp, bottom = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content,
    )
}

/** One setup step: its page, then its [actions]. */
@Composable
private fun SetupStep(
    title: String,
    body: String,
    picture: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit = {},
    actions: @Composable ColumnScope.() -> Unit,
) {
    Scaffold { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Box(Modifier.weight(1f)) { StepPage(title, body, content, picture) }
            StepActions(actions)
        }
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
private fun DefaultSmsStep(onNext: () -> Unit) {
    val context = LocalContext.current
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            if (DefaultSmsAppHelper.isDefaultSmsApp(context)) onNext()
        }

    LaunchedEffect(Unit) {
        if (DefaultSmsAppHelper.isDefaultSmsApp(context)) onNext()
    }

    SetupStep(
        title = stringResource(R.string.onboarding_default_sms_title),
        body = stringResource(R.string.onboarding_default_sms_body),
        picture = { IrisMark(filled = 1f, width = SETUP_MARK) },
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
        SetupStep(
            title = stringResource(R.string.onboarding_read_title),
            body = stringResource(R.string.onboarding_read_body),
            picture = { IrisMark(filled = 0f, width = SETUP_MARK) },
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
    val done by animateFloatAsState(if (total > 0) imported.toFloat() / total else 0f, label = "import")
    SetupStep(
        title = stringResource(R.string.onboarding_sync_title),
        body = stringResource(R.string.onboarding_sync_body),
        // The rainbow fills as the messages come in.
        picture = {
            IrisMark(
                filled = done,
                width = SETUP_MARK,
                modifier = Modifier.progressSemantics(done),
            )
        },
        content = {
            Spacer(Modifier.height(20.dp))
            if (total > 0) {
                Text(
                    text = stringResource(R.string.sync_progress, imported, total),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                CircularProgressIndicator()
            }
        },
    ) {
        StepButton(stringResource(R.string.onboarding_next), onSkip)
    }
}

@Composable
private fun ThemeStep(
    selected: ThemeMode,
    onPick: (ThemeMode) -> Unit,
    onFinish: () -> Unit,
) {
    SetupStep(
        title = stringResource(R.string.onboarding_theme_title),
        body = stringResource(R.string.onboarding_theme_body),
        picture = {
            Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ThemeMode.entries.forEach { mode ->
                    ThemeTile(mode, selected == mode, onClick = { onPick(mode) }, modifier = Modifier.weight(1f))
                }
            }
        },
    ) {
        StepButton(stringResource(R.string.onboarding_done), onFinish)
    }
}

/** A small inbox in the look it picks; the phone's own setting shows both. */
@Composable
private fun ThemeTile(
    mode: ThemeMode,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier =
            modifier
                .clip(MaterialTheme.shapes.large)
                .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
                .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(150.dp)
                .clip(MaterialTheme.shapes.medium)
                .border(
                    if (selected) 3.dp else 1.dp,
                    if (selected) colors.primary else colors.outlineVariant,
                    MaterialTheme.shapes.medium,
                ),
        ) {
            if (mode != ThemeMode.DARK) TinyInbox(AppSection.INBOX.light, Modifier.weight(1f))
            if (mode != ThemeMode.LIGHT) TinyInbox(AppSection.INBOX.dark, Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text =
                stringResource(
                    when (mode) {
                        ThemeMode.SYSTEM -> R.string.theme_system
                        ThemeMode.LIGHT -> R.string.theme_light
                        ThemeMode.DARK -> R.string.theme_dark
                    },
                ),
            style = MaterialTheme.typography.titleSmall,
            color = if (selected) colors.primary else colors.onSurface,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun TinyInbox(
    colors: SectionColors,
    modifier: Modifier,
) {
    Column(
        modifier = modifier.fillMaxHeight().background(colors.page).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.size(width = 26.dp, height = 8.dp).background(colors.ink, CircleShape))
        listOf(colors.card, colors.tint, colors.card).forEach { fill ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .background(fill, bubbleShape(9.dp))
                    .padding(8.dp),
            ) {
                Box(
                    Modifier.fillMaxWidth(0.7f).height(5.dp).background(
                        if (fill ==
                            colors.tint
                        ) {
                            colors.accent
                        } else {
                            colors.quiet
                        },
                        CircleShape,
                    ),
                )
            }
        }
    }
}

private val SETUP_MARK = 168.dp
