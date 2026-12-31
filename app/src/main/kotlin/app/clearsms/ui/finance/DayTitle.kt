package app.clearsms.ui.finance

import app.clearsms.ui.common.RelativeTime
import java.time.LocalDate
import java.time.format.DateTimeFormatter

// Patterns only: the locale that renders them is applied per call.
private val DAY = DateTimeFormatter.ofPattern("d MMMM")
private val DAY_WITH_YEAR = DateTimeFormatter.ofPattern("d MMMM yyyy")

/** "Today", "Yesterday", "28 December", or "28 December 2025" outside [today]'s year. */
internal fun dayTitle(
    date: LocalDate,
    today: LocalDate,
    strings: RelativeTime.Strings,
): String =
    when (date) {
        today -> strings.today
        today.minusDays(1) -> strings.yesterday
        else -> (if (date.year == today.year) DAY else DAY_WITH_YEAR).withLocale(strings.locale).format(date)
    }
