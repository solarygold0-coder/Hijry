package com.taqwim.ummalqura

import java.time.DayOfWeek
import java.time.LocalDate

/** Ministry of Finance 2026 schedule, including the announced May exception.
 * https://www.mof.gov.sa/mediacenter/Payroll/Pages/2026.aspx
 * Other years use the standard weekend rule and are labelled as estimates.
 */
object SaudiPayroll {
    private val published2026 = listOf(27, 26, 26, 27, 24, 28, 27, 27, 27, 27, 26, 27)

    fun hasPublishedSchedule(year: Int): Boolean = year == 2026

    fun dateForMonth(year: Int, month: Int): LocalDate {
        require(month in 1..12)
        if (hasPublishedSchedule(year)) return LocalDate.of(year, month, published2026[month - 1])
        val date = LocalDate.of(year, month, 27)
        return when (date.dayOfWeek) {
            DayOfWeek.FRIDAY -> date.minusDays(1)
            DayOfWeek.SATURDAY -> date.plusDays(1)
            else -> date
        }
    }
}
