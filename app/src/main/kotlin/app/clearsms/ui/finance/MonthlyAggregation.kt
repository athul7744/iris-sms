package app.clearsms.ui.finance

import app.clearsms.data.db.TransactionEntity
import app.clearsms.domain.model.CurrencyCatalog
import app.clearsms.domain.model.TransactionType
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * One month's debit/credit totals for the hand-rolled bar chart - in ONE
 * [currency]; rows in any other currency are counted in
 * [otherCurrencyCount] and never added to the bars.
 */
data class MonthlyTotals(
    val month: YearMonth,
    val debits: Double,
    val credits: Double,
    val currency: String = CurrencyCatalog.INR_CODE,
    val otherCurrencyCount: Int = 0,
) {
    /** "Jun" - the bar's axis label, with the month name in [locale] (the display locale). */
    fun label(locale: Locale): String = month.format(MONTH_FORMAT.withLocale(locale))

    /** "June 2026" - used by the selection details row and bar accessibility labels. */
    fun fullLabel(locale: Locale): String = month.format(FULL_MONTH_FORMAT.withLocale(locale))

    private companion object {
        // Patterns only: user-facing month names are rendered in the display
        // locale per call (withLocale), so they follow the app language.
        val MONTH_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM")
        val FULL_MONTH_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM yyyy")
    }
}

/** "December", or "December 2025" outside [current]'s year, in [locale]. */
internal fun monthTitle(
    month: YearMonth,
    current: YearMonth,
    locale: Locale,
): String {
    // Some Android versions give a number for the standalone name.
    val name =
        month.month.getDisplayName(TextStyle.FULL_STANDALONE, locale).takeUnless { it.first().isDigit() }
            ?: month.month.getDisplayName(TextStyle.FULL, locale)
    val title = name.replaceFirstChar { it.titlecase(locale) }
    return if (month.year == current.year) title else "$title ${month.year}"
}

/** Pure aggregation of transactions into month buckets. */
object MonthlyAggregation {
    /**
     * Totals for the last [months] calendar months ending at [endMonth],
     * oldest first; months with no transactions produce zero rows.
     */
    fun lastMonths(
        transactions: List<TransactionEntity>,
        months: Int,
        endMonth: YearMonth,
        zone: ZoneId = ZoneId.systemDefault(),
        /**
         * The currency the bars are drawn in - one axis, one currency. Defaults
         * to the dominant currency of [transactions] (see
         * [MonthSummary.dominantCurrency]); rows in any other currency are
         * counted per month, never summed.
         */
        currency: String = MonthSummary.dominantCurrency(transactions),
    ): List<MonthlyTotals> {
        val byMonth = transactions.groupBy { YearMonth.from(Instant.ofEpochMilli(it.timestamp).atZone(zone)) }
        return (months - 1 downTo 0).map { back ->
            val month = endMonth.minusMonths(back.toLong())
            val (txs, other) = byMonth[month].orEmpty().partition { it.currency == currency }
            MonthlyTotals(
                month = month,
                debits = txs.filter { it.type == TransactionType.DEBIT }.sumOf { it.amount },
                credits = txs.filter { it.type == TransactionType.CREDIT }.sumOf { it.amount },
                currency = currency,
                otherCurrencyCount = other.size,
            )
        }
    }

    /**
     * The last of the [count] months drawn as bars while [shown] is picked.
     * The window moves by whole pages, so the bars stay put while the user
     * steps inside one.
     */
    fun barWindowEnd(
        shown: YearMonth,
        current: YearMonth,
        count: Int,
    ): YearMonth {
        val back = ChronoUnit.MONTHS.between(shown, current).coerceAtLeast(0)
        return current.minusMonths(back / count * count)
    }

    /**
     * Net amount (credits − debits) across the [transactions] denominated in
     * [currency] (default: their dominant currency); other currencies are
     * never folded in.
     */
    fun net(
        transactions: List<TransactionEntity>,
        currency: String = MonthSummary.dominantCurrency(transactions),
    ): Double =
        transactions
            .filter { it.currency == currency }
            .sumOf { if (it.type == TransactionType.CREDIT) it.amount else -it.amount }
}
