package com.taqwim.ummalqura
import com.taqwim.ummalqura.appointments.*
import org.junit.Test
import org.junit.Assert.*
import java.io.FileInputStream
import java.time.*
class AppointmentEventIdentityTest {
 private val cal=CoreCal(FileInputStream("src/main/assets/ummalqura.bin"))
 private fun at(date: String,minute: Int,repeat: Repeat)=Appointment("id","موعد",epochDay=LocalDate.parse(date).toEpochDay(),minuteOfDay=minute,repeat=repeat)
 @Test fun everyRepeatRecognizesItsOwnGeneratedEvent() {
  val zone=ZoneId.of("Asia/Riyadh");val after=Instant.parse("2026-11-01T00:00:00Z").toEpochMilli()
  for(repeat in Repeat.entries) {
   val a=at("2026-11-02",720,repeat).let { if (repeat == Repeat.DAILY_EXCEPT) it.copy(excludedWeekdays = ExcludedWeekdays.toggle(0, DayOfWeek.MONDAY)) else it };val event=AppointmentTimes.nextEvent(a,after,zone,cal)!!
   assertTrue(repeat.name,AppointmentTimes.matchesEvent(a,event,zone,cal))
   assertFalse(repeat.name,AppointmentTimes.matchesEvent(a,event,ZoneId.of("Asia/Dubai"),cal))
  }
 }
 @Test fun daylightSavingGapStillRecognizesResolvedEvent() {
  val zone=ZoneId.of("America/New_York");val a=at("2026-03-07",150,Repeat.DAILY)
  val event=AppointmentTimes.nextEvent(a,Instant.parse("2026-03-08T00:00:00Z").toEpochMilli(),zone,cal)!!
  assertEquals(3,Instant.ofEpochMilli(event).atZone(zone).hour)
  assertTrue(AppointmentTimes.matchesEvent(a,event,zone,cal))
 }
 @Test fun clampedLeapAnniversaryStillMatches() {
  val a=at("2024-02-29",720,Repeat.YEARLY);val zone=ZoneId.of("Asia/Riyadh")
  val event=AppointmentTimes.nextEvent(a,Instant.parse("2025-01-01T00:00:00Z").toEpochMilli(),zone,cal)!!
  assertEquals(LocalDate.of(2025,2,28),Instant.ofEpochMilli(event).atZone(zone).toLocalDate())
  assertTrue(AppointmentTimes.matchesEvent(a,event,zone,cal))
 }
}
