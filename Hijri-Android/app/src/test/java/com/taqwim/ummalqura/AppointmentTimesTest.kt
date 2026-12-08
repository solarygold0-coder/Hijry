package com.taqwim.ummalqura

import com.taqwim.ummalqura.appointments.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.Before
import java.time.*

class AppointmentTimesTest {
    @Test fun clockDistinguishesMidnightNoonAndPreservesMinutesWhenSwitchingPeriod() {
        assertEquals("12:00 صباحًا",AppointmentClock.label(0))
        assertEquals("12:00 مساءً",AppointmentClock.label(720))
        assertEquals("01:05 مساءً",AppointmentClock.label(785))
        assertEquals("11:59 مساءً",AppointmentClock.label(1439))
        for (minute in 0..1439) {
            assertEquals(minute % 720,AppointmentClock.withPeriod(minute,false))
            assertEquals(minute % 720+720,AppointmentClock.withPeriod(minute,true))
        }
    }

    private lateinit var cal: CoreCal
    private val zone=ZoneId.of("Asia/Riyadh")
    @Before fun init() { cal=CoreCal(java.io.FileInputStream("src/main/assets/ummalqura.bin")) }
    private fun at(date: LocalDate,minutes: Int=540,z: ZoneId=zone)=date.atTime(minutes/60,minutes%60).atZone(z).toInstant().toEpochMilli()
    private fun ap(date: LocalDate,repeat: Repeat=Repeat.NONE,minutes: Int=540)=
        Appointment("test","موعد",epochDay=date.toEpochDay(),minuteOfDay=minutes,repeat=repeat)
    @Test fun onceExpiresWithoutCreatingAnotherEvent() {
        val date=LocalDate.of(2026,10,18);val a=ap(date)
        assertEquals(at(date),AppointmentTimes.nextEvent(a,at(date)-1,zone,cal))
        assertNull(AppointmentTimes.nextEvent(a,at(date)+1,zone,cal))
    }
    @Test fun monthlyKeepsOriginalDayAfterShortMonth() {
        val a=ap(LocalDate.of(2027,1,31),Repeat.MONTHLY)
        assertEquals(at(LocalDate.of(2027,2,28)),AppointmentTimes.nextEvent(a,at(LocalDate.of(2027,2,1)),zone,cal))
        assertEquals(at(LocalDate.of(2027,3,31)),AppointmentTimes.nextEvent(a,at(LocalDate.of(2027,3,1)),zone,cal))
    }
    @Test fun yearlyLeapAnchorRestoresFebruary29() {
        val a=ap(LocalDate.of(2024,2,29),Repeat.YEARLY)
        assertEquals(at(LocalDate.of(2025,2,28)),AppointmentTimes.nextEvent(a,at(LocalDate.of(2025,1,1)),zone,cal))
        assertEquals(at(LocalDate.of(2028,2,29)),AppointmentTimes.nextEvent(a,at(LocalDate.of(2028,1,1)),zone,cal))
    }
    @Test fun dailyStaysAtLocalTimeAcrossDstAndZoneChanges() {
        val date=LocalDate.of(2026,3,7);val a=ap(date,Repeat.DAILY);val ny=ZoneId.of("America/New_York")
        val next=AppointmentTimes.nextEvent(a,at(date,540,ny)+1,ny,cal)!!
        assertEquals(at(date.plusDays(1),540,ny),next)
        assertEquals(23*3600000L,next-at(date,540,ny))
        assertEquals(at(date,540,zone),AppointmentTimes.nextEvent(a,at(date,0,zone),zone,cal))
    }
    @Test fun dailyExceptSkipsExcludedDaysWithoutAdvancingTheStartDate() {
        val friday = LocalDate.of(2026, 11, 20)
        val mask = listOf(DayOfWeek.FRIDAY, DayOfWeek.SATURDAY).fold(0, ExcludedWeekdays::toggle)
        val a = ap(friday, Repeat.DAILY_EXCEPT).copy(excludedWeekdays = mask)
        val sunday = friday.plusDays(2)
        assertEquals(at(sunday), AppointmentTimes.nextEvent(a, at(friday.minusDays(1)), zone, cal))
        assertFalse(AppointmentTimes.matchesEvent(a, at(friday), zone, cal))
        assertEquals(at(sunday.plusDays(1)), AppointmentTimes.nextTrigger(a, at(sunday), zone, cal) { at(sunday) }?.eventMillis)
    }
    @Test fun decemberSixAlarmNeverRingsOnTheThreeExcludedDays() {
        val start = LocalDate.of(2026, 12, 6)
        val mask = listOf(DayOfWeek.THURSDAY, DayOfWeek.FRIDAY, DayOfWeek.SATURDAY)
            .fold(0, ExcludedWeekdays::toggle)
        val alarm = ap(start, Repeat.DAILY_EXCEPT).copy(excludedWeekdays = mask)
        var cursor = at(start) - 1
        val dates = (1..5).map {
            val at = AppointmentTimes.nextTrigger(alarm, cursor, zone, cal)!!.triggerMillis
            cursor = at + 1
            Instant.ofEpochMilli(at).atZone(zone).toLocalDate().dayOfMonth
        }
        assertEquals(listOf(6, 7, 8, 9, 13), dates)
        assertFalse(AppointmentTimes.matchesEvent(alarm, at(start.plusDays(4)), zone, cal))
    }

    @Test fun dailyExceptFindsNextWeekWhenTheOnlyAllowedDayHasPassed() {
        val sunday = LocalDate.of(2026, 11, 22)
        val mask = DayOfWeek.values().filterNot { it == DayOfWeek.SUNDAY }.fold(0, ExcludedWeekdays::toggle)
        val a = ap(sunday, Repeat.DAILY_EXCEPT).copy(excludedWeekdays = mask)
        assertEquals(at(sunday.plusWeeks(1)), AppointmentTimes.nextEvent(a, at(sunday) + 1, zone, cal))
    }
    @Test fun dailyExceptRequiresBothAnExcludedAndAnAllowedDay() {
        val date = LocalDate.of(2026, 11, 16)
        val base = ap(date, Repeat.DAILY_EXCEPT)
        for (mask in listOf(0, 127, 128, -1)) {
            val a = base.copy(excludedWeekdays = mask)
            assertEquals(AppointmentIssue.WEEKDAYS, AppointmentValidation.issue(a, at(date), zone))
            assertNull(AppointmentTimes.nextEvent(a, at(date), zone, cal))
        }
    }
    @Test fun weeklyPreservesWeekdayAndSkipsPastInstances() {
        val date=LocalDate.of(2026,10,16);val a=ap(date,Repeat.WEEKLY)
        assertEquals(at(date.plusWeeks(1)),AppointmentTimes.nextEvent(a,at(date)+1,zone,cal))
        assertEquals(at(date.plusWeeks(20)),AppointmentTimes.nextEvent(a,at(date.plusWeeks(20))-1,zone,cal))
    }
    @Test fun hijriMonthlyClampsWithoutDriftingFromOriginalDay() {
        val date=cal.date(true,1447,1,30);val a=ap(date,Repeat.HIJRI_MONTHLY)
        val expected=cal.date(true,1447,2,minOf(30,cal.length(true,1447,2)))
        assertEquals(at(expected),AppointmentTimes.nextEvent(a,at(date)+1,zone,cal))
        val after=cal.date(true,1447,3,minOf(30,cal.length(true,1447,3)))
        assertEquals(at(after),AppointmentTimes.nextEvent(a,at(expected)+1,zone,cal))
    }
    @Test fun hijriYearlyUsesHijriCalendarAndStopsAtTableBoundary() {
        val date=cal.date(true,1447,9,1);val a=ap(date,Repeat.HIJRI_YEARLY)
        assertEquals(at(cal.date(true,1448,9,1)),AppointmentTimes.nextEvent(a,at(date)+1,zone,cal))
        val last=cal.date(true,1600,12,cal.length(true,1600,12))
        assertNull(AppointmentTimes.nextEvent(a,at(last.plusDays(1)),zone,cal))
    }
    @Test fun multipleAlertsAdvanceAndDeliveredEventsAreNotRepeated() {
        val date=LocalDate.of(2026,10,18);val a=ap(date).copy(offsets=listOf(0,15,60))
        val event=at(date)
        val first=AppointmentTimes.nextTrigger(a,event-7200000,zone,cal)!!
        assertEquals(60,first.offset);assertEquals(event-3600000,first.triggerMillis)
        val second=AppointmentTimes.nextTrigger(a,first.triggerMillis+1,zone,cal)!!
        assertEquals(15,second.offset)
        assertNull(AppointmentTimes.nextTrigger(a,event-7200000,zone,cal) {event})
        assertNull(AppointmentTimes.nextTrigger(a.copy(notify=false),event-7200000,zone,cal))
    }
    @Test fun undeliveredDueAlertIsRecoveredAfterRestartOrDoze() {
        val date=LocalDate.of(2026,10,18);val a=ap(date);val event=at(date)
        val trigger=ReminderTrigger(event,event,0)
        assertEquals(trigger,AppointmentTimes.recover(a,trigger,event+600000,0))
        assertNull(AppointmentTimes.recover(a,trigger,event-1,0))
        assertNull(AppointmentTimes.recover(a,trigger,event+86400001,0))
    }
    @Test fun recoveryDoesNotRepeatDeliveredOrDisabledAlerts() {
        val date=LocalDate.of(2026,10,18);val a=ap(date);val event=at(date)
        val trigger=ReminderTrigger(event,event,0)
        assertNull(AppointmentTimes.recover(a,trigger,event+1,event))
        assertNull(AppointmentTimes.recover(a.copy(notify=false),trigger,event+1,0))
        assertNull(AppointmentTimes.recover(a.copy(offsets=listOf(15)),trigger,event+1,0))
    }
}
