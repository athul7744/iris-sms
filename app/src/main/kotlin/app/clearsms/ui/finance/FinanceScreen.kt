package app.clearsms.ui.finance

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Wallet
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.clearsms.R
import app.clearsms.data.db.AccountEntity
import app.clearsms.data.db.TransactionEntity
import app.clearsms.domain.model.CurrencyCatalog
import app.clearsms.domain.model.FinanceTab
import app.clearsms.domain.model.MoneyFormat
import app.clearsms.ui.common.CrossScreenUndoEffect
import app.clearsms.ui.common.RelativeTime
import app.clearsms.ui.common.rememberDisplayLocale
import app.clearsms.ui.common.rememberRelativeTimeStrings
import app.clearsms.ui.components.AmountKind
import app.clearsms.ui.components.AppDropdownMenu
import app.clearsms.ui.components.BalanceMask
import app.clearsms.ui.components.BalanceRevealButton
import app.clearsms.ui.components.BalanceRevealEye
import app.clearsms.ui.components.EmptyState
import app.clearsms.ui.components.GroupedRow
import app.clearsms.ui.components.MaskedAmountText
import app.clearsms.ui.components.Motion
import app.clearsms.ui.components.QuietButton
import app.clearsms.ui.components.RevealButtonState
import app.clearsms.ui.components.SenderAvatar
import app.clearsms.ui.components.SwipeDismissSnackbarHost
import app.clearsms.ui.components.TurningArrow
import app.clearsms.ui.components.Unfold
import app.clearsms.ui.components.fadeInOn
import app.clearsms.ui.components.pressScale
import app.clearsms.ui.navigation.BottomBarSpace
import app.clearsms.ui.navigation.FilterDock
import app.clearsms.ui.navigation.FilterSegment
import app.clearsms.ui.navigation.PillConfig
import app.clearsms.ui.navigation.ScrollToTopTitle
import app.clearsms.ui.navigation.SearchSettingsActions
import app.clearsms.ui.navigation.SectionTopBar
import app.clearsms.ui.theme.AmountStyle
import app.clearsms.ui.theme.AppSection
import app.clearsms.ui.theme.LocalBuiltInPaletteDark
import app.clearsms.ui.theme.LocalSemanticAmountColors
import app.clearsms.ui.theme.bubbleShape
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

/**
 * The Money tab: what the month cost, then the section its pill picks. The
 * first pill is the overview: accounts and cards, where the money went and
 * the latest payments. The others are full lists.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinanceScreen(
    onOpenAccount: (accountNumber: String, bank: String) -> Unit,
    onOpenCash: () -> Unit,
    onOpenMessage: (threadId: Long, messageId: Long) -> Unit,
    onSearch: () -> Unit,
    onSettings: () -> Unit,
    /** Rolls the filters up from the bottom bar with the tab, and back down when it leaves. */
    filterMotion: Modifier = Modifier,
    viewModel: FinanceViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val summaryExpanded by viewModel.summaryExpanded.collectAsStateWithLifecycle()
    val showOlderAccounts by viewModel.showOlderAccounts.collectAsStateWithLifecycle()
    val showOlderCards by viewModel.showOlderCards.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    // Hoisted so the title's tap-to-top (ScrollToTopTitle) can drive the list.
    val listState = rememberLazyListState()
    var allAccountsShown by rememberSaveable { mutableStateOf(false) }
    // Single-expansion contract shared with the account detail screen: at
    // most one transaction row (across the Transactions and Recharges
    // pills) shows its inline details at a time.
    var expandedTxId by rememberSaveable { mutableStateOf<Long?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    // With the Inbox tab hidden this start tab is where a conversation
    // deleted from its own overflow menu returns, so it shows that Undo
    // (issue #184).
    CrossScreenUndoEffect(snackbarHostState)
    val scope = rememberCoroutineScope()
    val sourceDeletedMessage = stringResource(R.string.source_message_deleted)

    fun openRef(ref: MessageRef?) {
        if (ref != null) {
            onOpenMessage(ref.threadId, ref.messageId)
        } else {
            scope.launch { snackbarHostState.showSnackbar(sourceDeletedMessage) }
        }
    }

    val openTransaction: (TransactionEntity) -> Unit = { tx ->
        scope.launch { openRef(viewModel.sourceMessageFor(tx.rawSmsId)) }
    }
    val openAccountSource: (AccountEntity) -> Unit = { account ->
        scope.launch { openRef(viewModel.sourceMessageForAccount(account)) }
    }

    // ONE screen-level reveal, the floating eye. The gate is global:
    // authenticating once reveals every gated figure on the screen.
    val onToggleBalances =
        balanceToggleHandler(
            revealed = state.balancesRevealed,
            onReveal = viewModel::revealBalances,
            onConceal = viewModel::concealBalances,
        )
    val hasAccounts =
        state.bankAccounts.isNotEmpty() ||
            state.staleBankAccounts.isNotEmpty() ||
            state.creditCards.isNotEmpty() ||
            state.staleCreditCards.isNotEmpty()
    // With Track cash on, the cash row is an account of its own: a user
    // with no bank SMS yet still reaches it instead of the empty state.
    val nothingYet = state.latestTransactions.isEmpty() && !hasAccounts && !state.trackCash
    // Nothing to hide until the settings are known, nor on the empty page.
    val eye =
        if (state.loaded && !nothingYet) {
            BalanceRevealButton.state(gated = state.balanceGated, revealed = state.balancesRevealed)
        } else {
            RevealButtonState.NONE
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
                        label = stringResource(R.string.nav_finance),
                    )
                },
                actions = {
                    // Same search and menu as the Inbox (see SearchSettingsActions).
                    SearchSettingsActions(onSearch = onSearch, onSettings = onSettings)
                },
                scrollBehavior = scrollBehavior,
            )
        },
        bottomBar = {
            // The filters' card holds its own space for the bottom bar, so
            // the two overlap rather than stack.
            Box {
                if (state.loaded && !nothingYet) {
                    // Every pill hidden = no pills at all (shared PillConfig
                    // rule); the eye still needs its place.
                    if (state.pills.showsRow || eye != RevealButtonState.NONE) {
                        FinanceDock(
                            selected = selectedTab,
                            counts = state.pillCounts,
                            pills = state.pills,
                            onSelect = viewModel::setTab,
                            eye = eye,
                            onToggleBalances = onToggleBalances,
                            modifier = filterMotion,
                        )
                    }
                }
                BottomBarSpace()
            }
        },
    ) { padding ->
        // Issue #63: the state starts on FinanceUiState's defaults - the
        // built-in pill set and order, balances unmasked - until the first
        // settings + data emission sets loaded. Those are not the user's
        // values, so the body stays blank (title bar only) until they are;
        // same gate as the Inbox and Alerts, same reason no spinner.
        if (!state.loaded) return@Scaffold
        if (nothingYet) {
            EmptyState(
                icon = Icons.Outlined.Wallet,
                title = stringResource(R.string.finance_empty_title),
                subtitle = stringResource(R.string.finance_empty_subtitle),
                modifier = Modifier.padding(padding),
            )
            return@Scaffold
        }
        // Side by side, a large figure would break over two lines in large text.
        val tileColumns = if (FinanceRowLayout.amountBelowName()) 1 else 2
        // With the overview's own pill hidden, the split moves up so that it is never lost.
        val overviewHidden = FinanceTab.ACCOUNTS !in state.pills.visible
        val bottomRoom = 16.dp
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()),
            contentPadding = PaddingValues(start = 16.dp, top = 4.dp, end = 16.dp, bottom = bottomRoom + padding.calculateBottomPadding()),
        ) {
            item(key = "summary") {
                MonthSummarySection(
                    state = state,
                    expanded = summaryExpanded,
                    onToggle = viewModel::toggleSummaryBreakdown,
                    onEarlier = viewModel::showEarlierMonth.takeIf { state.hasEarlierMonth },
                    onLater = viewModel::showLaterMonth.takeIf { state.month < state.currentMonth },
                    onPickMonth = viewModel::showMonth,
                    onScopeChange = viewModel::setMonthScope,
                )
            }
            if (overviewHidden) spendingSection(state)
            when (selectedTab) {
                // Every tab hidden: the screen is the month summary alone.
                null -> {
                    Unit
                }

                FinanceTab.ACCOUNTS -> {
                    accountsSection(
                        state = state,
                        columns = tileColumns,
                        showAll = allAccountsShown,
                        onToggleShowAll = { allAccountsShown = !allAccountsShown },
                        showOlder = showOlderAccounts,
                        onToggleShowOlder = viewModel::toggleShowOlderAccounts,
                        onOpenAccount = onOpenAccount,
                        onOpenSource = openAccountSource,
                        onOpenCash = onOpenCash,
                    )
                    spendingSection(state)
                    latestSection(
                        state = state,
                        expandedTxId = expandedTxId,
                        onToggleExpanded = { expandedTxId = TransactionExpansion.toggle(expandedTxId, it) },
                        loadSms = viewModel::smsBodyFor,
                        onOpenTransaction = openTransaction,
                        onSeeAll = {
                            viewModel.setTab(FinanceTab.TRANSACTIONS)
                            // The new list starts at its top.
                            listState.requestScrollToItem(FIRST_AFTER_SUMMARY)
                        },
                    )
                }

                FinanceTab.CREDIT_CARDS -> {
                    creditCardsSection(
                        state = state,
                        showOlder = showOlderCards,
                        onToggleShowOlder = viewModel::toggleShowOlderCards,
                        onOpenAccount = onOpenAccount,
                        onOpenSource = openAccountSource,
                    )
                }

                FinanceTab.TRANSACTIONS -> {
                    transactionsSection(
                        state = state,
                        expandedTxId = expandedTxId,
                        onToggleExpanded = { expandedTxId = TransactionExpansion.toggle(expandedTxId, it) },
                        loadSms = viewModel::smsBodyFor,
                        onOpenTransaction = openTransaction,
                        onLoadMore = viewModel::loadMore,
                    )
                }

                FinanceTab.RECHARGES -> {
                    rechargesSection(
                        state = state,
                        expandedTxId = expandedTxId,
                        onToggleExpanded = { expandedTxId = TransactionExpansion.toggle(expandedTxId, it) },
                        loadSms = viewModel::smsBodyFor,
                        onOpenTransaction = openTransaction,
                    )
                }
            }
        }
    }
}

/** The chosen filter's list starts here while the overview shows. */
private const val FIRST_AFTER_SUMMARY = 1

/** Accounts and cards shown before "See all". */
private const val TILES_SHOWN = 4

/** Payments on the overview. */
private const val LATEST_SHOWN = 5

/** The filters and the balances' eye, on the bottom bar's card. */
@Composable
private fun FinanceDock(
    selected: FinanceTab?,
    counts: Map<FinanceTab, Int>,
    pills: PillConfig<FinanceTab>,
    onSelect: (FinanceTab) -> Unit,
    eye: RevealButtonState,
    onToggleBalances: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FilterDock(
        selectedIndex = pills.visible.indexOf(selected),
        modifier = modifier,
        end = { BalanceRevealEye(state = eye, onToggle = onToggleBalances) },
    ) {
        items(pills.visible, key = { it.name }) { tab ->
            FilterSegment(
                label = tab.displayName(),
                selected = selected == tab,
                onClick = { onSelect(tab) },
                count = counts[tab] ?: 0,
            )
        }
    }
}

@Composable
internal fun FinanceTab.displayName(): String =
    when (this) {
        FinanceTab.ACCOUNTS -> stringResource(R.string.finance_accounts)
        FinanceTab.CREDIT_CARDS -> stringResource(R.string.finance_credit_cards)
        FinanceTab.TRANSACTIONS -> stringResource(R.string.finance_latest_transactions)
        FinanceTab.RECHARGES -> stringResource(R.string.finance_recharges)
    }

/** One tile of "Accounts and cards". */
private sealed interface MoneyTile {
    val key: String

    data class Bank(
        val account: AccountEntity,
    ) : MoneyTile {
        override val key get() = "acc_${account.id}"
    }

    data class Card(
        val item: CreditCardItem,
    ) : MoneyTile {
        override val key get() = "card_${item.account.id}"
    }

    data object Cash : MoneyTile {
        override val key get() = "acc_cash"
    }
}

/** Banks and cards, the last used first. Cash is always among the first few. */
private fun FinanceUiState.tiles(): List<MoneyTile> {
    val used =
        buildList<Pair<Long, MoneyTile>> {
            bankAccounts.forEach { add(it.lastUpdated to MoneyTile.Bank(it)) }
            creditCards.forEach { add(it.account.lastUpdated to MoneyTile.Card(it)) }
        }
    val tiles = used.sortedByDescending { it.first }.mapTo(mutableListOf()) { it.second }
    if (trackCash) tiles.add(minOf(tiles.size, TILES_SHOWN - 1), MoneyTile.Cash)
    return tiles
}

private fun LazyListScope.accountsSection(
    state: FinanceUiState,
    columns: Int,
    showAll: Boolean,
    onToggleShowAll: () -> Unit,
    showOlder: Boolean,
    onToggleShowOlder: () -> Unit,
    onOpenAccount: (accountNumber: String, bank: String) -> Unit,
    onOpenSource: (AccountEntity) -> Unit,
    onOpenCash: () -> Unit,
) {
    val tiles = state.tiles()
    if (tiles.isEmpty() && state.staleBankAccounts.isEmpty()) return
    val folds = tiles.size > TILES_SHOWN
    item(key = "accounts_header") {
        SectionTitle(stringResource(R.string.finance_accounts_cards)) {
            if (folds) {
                HeaderAction(
                    label =
                        if (showAll) stringResource(R.string.finance_see_less) else stringResource(R.string.finance_see_all, tiles.size),
                    onClick = onToggleShowAll,
                )
            }
        }
    }
    val tileRows: @Composable (List<MoneyTile>) -> Unit = { some ->
        some.chunked(columns).forEach { TileRow(it, state, columns, onOpenAccount, onOpenSource, onOpenCash) }
    }
    items(tiles.take(TILES_SHOWN).chunked(columns), key = { it.first().key }) { row ->
        TileRow(row, state, columns, onOpenAccount, onOpenSource, onOpenCash)
    }
    // One item each: a dozen tiles at most, and it unfolds as one.
    if (folds) {
        item(key = "accounts_rest") {
            Unfold(showAll) { tileRows(tiles.drop(TILES_SHOWN)) }
        }
    }
    if (state.staleBankAccounts.isNotEmpty()) {
        item(key = "accounts_show_older") {
            Unfold(showAll || !folds) {
                ShowOlderRow(
                    count = state.staleBankAccounts.size,
                    expanded = showOlder,
                    onToggle = onToggleShowOlder,
                )
                Unfold(showOlder) { tileRows(state.staleBankAccounts.map { MoneyTile.Bank(it) }) }
            }
        }
    }
}

/** One or two tiles side by side. */
@Composable
private fun TileRow(
    row: List<MoneyTile>,
    state: FinanceUiState,
    columns: Int,
    onOpenAccount: (accountNumber: String, bank: String) -> Unit,
    onOpenSource: (AccountEntity) -> Unit,
    onOpenCash: () -> Unit,
) {
    // Neighbours share the taller one's height.
    Row(
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max).padding(bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        row.forEach { tile ->
            val modifier = Modifier.weight(1f).fillMaxHeight()
            when (tile) {
                is MoneyTile.Bank -> {
                    val account = tile.account
                    BankTile(
                        account = account,
                        nickname = state.accountSelection.accountLabel(account),
                        gated = state.balanceGated,
                        revealed = state.balancesRevealed,
                        onOpen = { onOpenAccount(account.accountNumber, account.bankName) },
                        onOpenSource = { onOpenSource(account) },
                        modifier = modifier,
                    )
                }

                is MoneyTile.Card -> {
                    val account = tile.item.account
                    CardTile(
                        card = tile.item,
                        nickname = state.accountSelection.accountLabel(account),
                        gated = state.balanceGated,
                        revealed = state.balancesRevealed,
                        onOpen = { onOpenAccount(account.accountNumber, account.bankName) },
                        onOpenSource = { onOpenSource(account) },
                        modifier = modifier,
                    )
                }

                MoneyTile.Cash -> {
                    CashTile(state = state, onOpen = onOpenCash, modifier = modifier)
                }
            }
        }
        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
    }
}

/**
 * One account, card or the cash wallet: a name, a figure and a quiet line.
 * A tap opens it; a long press on an account opens its source message.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TileFrame(
    name: String,
    nickname: String?,
    line: String,
    onClickLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    lineColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    onLongClick: (() -> Unit)? = null,
    figure: @Composable () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    Column(
        modifier
            .pressScale(source)
            .clip(bubbleShape())
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .combinedClickable(
                interactionSource = source,
                indication = LocalIndication.current,
                onClickLabel = onClickLabel,
                onLongClickLabel = stringResource(R.string.finance_open_source_sms).takeIf { onLongClick != null },
                onClick = onClick,
                onLongClick = onLongClick,
            ).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = FinanceRowLayout.MAX_NAME_LINES,
            overflow = TextOverflow.Ellipsis,
        )
        AccountNickname(nickname)
        figure()
        Text(text = line, style = MaterialTheme.typography.bodyMedium, color = lineColor)
    }
}

@Composable
private fun BankTile(
    account: AccountEntity,
    nickname: String?,
    gated: Boolean,
    revealed: Boolean,
    onOpen: () -> Unit,
    onOpenSource: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TileFrame(
        name = accountName(account.bankName, account.accountNumber),
        nickname = nickname,
        line =
            stringResource(
                R.string.finance_updated,
                RelativeTime.format(account.lastUpdated, rememberRelativeTimeStrings()),
            ),
        onClickLabel = stringResource(R.string.finance_open_account_detail),
        onClick = onOpen,
        onLongClick = onOpenSource,
        modifier = modifier,
    ) {
        account.lastKnownBalance?.let { TileAmount(it, account.currency, gated, revealed) } ?: Text(text = "-", style = AmountStyle)
    }
}

/** A card's next bill when an SMS gave one, else its limit. */
@Composable
private fun CardTile(
    card: CreditCardItem,
    nickname: String?,
    gated: Boolean,
    revealed: Boolean,
    onOpen: () -> Unit,
    onOpenSource: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val account = card.account
    val headline = CreditCardFigures.headline(card.figures)
    val line =
        when {
            card.due != null -> {
                stringResource(R.string.finance_due_on, dueDay(card.due.dueDate, rememberDisplayLocale()))
            }

            headline is CardHeadline.AvailableLimit -> {
                stringResource(R.string.finance_available_limit)
            }

            headline is CardHeadline.Outstanding -> {
                stringResource(R.string.finance_outstanding)
            }

            else -> {
                stringResource(R.string.finance_no_limit_data)
            }
        }
    TileFrame(
        name = accountName(account.bankName, account.accountNumber),
        nickname = nickname,
        line = line,
        lineColor = if (card.due != null) dueColor() else MaterialTheme.colorScheme.onSurfaceVariant,
        onClickLabel = stringResource(R.string.finance_open_account_detail),
        onClick = onOpen,
        onLongClick = onOpenSource,
        modifier = modifier,
    ) {
        when {
            card.due != null -> TileAmount(card.due.amount, CurrencyCatalog.INR_CODE, gated, revealed)
            headline is CardHeadline.AvailableLimit -> TileAmount(headline.amount, account.currency, gated, revealed)
            headline is CardHeadline.Outstanding -> TileAmount(headline.amount, account.currency, gated, revealed)
        }
    }
}

/** Cash is an account of its own while Settings > Track cash is on. The user types its figure; no SMS gives it. */
@Composable
private fun CashTile(
    state: FinanceUiState,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val others = state.cashSummary.otherCurrencyCount
    TileFrame(
        name = stringResource(R.string.cash_wallet_name),
        nickname = null,
        line =
            if (others > 0) {
                pluralStringResource(R.plurals.cash_other_currency_count, others, others)
            } else {
                stringResource(R.string.cash_wallet_subtitle)
            },
        onClickLabel = stringResource(R.string.cash_open_screen),
        onClick = onOpen,
        modifier = modifier,
    ) {
        TileAmount(state.cashSummary.balance, state.cashCurrency, state.balanceGated, state.balancesRevealed)
    }
}

@Composable
private fun TileAmount(
    amount: Double,
    currency: String,
    gated: Boolean,
    revealed: Boolean,
) {
    MaskedAmountText(
        amount = amount,
        currency = currency,
        kind = AmountKind.BALANCE,
        gated = gated,
        revealed = revealed,
        style = AmountStyle,
    )
}

private val DUE_DAY = DateTimeFormatter.ofPattern("d MMM")

private fun dueDay(
    dueDate: Long,
    locale: Locale,
): String = DUE_DAY.withLocale(locale).format(Instant.ofEpochMilli(dueDate).atZone(ZoneId.systemDefault()))

/** A date wears the Due tab's colour, unless wallpaper colours replace every tab's own. */
@Composable
private fun dueColor(): Color =
    when (LocalBuiltInPaletteDark.current) {
        true -> AppSection.ALERTS.dark.accent
        false -> AppSection.ALERTS.light.accent
        null -> MaterialTheme.colorScheme.primary
    }

/** Where the month's money went. Hidden with the balances: the bars would give the amounts away. */
private fun LazyListScope.spendingSection(state: FinanceUiState) {
    if (state.monthSpending.isEmpty() || BalanceMask.isMasked(state.balanceGated, state.balancesRevealed)) return
    item(key = "spending") {
        // Fades in with a reveal, and goes at once when balances are hidden again.
        Column(Modifier.animateItem(fadeInSpec = Motion.change(), placementSpec = null, fadeOutSpec = null)) {
            SectionTitle(stringResource(R.string.finance_where_it_went))
            SpendBars(state.monthSpending, state.monthCurrency, Modifier.padding(top = 4.dp, bottom = 8.dp))
        }
    }
}

private fun LazyListScope.latestSection(
    state: FinanceUiState,
    expandedTxId: Long?,
    onToggleExpanded: (Long) -> Unit,
    loadSms: suspend (rawSmsId: Long) -> String?,
    onOpenTransaction: (TransactionEntity) -> Unit,
    onSeeAll: () -> Unit,
) {
    if (state.latestTransactions.isEmpty()) return
    item(key = "latest_header") {
        SectionTitle(stringResource(R.string.finance_latest)) {
            // A hidden pill cannot be opened, so nothing may lead to it.
            if (FinanceTab.TRANSACTIONS in state.pills.visible) {
                HeaderAction(stringResource(R.string.finance_see_all_plain), onSeeAll)
            }
        }
    }
    transactionRows(state.latestTransactions.take(LATEST_SHOWN), "tx", state, expandedTxId, onToggleExpanded, loadSms, onOpenTransaction)
}

/** Every list of payments on this tab. */
private fun LazyListScope.transactionRows(
    transactions: List<TransactionEntity>,
    keyPrefix: String,
    state: FinanceUiState,
    expandedTxId: Long?,
    onToggleExpanded: (Long) -> Unit,
    loadSms: suspend (rawSmsId: Long) -> String?,
    onOpenTransaction: (TransactionEntity) -> Unit,
) {
    items(transactions, key = { "${keyPrefix}_${it.id}" }) { tx ->
        TransactionRow(
            tx = tx,
            withAccount = true,
            richAvatars = state.showRichAvatars,
            expanded = expandedTxId == tx.id,
            onToggleExpanded = { onToggleExpanded(tx.id) },
            loadSms = { loadSms(tx.rawSmsId) },
            balanceGated = state.balanceGated,
            balancesRevealed = state.balancesRevealed,
            onOpenMessage = { onOpenTransaction(tx) },
        )
    }
}

/** A section's name with an action beside it. */
@Composable
private fun SectionTitle(
    title: String,
    action: @Composable () -> Unit = {},
) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(text = title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).semantics { heading() })
        action()
    }
}

@Composable
private fun HeaderAction(
    label: String,
    onClick: () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .heightIn(min = 48.dp)
                .clip(MaterialTheme.shapes.small)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(start = 12.dp),
        contentAlignment = Alignment.CenterEnd,
    ) {
        Text(text = label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * Disclosure row for accounts/cards with no update in over a year
 * ([StaleAccounts.STALE_AFTER]). Collapsed by default; expansion is
 * session-only.
 */
@Composable
private fun ShowOlderRow(
    count: Int,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TurningArrow(expanded)
        Text(
            text =
                if (expanded) {
                    stringResource(R.string.finance_hide_older)
                } else {
                    stringResource(R.string.finance_show_older, count)
                },
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun LazyListScope.creditCardsSection(
    state: FinanceUiState,
    showOlder: Boolean,
    onToggleShowOlder: () -> Unit,
    onOpenAccount: (accountNumber: String, bank: String) -> Unit,
    onOpenSource: (AccountEntity) -> Unit,
) {
    if (state.creditCards.isEmpty() && state.staleCreditCards.isEmpty()) {
        emptySectionItem()
        return
    }
    if (state.cardsAboveSafeLimit > 0) {
        item(key = "cards_alert") {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        Icons.Outlined.WarningAmber,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                        text = stringResource(R.string.finance_high_usage_alert, state.cardsAboveSafeLimit),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
    }
    itemsIndexed(state.creditCards, key = { _, it -> "card_${it.account.id}" }) { index, card ->
        GroupedRow(index, state.creditCards.size) {
            CreditCardRow(
                card = card,
                nickname = state.accountSelection.accountLabel(card.account),
                richAvatars = state.showRichAvatars,
                gated = state.balanceGated,
                revealed = state.balancesRevealed,
                onOpen = { onOpenAccount(card.account.accountNumber, card.account.bankName) },
                onOpenSource = { onOpenSource(card.account) },
            )
        }
    }
    if (state.staleCreditCards.isNotEmpty()) {
        item(key = "cards_show_older") {
            ShowOlderRow(
                count = state.staleCreditCards.size,
                expanded = showOlder,
                onToggle = onToggleShowOlder,
            )
        }
        item(key = "cards_older") {
            Unfold(showOlder) {
                state.staleCreditCards.forEachIndexed { index, card ->
                    GroupedRow(index, state.staleCreditCards.size) {
                        CreditCardRow(
                            card = card,
                            nickname = state.accountSelection.accountLabel(card.account),
                            richAvatars = state.showRichAvatars,
                            gated = state.balanceGated,
                            revealed = state.balancesRevealed,
                            onOpen = { onOpenAccount(card.account.accountNumber, card.account.bankName) },
                            onOpenSource = { onOpenSource(card.account) },
                        )
                    }
                }
            }
        }
    }
}

private fun LazyListScope.transactionsSection(
    state: FinanceUiState,
    expandedTxId: Long?,
    onToggleExpanded: (Long) -> Unit,
    loadSms: suspend (rawSmsId: Long) -> String?,
    onOpenTransaction: (TransactionEntity) -> Unit,
    onLoadMore: () -> Unit,
) {
    if (state.latestTransactions.isEmpty()) {
        emptySectionItem()
        return
    }
    transactionRows(state.latestTransactions, "tx", state, expandedTxId, onToggleExpanded, loadSms, onOpenTransaction)
    item(key = "tx_load_more") {
        LoadMoreRow(
            hasMore = state.hasMoreTransactions,
            loading = state.isLoadingMore,
            onLoadMore = onLoadMore,
        )
    }
}

/** Prepaid recharges only - same row rendering as the transactions pill. */
private fun LazyListScope.rechargesSection(
    state: FinanceUiState,
    expandedTxId: Long?,
    onToggleExpanded: (Long) -> Unit,
    loadSms: suspend (rawSmsId: Long) -> String?,
    onOpenTransaction: (TransactionEntity) -> Unit,
) {
    if (state.rechargeTransactions.isEmpty()) {
        emptySectionItem()
        return
    }
    transactionRows(state.rechargeTransactions, "rc", state, expandedTxId, onToggleExpanded, loadSms, onOpenTransaction)
}

/** "Load more" control, replaced by a subtle terminator once everything is loaded. */
@Composable
fun LoadMoreRow(
    hasMore: Boolean,
    loading: Boolean,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
        if (hasMore) {
            val description = stringResource(R.string.finance_load_more_desc)
            QuietButton(
                onClick = onLoadMore,
                enabled = !loading,
                modifier = Modifier.semantics { contentDescription = description },
            ) {
                if (loading) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.finance_loading_more))
                } else {
                    Text(stringResource(R.string.finance_load_more))
                }
            }
        } else {
            Text(
                text = stringResource(R.string.finance_all_loaded),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private fun LazyListScope.emptySectionItem() {
    item(key = "section_empty") {
        Text(
            text = stringResource(R.string.finance_section_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 24.dp),
        )
    }
}

@Composable
private fun AccountNickname(nickname: String?) {
    if (nickname.isNullOrBlank()) return
    Text(
        text = nickname,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
internal fun FinanceAccountScope.displayName(): String =
    stringResource(
        when (this) {
            FinanceAccountScope.ALL -> R.string.finance_scope_all
            FinanceAccountScope.PERSONAL -> R.string.finance_scope_personal
            FinanceAccountScope.BUSINESS -> R.string.finance_scope_business
            FinanceAccountScope.OTHER -> R.string.finance_scope_other
        },
    )

/**
 * The account-group switch in the summary: the current group's name and
 * a menu of All accounts plus the groups in use.
 */
@Composable
private fun MonthScopeSelector(
    scope: FinanceAccountScope,
    scopeName: String,
    usedGroups: List<FinanceAccountGroup>,
    onScopeChange: (FinanceAccountScope) -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val changeLabel = stringResource(R.string.finance_scope_change)
    val options = listOf(FinanceAccountScope.ALL) + FinanceAccountScope.entries.filter { it.group in usedGroups }
    Box(modifier) {
        TextButton(
            onClick = { menuOpen = true },
            modifier = Modifier.heightIn(min = 48.dp).semantics { onClick(label = changeLabel, action = null) },
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
        ) {
            Text(
                text = scopeName,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Icon(Icons.Outlined.ArrowDropDown, contentDescription = null)
        }
        AppDropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            options.forEach { option ->
                val selected = option == scope
                DropdownMenuItem(
                    text = { Text(option.displayName()) },
                    onClick = {
                        menuOpen = false
                        // Always written, even for the shown choice: the
                        // stored scope can differ from the shown one (its
                        // group emptied), and only a write clears it.
                        onScopeChange(option)
                    },
                    leadingIcon = {
                        if (selected) Icon(Icons.Outlined.Check, contentDescription = null)
                    },
                    modifier = Modifier.semantics { this.selected = selected },
                )
            }
        }
    }
}

/**
 * What the month cost: money spent, what is left of what came in, and six
 * months of bars. Tapping the figures opens the counts in place; it does not
 * open the transaction list, which has no month filter.
 *
 * The totals exclude self-transfers and credit-card bill payments (see
 * [MonthSummary]). While balances are hidden every amount is masked and the
 * bars lie flat: their heights would give the amounts away.
 */
@Composable
private fun MonthSummarySection(
    state: FinanceUiState,
    expanded: Boolean,
    onToggle: () -> Unit,
    /** Step to the month before; null when there is nothing older. */
    onEarlier: (() -> Unit)?,
    /** Step to the month after; null on the current month. */
    onLater: (() -> Unit)?,
    onPickMonth: (YearMonth) -> Unit,
    onScopeChange: (FinanceAccountScope) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val credit = LocalSemanticAmountColors.current.credit
    val currency = state.monthCurrency
    val month = monthTitle(state.month, state.currentMonth, rememberDisplayLocale())
    val scopeName = state.monthScope.displayName()
    // Counts stay visible: they carry no amounts.
    val masked = BalanceMask.isMasked(state.balanceGated, state.balancesRevealed)
    val creditsText = if (masked) BalanceMask.mask(currency) else MoneyFormat.format(state.monthCredits, currency)
    val debitsText = if (masked) BalanceMask.mask(currency) else MoneyFormat.format(state.monthDebits, currency)
    val valueDescription =
        if (masked) {
            stringResource(R.string.balance_hidden)
        } else {
            stringResource(
                R.string.finance_month_desc,
                if (state.monthScope == FinanceAccountScope.ALL) month else "$month, $scopeName",
                debitsText,
                creditsText,
                MoneyFormat.format(state.monthNet, currency),
                state.monthTxCount,
            )
        }
    val clickLabel =
        stringResource(
            if (expanded) R.string.finance_summary_hide_breakdown else R.string.finance_summary_show_breakdown,
        )
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.finance_spent_in, month),
                style = MaterialTheme.typography.bodyLarge,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            // Only once the user has put an account in a group.
            if (state.usedGroups.isNotEmpty()) {
                MonthScopeSelector(
                    scope = state.monthScope,
                    scopeName = scopeName,
                    usedGroups = state.usedGroups,
                    onScopeChange = onScopeChange,
                    // At most half the space, so a long group name in large
                    // text is cut short before it squeezes out the month.
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
            MonthStepButton(
                Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                stringResource(R.string.finance_month_earlier),
                onEarlier,
            )
            MonthStepButton(
                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                stringResource(R.string.finance_month_later),
                onLater,
            )
        }
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(MaterialTheme.shapes.medium)
                .clickable(onClickLabel = clickLabel, onClick = onToggle)
                .semantics { contentDescription = valueDescription }
                .padding(bottom = 6.dp),
        ) {
            SpentFigure(month = state.month, text = debitsText, masked = masked)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text =
                        when {
                            masked -> {
                                leftLine(R.string.finance_left_of, creditsText, creditsText, credit)
                            }

                            state.monthCredits <= 0.0 -> {
                                AnnotatedString(stringResource(R.string.finance_none_received))
                            }

                            state.monthNet < 0 -> {
                                leftLine(
                                    R.string.finance_overspent,
                                    MoneyFormat.format(abs(state.monthNet), currency),
                                    creditsText,
                                    colors.error,
                                )
                            }

                            else -> {
                                leftLine(R.string.finance_left_of, MoneyFormat.format(state.monthNet, currency), creditsText, credit)
                            }
                        },
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.weight(1f).fadeInOn(state.month to masked),
                )
                TurningArrow(expanded)
            }
            Unfold(expanded) {
                Column(Modifier.padding(top = 8.dp)) {
                    SummaryBreakdownRow(
                        label = stringResource(R.string.finance_breakdown_received, state.monthCreditCount),
                        amountText = creditsText,
                        color = credit,
                    )
                    SummaryBreakdownRow(
                        label = stringResource(R.string.finance_breakdown_spent, state.monthDebitCount),
                        amountText = debitsText,
                        color = colors.onSurface,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.finance_summary_tx_count, state.monthTxCount),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant,
                    )
                    // Money in another currency is never added to these
                    // figures (no exchange rates, so a converted total would
                    // be a guess); it is reported as a count instead, so a
                    // foreign card spend is never silently missing either.
                    val others = state.monthOtherCurrencyCount
                    if (others > 0) {
                        Text(
                            text = pluralStringResource(R.plurals.finance_summary_other_currency, others, others),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        MonthBars(
            bars = state.monthBars,
            shown = state.month,
            firstMonth = state.firstMonth,
            masked = masked,
            onPick = onPickMonth,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

/**
 * The month's main figure. Another month's slides in from the side it lies
 * on; a changed total fades over the old one. A hidden figure goes at once
 * instead, so it is never on screen after the balances were hidden.
 */
@Composable
private fun SpentFigure(
    month: YearMonth,
    text: String,
    masked: Boolean,
) {
    val figure: @Composable (String) -> Unit = {
        Text(text = it, style = MaterialTheme.typography.displaySmall, autoSize = mainFigureSize(), maxLines = 1)
    }
    Box(Modifier.fillMaxWidth().fadeInOn(masked)) {
        if (masked) {
            figure(text)
        } else {
            val later = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
            AnimatedContent(
                targetState = month to text,
                transitionSpec = {
                    val side = later * targetState.first.compareTo(initialState.first).coerceIn(-1, 1)
                    val enter = slideInHorizontally(Motion.move()) { side * it / 8 } + fadeIn(Motion.change())
                    val exit = slideOutHorizontally(Motion.move()) { -side * it / 8 } + fadeOut(Motion.change())
                    (enter togetherWith exit).using(SizeTransform(clip = false))
                },
                label = "month figure",
                modifier = Modifier.fillMaxWidth(),
            ) { (_, shown) ->
                Box(Modifier.fillMaxWidth()) { figure(shown) }
            }
        }
    }
}

private val BAR_HEIGHT = 72.dp

/** Every bar's height while the amounts are hidden, as a share of [BAR_HEIGHT]. */
private const val MASKED_BAR = 0.4f

/** Money spent by month. A tap shows that month above. */
@Composable
private fun MonthBars(
    bars: List<MonthlyTotals>,
    shown: YearMonth,
    firstMonth: YearMonth,
    masked: Boolean,
    onPick: (YearMonth) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val locale = rememberDisplayLocale()
    val tallest = remember(bars) { bars.maxOfOrNull { it.debits }?.takeIf { it > 0 } ?: 1.0 }
    val hidden = stringResource(R.string.balance_hidden)
    Row(modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        bars.forEach { bar ->
            val isShown = bar.month == shown
            val part = if (masked) MASKED_BAR else (bar.debits / tallest).toFloat()
            val grown = animateFloatAsState(part, Motion.move(), label = "month bar")
            val fill by animateColorAsState(if (isShown) colors.primary else colors.surfaceVariant, Motion.change(), label = "month")
            val spent =
                if (masked) hidden else stringResource(R.string.finance_month_spent, MoneyFormat.format(bar.debits, bar.currency))
            val description = "${bar.fullLabel(locale)}, $spent"
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier =
                    Modifier
                        .weight(1f)
                        .clip(MaterialTheme.shapes.small)
                        .selectable(
                            selected = isShown,
                            // Nothing was recorded before the first month.
                            enabled = bar.month >= firstMonth,
                            role = Role.Tab,
                            onClick = { onPick(bar.month) },
                        ).semantics { contentDescription = description },
            ) {
                Box(Modifier.fillMaxWidth().height(BAR_HEIGHT), contentAlignment = Alignment.BottomCenter) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .layout { measurable, constraints ->
                                // Hidden bars fall flat at once: a shrinking one would still tell the amount.
                                val share = if (masked) MASKED_BAR else grown.value
                                val height = (BAR_HEIGHT * share).coerceIn(4.dp, BAR_HEIGHT).roundToPx()
                                val drawn = measurable.measure(constraints.copy(minHeight = height, maxHeight = height))
                                layout(drawn.width, height) { drawn.place(0, 0) }
                            }.background(fill, RoundedCornerShape(10.dp)),
                    )
                }
                Text(
                    text = bar.label(locale),
                    style = MaterialTheme.typography.labelMedium,
                    // Large text shrinks to fit its column, never breaks a word.
                    autoSize =
                        TextAutoSize.StepBased(minFontSize = 6.sp, maxFontSize = MaterialTheme.typography.labelMedium.fontSize),
                    color = if (isShown) colors.onSurface else colors.onSurfaceVariant,
                    maxLines = 1,
                    modifier = Modifier.padding(vertical = 6.dp).clearAndSetSemantics {},
                )
            }
        }
    }
}

@Composable
private fun MonthStepButton(
    icon: ImageVector,
    label: String,
    onClick: (() -> Unit)?,
) {
    IconButton(
        onClick = { onClick?.invoke() },
        enabled = onClick != null,
        colors = IconButtonDefaults.iconButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
    ) {
        Icon(icon, contentDescription = label)
    }
}

/** Stands in for the amount while the text is put together, so it is found wherever a language puts it. */
private const val AMOUNT_MARK = "\u0001"

/** [template] with [amount] in [color]; [received] stays quiet. */
@Composable
private fun leftLine(
    @StringRes template: Int,
    amount: String,
    received: String,
    color: Color,
): AnnotatedString {
    val text = stringResource(template, AMOUNT_MARK, received)
    return buildAnnotatedString {
        append(text.substringBefore(AMOUNT_MARK))
        withStyle(SpanStyle(color = color, fontWeight = FontWeight.SemiBold)) { append(amount) }
        append(text.substringAfter(AMOUNT_MARK))
    }
}

@Composable
private fun SummaryBreakdownRow(
    label: String,
    amountText: String,
    color: Color,
) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = amountText,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = color,
        )
    }
}

/**
 * One credit card in the Credit cards list. The headline figure is the issuer-reported AVAILABLE
 * LIMIT (see [CreditCardFigures.headline]) - never a fabricated ₹0 balance.
 * When both the total limit and the available limit are known, outstanding
 * (total − available) is shown as a secondary line and drives the
 * utilization bar. Tap opens the account detail; long-press opens the
 * source message (the open-source button was removed with the per-row eye).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CreditCardRow(
    card: CreditCardItem,
    nickname: String?,
    richAvatars: Boolean,
    gated: Boolean,
    revealed: Boolean,
    onOpen: () -> Unit,
    onOpenSource: () -> Unit,
) {
    val figures = card.figures
    val barColor = MaterialTheme.colorScheme.primary
    val stacked = FinanceRowLayout.amountBelowName()
    val headline: @Composable () -> Unit = {
        Column(horizontalAlignment = if (stacked) Alignment.Start else Alignment.End) {
            when (val headline = CreditCardFigures.headline(figures)) {
                is CardHeadline.AvailableLimit -> {
                    Text(
                        text = stringResource(R.string.finance_available_limit),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    MaskedAmountText(
                        amount = headline.amount,
                        currency = card.account.currency,
                        kind = AmountKind.BALANCE,
                        gated = gated,
                        revealed = revealed,
                    )
                }

                is CardHeadline.Outstanding -> {
                    Text(
                        text = stringResource(R.string.finance_outstanding),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    MaskedAmountText(
                        amount = headline.amount,
                        currency = card.account.currency,
                        kind = AmountKind.BALANCE,
                        gated = gated,
                        revealed = revealed,
                    )
                }

                CardHeadline.NoData -> {
                    Text(
                        text = stringResource(R.string.finance_no_limit_data),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
    Column(
        Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClickLabel = stringResource(R.string.finance_open_account_detail),
                onLongClickLabel = stringResource(R.string.finance_open_source_sms),
                onClick = onOpen,
                onLongClick = onOpenSource,
            ).padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SenderAvatar(
                name = card.account.bankName.ifBlank { stringResource(R.string.finance_unknown_bank) },
                richAvatars = richAvatars,
                isKnownSender = card.account.bankName.isNotBlank(),
                glyph = accountGlyph(card.account.type),
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = card.account.bankName.ifBlank { stringResource(R.string.finance_unknown_bank) },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = FinanceRowLayout.MAX_NAME_LINES,
                    overflow = TextOverflow.Ellipsis,
                )
                AccountNickname(nickname)
                maskedAccountLabel(card.account.accountNumber)?.let { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (stacked) headline()
            }
            if (!stacked) {
                Spacer(Modifier.width(12.dp))
                headline()
            }
        }
        // Outstanding = total − available, only when derivable AND not
        // already the headline (i.e. the available limit is known).
        if (figures.availableLimit != null && figures.outstanding != null) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.finance_outstanding),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                MaskedAmountText(
                    amount = figures.outstanding,
                    currency = card.account.currency,
                    kind = AmountKind.BALANCE,
                    gated = gated,
                    revealed = revealed,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        AnimatedVisibility(visible = figures.utilization != null) {
            Column {
                Spacer(Modifier.height(12.dp))
                LinearProgressIndicator(
                    progress = { figures.utilization ?: 0f },
                    modifier = Modifier.fillMaxWidth(),
                    color = barColor,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text =
                        stringResource(
                            R.string.finance_utilization,
                            ((figures.utilization ?: 0f) * 100).toInt(),
                        ),
                    style = MaterialTheme.typography.labelMedium,
                    color = barColor,
                )
            }
        }
    }
}
