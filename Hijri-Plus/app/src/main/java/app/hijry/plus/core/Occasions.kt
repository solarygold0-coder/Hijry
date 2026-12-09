package app.hijry.plus.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.MonthDay

enum class OccasionKind(val label: String) { RELIGIOUS("دينية"), NATIONAL("وطنية") }

sealed interface Rule {
    /** A fixed day of a Hijri month. */
    data class Hijri(val month: Int, val day: Int) : Rule
    /** A fixed day of a Gregorian month. */
    data class Gregorian(val month: Int, val day: Int) : Rule
}

data class Occasion(
    val id: String,
    val name: String,
    val kind: OccasionKind,
    val rule: Rule,
    val days: Int = 1,
    val about: String,
)

/** One year's instance of an occasion: [start] and the inclusive [end]. */
data class OccasionDate(val occasion: Occasion, val start: LocalDate) {
    val end: LocalDate get() = start.plusDays(occasion.days - 1L)
    fun covers(date: LocalDate) = !date.isBefore(start) && !date.isAfter(end)
}

object Occasions {
    val all: List<Occasion> = listOf(
        Occasion("hijri_new_year", "رأس السنة الهجرية", OccasionKind.RELIGIOUS, Rule.Hijri(1, 1), about = "أول أيام شهر محرم"),
        Occasion("ashura", "يوم عاشوراء", OccasionKind.RELIGIOUS, Rule.Hijri(1, 10), about = "يُستحب صيامه مع يوم قبله أو بعده"),
        Occasion("ramadan", "شهر رمضان", OccasionKind.RELIGIOUS, Rule.Hijri(9, 1), about = "أول أيام الصيام حسب تقويم أم القرى، والإعلان الرسمي بالرؤية"),
        Occasion("last_ten", "العشر الأواخر", OccasionKind.RELIGIOUS, Rule.Hijri(9, 21), about = "ليالي العشر الأواخر من رمضان"),
        Occasion("eid_fitr", "عيد الفطر", OccasionKind.RELIGIOUS, Rule.Hijri(10, 1), about = "أول أيام شوال، والإعلان الرسمي بالرؤية"),
        Occasion("dhul_hijjah", "عشر ذي الحجة", OccasionKind.RELIGIOUS, Rule.Hijri(12, 1), about = "أفضل أيام الدنيا"),
        Occasion("arafah", "يوم عرفة", OccasionKind.RELIGIOUS, Rule.Hijri(12, 9), about = "يُستحب صيامه لغير الحاج"),
        Occasion("eid_adha", "عيد الأضحى", OccasionKind.RELIGIOUS, Rule.Hijri(12, 10), about = "يوم النحر"),
        Occasion("tashreeq", "أيام التشريق", OccasionKind.RELIGIOUS, Rule.Hijri(12, 11), days = 3, about = "الحادي عشر إلى الثالث عشر من ذي الحجة، ويحرم صيامها"),
        Occasion("founding_day", "يوم التأسيس", OccasionKind.NATIONAL, Rule.Gregorian(2, 22), about = "ذكرى تأسيس الدولة السعودية الأولى عام ١٧٢٧م"),
        Occasion("flag_day", "يوم العلم", OccasionKind.NATIONAL, Rule.Gregorian(3, 11), about = "ذكرى إقرار العلم السعودي"),
        Occasion("national_day", "اليوم الوطني السعودي", OccasionKind.NATIONAL, Rule.Gregorian(9, 23), about = "ذكرى توحيد المملكة عام ١٩٣٢م"),
    )

    /** Every instance whose span touches [from]..[until], sorted by start date. */
    fun between(calendar: UmmAlQura, from: LocalDate, until: LocalDate): List<OccasionDate> {
        val out = ArrayList<OccasionDate>()
        val firstHijri = calendar.toHijri(maxOf(calendar.firstDay, from.minusDays(30))).year
        val lastHijri = calendar.toHijri(minOf(calendar.lastDay, until)).year
        for (occasion in all) {
            when (val rule = occasion.rule) {
                is Rule.Hijri -> for (year in firstHijri..lastHijri) {
                    val date = HijriDate(year, rule.month, rule.day)
                    if (calendar.isValid(date)) out += OccasionDate(occasion, calendar.toGregorian(date))
                }
                is Rule.Gregorian -> for (year in from.year - 1..until.year) {
                    out += OccasionDate(occasion, MonthDay.of(rule.month, rule.day).atYear(year))
                }
            }
        }
        return out.filter { !it.end.isBefore(from) && !it.start.isAfter(until) }
            .sortedWith(compareBy({ it.start }, { all.indexOf(it.occasion) }))
    }

    fun on(calendar: UmmAlQura, date: LocalDate): List<OccasionDate> = between(calendar, date, date)

    /** Occasions still to come (or under way) from [today], over the next year. */
    fun upcoming(calendar: UmmAlQura, today: LocalDate, limit: Int = Int.MAX_VALUE): List<OccasionDate> =
        between(calendar, today, minOf(calendar.lastDay, today.plusDays(366))).take(limit)
}

/** Short notes about a day: voluntary fasts and the day of Ramadan. */
object DayNotes {
    fun of(calendar: UmmAlQura, date: LocalDate): List<String> {
        val h = calendar.toHijri(date)
        val notes = ArrayList<String>()
        val forbidden = (h.month == 10 && h.day == 1) || (h.month == 12 && h.day in 10..13)
        if (h.month == 9) notes += "اليوم ${ArabicText.ordinalDay(h.day)} من رمضان"
        if (!forbidden && h.month != 9) {
            if (h.day in 13..15) notes += "من الأيام البيض، يُستحب صيامها"
            if (date.dayOfWeek == DayOfWeek.MONDAY || date.dayOfWeek == DayOfWeek.THURSDAY) {
                notes += "يُستحب صيام الاثنين والخميس"
            }
        }
        return notes
    }
}
