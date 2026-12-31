package app.clearsms.ui.finance

import androidx.lifecycle.SavedStateHandle
import app.clearsms.R
import app.clearsms.data.db.AccountEntity
import app.clearsms.data.db.ReminderEntity
import app.clearsms.data.db.TransactionEntity
import app.clearsms.domain.model.AccountType
import app.clearsms.domain.model.MerchantCategory
import app.clearsms.domain.model.ReminderType
import app.clearsms.domain.model.TransactionType
import app.clearsms.testing.FakeSettingsRepository
import app.clearsms.ui.common.RelativeTime
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

/** An account's statement by day, its main figure, and a card's next bill. */
@OptIn(ExperimentalCoroutinesApi::class)
class AccountStatementTest {
    private val dispatcher = StandardTestDispatcher()
    private val day = LocalDate.of(2026, 3, 10)

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun at(
        date: LocalDate,
        hour: Int,
    ): Long =
        date
            .atTime(hour, 0)
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()

    private fun tx(
        id: Long,
        amount: Double,
        timestamp: Long,
        type: TransactionType = TransactionType.DEBIT,
        currency: String = "INR",
        balance: Double? = null,
        merchant: String? = null,
        category: MerchantCategory = MerchantCategory.OTHER,
    ) = TransactionEntity(
        id = id,
        amount = amount,
        currency = currency,
        type = type,
        merchantName = merchant,
        accountNumber = "4421",
        bankName = "Northbank",
        timestamp = timestamp,
        balance = balance,
        category = category,
        rawSmsId = id,
    )

    private fun account(
        updated: Long,
        type: AccountType = AccountType.SAVINGS,
        balance: Double? = 100.0,
        limit: Double? = null,
    ) = AccountEntity(
        accountNumber = "4421",
        bankName = "Northbank",
        type = type,
        lastKnownBalance = balance,
        availableLimit = limit,
        lastUpdated = updated,
    )

    private fun viewModel(repository: FakeAccountFinanceRepository) =
        AccountDetailViewModel(
            savedStateHandle = SavedStateHandle(mapOf("accountNumber" to "4421", "bank" to "Northbank")),
            financeRepository = repository,
            settingsRepository = FakeSettingsRepository(),
            messageLookup = { null },
            balanceVisibility = BalanceVisibility(),
            ioDispatcher = dispatcher,
        )

    @Test
    fun `days come newest first with their own out and in`() =
        runTest(dispatcher) {
            val repository = FakeAccountFinanceRepository()
            repository.transactions.value =
                listOf(
                    tx(1, 230.0, at(day, 13)),
                    tx(2, 900.0, at(day, 9), TransactionType.CREDIT),
                    tx(3, 5.0, at(day, 8), currency = "USD"),
                    tx(4, 460.0, at(day.minusDays(1), 18)),
                )
            val vm = viewModel(repository)
            val collector = launch { vm.uiState.collect {} }

            val days = vm.uiState.first { it.loaded }.groups
            assertThat(days.map { it.date }).containsExactly(day, day.minusDays(1)).inOrder()
            assertThat(days[0].transactions.map { it.id }).containsExactly(1L, 2L, 3L).inOrder()
            assertThat(days[0].debits).isEqualTo(230.0)
            assertThat(days[0].credits).isEqualTo(900.0)
            assertThat(days[0].otherCurrencyCount).isEqualTo(1)

            vm.setFilter(TxFilter.CREDITED)
            val credited =
                vm.uiState
                    .first { it.filter == TxFilter.CREDITED }
                    .groups
                    .single()
            assertThat(credited.transactions.map { it.id }).containsExactly(2L)
            assertThat(credited.debits).isEqualTo(0.0)
            collector.cancel()
        }

    @Test
    fun `a day cut by the page still shows its whole total`() =
        runTest(dispatcher) {
            val repository = FakeAccountFinanceRepository()
            repository.transactions.value = List(TransactionPaging.PAGE_SIZE + 5) { tx(it + 1L, 10.0, at(day, 12)) }
            val vm = viewModel(repository)
            val collector = launch { vm.uiState.collect {} }

            val only =
                vm.uiState
                    .first { it.loaded }
                    .groups
                    .single()
            assertThat(only.transactions).hasSize(TransactionPaging.PAGE_SIZE)
            assertThat(only.debits).isEqualTo((TransactionPaging.PAGE_SIZE + 5) * 10.0)
            collector.cancel()
        }

    @Test
    fun `a balance is dated by the message that gave it, not by a later payment`() {
        val rows = listOf(tx(1, 20.0, at(day, 13)), tx(2, 30.0, at(day, 9), balance = 100.0))
        assertThat(AccountFigure.of(account(updated = at(day, 13)), rows)?.asOf).isEqualTo(at(day, 9))
        // A balance message after every payment.
        assertThat(AccountFigure.of(account(updated = at(day, 15)), rows)?.asOf).isEqualTo(at(day, 15))
        // Nothing says when: no date is made up.
        assertThat(AccountFigure.of(account(updated = at(day, 13), balance = 70.0), rows)?.asOf).isNull()
        assertThat(AccountFigure.of(account(updated = at(day, 13), balance = null), rows)).isNull()
    }

    @Test
    fun `a card's figure is its limit, never a balance`() {
        val figure = AccountFigure.of(account(at(day, 9), AccountType.CREDIT_CARD, limit = 5_000.0), emptyList())
        assertThat(figure?.label).isEqualTo(R.string.finance_available_limit)
        assertThat(figure?.amount).isEqualTo(5_000.0)
    }

    @Test
    fun `a card shows its nearest bill and never another bank's`() {
        val card = account(at(day, 9), AccountType.CREDIT_CARD)

        fun bill(
            due: LocalDate?,
            total: Double? = 500.0,
            bank: String? = "Northbank",
            dismissed: Long? = null,
        ) = ReminderEntity(
            type = ReminderType.CREDIT_CARD,
            dueDate = due?.let { at(it, 0) },
            totalDue = total,
            accountLast4 = "4421",
            bankName = bank,
            rawSmsId = 1,
            createdAt = 0,
            dismissedAt = dismissed,
        )
        val bills =
            listOf(
                bill(day.plusDays(9), total = 900.0),
                bill(day.plusDays(4)),
                bill(day.minusDays(1), total = 1.0),
                bill(day, total = null),
                bill(day, total = 2.0, bank = "Otherbank"),
                bill(day, total = 3.0, dismissed = 1L),
                bill(null, total = 4.0),
            )
        assertThat(CreditCardFigures.nextDue(card, bills, at(day, 0))).isEqualTo(CardDue(500.0, at(day.plusDays(4), 0)))
        assertThat(CreditCardFigures.nextDue(card, emptyList(), at(day, 0))).isNull()
    }

    @Test
    fun `a day is named by word, then by date, with the year only outside this one`() {
        val strings = RelativeTime.Strings("Today", "Yesterday", Locale.ENGLISH, is24Hour = true)
        assertThat(dayTitle(day, day, strings)).isEqualTo("Today")
        assertThat(dayTitle(day.minusDays(1), day, strings)).isEqualTo("Yesterday")
        assertThat(dayTitle(LocalDate.of(2026, 1, 2), day, strings)).isEqualTo("2 January")
        assertThat(dayTitle(LocalDate.of(2025, 12, 28), day, strings)).isEqualTo("28 December 2025")
    }

    @Test
    fun `a row names only a kind the app knows`() {
        assertThat(transactionCategoryLabel(tx(1, 1.0, 0))).isNull()
        assertThat(transactionCategoryLabel(tx(1, 1.0, 0, category = MerchantCategory.TRANSFER))).isEqualTo(R.string.category_transfer)
        assertThat(transactionCategoryLabel(tx(1, 1.0, 0, merchant = "Mobile recharge"))).isEqualTo(R.string.category_recharge)
    }
}
