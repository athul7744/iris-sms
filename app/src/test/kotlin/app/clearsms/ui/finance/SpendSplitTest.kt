package app.clearsms.ui.finance

import app.clearsms.data.db.TransactionEntity
import app.clearsms.domain.model.MerchantCategory
import app.clearsms.domain.model.TransactionType
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.YearMonth
import java.util.Locale

class SpendSplitTest {
    private fun tx(
        amount: Double,
        category: MerchantCategory,
        type: TransactionType = TransactionType.DEBIT,
        currency: String = "INR",
    ) = TransactionEntity(
        id = nextId++,
        amount = amount,
        currency = currency,
        type = type,
        accountNumber = "1234",
        bankName = "Bank",
        timestamp = 0,
        category = category,
        rawSmsId = 0,
    )

    private var nextId = 1L

    @Test
    fun `parts are largest first with Other last, and empty parts are left out`() {
        val split =
            SpendSplit.of(
                listOf(
                    tx(900.0, MerchantCategory.HOSPITAL),
                    tx(100.0, MerchantCategory.FOOD),
                    tx(200.0, MerchantCategory.UTILITY_BILL),
                    tx(50.0, MerchantCategory.RECHARGE),
                    tx(5_000.0, MerchantCategory.SHOPPING, TransactionType.CREDIT),
                ),
            )

        assertThat(split)
            .containsExactly(
                SpendShare(SpendGroup.BILLS, 250.0),
                SpendShare(SpendGroup.FOOD, 100.0),
                SpendShare(SpendGroup.OTHER, 900.0),
            ).inOrder()
    }

    @Test
    fun `the split adds up to the money spent and skips what the total skips`() {
        val totals =
            MonthSummary.compute(
                listOf(
                    tx(300.0, MerchantCategory.FOOD),
                    tx(120.0, MerchantCategory.TRANSPORTATION),
                    tx(9_000.0, MerchantCategory.TRANSFER),
                    tx(40.0, MerchantCategory.FOOD, currency = "USD"),
                ),
                MonthSummary.cardIdentity(emptyList()),
            )

        assertThat(totals.debits).isEqualTo(420.0)
        assertThat(totals.spending.sumOf { it.amount }).isEqualTo(totals.debits)
        assertThat(totals.spending.map { it.group }).containsExactly(SpendGroup.FOOD, SpendGroup.TRAVEL).inOrder()
    }

    @Test
    fun `the month title names the year only outside the current one`() {
        val current = YearMonth.of(2026, 1)
        assertThat(monthTitle(current, current, Locale.ENGLISH)).isEqualTo("January")
        assertThat(monthTitle(YearMonth.of(2025, 12), current, Locale.ENGLISH)).isEqualTo("December 2025")
        assertThat(monthTitle(current, current, Locale.forLanguageTag("ru"))).isEqualTo("Январь")
        assertThat(monthTitle(current, current, Locale.forLanguageTag("es"))).isEqualTo("Enero")
    }
}
