package app.clearsms.ui.alerts

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import app.clearsms.data.db.AccountEntity
import app.clearsms.data.db.MessageEntity
import app.clearsms.data.db.ReminderEntity
import app.clearsms.data.db.TransactionEntity
import app.clearsms.data.repository.FinanceRepository
import app.clearsms.domain.model.Category
import app.clearsms.domain.model.CurrencyCatalog
import app.clearsms.domain.model.MoneyFormat
import app.clearsms.domain.model.ReminderType
import app.clearsms.domain.parser.DeliveryStep
import app.clearsms.domain.parser.DueDetails
import app.clearsms.domain.parser.DueInfo
import app.clearsms.domain.parser.DueKind
import app.clearsms.testing.FakeSettingsRepository
import app.clearsms.ui.finance.MessageLookup
import app.clearsms.ui.finance.MessageRef
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class AlertsViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun reminder(id: Long) =
        ReminderEntity(
            id = id,
            type = ReminderType.CREDIT_CARD,
            dueDate = 1_000L,
            accountLast4 = "1234",
            bankName = "IDFC FIRST",
            rawSmsId = id * 10,
            createdAt = id,
        )

    private fun viewModel(
        repository: FakeFinanceRepository = FakeFinanceRepository(past = listOf(reminder(1), reminder(2))),
        messages: Map<Long, MessageEntity> = emptyMap(),
        settings: FakeSettingsRepository = FakeSettingsRepository(),
    ): AlertsViewModel =
        AlertsViewModel(
            financeRepository = repository,
            settingsRepository = settings,
            messageLookup = MessageLookup { id -> messages[id] },
            ioDispatcher = dispatcher,
        )

    @Test
    fun `older section is collapsed by default and toggles`() =
        runTest {
            val vm = viewModel()

            vm.uiState.test {
                var state = awaitItem()
                if (!state.loaded) state = awaitItem()
                assertThat(state.pastExpanded).isFalse()
                assertThat(state.past).hasSize(2)

                vm.togglePastExpanded()
                assertThat(awaitItem().pastExpanded).isTrue()

                vm.togglePastExpanded()
                assertThat(awaitItem().pastExpanded).isFalse()
                cancelAndIgnoreRemainingEvents()
            }
        }

    // --- Pill visibility (shared PillConfig mechanism) -----------------------

    private fun emi(id: Long) = reminder(id).copy(type = ReminderType.EMI)

    private suspend fun ReceiveTurbine<AlertsUiState>.loaded(): AlertsUiState {
        var state = awaitItem()
        while (!state.loaded) state = awaitItem()
        return state
    }

    @Test
    fun `hidden pills leave the row - in order - and all hidden removes the row`() =
        runTest {
            val settings = FakeSettingsRepository()
            settings.alertsHiddenPills.value = setOf(AlertFilter.EMI, AlertFilter.TRAVEL)
            val vm = viewModel(settings = settings)

            vm.uiState.test {
                val state = loaded()
                assertThat(state.pills.visible).isEqualTo(AlertFilter.entries - AlertFilter.EMI - AlertFilter.TRAVEL)
                assertThat(state.pills.showsRow).isTrue()

                settings.alertsHiddenPills.value = AlertFilter.entries.toSet()
                val none = awaitItem()
                assertThat(none.pills.visible).isEmpty()
                assertThat(none.pills.showsRow).isFalse()
                // No row, no filter: the list is the unfiltered view.
                assertThat(none.filter).isEqualTo(AlertFilter.ALL)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `hiding the selected pill drops the filter back to ALL, and un-hiding restores it`() =
        runTest {
            val settings = FakeSettingsRepository()
            val repository = FakeFinanceRepository(upcoming = listOf(reminder(1), emi(2)))
            val vm = viewModel(repository = repository, settings = settings)

            vm.uiState.test {
                loaded()
                vm.setFilter(AlertFilter.EMI)
                val filtered = awaitItem()
                assertThat(filtered.filter).isEqualTo(AlertFilter.EMI)
                assertThat(filtered.upcoming.map { it.id }).containsExactly(2L)

                settings.alertsHiddenPills.value = setOf(AlertFilter.EMI)
                val guarded = awaitItem()
                assertThat(guarded.filter).isEqualTo(AlertFilter.ALL)
                assertThat(guarded.upcoming.map { it.id }).containsExactly(1L, 2L)
                assertThat(guarded.pills.visible).doesNotContain(AlertFilter.EMI)

                // The raw selection was kept: showing the pill again restores it.
                settings.alertsHiddenPills.value = emptySet()
                val restored = awaitItem()
                assertThat(restored.filter).isEqualTo(AlertFilter.EMI)
                assertThat(restored.upcoming.map { it.id }).containsExactly(2L)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `hiding the ALL chip keeps the unfiltered view - nothing is silently filtered`() =
        runTest {
            val settings = FakeSettingsRepository()
            settings.alertsHiddenPills.value = setOf(AlertFilter.ALL)
            val repository = FakeFinanceRepository(upcoming = listOf(reminder(1), emi(2)))
            val vm = viewModel(repository = repository, settings = settings)

            vm.uiState.test {
                val state = loaded()
                assertThat(state.filter).isEqualTo(AlertFilter.ALL)
                assertThat(state.upcoming).hasSize(2)
                assertThat(state.pills.visible.first()).isEqualTo(AlertFilter.CREDIT_CARDS)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `source message resolves to thread and message id`() =
        runTest {
            val message =
                MessageEntity(
                    id = 10,
                    threadId = 3,
                    sender = "VM-IDFCFB",
                    normalizedSender = "IDFCFB",
                    body = "bill",
                    timestamp = 1L,
                    category = Category.IMPORTANT,
                )
            val vm = viewModel(messages = mapOf(10L to message))

            assertThat(vm.sourceMessageFor(10L)).isEqualTo(MessageRef(threadId = 3, messageId = 10))
        }

    @Test
    fun `deleted source message resolves to null`() =
        runTest {
            assertThat(viewModel().sourceMessageFor(999L)).isNull()
        }

    @Test
    fun `dismiss restore and delete route to the repository as flag operations`() =
        runTest {
            val repository = FakeFinanceRepository()
            val vm = viewModel(repository)

            vm.dismiss(7L)
            advanceUntilIdle()
            assertThat(repository.dismissed).containsExactly(7L)

            vm.restore(7L)
            advanceUntilIdle()
            assertThat(repository.restored).containsExactly(7L)

            vm.deleteForever(8L)
            advanceUntilIdle()
            assertThat(repository.deletedForever).containsExactly(8L)
        }

    @Test
    fun `opening the tab never clears history - clear older is explicit`() =
        runTest {
            val repository = FakeFinanceRepository()

            val vm = viewModel(repository)
            advanceUntilIdle()
            // Regression for the v0.10.5 90-day auto-purge: nothing is
            // deleted just by opening the screen.
            assertThat(repository.clearOlderCount).isEqualTo(0)

            vm.clearOlder()
            advanceUntilIdle()
            assertThat(repository.clearOlderCount).isEqualTo(1)
        }

    private fun typed(
        id: Long,
        type: ReminderType,
    ) = reminder(id).copy(type = type)

    @Test
    fun `selected pill filters both active and older lists`() =
        runTest {
            val vm =
                viewModel(
                    FakeFinanceRepository(
                        upcoming =
                            listOf(
                                typed(1, ReminderType.INSURANCE),
                                typed(2, ReminderType.CREDIT_CARD),
                            ),
                        past =
                            listOf(
                                typed(3, ReminderType.INSURANCE),
                                typed(4, ReminderType.OTHER),
                            ),
                    ),
                )

            vm.uiState.test {
                var state = awaitItem()
                if (!state.loaded) state = awaitItem()
                assertThat(state.upcoming).hasSize(2)
                assertThat(state.past).hasSize(2)

                vm.setFilter(AlertFilter.INSURANCE)
                state = awaitItem()
                assertThat(state.upcoming.map { it.id }).containsExactly(1L)
                assertThat(state.past.map { it.id }).containsExactly(3L)

                vm.setFilter(AlertFilter.BILL)
                state = awaitItem()
                assertThat(state.upcoming).isEmpty()
                assertThat(state.past.map { it.id }).containsExactly(4L)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `lists split into late, dated, undated and older`() =
        runTest {
            fun due(
                id: Long,
                days: Long,
                type: ReminderType = ReminderType.CREDIT_CARD,
                dismissedAt: Long? = null,
            ) = reminder(id).copy(
                type = type,
                dismissedAt = dismissedAt,
                dueDate =
                    LocalDate
                        .now()
                        .plusDays(days)
                        .atStartOfDay(ZoneId.systemDefault())
                        .toInstant()
                        .toEpochMilli(),
            )
            val repository =
                FakeFinanceRepository(
                    upcoming = listOf(due(1, 0), due(2, 3), reminder(3).copy(dueDate = null)),
                    past =
                        listOf(
                            due(4, -1),
                            due(5, -7),
                            due(6, -8),
                            due(7, -2, dismissedAt = 5L),
                            due(8, -2, ReminderType.DELIVERY),
                            due(9, -2, ReminderType.EMI),
                        ),
                )
            val vm = viewModel(repository)

            vm.uiState.test {
                val state = loaded()
                assertThat(state.overdue.map { it.id }).containsExactly(5L, 4L).inOrder()
                assertThat(state.timeline.map { it.reminder.id }).containsExactly(5L, 4L, 1L, 2L).inOrder()
                assertThat(state.timeline.map { it.day.toEpochDay() - state.today.toEpochDay() })
                    .containsExactly(-7L, -1L, 0L, 3L)
                    .inOrder()
                assertThat(state.undated.map { it.id }).containsExactly(3L)
                assertThat(state.past.map { it.id }).containsExactly(6L, 7L, 8L, 9L).inOrder()

                // "Clear older" ignores the pill, so its count does too.
                vm.setFilter(AlertFilter.EMI)
                advanceUntilIdle()
                val filtered = expectMostRecentItem()
                assertThat(filtered.past).hasSize(1)
                assertThat(filtered.pastTotal).isEqualTo(4)
                cancelAndIgnoreRemainingEvents()
            }
        }

    private val today = LocalDate.of(2027, 1, 1)

    private fun bill(
        id: Long,
        days: Long?,
        total: Double?,
        type: ReminderType = ReminderType.OTHER,
    ) = reminder(id).copy(
        type = type,
        totalDue = total,
        dueDate =
            days?.let {
                today
                    .plusDays(it)
                    .atStartOfDay(ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli()
            },
    )

    private fun rupees(amount: Double) = MoneyFormat.format(amount, CurrencyCatalog.INR_CODE)

    @Test
    fun `a day is named once, on its first card`() {
        val entries = dueTimeline(listOf(bill(1, -2, 10.0), bill(2, 4, 10.0), bill(3, 4, 10.0), bill(4, null, 10.0)))

        assertThat(entries.map { it.reminder.id }).containsExactly(1L, 2L, 3L).inOrder()
        assertThat(entries.map { it.opensDay }).containsExactly(true, true, false).inOrder()
    }

    @Test
    fun `within a day, cards follow the clock after those with no time`() {
        fun at(hour: Int) = DueInfo(DueKind.APPOINTMENT, DueDetails(time = LocalTime.of(hour, 15)))
        val reminders = listOf(bill(1, 4, 10.0), bill(2, 4, 10.0), bill(3, 4, 10.0), bill(4, 2, 10.0))

        val entries = dueTimeline(reminders, mapOf(1L to at(18), 2L to at(16), 4L to at(20)))

        assertThat(entries.map { it.reminder.id }).containsExactly(4L, 3L, 2L, 1L).inOrder()
    }

    @Test
    fun `the amount to pay adds late and coming bills, never parcels or journeys`() {
        val reminders =
            listOf(
                bill(1, -2, 1_450.0),
                bill(2, 6, 2_150.0),
                bill(3, null, 100.0),
                bill(4, 9, null),
                bill(5, 10, 999.0, ReminderType.DELIVERY),
                bill(6, 11, 999.0, ReminderType.TRAVEL),
            )

        assertThat(amountToPay(reminders, today)).isEqualTo(ToPay(rupees(3_700.0), today.plusDays(6)))
    }

    @Test
    fun `nothing owed shows no amount, and an unknown day names none`() {
        assertThat(amountToPay(listOf(bill(1, 2, null), bill(2, 1, 5.0, ReminderType.DELIVERY)), today)).isNull()
        assertThat(amountToPay(listOf(bill(1, null, 100.0)), today)).isEqualTo(ToPay(rupees(100.0), by = null))
        // Late bills alone keep their day; beside an undated one the sum is not all late.
        assertThat(amountToPay(listOf(bill(1, -2, 100.0)), today)).isEqualTo(ToPay(rupees(100.0), today.minusDays(2)))
        assertThat(amountToPay(listOf(bill(1, -2, 100.0), bill(2, null, 50.0)), today))
            .isEqualTo(ToPay(rupees(150.0), by = null))
    }

    private fun sms(
        id: Long,
        body: String,
    ) = MessageEntity(
        id = id,
        threadId = 1,
        sender = "VM-SAMPLE",
        normalizedSender = "SAMPLE",
        body = body,
        timestamp = 1L,
        category = Category.IMPORTANT,
    )

    @Test
    fun `live cards read their message, older ones do not`() =
        runTest {
            val asked = mutableListOf<Long>()
            val messages =
                mapOf(
                    10L to sms(10, "Your parcel AWB12345 is out for delivery today"),
                    30L to sms(30, "Your parcel AWB99999 has been shipped"),
                )
            val vm =
                AlertsViewModel(
                    financeRepository =
                        FakeFinanceRepository(
                            upcoming = listOf(typed(1, ReminderType.DELIVERY), typed(2, ReminderType.CREDIT_CARD)),
                            past = listOf(typed(3, ReminderType.DELIVERY)),
                        ),
                    settingsRepository = FakeSettingsRepository(),
                    messageLookup =
                        MessageLookup { id ->
                            asked += id
                            messages[id]
                        },
                    ioDispatcher = dispatcher,
                )

            vm.uiState.test {
                val state = loaded()
                assertThat(state.info.keys).containsExactly(1L, 2L)
                assertThat(state.info[1L]?.details?.step).isEqualTo(DeliveryStep.OUT_FOR_DELIVERY)
                assertThat(state.info[2L]?.kind).isEqualTo(DueKind.CARD_BILL)

                // Another pill shows the same cards again: nothing is read twice.
                vm.setFilter(AlertFilter.DELIVERY)
                awaitItem()
                assertThat(asked).containsExactly(10L)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `the page says nothing is due only without a filter and with no live card`() {
        assertThat(AlertsUiState(past = listOf(reminder(1))).nothingDue).isTrue()
        assertThat(AlertsUiState(past = listOf(reminder(1)), filter = AlertFilter.EMI).nothingDue).isFalse()
        assertThat(AlertsUiState(upcoming = listOf(reminder(1))).nothingDue).isFalse()
        assertThat(AlertsUiState(overdue = listOf(reminder(1))).nothingDue).isFalse()
    }

    @Test
    fun `filters are offered only when the page holds more than one kind`() =
        runTest {
            val vm =
                viewModel(
                    FakeFinanceRepository(
                        upcoming = listOf(typed(1, ReminderType.EMI)),
                        past = listOf(typed(2, ReminderType.DEPOSIT)),
                    ),
                )

            vm.uiState.test {
                assertThat(loaded().filterable).isFalse()

                // Unfolding Older puts a second kind on the page.
                vm.togglePastExpanded()
                assertThat(awaitItem().filterable).isTrue()
                vm.togglePastExpanded()
                assertThat(awaitItem().filterable).isFalse()

                // An active filter always keeps its pill, or nothing could clear it.
                vm.setFilter(AlertFilter.EMI)
                assertThat(awaitItem().filterable).isTrue()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `pill counts reflect all reminders regardless of active filter`() =
        runTest {
            val vm =
                viewModel(
                    FakeFinanceRepository(
                        upcoming = listOf(typed(1, ReminderType.SUBSCRIPTION)),
                        past = listOf(typed(2, ReminderType.DEPOSIT), typed(3, ReminderType.DEPOSIT)),
                    ),
                )

            vm.uiState.test {
                var state = awaitItem()
                if (!state.loaded) state = awaitItem()
                assertThat(state.counts[AlertFilter.ALL]).isEqualTo(3)
                assertThat(state.counts[AlertFilter.SUBSCRIPTION]).isEqualTo(1)
                assertThat(state.counts[AlertFilter.DEPOSIT]).isEqualTo(2)

                vm.setFilter(AlertFilter.DEPOSIT)
                state = awaitItem()
                // Counts stay global so the badges do not collapse to the
                // filtered subset.
                assertThat(state.counts[AlertFilter.ALL]).isEqualTo(3)
                assertThat(state.counts[AlertFilter.SUBSCRIPTION]).isEqualTo(1)
                cancelAndIgnoreRemainingEvents()
            }
        }
}

private class FakeFinanceRepository(
    private val upcoming: List<ReminderEntity> = emptyList(),
    private val past: List<ReminderEntity> = emptyList(),
) : FinanceRepository {
    val dismissed = mutableListOf<Long>()
    val restored = mutableListOf<Long>()
    val deletedForever = mutableListOf<Long>()
    var clearOlderCount = 0

    override fun observeTransactions(): Flow<List<TransactionEntity>> = flowOf(emptyList())

    override fun observeLatestTransactions(limit: Int): Flow<List<TransactionEntity>> = flowOf(emptyList())

    override fun observeTransactionsByAccount(
        accountNumber: String,
        bankName: String,
    ): Flow<List<TransactionEntity>> = flowOf(emptyList())

    override fun observeTransactionsByAccount(
        accountNumber: String,
        bankName: String,
        limit: Int,
    ): Flow<List<TransactionEntity>> = flowOf(emptyList())

    override suspend fun latestTransactionForAccount(
        accountNumber: String,
        bankName: String,
    ): TransactionEntity? = null

    override fun observeAccounts(): Flow<List<AccountEntity>> = flowOf(emptyList())

    override fun observeReminders(): Flow<List<ReminderEntity>> = flowOf(upcoming)

    override fun observeUpcomingReminders(nowMs: Long): Flow<List<ReminderEntity>> = flowOf(upcoming)

    override fun observePastReminders(nowMs: Long): Flow<List<ReminderEntity>> = flowOf(past)

    override suspend fun dismissReminder(
        reminderId: Long,
        dismissedAt: Long,
    ) {
        dismissed += reminderId
    }

    override suspend fun restoreReminder(reminderId: Long) {
        restored += reminderId
    }

    override suspend fun deleteReminderForever(reminderId: Long) {
        deletedForever += reminderId
    }

    override suspend fun clearOlderReminders(nowMs: Long): Int {
        clearOlderCount++
        return 0
    }

    override suspend fun addNote(
        transactionId: Long,
        note: String?,
    ) = Unit
}
