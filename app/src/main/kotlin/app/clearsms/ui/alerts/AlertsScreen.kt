package app.clearsms.ui.alerts

import androidx.annotation.StringRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Train
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.clearsms.R
import app.clearsms.data.db.ReminderEntity
import app.clearsms.domain.model.CurrencyCatalog
import app.clearsms.domain.model.MoneyFormat
import app.clearsms.domain.model.ReminderType
import app.clearsms.ui.common.CrossScreenUndoEffect
import app.clearsms.ui.common.rememberDisplayLocale
import app.clearsms.ui.components.AppAlertDialog
import app.clearsms.ui.components.AvatarDefaults
import app.clearsms.ui.components.DialogButton
import app.clearsms.ui.components.EmptyState
import app.clearsms.ui.components.FilterPill
import app.clearsms.ui.components.SenderAvatar
import app.clearsms.ui.components.SwipeDismissSnackbarHost
import app.clearsms.ui.components.TooltipIconButton
import app.clearsms.ui.finance.FinanceRowLayout
import app.clearsms.ui.finance.reminderGlyph
import app.clearsms.ui.navigation.BottomBarSpace
import app.clearsms.ui.navigation.PillConfig
import app.clearsms.ui.navigation.ScrollToTopTitle
import app.clearsms.ui.navigation.SearchSettingsActions
import app.clearsms.ui.navigation.SectionTopBar
import app.clearsms.ui.theme.LocalSemanticAmountColors
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.abs

// Patterns only - rendered in the display locale per call (withLocale), so
// the day and month names follow the app language.
private val DAY_FORMAT = DateTimeFormatter.ofPattern("EEE d MMM")
private val DAY_YEAR_FORMAT = DateTimeFormatter.ofPattern("d MMM yyyy")

/** Alerts: overdue, today's and upcoming reminders, then a collapsible section of older ones. */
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
                        icon = Icons.Outlined.Notifications,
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
        if (state.overdue.isEmpty() && state.upcoming.isEmpty() && state.past.isEmpty() && state.filter == AlertFilter.ALL) {
            EmptyState(
                icon = Icons.Outlined.NotificationsNone,
                title = stringResource(R.string.alerts_empty_title),
                subtitle = stringResource(R.string.alerts_empty_subtitle),
                modifier = Modifier.padding(padding),
            )
            return@Scaffold
        }
        val liveCard: @Composable (ReminderEntity) -> Unit = { reminder ->
            ReminderCard(
                reminder = reminder,
                today = state.today,
                richAvatars = state.showRichAvatars,
                onOpen = { openReminder(reminder) },
                onDismiss = { viewModel.dismiss(reminder.id) },
            )
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()),
            contentPadding = PaddingValues(bottom = 16.dp + padding.calculateBottomPadding()),
        ) {
            // Every pill hidden = no pill row at all (shared PillConfig rule).
            if (state.pills.showsRow) {
                item(key = "chips") {
                    AlertsPillRow(state = state, onSelect = viewModel::setFilter)
                }
            }
            alertSection("overdue", R.string.alerts_overdue, state.overdue, urgent = true, card = liveCard)
            alertSection("today", R.string.date_today, state.dueToday, card = liveCard)
            alertSection("later", R.string.alerts_upcoming, state.dueLater, card = liveCard)
            if (state.overdue.isEmpty() && state.upcoming.isEmpty()) {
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
                item(key = "past_header") {
                    PastRemindersHeader(
                        count = state.past.size,
                        expanded = state.pastExpanded,
                        onToggle = viewModel::togglePastExpanded,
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
                            richAvatars = state.showRichAvatars,
                            onOpen = { openReminder(reminder) },
                            onRestore = { viewModel.restore(reminder.id) },
                            onDelete = { viewModel.deleteForever(reminder.id) },
                        )
                    }
                    val remaining = OlderPaging.remaining(total = state.past.size, requested = olderVisible)
                    item(key = "past_footer") {
                        Row(modifier = Modifier.padding(horizontal = 16.dp)) {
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
 * The Alerts filter chips: only the VISIBLE pills, in the user's order,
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
                onClick = { onSelect(option) },
                count = count,
                modifier = Modifier.semantics { contentDescription = description },
            )
        }
    }
}

/** Collapsible section header: count in the title and a rotation-animated chevron. */
@Composable
private fun PastRemindersHeader(
    count: Int,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    val rotation by animateFloatAsState(targetValue = if (expanded) 180f else 0f, label = "past_chevron")
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(
                    onClickLabel =
                        if (expanded) {
                            stringResource(R.string.alerts_collapse_past)
                        } else {
                            stringResource(R.string.alerts_expand_past)
                        },
                    onClick = onToggle,
                ).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.alerts_past_reminders_count, count),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        Icon(
            imageVector = Icons.Outlined.ExpandMore,
            contentDescription =
                if (expanded) {
                    stringResource(R.string.alerts_collapse_past)
                } else {
                    stringResource(R.string.alerts_expand_past)
                },
            modifier = Modifier.rotate(rotation),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** A titled run of cards; nothing at all when [reminders] is empty. */
private fun LazyListScope.alertSection(
    name: String,
    @StringRes title: Int,
    reminders: List<ReminderEntity>,
    urgent: Boolean = false,
    card: @Composable (ReminderEntity) -> Unit,
) {
    if (reminders.isEmpty()) return
    item(key = "title_$name") {
        val colors = MaterialTheme.colorScheme
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 6.dp)
                    .semantics(mergeDescendants = true) { heading() },
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(title),
                style = MaterialTheme.typography.titleLarge,
                color = if (urgent) colors.error else colors.onSurface,
                modifier = Modifier.alignByBaseline(),
            )
            Text(
                text = reminders.size.toString(),
                style = MaterialTheme.typography.labelLarge,
                color = colors.onSurfaceVariant,
                modifier = Modifier.alignByBaseline(),
            )
        }
    }
    items(reminders, key = { "up_${it.id}" }) { card(it) }
}

/**
 * One alert: what it is, who it is from, the amount and when. A live alert
 * passes [onDismiss]; one in the Older section passes [onDelete], plus
 * [onRestore] to bring a dismissed one back.
 */
@Composable
private fun ReminderCard(
    reminder: ReminderEntity,
    today: LocalDate,
    richAvatars: Boolean,
    onOpen: () -> Unit,
    onDismiss: (() -> Unit)? = null,
    onRestore: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val typeName = reminder.type.displayName()
    val text = alertText(reminder, typeName)
    val details =
        listOfNotNull(
            text.type,
            text.detail,
            text.reference?.let { stringResource(R.string.alerts_tracking_ref, it) },
            text.last4?.let { stringResource(R.string.finance_masked_account, it) },
        ).joinToString(", ")
    val stacked = FinanceRowLayout.amountBelowName()
    // Bill figures come from the rupee-anchored reminder grammar
    // ("Total due Rs ..."), so they render as rupees.
    val amount: @Composable (Modifier) -> Unit = { modifier ->
        reminder.totalDue?.let {
            Text(
                text = MoneyFormat.format(it, CurrencyCatalog.INR_CODE),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = modifier,
            )
        }
    }
    Surface(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.5.dp),
        shape = RoundedCornerShape(18.dp),
        color = colors.surfaceContainerLow,
        border = BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Row(
            Modifier
                .clickable(onClickLabel = stringResource(R.string.finance_open_source_sms), onClick = onOpen)
                .padding(start = 14.dp, end = if (onDismiss != null) 0.dp else 14.dp),
        ) {
            AlertAvatar(reminder, richAvatars, Modifier.padding(top = 13.dp))
            Column(Modifier.weight(1f).padding(start = 12.dp, top = 13.dp, bottom = if (onDelete != null) 4.dp else 13.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = text.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).alignByBaseline(),
                    )
                    if (!stacked) amount(Modifier.alignByBaseline())
                }
                if (details.isNotEmpty()) {
                    Text(
                        text = details,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                    )
                }
                if (stacked) amount(Modifier)
                reminder.minDue?.let {
                    Text(
                        text = stringResource(R.string.alerts_min_due) + " " + MoneyFormat.format(it, CurrencyCatalog.INR_CODE),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                    )
                }
                AlertDateTag(reminder, today, old = onDismiss == null)
                if (onDelete != null) {
                    // Older section: a dismissed card can come back; either
                    // kind can be deleted for good.
                    Row(Modifier.offset(x = (-12).dp)) {
                        if (reminder.dismissedAt != null && onRestore != null) {
                            TextButton(onClick = onRestore) { Text(stringResource(R.string.alerts_restore)) }
                        }
                        TextButton(onClick = onDelete, colors = ButtonDefaults.textButtonColors(contentColor = colors.error)) {
                            Text(stringResource(R.string.alerts_delete_forever))
                        }
                    }
                }
            }
            if (onDismiss != null) {
                TooltipIconButton(
                    label = stringResource(R.string.alerts_dismiss) + ", " + text.title,
                    onClick = onDismiss,
                    icon = Icons.Outlined.Close,
                    tint = colors.onSurfaceVariant,
                )
            }
        }
    }
}

/** The sender's avatar, or a plain icon for a journey or bill that names no sender. */
@Composable
private fun AlertAvatar(
    reminder: ReminderEntity,
    richAvatars: Boolean,
    modifier: Modifier = Modifier,
) {
    val sender = reminder.bankName?.takeIf { it.isNotBlank() }
    if (sender != null) {
        SenderAvatar(
            name = sender,
            richAvatars = richAvatars,
            isKnownSender = true,
            glyph = reminderGlyph(reminder.type),
            modifier = modifier,
        )
        return
    }
    val icon =
        when (reminder.type) {
            // The app writes this label itself, always in English.
            ReminderType.TRAVEL -> if (reminder.label?.startsWith("Train ") == true) Icons.Outlined.Train else Icons.Outlined.Flight

            ReminderType.DELIVERY -> Icons.Outlined.LocalShipping

            ReminderType.CREDIT_CARD -> Icons.Outlined.CreditCard

            else -> Icons.AutoMirrored.Outlined.ReceiptLong
        }
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = modifier.size(AvatarDefaults.size).background(colors.primaryContainer, AvatarDefaults.shape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = colors.primary, modifier = Modifier.size(22.dp))
    }
}

/** When the alert is due, coloured by how pressing it is. No date, no tag. */
@Composable
private fun AlertDateTag(
    reminder: ReminderEntity,
    today: LocalDate,
    old: Boolean,
) {
    val day = reminder.dueDay() ?: return
    val colors = MaterialTheme.colorScheme
    val late = ChronoUnit.DAYS.between(day, today).toInt()
    val delivery = reminder.type == ReminderType.DELIVERY
    val travel = reminder.type == ReminderType.TRAVEL
    // The year only where it could be mistaken: 3 January, seen on 30 December, needs none.
    val near = abs(late) < 180
    val date = day.format((if (near) DAY_FORMAT else DAY_YEAR_FORMAT).withLocale(rememberDisplayLocale()))
    val text =
        when {
            !old && late > 0 -> pluralStringResource(R.plurals.alerts_due_days_ago, late, late)
            !old && late == 0 && delivery -> stringResource(R.string.inbox_tag_arriving_today)
            !old && late == 0 && !travel -> stringResource(R.string.alerts_due_today)
            travel -> date
            delivery -> stringResource(R.string.alerts_expected_on, date)
            else -> stringResource(R.string.alerts_due_on, date)
        }
    val (background, content) =
        when {
            old -> colors.surfaceVariant to colors.onSurfaceVariant
            late > 0 -> colors.errorContainer to colors.onErrorContainer
            late == 0 && delivery -> colors.surfaceVariant to LocalSemanticAmountColors.current.credit
            else -> colors.primaryContainer to colors.onPrimaryContainer
        }
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = content,
        modifier =
            Modifier
                .padding(top = 7.dp)
                .background(background, RoundedCornerShape(8.dp))
                .padding(horizontal = 9.dp, vertical = 3.dp),
    )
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

@Composable
private fun ReminderType.displayName(): String =
    when (this) {
        ReminderType.CREDIT_CARD -> stringResource(R.string.alerts_type_credit_card)
        ReminderType.EMI -> stringResource(R.string.alerts_type_emi)
        ReminderType.DEPOSIT -> stringResource(R.string.alerts_type_deposit)
        ReminderType.INSURANCE -> stringResource(R.string.alerts_type_insurance)
        ReminderType.SUBSCRIPTION -> stringResource(R.string.alerts_type_subscription)
        ReminderType.DELIVERY -> stringResource(R.string.alerts_type_delivery)
        ReminderType.TRAVEL -> stringResource(R.string.alerts_type_travel)
        ReminderType.OTHER -> stringResource(R.string.alerts_type_other)
    }
