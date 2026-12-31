package app.clearsms.ui.finance

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.clearsms.data.db.AccountEntity
import app.clearsms.data.db.TransactionEntity
import app.clearsms.data.prefs.SettingsRepository
import app.clearsms.data.repository.FinanceRepository
import app.clearsms.di.IoDispatcher
import app.clearsms.domain.model.CurrencyCatalog
import app.clearsms.domain.model.TransactionType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import javax.inject.Inject

/** Transaction direction filter for the detail view. */
enum class TxFilter {
    ALL,
    DEBITED,
    CREDITED,
    ;

    fun matches(tx: TransactionEntity): Boolean =
        when (this) {
            ALL -> true
            DEBITED -> tx.type == TransactionType.DEBIT
            CREDITED -> tx.type == TransactionType.CREDIT
        }
}

/** One day of the statement: its totals and its transactions. */
data class DayGroup(
    val date: LocalDate,
    /** Totals in [currency] only; rows in other currencies are listed but counted, never summed. */
    val credits: Double,
    val debits: Double,
    val transactions: List<TransactionEntity>,
    val currency: String = CurrencyCatalog.INR_CODE,
    val otherCurrencyCount: Int = 0,
)

data class AccountDetailUiState(
    val accountNumber: String = "",
    val bankName: String = "",
    val filter: TxFilter = TxFilter.ALL,
    val chart: List<MonthlyTotals> = emptyList(),
    /** The statement, newest day first. */
    val groups: List<DayGroup> = emptyList(),
    /** The balance, or a card's limit; null until a message gives one. */
    val figure: AccountFigure? = null,
    /** True while more transactions exist beyond the current page. */
    val hasMoreTransactions: Boolean = false,
    /**
     * UNFILTERED rows currently loaded (the page size the limit governs).
     * The load-more spinner must stop against THIS, not the filtered
     * on-screen count: under a Credit/Debit filter the visible count can
     * never reach the unfiltered limit, which kept the spinner alive
     * forever (the reported infinite Load more).
     */
    val loadedCount: Int = 0,
    /** True while the next requested page is still resolving. */
    val isLoadingMore: Boolean = false,
    /** Mirrors Settings → Appearance → Show logos and contact photos. */
    val showRichAvatars: Boolean = true,
    /** True when Settings → Privacy → Show balance is OFF (masking active). */
    val balanceGated: Boolean = false,
    /** True when balances may render: setting ON, or unlocked this session. */
    val balancesRevealed: Boolean = true,
    /**
     * False for an account with no number or an unknown bank (see
     * [FinanceAccountKey]): the screen then explains that it cannot be
     * grouped instead of offering the editor.
     */
    val canGroup: Boolean = false,
    /** The Finance account group this account is in, null for none. */
    val group: FinanceAccountGroup? = null,
    /** The user's nickname for this account, blank for none. */
    val nickname: String = "",
    val loaded: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class AccountDetailViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val financeRepository: FinanceRepository,
        private val settingsRepository: SettingsRepository,
        private val messageLookup: MessageLookup,
        private val balanceVisibility: BalanceVisibility,
        @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    ) : ViewModel() {
        private val accountNumber: String = checkNotNull(savedStateHandle["accountNumber"])
        private val bankName: String = savedStateHandle.get<String>("bank").orEmpty()
        private val accountKey: FinanceAccountKey? = FinanceAccountKey.from(bankName, accountNumber)

        private val filter = MutableStateFlow(TxFilter.ALL)

        /** Growing LIMIT for the transaction list (the chart always sees all months). */
        private val txLimit = MutableStateFlow(TransactionPaging.PAGE_SIZE)
        private val loadingMore = MutableStateFlow(false)

        val uiState: StateFlow<AccountDetailUiState> =
            combine(
                txLimit
                    .flatMapLatest { limit ->
                        combine(
                            financeRepository.observeTransactionsByAccount(accountNumber, bankName),
                            financeRepository.observeTransactionsByAccount(accountNumber, bankName, limit),
                            filter,
                            financeRepository.observeAccounts(),
                        ) { allTransactions, page, currentFilter, accounts ->
                            buildState(allTransactions, page, currentFilter, accounts)
                        }
                    }.onEach { state ->
                        if (state.loadedCount >= txLimit.value || !state.hasMoreTransactions) loadingMore.value = false
                    },
                loadingMore,
                settingsRepository.showRichAvatars,
                settingsRepository.showBalance,
                balanceVisibility.revealed,
            ) { state, pending, richAvatars, showBalance, revealed ->
                state.copy(
                    isLoadingMore = pending && state.hasMoreTransactions,
                    showRichAvatars = richAvatars,
                    balanceGated = !showBalance,
                    balancesRevealed = showBalance || revealed,
                )
            }.combine(settingsRepository.financeAccountSelection) { state, selection ->
                state.copy(
                    canGroup = accountKey != null,
                    group = selection.groupOf(accountKey),
                    nickname = accountKey?.let(selection.accountLabels::get).orEmpty(),
                )
            }.flowOn(ioDispatcher)
                // The nav arguments name the account, so the initial state
                // carries it: the title is right and the group row is in the
                // list from the first frame, instead of arriving above the
                // chart once data loads and opening scrolled out of view.
                .stateIn(
                    viewModelScope,
                    SharingStarted.WhileSubscribed(5_000),
                    AccountDetailUiState(accountNumber = accountNumber, bankName = bankName, canGroup = accountKey != null),
                )

        /** Called only after a successful device-lock authentication. */
        fun revealBalances() = balanceVisibility.reveal()

        /** Re-masks immediately (eye tap while revealed); no auth needed to hide. */
        fun concealBalances() = balanceVisibility.conceal()

        private fun buildState(
            allTransactions: List<TransactionEntity>,
            page: List<TransactionEntity>,
            currentFilter: TxFilter,
            accounts: List<AccountEntity>,
        ): AccountDetailUiState {
            val account = accounts.firstOrNull { it.accountNumber == accountNumber && it.bankName == bankName }
            return AccountDetailUiState(
                accountNumber = accountNumber,
                bankName = bankName,
                filter = currentFilter,
                chart = MonthlyAggregation.lastMonths(allTransactions, months = 6, endMonth = YearMonth.now()),
                groups = dayGroups(allTransactions, page, currentFilter),
                figure = account?.let { AccountFigure.of(it, allTransactions) },
                hasMoreTransactions = TransactionPaging.hasMore(shown = page.size, total = allTransactions.size),
                loadedCount = page.size,
                loaded = true,
            )
        }

        /**
         * [page] by day. The totals come from [allTransactions]: the last day
         * on a page can go on past it, and its header must not change when
         * the next page loads.
         */
        private fun dayGroups(
            allTransactions: List<TransactionEntity>,
            page: List<TransactionEntity>,
            currentFilter: TxFilter,
        ): List<DayGroup> {
            val zone = ZoneId.systemDefault()

            fun dayOf(tx: TransactionEntity) = Instant.ofEpochMilli(tx.timestamp).atZone(zone).toLocalDate()
            val shown = page.filter(currentFilter::matches).groupBy(::dayOf)
            val oldest = shown.keys.minOrNull() ?: return emptyList()
            val from = oldest.atStartOfDay(zone).toInstant().toEpochMilli()
            val whole = allTransactions.filter { it.timestamp >= from && currentFilter.matches(it) }.groupBy(::dayOf)
            // One currency per header - the account's dominant one; a
            // foreign-currency spend on the card is listed in its own
            // currency and counted, never added into the header.
            val currency = MonthSummary.dominantCurrency(allTransactions)
            return shown.entries.sortedByDescending { it.key }.map { (date, rows) ->
                val (inCurrency, other) = (whole[date] ?: rows).partition { it.currency == currency }
                DayGroup(
                    date = date,
                    credits = inCurrency.filter { it.type == TransactionType.CREDIT }.sumOf { it.amount },
                    debits = inCurrency.filter { it.type == TransactionType.DEBIT }.sumOf { it.amount },
                    transactions = rows,
                    currency = currency,
                    otherCurrencyCount = other.size,
                )
            }
        }

        /** Appends the next page of transactions to the list. */
        fun loadMore() {
            loadingMore.value = true
            txLimit.value = TransactionPaging.nextLimit(txLimit.value)
        }

        fun setFilter(value: TxFilter) {
            filter.value = value
        }

        fun addNote(
            transactionId: Long,
            note: String,
        ) {
            viewModelScope.launch(ioDispatcher) {
                financeRepository.addNote(transactionId, note.ifBlank { null })
            }
        }

        /** Puts this account in [group] (null = no group) and sets its nickname, in one write. */
        fun saveGroup(
            group: FinanceAccountGroup?,
            nickname: String,
        ) {
            val key = accountKey ?: return
            viewModelScope.launch(ioDispatcher) {
                settingsRepository.updateFinanceAccountSelection { it.withGroup(key, group).withLabel(key, nickname) }
            }
        }

        /** Loads the full SMS body behind a transaction for the expanded row. */
        suspend fun smsBodyFor(rawSmsId: Long): String? =
            withContext(ioDispatcher) {
                messageLookup.byId(rawSmsId)?.body
            }

        /** Conversation target for the SMS behind [rawSmsId]; null when it was deleted. */
        suspend fun sourceMessageFor(rawSmsId: Long): MessageRef? =
            withContext(ioDispatcher) {
                SourceMessageResolver.resolve(messageLookup.byId(rawSmsId))
            }
    }
