package com.taqwim.ummalqura

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class SchoolHolidaysTest {
    private fun d(s: String)=LocalDate.parse(s)
    @Test fun publishedMinistryDatesAreExact() {
        val list=SchoolHolidays.all(SchoolCalendar.GENERAL).associateBy {it.id}
        assertEquals(d("2026-11-20"),list.getValue("school:autumn").date)
        assertEquals(d("2027-01-08"),list.getValue("school:midyear").date)
        assertEquals(d("2027-02-19"),list.getValue("school:founding").date)
        assertEquals(d("2027-02-26"),list.getValue("school:fitr").date)
        assertEquals(d("2027-05-07"),list.getValue("school:adha").date)
        assertEquals(d("2027-06-24"),list.getValue("school:summer").date)
    }
    @Test fun westernDatesAndAdditionalHolidaysDiffer() {
        val general=SchoolHolidays.all(SchoolCalendar.GENERAL)
        val west=SchoolHolidays.all(SchoolCalendar.WESTERN)
        assertEquals(4,general.count {it.id.startsWith("school:extra")})
        assertEquals(1,west.count {it.id.startsWith("school:extra")})
        assertEquals(d("2027-04-30"),west.first {it.id=="school:adha"}.date)
        assertEquals(d("2027-07-01"),west.first {it.id=="school:summer"}.date)
        assertEquals(general.first {it.id=="school:adha"}.endDate,west.first {it.id=="school:adha"}.endDate)
    }
    @Test fun ongoingHolidayRemainsVisibleUntilItsLastDay() {
        for(date in listOf("2026-11-20","2026-11-25","2026-11-28"))
            assertTrue(SchoolHolidays.upcoming(d(date),1,SchoolCalendar.GENERAL).any {it.id=="school:autumn"})
        assertFalse(SchoolHolidays.upcoming(d("2026-11-29"),1,SchoolCalendar.GENERAL).any {it.id=="school:autumn"})
    }
    @Test fun noAnnualGuessingOrInventedFutureDates() {
        assertTrue(SchoolHolidays.upcoming(d("2027-07-02"),800,SchoolCalendar.GENERAL).isEmpty())
        assertTrue(SchoolHolidays.upcoming(d("2026-10-20"),0,SchoolCalendar.GENERAL).isEmpty())
        assertTrue(SchoolHolidays.upcoming(d("2026-10-20"),4,SchoolCalendar.GENERAL).isEmpty())
        assertTrue(SchoolHolidays.upcoming(d("2026-10-20"),6,SchoolCalendar.GENERAL).any {it.date==d("2026-10-25")})
    }
    @Test fun stableIdsUniqueAndDatesValid() {
        val a=SchoolHolidays.all(SchoolCalendar.GENERAL);val b=SchoolHolidays.all(SchoolCalendar.WESTERN)
        assertEquals(a.size,a.map {it.id}.distinct().size)
        assertTrue(b.all {it.id in a.map {it.id}})
        assertTrue((a+b).all {it.endDate==null || it.endDate>=it.date})
    }
    @Test fun schoolHolidaysIntegrateWithoutReplacingEidOccasions() {
        Cal.initialize(java.io.File("src/main/assets/ummalqura.bin").inputStream())
        val date=d("2027-02-26")
        val events=Cal.upcoming(date,30,SchoolCalendar.GENERAL)
        assertTrue(events.any {it.id=="school:fitr"})
        assertTrue(events.any {it.name=="عيد الفطر المبارك"})
        assertEquals(HDate(1448,9,19),Cal.hijri(events.first {it.id=="school:fitr"}.date))
    }
    @Test fun remindersUseStartOnlyAndDoNotRepeatDuringBreak() {
        val school=SchoolHolidays.all(SchoolCalendar.GENERAL).first {it.id=="school:autumn"}
        val e=OccasionCandidate(school.id,school.name,school.date)
        val zone=java.time.ZoneId.of("Asia/Riyadh")
        fun due(date: LocalDate)=OccasionReminderPlan.due(listOf(e),date.atTime(10,0).atZone(zone).toInstant(),zone,540)
        assertEquals(1,due(school.date).size)
        assertTrue(due(school.date.plusDays(1)).isEmpty())
    }
}
