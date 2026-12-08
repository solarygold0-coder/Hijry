package com.taqwim.ummalqura

import java.time.LocalDate
import java.time.MonthDay
import java.time.temporal.ChronoUnit

/** Fixed civil-date anwaa calendar, a regional traditional convention, not a weather forecast.
 * Mansion order, grouping and October anchors: almisnid.com/almisnid/articles.php?id=63
 * Fixed civil-date table: ahsebha.com/astronomical-houses
 * Feb 29 is naturally included in the period between Feb 23 and Mar 8.
 */
object TraditionalSeasons {
    private data class Entry(val name: String, val season: String, val start: MonthDay)
    private fun entry(name: String, season: String, month: Int, day: Int) =
        Entry(name, season, MonthDay.of(month, day))
    private val entries = listOf(
        entry("الشولة", "المربعانية", 1, 2),
        entry("النعايم", "الشبط", 1, 15),
        entry("البلدة", "الشبط", 1, 28),
        entry("سعد الذابح", "العقارب", 2, 10),
        entry("سعد بلع", "العقارب", 2, 23),
        entry("سعد السعود", "العقارب", 3, 8),
        entry("سعد الأخبية", "الحميمين", 3, 21),
        entry("المقدم", "الحميمين", 4, 3),
        entry("المؤخر", "الذراعين", 4, 16),
        entry("الرشاء", "الذراعين", 4, 29),
        entry("الشرطين", "الثريا", 5, 12),
        entry("البطين", "الثريا", 5, 25),
        entry("الثريا", "الثريا", 6, 7),
        entry("الدبران", "التويبع", 6, 20),
        entry("الهقعة", "الجوزاء", 7, 3),
        entry("الهنعة", "الجوزاء", 7, 16),
        entry("الذراع", "المرزم", 7, 29),
        entry("النثرة", "الكليبين", 8, 11),
        entry("الطرف", "سهيل", 8, 24),
        entry("الجبهة", "سهيل", 9, 6),
        entry("الزبرة", "سهيل", 9, 20),
        entry("الصرفة", "سهيل", 10, 3),
        entry("العواء", "الوسم", 10, 16),
        entry("السماك", "الوسم", 10, 29),
        entry("الغفر", "الوسم", 11, 11),
        entry("الزبانا", "الوسم", 11, 24),
        entry("الإكليل", "المربعانية", 12, 7),
        entry("القلب", "المربعانية", 12, 20),
    )
    enum class Quarter(private val titleText: Bilingual) {
        WINTER(Bilingual("الشتاء", "Winter")), SPRING(Bilingual("الربيع", "Spring")), SUMMER(Bilingual("الصيف", "Summer")), AUTUMN(Bilingual("الخريف", "Autumn"));

        val title: String get() = titleText.text

    }
    data class Period(val name: String, val season: String, val start: LocalDate, val end: LocalDate) {
        // Four seven-mansion seasons in the traditional anwaa table, not equinox dates.
        val quarter: Quarter get() {
            val md = MonthDay.from(start)
            return when {
                md >= MonthDay.of(12,7) || md < MonthDay.of(3,8) -> Quarter.WINTER
                md < MonthDay.of(6,7) -> Quarter.SPRING
                md < MonthDay.of(9,6) -> Quarter.SUMMER
                else -> Quarter.AUTUMN
            }
        }
        fun daysToStart(today: LocalDate): Long = ChronoUnit.DAYS.between(today, start).coerceAtLeast(0)
        fun daysToEnd(today: LocalDate): Long = ChronoUnit.DAYS.between(today, end.plusDays(1)).coerceAtLeast(0)
    }

    /** The current mansion followed by the next 27, without gaps at New Year or leap day. */
    fun timeline(today: LocalDate): List<Period> =
        (today.year - 1..today.year + 2).flatMap { year -> entries.map { it to it.start.atYear(year) } }
            .zipWithNext { (entry, start), (_, next) -> Period(entry.name, entry.season, start, next.minusDays(1)) }
            .dropWhile { it.end < today }.take(28)
}
