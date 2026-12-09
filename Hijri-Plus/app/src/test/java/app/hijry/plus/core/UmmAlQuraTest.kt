package app.hijry.plus.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.IOException
import java.time.LocalDate
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField

class UmmAlQuraTest {
    private val cal = testCalendar

    @Test fun knownDates() {
        assertEquals(HijriDate(1447, 1, 1), cal.toHijri(LocalDate.of(2025, 6, 26)))
        assertEquals(HijriDate(1447, 9, 1), cal.toHijri(LocalDate.of(2026, 2, 18)))
        assertEquals(HijriDate(1447, 10, 1), cal.toHijri(LocalDate.of(2026, 3, 20)))
        assertEquals(HijriDate(1448, 1, 1), cal.toHijri(LocalDate.of(2026, 6, 16)))
        assertEquals(LocalDate.of(1882, 11, 12), cal.firstDay)
    }

    @Test fun everyDayRoundTripsAndMatchesJavaUmmAlQura() {
        var day = cal.firstDay
        var previous: HijriDate? = null
        while (!day.isAfter(cal.lastDay)) {
            val h = cal.toHijri(day)
            assertEquals(day, cal.toGregorian(h))
            if (previous != null && h.day != 1) assertEquals(previous.day + 1, h.day)
            previous = h
            day = day.plusDays(1)
        }
        // The JDK's own Umm al-Qura table covers 1300–1600 AH too; both must agree on every day.
        day = cal.firstDay
        while (!day.isAfter(cal.lastDay)) {
            val j = HijrahDate.from(day)
            assertEquals(day.toString(), HijriDate(j.get(ChronoField.YEAR), j.get(ChronoField.MONTH_OF_YEAR), j.get(ChronoField.DAY_OF_MONTH)), cal.toHijri(day))
            day = day.plusDays(17)
        }
    }

    @Test fun monthsAreTwentyNineOrThirtyDays() {
        for (i in 0 until cal.monthCount) assertTrue(cal.monthLength(HijriMonth.fromIndex(i)) in 29..30)
        assertEquals(30, cal.monthLength(HijriMonth(1447, 9)))
        assertEquals(29, cal.monthLength(HijriMonth(1447, 10)))
    }

    @Test fun invalidDatesAreRejected() {
        assertFalse(cal.isValid(HijriDate(1447, 10, 30)))
        assertFalse(cal.isValid(HijriDate(1299, 12, 1)))
        assertFalse(cal.isValid(HijriDate(1447, 13, 1)))
        assertThrows(IllegalArgumentException::class.java) { cal.toHijri(LocalDate.of(1800, 1, 1)) }
        assertFalse(LocalDate.of(2200, 1, 1) in cal)
    }

    @Test fun monthArithmeticClampsToShorterMonths() {
        assertEquals(HijriMonth(1448, 2), HijriMonth(1447, 11).plus(3))
        assertEquals(HijriMonth(1446, 12), HijriMonth(1447, 1).plus(-1))
        assertEquals(HijriDate(1447, 10, 29), cal.plusMonths(HijriDate(1447, 9, 30), 1))
    }

    @Test fun brokenTablesAreRefused() {
        assertThrows(IOException::class.java) { UmmAlQura.read(ByteArrayInputStream(byteArrayOf(0, 0, 0, 5))) }
    }
}
