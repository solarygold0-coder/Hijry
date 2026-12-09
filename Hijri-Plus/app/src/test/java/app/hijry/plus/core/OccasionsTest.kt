package app.hijry.plus.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class OccasionsTest {
    private val cal = testCalendar

    @Test fun eidAndRamadanFollowUmmAlQura() {
        val y = Occasions.between(cal, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31)).associate { it.occasion.id to it.start }
        assertEquals(LocalDate.of(2026, 2, 18), y["ramadan"])
        assertEquals(LocalDate.of(2026, 3, 20), y["eid_fitr"])
        assertEquals(LocalDate.of(2026, 2, 22), y["founding_day"])
        assertEquals(LocalDate.of(2026, 9, 23), y["national_day"])
        assertEquals(cal.toGregorian(HijriDate(1447, 12, 10)), y["eid_adha"])
    }

    @Test fun upcomingIsSortedAndStartsToday() {
        val today = LocalDate.of(2026, 3, 1)
        val list = Occasions.upcoming(cal, today)
        assertEquals("last_ten", list.first().occasion.id)
        assertEquals(list.sortedBy { it.start }, list)
        assertTrue(list.all { !it.end.isBefore(today) })
        assertTrue(list.last().start <= today.plusDays(366))
    }

    @Test fun multiDayOccasionsCoverEveryDay() {
        val first = cal.toGregorian(HijriDate(1447, 12, 11))
        for (d in 0..2) assertTrue(Occasions.on(cal, first.plusDays(d.toLong())).any { it.occasion.id == "tashreeq" })
        assertTrue(Occasions.on(cal, first.plusDays(3)).none { it.occasion.id == "tashreeq" })
        // Still listed while it is under way.
        assertEquals("tashreeq", Occasions.upcoming(cal, first.plusDays(1)).first().occasion.id)
    }

    @Test fun dayNotes() {
        val white = cal.toGregorian(HijriDate(1447, 8, 13))
        assertTrue(DayNotes.of(cal, white).any { "البيض" in it })
        val eidDay = cal.toGregorian(HijriDate(1447, 12, 13))
        assertTrue(DayNotes.of(cal, eidDay).isEmpty())
        val ramadan = cal.toGregorian(HijriDate(1447, 9, 27))
        assertEquals(listOf("اليوم السابع والعشرون من رمضان"), DayNotes.of(cal, ramadan))
    }
}
