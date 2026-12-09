package app.hijry.plus.core

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class DurationsAndTextTest {
    private val cal = testCalendar

    @Test fun hijriAndGregorianSpans() {
        val a = cal.toGregorian(HijriDate(1440, 3, 15))
        val b = cal.toGregorian(HijriDate(1447, 9, 20))
        val d = Durations.between(cal, b, a)
        assertEquals(Span(7, 6, 5), d.hijri)
        assertEquals(java.time.temporal.ChronoUnit.DAYS.between(a, b), d.totalDays)
    }

    @Test fun spanBorrowsDaysFromShortMonths() {
        // 30 Ramadan to 1 Dhu al-Qadah 1447: Shawwal has only 29 days.
        val a = cal.toGregorian(HijriDate(1447, 9, 30))
        val b = cal.toGregorian(HijriDate(1447, 11, 1))
        assertEquals(Span(0, 1, 1), Durations.between(cal, a, b).hijri)
        assertEquals(Span(0, 0, 0), Durations.between(cal, a, a).hijri)
    }

    @Test fun gregorianSpan() {
        assertEquals(Span(1, 2, 3), Durations.between(cal, LocalDate.of(2024, 1, 1), LocalDate.of(2025, 3, 4)).gregorian)
    }

    @Test fun arabicNumberAgreement() {
        assertEquals("يوم واحد", ArabicText.days(1, true))
        assertEquals("يومان", ArabicText.days(2, true))
        assertEquals("٣ أيام", ArabicText.days(3, true))
        assertEquals("١٠ أيام", ArabicText.days(10, true))
        assertEquals("١١ يومًا", ArabicText.days(11, true))
        assertEquals("١٠٠ يوم", ArabicText.days(100, true))
        assertEquals("103 أيام", ArabicText.days(103, false))
        assertEquals("١٥ سنة", ArabicText.years(15, true))
        assertEquals("سنتان و٣ أشهر ويوم واحد", ArabicText.span(Span(2, 3, 1), true))
        assertEquals("غدًا", ArabicText.countdown(1, true))
        assertEquals("قبل ٤ أيام", ArabicText.countdown(-4, true))
    }

    @Test fun dateLabels() {
        assertEquals("١ رمضان ١٤٤٧ هـ", ArabicText.hijri(HijriDate(1447, 9, 1), true))
        assertEquals("18 فبراير 2026 م", ArabicText.gregorian(LocalDate.of(2026, 2, 18), false))
    }
}
