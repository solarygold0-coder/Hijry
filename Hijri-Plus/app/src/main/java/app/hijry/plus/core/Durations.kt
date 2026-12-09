package app.hijry.plus.core

import java.time.LocalDate
import java.time.Period
import java.time.temporal.ChronoUnit

/** Years, months and days between two dates, counted in one calendar. */
data class Span(val years: Int, val months: Int, val days: Int)

data class Duration(val totalDays: Long, val hijri: Span, val gregorian: Span)

object Durations {
    fun between(calendar: UmmAlQura, a: LocalDate, b: LocalDate): Duration {
        val start = minOf(a, b)
        val end = maxOf(a, b)
        val p = Period.between(start, end)
        return Duration(
            totalDays = ChronoUnit.DAYS.between(start, end),
            hijri = hijriSpan(calendar, start, end),
            gregorian = Span(p.years, p.months, p.days),
        )
    }

    private fun hijriSpan(calendar: UmmAlQura, start: LocalDate, end: LocalDate): Span {
        val s = calendar.toHijri(start)
        val e = calendar.toHijri(end)
        var months = (e.year - s.year) * 12 + e.month - s.month
        if (e.day < s.day) months--
        var anchor = calendar.toGregorian(calendar.plusMonths(s, months))
        // A short month can push the anchor past the end; step back one month when it does.
        while (anchor.isAfter(end)) {
            months--
            anchor = calendar.toGregorian(calendar.plusMonths(s, months))
        }
        return Span(months / 12, months % 12, ChronoUnit.DAYS.between(anchor, end).toInt())
    }
}
