package com.taqwim.ummalqura
import org.junit.Assert.*
import org.junit.Test
import org.junit.Before
import java.time.LocalDate
class CalendarLogicTest {
    @Before fun loadBundledTable() {
        Cal.initialize(java.io.FileInputStream("src/main/assets/ummalqura.bin"))
    }
    @Test fun everyHijriMonthRoundTripsAndHasCorrectGrid() {
        for (year in 1300..1600) for (month in 1..12) {
            val len = Cal.hijriMonthLength(year, month)
            assertTrue(len in 29..30)
            for (day in listOf(1,len)) {
                val date=Cal.fromHijri(year,month,day)
                assertEquals(HDate(year,month,day), Cal.hijri(date))
            }
            val cells=Cal.grid(CalMode.HIJRI, MonthKey(year,month))
            assertEquals(42,cells.size)
            assertEquals(len,cells.filterNotNull().size)
            assertEquals(Cal.sundayIndex(Cal.fromHijri(year,month,1)),cells.indexOfFirst { it != null })
        }
    }
    @Test fun gregorianLeapYearAndSaudiOccasions() {
        assertEquals(29, Cal.grid(CalMode.GREGORIAN,MonthKey(2024,2)).filterNotNull().size)
        assertTrue(Cal.occasionsOn(LocalDate.of(2026,9,23)).contains("اليوم الوطني السعودي"))
        assertTrue(Cal.occasionsOn(Cal.fromHijri(1447,10,1)).contains("عيد الفطر المبارك"))
        assertEquals(MonthKey(1446,12),Cal.shift(MonthKey(1447,1),-1))
    }
    @Test fun invalidHijriDateIsRejected() {
        try { Cal.fromHijri(1447,2,31); fail("Invalid day accepted") }
        catch (expected: java.time.DateTimeException) {}
    }
    @Test fun spinnerClampsShortMonthsAndSupportedBoundaries() {
        assertEquals(LocalDate.of(2025,2,28),Cal.pickerDate(CalMode.GREGORIAN,2025,2,31))
        assertEquals(LocalDate.of(2024,2,29),Cal.pickerDate(CalMode.GREGORIAN,2024,2,31))
        assertEquals(Cal.minDate,Cal.pickerDate(CalMode.GREGORIAN,Cal.minDate.year,1,1))
        assertEquals(Cal.maxDate,Cal.pickerDate(CalMode.GREGORIAN,Cal.maxDate.year,12,31))
        for (date in listOf(Cal.minDate,Cal.maxDate)) {
            val grid=Cal.grid(CalMode.GREGORIAN,Cal.monthKeyFor(CalMode.GREGORIAN,date))
            assertEquals(42,grid.size)
            assertTrue(grid.filterNotNull().any { it.date == date })
            assertTrue(grid.filterNotNull().all { it.date in Cal.minDate..Cal.maxDate })
        }
        val length=Cal.hijriMonthLength(1447,2)
        assertEquals(length,Cal.hijri(Cal.pickerDate(CalMode.HIJRI,1447,2,31)).day)
    }

    @Test fun durationHandlesYearsMonthsPastFutureAndLeapDates() {
        val a = LocalDate.of(2020,3,15)
        val b = LocalDate.of(2026,10,14)
        assertEquals(DateSpan(6,6,29),Cal.duration(a,b,CalMode.GREGORIAN))
        assertEquals(Cal.duration(a,b,CalMode.GREGORIAN),Cal.duration(b,a,CalMode.GREGORIAN))
        assertEquals(DateSpan(0,0,0),Cal.duration(a,a,CalMode.HIJRI))
        assertEquals(DateSpan(0,0,28),Cal.duration(LocalDate.of(2025,1,31),LocalDate.of(2025,2,28),CalMode.GREGORIAN))
        assertEquals(DateSpan(0,11,30),Cal.duration(LocalDate.of(2024,2,29),LocalDate.of(2025,2,28),CalMode.GREGORIAN))
        val start=Cal.fromHijri(1440,2,10)
        val end=Cal.fromHijri(1447,5,20)
        assertEquals(DateSpan(7,3,10),Cal.duration(start,end,CalMode.HIJRI))
    }

    @Test fun bundledTableMatchesReferenceForEverySupportedDate() {
        var d = Cal.minDate
        val last = Cal.maxDate
        while (d <= last) {
            val ref = java.time.chrono.HijrahDate.from(d)
            val h = Cal.hijri(d)
            assertEquals(ref.get(java.time.temporal.ChronoField.YEAR), h.year)
            assertEquals(ref.get(java.time.temporal.ChronoField.MONTH_OF_YEAR), h.month)
            assertEquals(ref.get(java.time.temporal.ChronoField.DAY_OF_MONTH), h.day)
            assertEquals(d, Cal.fromHijri(h.year,h.month,h.day))
            d = d.plusDays(1)
        }
    }

    @Test fun invalidMonthIsRejectedInMonthLength() {
        for (month in listOf(0, 13)) {
            try { Cal.hijriMonthLength(1447, month); fail("Invalid month accepted") }
            catch (expected: IllegalArgumentException) {}
        }
    }
    @Test fun upcomingStopsAtSupportedBoundaries() {
        assertTrue(Cal.upcoming(Cal.maxDate.minusDays(10), 400).all { it.date <= Cal.maxDate })
        assertTrue(Cal.upcoming(Cal.maxDate.plusDays(1), 400).isEmpty())
        assertTrue(Cal.upcoming(Cal.minDate.minusDays(10), 20).all { it.date >= Cal.minDate })
        assertTrue(Cal.upcoming(Cal.minDate, 0).isEmpty())
    }

    @Test fun widgetLabelsMatchBothCalendarsAndArabicDigits() {
        val engine = CoreCal(java.io.FileInputStream("src/main/assets/ummalqura.bin"))
        val d = LocalDate.of(2026,10,14)
        val labels = WidgetDates.labels(engine,d,false)
        assertEquals(Cal.weekdayName(d), labels[0])
        assertEquals(Cal.hijriLabel(d), labels[1])
        assertEquals(Cal.gregLabel(d), labels[2])
        assertTrue(WidgetDates.labels(engine,d,true).drop(1).all { text -> text.none { it in '0'..'9' } })
        assertEquals("١٤ هـ / ٢٠٢٦ م", WidgetDates.digits("14 هـ / 2026 م",true))
    }
    @Test fun widgetMidnightFollowsDeviceZoneAndDayChanges() {
        val zone=java.time.ZoneId.of("Asia/Riyadh")
        val now=java.time.Instant.parse("2026-10-14T20:59:59Z")
        assertEquals(java.time.Instant.parse("2026-10-14T21:00:00Z").toEpochMilli(), WidgetDates.nextMidnight(now,zone))
        assertEquals(java.time.Instant.parse("2026-10-15T21:00:00Z").toEpochMilli(), WidgetDates.nextMidnight(java.time.Instant.parse("2026-10-14T21:00:00Z"),zone))
    }
    @Test fun widgetMidnightHandlesShortAndLongDstDays() {
        val zone=java.time.ZoneId.of("America/New_York")
        for ((date,hours) in listOf(LocalDate.of(2026,3,8) to 23L, LocalDate.of(2026,11,1) to 25L)) {
            val start=date.atStartOfDay(zone).toInstant()
            assertEquals(hours*3600000L,WidgetDates.nextMidnight(start,zone)-start.toEpochMilli())
        }
    }

    @Test fun salaryScheduleMatchesPublished2026IncludingEidException() {
        val dates = listOf("2026-01-27", "2026-02-26", "2026-03-26", "2026-04-27",
            "2026-05-24", "2026-06-28", "2026-07-27", "2026-08-27",
            "2026-09-27", "2026-10-27", "2026-11-26", "2026-12-27")
        dates.forEachIndexed { index, date ->
            val actual = SaudiPayroll.dateForMonth(2026, index + 1)
            assertEquals(LocalDate.parse(date), actual)
            assertEquals(actual, SaudiPayments.next(actual, PaymentKind.SALARY).date)
        }
        assertEquals(LocalDate.of(2026,6,28),SaudiPayments.next(LocalDate.of(2026,5,27),PaymentKind.SALARY).date)
    }
    @Test fun estimatedSalaryAdjustsWeekendsAndUpcomingRemainsOrdered() {
        assertEquals(LocalDate.of(2027,8,26), SaudiPayroll.dateForMonth(2027,8))
        assertEquals(LocalDate.of(2027,2,28), SaudiPayroll.dateForMonth(2027,2))
        val list = Cal.upcoming(LocalDate.of(2026,10,16),400)
        assertTrue(list.zipWithNext().all { (a,b) -> a.date <= b.date })
        assertEquals(LocalDate.of(2026,10,27),list.first { it.name.startsWith("رواتب موظفي الدولة") }.date)
        assertTrue(SaudiPayments.next(LocalDate.of(2027,1,1),PaymentKind.SALARY).estimated)
    }
    @Test fun traditionalMansionsRespectSeasonAnchorsAndNewYear() {
        val current = TraditionalSeasons.timeline(LocalDate.of(2026,10,16)).first()
        assertEquals("الوسم",current.season)
        assertEquals("العواء",current.name)
        assertEquals(LocalDate.of(2026,10,28),current.end)
        assertEquals("الصرفة",TraditionalSeasons.timeline(LocalDate.of(2026,10,15)).first().name)
        assertEquals("القلب",TraditionalSeasons.timeline(LocalDate.of(2026,12,31)).first().name)
        assertEquals("الشولة",TraditionalSeasons.timeline(LocalDate.of(2027,1,2)).first().name)
        val forehead = TraditionalSeasons.timeline(LocalDate.of(2026,9,6)).first()
        assertEquals(14,java.time.temporal.ChronoUnit.DAYS.between(forehead.start,forehead.end).toInt()+1)
    }
    @Test fun mansionTimelineCoversNormalAndLeapYearsWithoutGaps() {
        for (year in listOf(2024,2026)) {
            var date = LocalDate.of(year,1,1)
            while (date.year == year) {
                val periods = TraditionalSeasons.timeline(date)
                assertEquals(28,periods.size)
                assertEquals(28,periods.map { it.name }.distinct().size)
                assertTrue(date in periods.first().start..periods.first().end)
                assertTrue(periods.zipWithNext().all { (a,b) -> a.end.plusDays(1)==b.start })
                date = date.plusDays(1)
            }
        }
    }
    @Test fun onlyOneUpcomingPaymentPerProgram() {
        val today=LocalDate.of(2026,10,16)
        val list=Cal.upcoming(today,400)
        for (kind in PaymentKind.entries) {
            assertEquals(1,list.count { it.name.startsWith(kind.title) })
            val next=SaudiPayments.next(today,kind)
            assertEquals(next,SaudiPayments.next(next.date,kind))
            assertTrue(SaudiPayments.next(next.date.plusDays(1),kind).date>next.date)
        }
        assertEquals(LocalDate.of(2026,11,1),SaudiPayments.next(today,PaymentKind.PENSION).date)
        assertEquals(LocalDate.of(2026,11,5),SaudiPayments.next(today,PaymentKind.HAFIZ).date)
        assertEquals(LocalDate.of(2026,11,10),SaudiPayments.next(today,PaymentKind.CITIZEN).date)
    }
    @Test fun supportWeekendRulesAndPensionPaidInPreviousMonth() {
        assertEquals(LocalDate.of(2026,7,30),SaudiPayments.forMonth(PaymentKind.PENSION,java.time.YearMonth.of(2026,8)).date)
        assertEquals(LocalDate.of(2027,2,4),SaudiPayments.forMonth(PaymentKind.HAFIZ,java.time.YearMonth.of(2027,2)).date)
        assertEquals(LocalDate.of(2027,6,6),SaudiPayments.forMonth(PaymentKind.HAFIZ,java.time.YearMonth.of(2027,6)).date)
        assertEquals(LocalDate.of(2026,7,9),SaudiPayments.forMonth(PaymentKind.CITIZEN,java.time.YearMonth.of(2026,7)).date)
        assertEquals(LocalDate.of(2026,1,11),SaudiPayments.forMonth(PaymentKind.CITIZEN,java.time.YearMonth.of(2026,1)).date)
        assertEquals(LocalDate.of(2026,12,31),SaudiPayments.next(LocalDate.of(2026,12,31),PaymentKind.PENSION).date)
    }
    @Test fun onlyRequestedReligiousOccasionsRemain() {
        val list=Cal.upcoming(LocalDate.of(2026,1,1),400).map { it.name }
        assertTrue(list.containsAll(listOf("أول أيام شهر رمضان","عيد الفطر المبارك","بداية مناسك الحج","يوم عرفة","عيد الأضحى المبارك")))
        assertFalse(list.any { it in listOf("رأس السنة الهجرية","يوم عاشوراء","ذكرى المولد النبوي","ذكرى الإسراء والمعراج","ليلة النصف من شعبان","ليلة السابع والعشرين من رمضان") })
    }
    @Test fun mansionCountdownHandlesFirstLastAndFollowingDays() {
        val start=LocalDate.of(2026,10,16)
        val current=TraditionalSeasons.timeline(start).first()
        assertEquals(13L,current.daysToEnd(start))
        assertEquals(1L,current.daysToEnd(current.end))
        assertEquals(0L,current.daysToEnd(current.end.plusDays(1)))
        val next=TraditionalSeasons.timeline(start)[1]
        assertEquals(13L,next.daysToStart(start))
        assertEquals(0L,next.daysToStart(next.start))
    }
    @Test fun traditionalFourSeasonsEachHaveSevenMansions() {
        val periods=TraditionalSeasons.timeline(LocalDate.of(2026,1,1))
        for (quarter in TraditionalSeasons.Quarter.entries) assertEquals(7,periods.count { it.quarter==quarter })
        assertEquals(TraditionalSeasons.Quarter.WINTER,TraditionalSeasons.timeline(LocalDate.of(2026,12,7)).first().quarter)
        assertEquals(TraditionalSeasons.Quarter.SPRING,TraditionalSeasons.timeline(LocalDate.of(2026,3,8)).first().quarter)
        assertEquals(TraditionalSeasons.Quarter.SUMMER,TraditionalSeasons.timeline(LocalDate.of(2026,6,7)).first().quarter)
        assertEquals(TraditionalSeasons.Quarter.AUTUMN,TraditionalSeasons.timeline(LocalDate.of(2026,9,6)).first().quarter)
    }
    @Test fun upcomingBoundsLargeDateWindowsWithoutOverflow() {
        assertTrue(Cal.upcoming(LocalDate.MAX,Int.MAX_VALUE).isEmpty())
        val items=Cal.upcoming(Cal.maxDate.minusDays(2),Int.MAX_VALUE)
        assertTrue(items.all {it.date<=Cal.maxDate})
    }

}
