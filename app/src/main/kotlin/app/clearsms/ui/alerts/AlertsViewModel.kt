package app.clearsms.ui.alerts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.clearsms.data.db.ReminderEntity
import app.clearsms.data.prefs.SettingsRepository
import app.clearsms.data.repository.FinanceRepository
import app.clearsms.data.repository.ReminderBucketing
import app.clearsms.di.IoDispatcher
import app.clearsms.domain.model.CurrencyCatalog
import app.clearsms.domain.model.MoneyFormat
import app.clearsms.domain.model.ReminderType
import app.clearsms.domain.parser.DueInfo
import app.clearsms.domain.parser.DueReader
import app.clearsms.ui.finance.MessageLookup
import app.clearsms.ui.finance.MessageRef
import app.clearsms.ui.finance.SourceMessageResolver
import app.clearsms.ui.navigation.PillConfig
import app.clearsms.ui.navigation.activePill
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

data class AlertsUiState(
    val filter: AlertFilter = AlertFilter.ALL,
    /** The day the lists were split on; the cards count days from it. */
    val today: LocalDate = LocalDate.now(),
    /** Bills just past their date, longest overdue first - see [ReminderBucketing.isOverdue]. */
    val overdue: List<ReminderEntity> = emptyList(),
    /** Everything still to come, today included. */
    val upcoming: List<ReminderEntity> = emptyList(),
    /** The Older section: dismissed and expired reminders, without [overdue]. */
    val past: List<ReminderEntity> = emptyList(),
    /** Older reminders under every pill: what "Clear older" deletes. */
    val pastTotal: Int = 0,
    /** What each live card is, and what its SMS adds, by reminder id. */
    val info: Map<Long, DueInfo> = emptyMap(),
    /** Reminders (upcoming + past) per pill, for the count badges. */
    val counts: Map<AlertFilter, Int> = emptyMap(),
    /**
     * Pill order and hidden set configured in Settings, resolved by the
     * mechanism shared with the Inbox and Finance rows: [PillConfig.visible]
     * is what the row renders, [PillConfig.showsRow] false removes the row.
     */
    val pills: PillConfig<AlertFilter> = PillConfig(AlertFilter.entries.toList()),
    /** Past reminders section is collapsed by default; session-only state. */
    val pastExpanded: Boolean = false,
    /** The page holds more than one kind of reminder, or a filter is on; else the pills have nothing to do. */
    val filterable: Boolean = false,
    val loaded: Boolean = false,
) {
    // Worked out once, with the state, not on every read.

    /** The dated cards, late ones first, then day by day. */
    val timeline: List<DueEntry> = dueTimeline(overdue + upcoming)

    /** Still to come, on a day the message did not give. */
    val undated: List<ReminderEntity> = upcoming.filter { it.dueDate == null }

    val toPay: ToPay? = amountToPay(overdue + upcoming, today)

    /** Nothing is due on the unfiltered page: it says so, with Older below. */
    val nothingDue: Boolean = filter == AlertFilter.ALL && overdue.isEmpty() && upcoming.isEmpty()
}

/** One card of the timeline. The first card of a day carries the date beside it. */
data class DueEntry(
    val reminder: ReminderEntity,
    val day: LocalDate,
    val opensDay: Boolean,
)

/** What the bills on the page add up to. */
data class ToPay(
    val amount: String,
    /** The last day one of them is due; null when no message gave the day that counts. */
    val by: LocalDate?,
)

internal fun dueTimeline(reminders: List<ReminderEntity>): List<DueEntry> {
    var previous: LocalDate? = null
    return reminders
        .mapNotNull { reminder -> reminder.dueDay()?.let { reminder to it } }
        .sortedBy { (_, day) -> day }
        .map { (reminder, day) ->
            DueEntry(reminder, day, opensDay = day != previous).also { previous = day }
        }
}

/** Null when nothing is owed. A parcel or a journey is never a payment, whatever amount it names. */
internal fun amountToPay(
    reminders: List<ReminderEntity>,
    today: LocalDate,
): ToPay? {
    val bills =
        reminders.filter {
            it.type != ReminderType.DELIVERY && it.type != ReminderType.TRAVEL && (it.totalDue ?: 0.0) > 0.0
        }
    if (bills.isEmpty()) return null
    val last = bills.mapNotNull { it.dueDay() }.maxOrNull()
    // With only late dates left, an undated bill is not late as well.
    val dayUnknown = last != null && last < today && bills.any { it.dueDate == null }
    // Reminder amounts are always rupees (see ReminderParser).
    return ToPay(
        amount = MoneyFormat.format(bills.sumOf { it.totalDue ?: 0.0 }, CurrencyCatalog.INR_CODE),
        by = last.takeUnless { dayUnknown },
    )
}

internal fun ReminderEntity.dueDay(zone: ZoneId = ZoneId.systemDefault()): LocalDate? =
    dueDate?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }

@HiltViewModel
class AlertsViewModel
    @Inject
    constructor(
        private val financeRepository: FinanceRepository,
        settingsRepository: SettingsRepository,
        private val messageLookup: MessageLookup,
        @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    ) : ViewModel() {
        private val filter = MutableStateFlow(AlertFilter.ALL)

        /** The Settings-side pill customisation (order + hidden set), resolved for rendering. */
        private val pillConfig: Flow<PillConfig<AlertFilter>> =
            combine(settingsRepository.alertsPillOrder, settingsRepository.alertsHiddenPills) { order, hidden ->
                PillConfig(AlertFilter.entries.toList(), order, hidden)
            }

        /**
         * The filter the list actually applies: the user's selection
         * constrained to the VISIBLE pills by the shared [activePill] guard,
         * falling back to [AlertFilter.ALL] - the unfiltered view - so hiding
         * the selected pill can never leave the list filtered with no chip to
         * clear it. The raw [filter] is kept as chosen, so un-hiding the pill
         * restores the selection.
         */
        private val effectiveFilter: Flow<Pair<AlertFilter, PillConfig<AlertFilter>>> =
            combine(filter, pillConfig) { current, config ->
                activePill(current, config.visible, fallback = AlertFilter.ALL) to config
            }

        /** Session-only expansion state for the "Older" section (collapsed by default). */
        private val pastExpanded = MutableStateFlow(false)

        /**
         * Upcoming/past cutoff: start of TODAY, so an item due (or a package
         * expected) today still counts as upcoming rather than instantly past.
         */
        private val today = LocalDate.now()

        private val nowMs =
            today
                .atStartOfDay(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()

        val uiState: StateFlow<AlertsUiState> =
            combine(
                financeRepository.observeUpcomingReminders(nowMs),
                financeRepository.observePastReminders(nowMs),
                effectiveFilter,
                pastExpanded,
            ) { upcoming, past, (currentFilter, pills), expanded ->
                val (overdue, older) = past.partition { ReminderBucketing.isOverdue(it, nowMs) }
                // Folded Older cards are not on the page, so their kinds do not count.
                val onPage = overdue + upcoming + if (expanded) older else emptyList()
                AlertsUiState(
                    filter = currentFilter,
                    today = today,
                    overdue = overdue.filter { currentFilter.matches(it.type) }.sortedBy { it.dueDate },
                    upcoming = upcoming.filter { currentFilter.matches(it.type) },
                    past = older.filter { currentFilter.matches(it.type) },
                    pastTotal = older.size,
                    info = readInfo(overdue + upcoming),
                    counts = AlertFilter.counts(upcoming, past),
                    pills = pills,
                    pastExpanded = expanded,
                    filterable = currentFilter != AlertFilter.ALL || onPage.distinctBy { it.type }.size > 1,
                    loaded = true,
                )
            }.flowOn(ioDispatcher)
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AlertsUiState())

        /** Read once per card. A changed card is a new key, and gone ones are dropped. */
        private val infoCache = ConcurrentHashMap<ReminderEntity, DueInfo>()

        private suspend fun readInfo(live: List<ReminderEntity>): Map<Long, DueInfo> {
            infoCache.keys.retainAll(live.toSet())
            return live.associate { reminder ->
                val info =
                    infoCache[reminder] ?: run {
                        val message = if (DueReader.needsMessage(reminder.type)) messageLookup.byId(reminder.rawSmsId) else null
                        DueReader
                            .read(reminder.type, reminder.label, reminder.totalDue, message?.sender, message?.body)
                            .also { infoCache[reminder] = it }
                    }
                reminder.id to info
            }
        }

        /**
         * Cards whose icon has already moved along its line. Kept here so
         * that opening an SMS and coming back does not play it again.
         */
        val movedIcons: MutableSet<Long> = mutableSetOf()

        // NO retention sweep: Older is the complete history. The
        // v0.10.5 90-day auto-purge erased cards the user wanted to look
        // back at; rows now leave Older only via delete-forever/clear-older.

        fun setFilter(value: AlertFilter) {
            filter.value = value
        }

        /** Toggles the Older section; remembered only for the session. */
        fun togglePastExpanded() {
            pastExpanded.value = !pastExpanded.value
        }

        /** Dismiss and Mark paid: the card moves to the Older section (never deleted here). */
        fun dismiss(reminderId: Long) {
            viewModelScope.launch(ioDispatcher) {
                financeRepository.dismissReminder(reminderId, System.currentTimeMillis())
            }
        }

        /** Restores (un-dismisses) a card from the Older section. */
        fun restore(reminderId: Long) {
            viewModelScope.launch(ioDispatcher) { financeRepository.restoreReminder(reminderId) }
        }

        /** Permanently deletes a card from the Older section. */
        fun deleteForever(reminderId: Long) {
            viewModelScope.launch(ioDispatcher) { financeRepository.deleteReminderForever(reminderId) }
        }

        /** Bulk "clear older": permanently deletes the whole Older archive (confirmed in the UI). */
        fun clearOlder() {
            viewModelScope.launch(ioDispatcher) { financeRepository.clearOlderReminders(nowMs) }
        }

        /** Conversation target for the SMS behind [rawSmsId]; null when it was deleted. */
        suspend fun sourceMessageFor(rawSmsId: Long): MessageRef? =
            withContext(ioDispatcher) {
                SourceMessageResolver.resolve(messageLookup.byId(rawSmsId))
            }
    }
