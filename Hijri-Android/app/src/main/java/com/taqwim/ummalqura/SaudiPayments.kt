package com.taqwim.ummalqura

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

enum class PaymentKind(private val titleText: Bilingual) {
    SALARY(Bilingual("رواتب موظفي الدولة", "Government salaries")),
    HAFIZ(Bilingual("حافز (إعانة البحث عن عمل)", "Hafiz (job seeker allowance)")),
    CITIZEN(Bilingual("حساب المواطن", "Citizen Account")),
    PENSION(Bilingual("معاش التقاعد المدني والعسكري", "Civil and military pensions")),
    INSURANCE(Bilingual("معاش التأمينات الاجتماعية", "Social insurance pensions")),
    SANED(Bilingual("ساند", "Saned")),
    DISABILITY(Bilingual("التأهيل الشامل", "Comprehensive Rehabilitation")),
    SOCIAL_SECURITY(Bilingual("الضمان الاجتماعي المطوّر", "Developed Social Security")),
    HOUSING(Bilingual("الدعم السكني", "Housing support")),;

    val title: String get() = titleText.text

}

data class ScheduledPayment(val kind: PaymentKind, val month: YearMonth, val date: LocalDate,
    val estimated: Boolean) {
    val label: String get() = "${kind.title} • ${domain(Cal.GREG_MONTHS[month.monthValue - 1])}" +
        if (estimated) tr(" (متوقع)", " (estimated)") else ""
}

/** Recurring dates. Exceptional public-holiday changes require an announced schedule.
 * HRDF: hrdf.org.sa/en/about/fund-policies-and-strategy/service-level-agreement
 * Citizen Account: standard 10th, Friday -> Thursday, Saturday -> Sunday.
 * GOSI: 1st, advanced to the last working day for a weekend.
 * Only the bundled Ministry of Finance salary schedule is marked confirmed.
 */
object SaudiPayments {
    fun forMonth(kind: PaymentKind, month: YearMonth): ScheduledPayment {
        val date = when (kind) {
            PaymentKind.SALARY -> SaudiPayroll.dateForMonth(month.year, month.monthValue)
            PaymentKind.HAFIZ -> adjustWeekend(month.atDay(5), false)
            PaymentKind.CITIZEN -> adjustWeekend(month.atDay(10), false)
            PaymentKind.PENSION, PaymentKind.INSURANCE, PaymentKind.SANED -> adjustWeekend(month.atDay(1), true)
            PaymentKind.DISABILITY -> nextWorkingDay(month.atDay(26))
            PaymentKind.SOCIAL_SECURITY -> adjustWeekend(month.atDay(1), false)
            PaymentKind.HOUSING -> nextWorkingDay(month.atDay(24))
        }
        return ScheduledPayment(kind, month, date,
            kind != PaymentKind.SALARY || !SaudiPayroll.hasPublishedSchedule(month.year))
    }

    // Support payments are estimated; exceptional dates require the issuer's announcement.
    private fun nextWorkingDay(date: LocalDate): LocalDate = when(date.dayOfWeek) {
        DayOfWeek.FRIDAY -> date.plusDays(2)
        DayOfWeek.SATURDAY -> date.plusDays(1)
        else -> date
    }

    private fun adjustWeekend(date: LocalDate, advanceSaturday: Boolean): LocalDate = when (date.dayOfWeek) {
        DayOfWeek.FRIDAY -> date.minusDays(1)
        DayOfWeek.SATURDAY -> if (advanceSaturday) date.minusDays(2) else date.plusDays(1)
        else -> date
    }

    /** Include today's payment, including next month's pension paid in this month. */
    fun next(from: LocalDate, kind: PaymentKind): ScheduledPayment {
        val month = YearMonth.from(from)
        return (0L..2L).asSequence().map { forMonth(kind, month.plusMonths(it)) }
            .first { it.date >= from }
    }
}

/** Company pay dates are user supplied; no public official date is assumed. */
enum class CompanyPay(private val titleText: Bilingual) { ARAMCO(Bilingual("رواتب أرامكو", "Aramco salaries")), SABIC(Bilingual("رواتب سابك", "SABIC salaries"));

    val title: String get() = titleText.text

}
enum class PayWeekend(private val titleText: Bilingual) {
    NONE(Bilingual("دون تعديل", "No adjustment")), PREVIOUS(Bilingual("تقديم إلى الخميس", "Move to Thursday")), NEXT(Bilingual("تأخير إلى الأحد", "Move to Sunday"));

    val title: String get() = titleText.text

}
object CustomPayroll {
    fun next(from: LocalDate,day: Int,weekend: PayWeekend): LocalDate {
        require(day in 1..31)
        // A delayed month-end payment can fall in the following month.
        return (-1L..2L).map { offset ->
            val month=YearMonth.from(from).plusMonths(offset)
            val date=month.atDay(minOf(day,month.lengthOfMonth()))
            when(date.dayOfWeek) {
                DayOfWeek.FRIDAY -> when(weekend) {PayWeekend.NONE->date;PayWeekend.PREVIOUS->date.minusDays(1);PayWeekend.NEXT->date.plusDays(2)}
                DayOfWeek.SATURDAY -> when(weekend) {PayWeekend.NONE->date;PayWeekend.PREVIOUS->date.minusDays(2);PayWeekend.NEXT->date.plusDays(1)}
                else -> date
            }
        }.first {it>=from}
    }
}
