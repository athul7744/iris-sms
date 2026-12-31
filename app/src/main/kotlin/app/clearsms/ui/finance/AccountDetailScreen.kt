package app.clearsms.ui.finance

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.clearsms.R
import app.clearsms.data.db.TransactionEntity
import app.clearsms.domain.model.MoneyFormat
import app.clearsms.ui.common.RelativeTime
import app.clearsms.ui.common.rememberRelativeTimeStrings
import app.clearsms.ui.components.AmountKind
import app.clearsms.ui.components.AppAlertDialog
import app.clearsms.ui.components.AppSheet
import app.clearsms.ui.components.AppTextField
import app.clearsms.ui.components.BrandGlyph
import app.clearsms.ui.components.DialogButton
import app.clearsms.ui.components.EmptyState
import app.clearsms.ui.components.FilterPill
import app.clearsms.ui.components.GroupHeader
import app.clearsms.ui.components.GroupedRow
import app.clearsms.ui.components.MaskedAmountText
import app.clearsms.ui.components.SenderAvatar
import app.clearsms.ui.components.SwipeDismissSnackbarHost
import app.clearsms.ui.components.TurningArrow
import app.clearsms.ui.components.Unfold
import app.clearsms.ui.navigation.DetailTopBar
import app.clearsms.ui.theme.LocalSemanticAmountColors
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * An account's statement: its balance, then its payments day by day. The
 * direction filter and the account group sit in the title bar, the month
 * chart behind a quiet row.
 */
@Composable
fun AccountDetailScreen(
    onBack: () -> Unit,
    onOpenMessage: (threadId: Long, messageId: Long) -> Unit,
    viewModel: AccountDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var noteDialogFor by remember { mutableStateOf<TransactionEntity?>(null) }
    var groupDialogOpen by rememberSaveable { mutableStateOf(false) }
    var chartOpen by rememberSaveable { mutableStateOf(false) }
    // Single-expansion contract shared with the Money tab's lists:
    // at most one row shows its inline details at a time.
    var expandedTxId by rememberSaveable { mutableStateOf<Long?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val sourceDeletedMessage = stringResource(R.string.source_message_deleted)

    val openTransaction: (TransactionEntity) -> Unit = { tx ->
        scope.launch {
            val ref = viewModel.sourceMessageFor(tx.rawSmsId)
            if (ref != null) {
                onOpenMessage(ref.threadId, ref.messageId)
            } else {
                snackbarHostState.showSnackbar(sourceDeletedMessage)
            }
        }
    }

    val filterNames = TxFilter.entries.map { it.displayName() }
    Scaffold(
        snackbarHost = { SwipeDismissSnackbarHost(snackbarHostState) },
        topBar = {
            DetailTopBar(
                onBack = onBack,
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SenderAvatar(
                            name = state.bankName.ifBlank { stringResource(R.string.finance_unknown_bank) },
                            richAvatars = state.showRichAvatars,
                            isKnownSender = state.bankName.isNotBlank(),
                            glyph = BrandGlyph.BANK,
                        )
                        Spacer(Modifier.padding(horizontal = 6.dp))
                        Column {
                            Text(
                                text = state.bankName.ifBlank { stringResource(R.string.finance_unknown_bank) },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.semantics { heading() },
                            )
                            val about =
                                listOfNotNull(
                                    maskedAccountLabel(state.accountNumber),
                                    state.group?.let { it.groupName() },
                                    state.nickname.takeIf { it.isNotBlank() },
                                ).joinToString(", ")
                            if (about.isNotEmpty()) {
                                Text(
                                    text = about,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                },
                // No per-screen reveal eye here: the transaction list (individual
                // amounts) is never masked, and the balance follows the
                // app-wide reveal set on the Money tab (shared session state).
                actions = {
                    FilterMenu(
                        options = filterNames,
                        selectedIndex = state.filter.ordinal,
                        onSelect = { viewModel.setFilter(TxFilter.entries[it]) },
                    )
                    MoreMenu(
                        text = stringResource(R.string.account_group_title),
                        description = stringResource(R.string.account_group_edit),
                        onClick = { groupDialogOpen = true },
                    )
                },
            )
        },
    ) { padding ->
        if (state.loaded && state.groups.isEmpty() && state.filter == TxFilter.ALL) {
            Column(Modifier.fillMaxSize().padding(padding)) {
                state.figure?.let {
                    StatementFigure(it, state.balanceGated, state.balancesRevealed, Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
                }
                EmptyState(
                    icon = Icons.AutoMirrored.Outlined.ReceiptLong,
                    title = stringResource(R.string.account_empty_title),
                    subtitle = stringResource(R.string.account_empty_subtitle),
                    modifier = Modifier.weight(1f),
                )
            }
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 16.dp),
        ) {
            // Always in the list, so data arriving later does not push the top out of view.
            item(key = "figure") {
                state.figure?.let { StatementFigure(it, state.balanceGated, state.balancesRevealed) }
            }
            item(key = "chart") {
                MonthChartRow(open = chartOpen, onToggle = { chartOpen = !chartOpen }, chart = state.chart)
            }
            if (state.filter != TxFilter.ALL) {
                item(key = "filter") {
                    // Says why rows are missing; a tap brings them back.
                    FilterPill(
                        label = filterNames[state.filter.ordinal],
                        selected = true,
                        onClick = { viewModel.setFilter(TxFilter.ALL) },
                    )
                }
            }
            val today = LocalDate.now()
            state.groups.forEach { day ->
                item(key = "day_${day.date}") { DayHeader(day, today) }
                items(day.transactions, key = { "tx_${it.id}" }) { tx ->
                    TransactionRow(
                        tx = tx,
                        withAccount = false,
                        richAvatars = state.showRichAvatars,
                        expanded = expandedTxId == tx.id,
                        onToggleExpanded = { expandedTxId = TransactionExpansion.toggle(expandedTxId, tx.id) },
                        loadSms = { viewModel.smsBodyFor(tx.rawSmsId) },
                        balanceGated = state.balanceGated,
                        balancesRevealed = state.balancesRevealed,
                        onOpenMessage = { openTransaction(tx) },
                        onAddNote = { noteDialogFor = tx },
                    )
                }
            }
            item(key = "tx_load_more") {
                LoadMoreRow(
                    hasMore = state.hasMoreTransactions,
                    loading = state.isLoadingMore,
                    onLoadMore = viewModel::loadMore,
                )
            }
        }
    }

    if (groupDialogOpen && state.loaded && !state.canGroup) {
        // An "Unknown bank" account: say why it has no group.
        AppAlertDialog(
            onDismissRequest = { groupDialogOpen = false },
            title = { Text(stringResource(R.string.account_group_title)) },
            text = { Text(stringResource(R.string.account_group_unavailable)) },
            confirmButton = {
                TextButton(onClick = { groupDialogOpen = false }) { Text(stringResource(R.string.action_ok)) }
            },
        )
    } else if (groupDialogOpen && state.loaded) {
        AccountGroupDialog(
            initialGroup = state.group,
            initialNickname = state.nickname,
            onDismiss = { groupDialogOpen = false },
            onSave = { group, nickname ->
                viewModel.saveGroup(group, nickname)
                groupDialogOpen = false
            },
        )
    }

    noteDialogFor?.let { tx ->
        AddNoteDialog(
            initial = tx.note.orEmpty(),
            onDismiss = { noteDialogFor = null },
            onConfirm = { note ->
                viewModel.addNote(tx.id, note)
                noteDialogFor = null
            },
        )
    }
}

@Composable
private fun TxFilter.displayName(): String =
    stringResource(
        when (this) {
            TxFilter.ALL -> R.string.account_filter_all
            TxFilter.DEBITED -> R.string.account_filter_debited
            TxFilter.CREDITED -> R.string.account_filter_credited
        },
    )

/** "Balance, 13:20" over the figure, masked with every other balance. */
@Composable
private fun StatementFigure(
    figure: AccountFigure,
    gated: Boolean,
    revealed: Boolean,
    modifier: Modifier = Modifier,
) {
    val asOf = figure.asOf?.let { RelativeTime.format(it, rememberRelativeTimeStrings()) }
    Column(modifier) {
        Text(
            text = listOfNotNull(stringResource(figure.label), asOf).joinToString(", "),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        MaskedAmountText(
            amount = figure.amount,
            currency = figure.currency,
            kind = AmountKind.BALANCE,
            gated = gated,
            revealed = revealed,
            style = MaterialTheme.typography.displaySmall,
            autoSize = mainFigureSize(),
        )
    }
}

/** The six-month chart, folded away until asked for. */
@Composable
private fun MonthChartRow(
    open: Boolean,
    onToggle: () -> Unit,
    chart: List<MonthlyTotals>,
) {
    Column {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .clickable(
                        onClickLabel =
                            stringResource(if (open) R.string.finance_collapse_section else R.string.finance_expand_section),
                        role = Role.Button,
                        onClick = onToggle,
                    ).heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.account_monthly_chart),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            TurningArrow(open)
        }
        Unfold(open) {
            GroupedRow(index = 0, count = 1) {
                MonthlyBarChart(data = chart, modifier = Modifier.padding(vertical = 12.dp))
            }
        }
    }
}

/** The day and what went out and came in on it, in the account's own currency. */
@Composable
private fun DayHeader(
    day: DayGroup,
    today: LocalDate,
) {
    val spent =
        if (day.debits > 0) stringResource(R.string.account_day_out, MoneyFormat.format(day.debits, day.currency)) else null
    val income =
        if (day.credits > 0) stringResource(R.string.account_day_in, MoneyFormat.format(day.credits, day.currency)) else null
    val credit = LocalSemanticAmountColors.current.credit
    Column {
        GroupHeader(title = dayTitle(day.date, today, rememberRelativeTimeStrings())) {
            Text(
                text =
                    buildAnnotatedString {
                        spent?.let { append(it) }
                        if (spent != null && income != null) append(", ")
                        income?.let { withStyle(SpanStyle(color = credit)) { append(it) } }
                    },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                // In large text it wraps and leaves room for the date.
                modifier = Modifier.widthIn(max = 220.dp),
            )
        }
        if (day.otherCurrencyCount > 0) {
            Text(
                text = pluralStringResource(R.plurals.account_month_other_currency, day.otherCurrencyCount, day.otherCurrencyCount),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AddNoteDialog(
    initial: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(initial) }
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.account_add_note)) },
        text = {
            AppTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(stringResource(R.string.account_note_label)) },
            )
        },
        confirmButton = {
            DialogButton(onClick = { onConfirm(text) }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

@Composable
private fun FinanceAccountGroup?.groupName(): String =
    if (this == null) {
        stringResource(R.string.account_group_none)
    } else {
        FinanceAccountScope.entries.first { it.group == this }.displayName()
    }

/**
 * Choose this account's group and nickname. Both survive rotation; nothing
 * is written until Save, and Save writes both in one settings update.
 */
@Composable
private fun AccountGroupDialog(
    initialGroup: FinanceAccountGroup?,
    initialNickname: String,
    onDismiss: () -> Unit,
    onSave: (FinanceAccountGroup?, String) -> Unit,
) {
    var group by rememberSaveable { mutableStateOf(initialGroup) }
    var nickname by rememberSaveable { mutableStateOf(initialNickname) }
    AppSheet(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.account_group_title),
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = stringResource(R.string.account_group_help),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                Column(Modifier.selectableGroup()) {
                    (listOf(null) + FinanceAccountGroup.entries).forEach { option ->
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .selectable(
                                        selected = group == option,
                                        onClick = { group = option },
                                        role = Role.RadioButton,
                                    ),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = group == option, onClick = null)
                            Spacer(Modifier.width(12.dp))
                            Text(option.groupName())
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                AppTextField(
                    value = nickname,
                    onValueChange = { nickname = it.take(FinanceAccountSelection.MAX_LABEL_LENGTH) },
                    label = { Text(stringResource(R.string.account_nickname_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            DialogButton(onClick = { onSave(group, nickname) }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}
