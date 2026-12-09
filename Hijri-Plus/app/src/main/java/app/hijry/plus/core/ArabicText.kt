package app.hijry.plus.core

import java.time.DayOfWeek
import java.time.LocalDate

object ArabicText {
    val hijriMonths = listOf(
        "محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة",
        "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة",
    )
    val gregorianMonths = listOf(
        "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
        "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر",
    )

    fun weekday(day: DayOfWeek): String = when (day) {
        DayOfWeek.SUNDAY -> "الأحد"
        DayOfWeek.MONDAY -> "الاثنين"
        DayOfWeek.TUESDAY -> "الثلاثاء"
        DayOfWeek.WEDNESDAY -> "الأربعاء"
        DayOfWeek.THURSDAY -> "الخميس"
        DayOfWeek.FRIDAY -> "الجمعة"
        DayOfWeek.SATURDAY -> "السبت"
    }

    /** One- or two-letter weekday header for the month grid. */
    fun weekdayShort(day: DayOfWeek): String = when (day) {
        DayOfWeek.SUNDAY -> "أحد"
        DayOfWeek.MONDAY -> "اثنين"
        DayOfWeek.TUESDAY -> "ثلاثاء"
        DayOfWeek.WEDNESDAY -> "أربعاء"
        DayOfWeek.THURSDAY -> "خميس"
        DayOfWeek.FRIDAY -> "جمعة"
        DayOfWeek.SATURDAY -> "سبت"
    }

    /** Write digits as Arabic-Indic (٠١٢) or keep them Western (012). */
    fun digits(text: String, arabicIndic: Boolean): String =
        if (!arabicIndic) text else buildString(text.length) {
            for (c in text) append(if (c in '0'..'9') '٠' + (c - '0') else c)
        }

    fun hijri(h: HijriDate, arabicIndic: Boolean): String =
        digits("${h.day} ${hijriMonths[h.month - 1]} ${h.year} هـ", arabicIndic)

    fun gregorian(d: LocalDate, arabicIndic: Boolean): String =
        digits("${d.dayOfMonth} ${gregorianMonths[d.monthValue - 1]} ${d.year} م", arabicIndic)

    /** «يوم واحد»، «يومان»، «٣ أيام»، «١١ يومًا»، «١٠٠ يوم» with the correct Arabic number agreement. */
    fun days(n: Long, arabicIndic: Boolean): String = counted(n, "يوم", "يوم واحد", "يومان", "أيام", "يومًا", arabicIndic)
    fun months(n: Int, arabicIndic: Boolean): String = counted(n.toLong(), "شهر", "شهر واحد", "شهران", "أشهر", "شهرًا", arabicIndic)
    fun years(n: Int, arabicIndic: Boolean): String = counted(n.toLong(), "سنة", "سنة واحدة", "سنتان", "سنوات", "سنة", arabicIndic)
    fun weeks(n: Long, arabicIndic: Boolean): String = counted(n, "أسبوع", "أسبوع واحد", "أسبوعان", "أسابيع", "أسبوعًا", arabicIndic)

    private fun counted(n: Long, single: String, one: String, two: String, few: String, many: String, arabicIndic: Boolean): String {
        if (n == 1L) return one
        if (n == 2L) return two
        val word = when (n % 100) {
            in 3..10 -> few
            in 11..99 -> many
            else -> single // 0, 100, 101, 102 …
        }
        return digits("$n $word", arabicIndic)
    }

    /** «بعد ٥ أيام»، «غدًا»، «اليوم» — how far away a date is. */
    fun countdown(days: Long, arabicIndic: Boolean): String = when {
        days == 0L -> "اليوم"
        days == 1L -> "غدًا"
        days == 2L -> "بعد غد"
        days > 0 -> "بعد ${days(days, arabicIndic)}"
        days == -1L -> "أمس"
        else -> "قبل ${days(-days, arabicIndic)}"
    }

    /** "and"-joined span such as «سنتان و٣ أشهر و٥ أيام». */
    fun span(span: Span, arabicIndic: Boolean): String {
        val parts = buildList {
            if (span.years > 0) add(years(span.years, arabicIndic))
            if (span.months > 0) add(months(span.months, arabicIndic))
            if (span.days > 0) add(days(span.days.toLong(), arabicIndic))
        }
        return if (parts.isEmpty()) "لا فرق" else parts.joinToString(" و")
    }

    private val ordinals = listOf(
        "الأول", "الثاني", "الثالث", "الرابع", "الخامس", "السادس", "السابع", "الثامن", "التاسع", "العاشر",
        "الحادي عشر", "الثاني عشر", "الثالث عشر", "الرابع عشر", "الخامس عشر", "السادس عشر", "السابع عشر",
        "الثامن عشر", "التاسع عشر", "العشرون", "الحادي والعشرون", "الثاني والعشرون", "الثالث والعشرون",
        "الرابع والعشرون", "الخامس والعشرون", "السادس والعشرون", "السابع والعشرون", "الثامن والعشرون",
        "التاسع والعشرون", "الثلاثون",
    )

    fun ordinalDay(day: Int): String = ordinals[day - 1]
}
