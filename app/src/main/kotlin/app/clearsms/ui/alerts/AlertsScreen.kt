package app.clearsms.ui.alerts

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.clearsms.R
import app.clearsms.data.db.ReminderEntity
import app.clearsms.domain.parser.DueInfo
import app.clearsms.ui.common.CrossScreenUndoEffect
import app.clearsms.ui.common.rememberDisplayLocale
import app.clearsms.ui.components.AppAlertDialog
import app.clearsms.ui.components.DialogButton
import app.clearsms.ui.components.EmptyState
import app.clearsms.ui.components.FilterPill
import app.clearsms.ui.components.GroupHeader
import app.clearsms.ui.components.Motion
import app.clearsms.ui.components.StackedCard
import app.clearsms.ui.components.SwipeDismissSnackbarHost
import app.clearsms.ui.finance.FinanceRowLayout
import app.clearsms.ui.navigation.BottomBarSpace
import app.clearsms.ui.navigation.PillConfig
import app.clearsms.ui.navigation.ScrollToTopTitle
import app.clearsms.ui.navigation.SearchSettingsActions
import app.clearsms.ui.navigation.SectionTopBar
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Beside the cards: wide enough for a day and a short month or "Today". */
private val DayColumn = 56.dp

private const val OLDER_HEADER = "past_header"

/** About 60 percent of what the bars leave free. A least height, so large text or a short screen just scrolls. */
@Composable
private fun nothingDueHeight(): Dp {
    val window = LocalWindowInfo.current.containerSize.height
    return with(LocalDensity.current) { window.toDp() } * 0.55f
}

/** Due: what is left to pay, a timeline of late and coming days, then a collapsible section of older cards. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlertsScreen(
    onOpenMessage: (threadId: Long, messageId: Long) -> Unit,
    onSearch: () -> Unit,
    onSettings: () -> Unit,
    viewModel: AlertsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    // Hoisted so the title's tap-to-top (ScrollToTopTitle) can drive the list.
    val listState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }
    // With the Inbox tab hidden this start tab is where a conversation
    // deleted from its own overflow menu returns, so it shows that Undo
    // (issue #184).
    CrossScreenUndoEffect(snackbarHostState)
    val scope = rememberCoroutineScope()
    val sourceDeletedMessage = stringResource(R.string.source_message_deleted)

    // How many Older cards are rendered; grows via the "Show more" button.
    var olderVisible by rememberSaveable { mutableIntStateOf(OlderPaging.PAGE_SIZE) }

    // Bulk clear-older confirmation dialog.
    var confirmClearOlder by rememberSaveable { mutableStateOf(false) }

    // Opening Older brings its header to the top, with the cards under it.
    var olderTapped by remember { mutableStateOf(false) }
    LaunchedEffect(state.pastExpanded) {
        if (!state.pastExpanded || !olderTapped) return@LaunchedEffect
        olderTapped = false
        // One frame for the list to lay the new cards out: before that it has nowhere to scroll.
        withFrameNanos {}
        val header = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == OLDER_HEADER } ?: return@LaunchedEffect
        listState.animateScrollBy(header.offset.toFloat(), Motion.move())
    }

    val openReminder: (ReminderEntity) -> Unit = { reminder ->
        scope.launch {
            val ref = viewModel.sourceMessageFor(reminder.rawSmsId)
            if (ref != null) {
                onOpenMessage(ref.threadId, ref.messageId)
            } else {
                snackbarHostState.showSnackbar(sourceDeletedMessage)
            }
        }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        snackbarHost = { SwipeDismissSnackbarHost(snackbarHostState) },
        topBar = {
            SectionTopBar(
                title = {
                    ScrollToTopTitle(
                        scrollBehavior = scrollBehavior,
                        listState = listState,
                        label = stringResource(R.string.nav_alerts),
                    )
                },
                // Same search and menu as the Inbox (see SearchSettingsActions).
                actions = { SearchSettingsActions(onSearch = onSearch, onSettings = onSettings) },
                scrollBehavior = scrollBehavior,
            )
        },
        bottomBar = { BottomBarSpace() },
    ) { padding ->
        // Issue #63: the state starts on AlertsUiState's defaults - the
        // built-in pill set and order - until the first settings + data
        // emission sets loaded. Those are not the user's values, so the body
        // stays blank (title bar only) until they are; same gate as the Inbox.
        if (!state.loaded) return@Scaffold
        if (state.nothingDue && state.past.isEmpty()) {
            EmptyState(
                icon = Icons.Outlined.Event,
                title = stringResource(R.string.alerts_empty_title),
                subtitle = stringResource(R.string.alerts_empty_subtitle),
                modifier = Modifier.padding(padding),
            )
            return@Scaffold
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()),
            contentPadding = PaddingValues(bottom = 16.dp + padding.calculateBottomPadding()),
        ) {
            state.toPay?.let { toPay ->
                item(key = "to_pay") { ToPayLine(toPay, state.today) }
            }
            // Every pill hidden = no pill row at all (shared PillConfig rule).
            if (state.pills.showsRow) {
                if (state.filterable) {
                    item(key = "chips") {
                        AlertsPillRow(state = state, onSelect = viewModel::setFilter)
                    }
                }
            }
            items(state.timeline, key = { "up_${it.reminder.id}" }) { entry ->
                TimelineRow(
                    entry = entry,
                    info = state.info[entry.reminder.id],
                    movedIcons = viewModel.movedIcons,
                    today = state.today,
                    modifier = Modifier.animateItem(Motion.change(), Motion.move(), Motion.change()),
                    onOpen = { openReminder(entry.reminder) },
                    onDismiss = { viewModel.dismiss(entry.reminder.id) },
                )
            }
            if (state.undated.isNotEmpty()) {
                item(key = "title_undated") {
                    GroupHeader(
                        stringResource(R.string.alerts_no_date),
                        Modifier.animateItem(Motion.change(), Motion.move(), Motion.change()).padding(horizontal = 16.dp),
                    )
                }
                items(state.undated, key = { "up_${it.id}" }) { reminder ->
                    ReminderCard(
                        reminder = reminder,
                        info = state.info[reminder.id],
                        movedIcons = viewModel.movedIcons,
                        today = state.today,
                        onOpen = { openReminder(reminder) },
                        modifier =
                            Modifier
                                .animateItem(Motion.change(), Motion.move(), Motion.change())
                                .padding(start = 16.dp, end = 16.dp, bottom = 6.dp),
                        onDismiss = { viewModel.dismiss(reminder.id) },
                    )
                }
            }
            if (state.nothingDue) {
                // Fills most of the page, so Older sits low, near the thumb.
                item(key = "nothing_due") {
                    EmptyState(
                        icon = Icons.Outlined.Event,
                        title = stringResource(R.string.alerts_empty_title),
                        subtitle = stringResource(R.string.alerts_empty_subtitle),
                        modifier =
                            Modifier
                                .animateItem(Motion.change(), Motion.move(), Motion.change())
                                .heightIn(min = nothingDueHeight()),
                    )
                }
            } else if (state.overdue.isEmpty() && state.upcoming.isEmpty()) {
                item(key = "none_due") {
                    Text(
                        text = stringResource(R.string.alerts_none_due),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp),
                    )
                }
            }
            if (state.past.isNotEmpty()) {
                item(key = OLDER_HEADER) {
                    PastRemindersHeader(
                        count = state.past.size,
                        expanded = state.pastExpanded,
                        onToggle = {
                            olderTapped = !state.pastExpanded
                            viewModel.togglePastExpanded()
                        },
                        modifier = Modifier.animateItem(Motion.change(), Motion.move(), Motion.change()),
                    )
                }
                if (state.pastExpanded) {
                    // Windowed composition: Older is a complete archive that
                    // can span years; render a page at a time and grow on
                    // demand (see OlderPaging).
                    val visible = OlderPaging.visibleCount(total = state.past.size, requested = olderVisible)
                    items(state.past.take(visible), key = { "past_${it.id}" }) { reminder ->
                        ReminderCard(
                            reminder = reminder,
                            today = state.today,
                            onOpen = { openReminder(reminder) },
                            modifier =
                                Modifier
                                    .animateItem(Motion.change(), Motion.move(), Motion.change())
                                    .padding(start = 16.dp, end = 16.dp, bottom = 6.dp),
                            onRestore = { viewModel.restore(reminder.id) },
                            onDelete = { viewModel.deleteForever(reminder.id) },
                        )
                    }
                    val remaining = OlderPaging.remaining(total = state.past.size, requested = olderVisible)
                    item(key = "past_footer") {
                        Row(
                            modifier =
                                Modifier
                                    .animateItem(Motion.change(), Motion.move(), Motion.change())
                                    .padding(horizontal = 16.dp),
                        ) {
                            if (remaining > 0) {
                                TextButton(onClick = { olderVisible = OlderPaging.grow(olderVisible) }) {
                                    Text(stringResource(R.string.alerts_show_more_older, remaining))
                                }
                            }
                            Spacer(Modifier.weight(1f))
                            // Older never auto-purges, so the only bulk way
                            // out of a years-long archive is explicit.
                            TextButton(onClick = { confirmClearOlder = true }) {
                                Text(stringResource(R.string.alerts_clear_older))
                            }
                        }
                    }
                }
            }
        }
    }
    if (confirmClearOlder) {
        AppAlertDialog(
            onDismissRequest = { confirmClearOlder = false },
            title = { Text(stringResource(R.string.alerts_clear_older_title)) },
            text = { Text(stringResource(R.string.alerts_clear_older_message, state.pastTotal)) },
            confirmButton = {
                DialogButton(
                    destructive = true,
                    onClick = {
                        confirmClearOlder = false
                        viewModel.clearOlder()
                    },
                ) { Text(stringResource(R.string.ui_action_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearOlder = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

/**
 * The filter chips: only the VISIBLE pills, in the user's order,
 * keyed and selected by identity (see [PillConfig]).
 */
@Composable
private fun AlertsPillRow(
    state: AlertsUiState,
    onSelect: (AlertFilter) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(state.pills.visible, key = { it.name }) { option ->
            val label = option.displayName()
            val count = state.counts[option] ?: 0
            val description =
                pluralStringResource(R.plurals.alerts_filter_pill_reminders, count, label, count)
            FilterPill(
                label = label,
                selected = state.filter == option,
                // A second tap shows everything again, which "All" cannot do while it is hidden.
                onClick = { onSelect(if (state.filter == option) AlertFilter.ALL else option) },
                count = count,
                modifier = Modifier.semantics { contentDescription = description },
            )
        }
    }
}

/** The amount in the page's one large figure, and the day it is due by in quiet words after it. */
@Composable
private fun ToPayLine(
    toPay: ToPay,
    today: LocalDate,
) {
    val typography = MaterialTheme.typography
    val colors = MaterialTheme.colorScheme
    val words =
        when {
            toPay.by == null -> stringResource(R.string.alerts_to_pay)
            toPay.by < today -> stringResource(R.string.alerts_to_pay_late)
            else -> stringResource(R.string.alerts_to_pay_by, toPay.by.dateText(today))
        }
    // Large text already makes the smaller heading as big as the figure.
    val figure = if (FinanceRowLayout.amountBelowName()) typography.headlineSmall else typography.displaySmall
    Text(
        text =
            buildAnnotatedString {
                withStyle(figure.toSpanStyle().copy(color = colors.onSurface)) { append(toPay.amount) }
                append(" ")
                append(words)
            },
        // Two sizes share the line, so it takes its height from them.
        style = typography.bodyLarge.copy(lineHeight = TextUnit.Unspecified),
        color = colors.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
    )
}

/** The Older section's header: a folded stack with its count and a chevron that turns. */
@Composable
private fun PastRemindersHeader(
    count: Int,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val rotation by animateFloatAsState(if (expanded) 180f else 0f, Motion.move(), label = "past_chevron")
    val action = stringResource(if (expanded) R.string.alerts_collapse_past else R.string.alerts_expand_past)
    StackedCard(modifier.padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 6.dp)) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable(onClickLabel = action, onClick = onToggle)
                    .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.alerts_past_reminders_count, count),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            Icon(
                imageVector = Icons.Outlined.ExpandMore,
                contentDescription = action,
                modifier = Modifier.rotate(rotation),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * One card with its day on the left, shown once per day. In large text the
 * day goes above the card, which needs the whole width.
 */
@Composable
private fun TimelineRow(
    entry: DueEntry,
    info: DueInfo?,
    movedIcons: MutableSet<Long>,
    today: LocalDate,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val late = entry.day < today
    val row = modifier.padding(start = 16.dp, end = 16.dp, top = if (entry.opensDay) 12.dp else 0.dp, bottom = 6.dp)
    val card: @Composable (Modifier) -> Unit = { cardModifier ->
        ReminderCard(
            reminder = entry.reminder,
            info = info,
            movedIcons = movedIcons,
            today = today,
            onOpen = onOpen,
            modifier = cardModifier,
            onMarkPaid = onDismiss.takeIf { late },
            onDismiss = onDismiss.takeUnless { late },
        )
    }
    if (FinanceRowLayout.amountBelowName()) {
        Column(row) {
            if (entry.opensDay) DayLine(entry.day, today)
            card(Modifier)
        }
    } else {
        Row(row, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.width(DayColumn)) {
                if (entry.opensDay) DayMark(entry.day, today)
            }
            card(Modifier.weight(1f))
        }
    }
}

/** The day number over its month, or over "Late" or "Today"; a screen reader hears the whole date. */
@Composable
private fun DayMark(
    day: LocalDate,
    today: LocalDate,
) {
    val colors = MaterialTheme.colorScheme
    val state = dayState(day, today)
    val locale = rememberDisplayLocale()
    val month =
        remember(day, today, locale) {
            day.format(DateTimeFormatter.ofPattern(if (day.isNear(today)) "MMM" else "MMM yyyy", locale))
        }
    val spoken = listOfNotNull(day.dateText(today), state).joinToString(", ")
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(top = 6.dp)
                .clearAndSetSemantics {
                    contentDescription = spoken
                    heading()
                },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = day.dayOfMonth.toString(),
            style = MaterialTheme.typography.headlineMedium.copy(fontSize = 24.sp, lineHeight = 26.sp),
            color = dayColor(day, today) ?: colors.onSurface,
            maxLines = 1,
        )
        Text(
            text = state ?: month,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 16.sp),
            color = dayColor(day, today) ?: colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
    }
}

/** [DayMark] on one line, for large text. */
@Composable
private fun DayLine(
    day: LocalDate,
    today: LocalDate,
) {
    Text(
        text = listOfNotNull(day.dateText(today), dayState(day, today)).joinToString(", "),
        style = MaterialTheme.typography.titleLarge,
        color = dayColor(day, today) ?: MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(bottom = 6.dp).semantics { heading() },
    )
}

@Composable
private fun dayState(
    day: LocalDate,
    today: LocalDate,
): String? =
    when {
        day < today -> stringResource(R.string.alerts_late)
        day == today -> stringResource(R.string.date_today)
        else -> null
    }

@Composable
private fun dayColor(
    day: LocalDate,
    today: LocalDate,
): Color? =
    when {
        day < today -> MaterialTheme.colorScheme.error
        day == today -> MaterialTheme.colorScheme.primary
        else -> null
    }

@Composable
internal fun AlertFilter.displayName(): String =
    when (this) {
        AlertFilter.ALL -> stringResource(R.string.alerts_filter_all)
        AlertFilter.CREDIT_CARDS -> stringResource(R.string.alerts_filter_credit_cards)
        AlertFilter.EMI -> stringResource(R.string.alerts_filter_emi)
        AlertFilter.INSURANCE -> stringResource(R.string.alerts_filter_insurance)
        AlertFilter.BILL -> stringResource(R.string.alerts_filter_bill)
        AlertFilter.SUBSCRIPTION -> stringResource(R.string.alerts_filter_subscription)
        AlertFilter.DEPOSIT -> stringResource(R.string.alerts_filter_deposit)
        AlertFilter.DELIVERY -> stringResource(R.string.alerts_filter_delivery)
        AlertFilter.TRAVEL -> stringResource(R.string.alerts_filter_travel)
    }
