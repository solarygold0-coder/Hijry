package com.taqwim.ummalqura
import com.taqwim.ummalqura.appointments.*
import org.junit.Test
import org.junit.Assert.*
import java.time.*
class AppointmentAlertModeTest {
 private val zone=ZoneId.of("Asia/Riyadh")
 private val date=LocalDate.of(2026,11,10)
 private val now=date.atTime(8,0).atZone(zone).toInstant().toEpochMilli()
 private fun draft()=Appointment("id","موعد",notes="ملاحظة",epochDay=date.toEpochDay(),minuteOfDay=600,
  repeat=Repeat.WEEKLY,sound="content://tone/1",soundConfirmed=true,revision=123)
 @Test fun vibrationOnlyNeverKeepsSoundOrRequiresATone() {
  val a=AppointmentAlertMode.VIBRATION.applyTo(draft().copy(soundConfirmed=false))
  assertEquals("silent",a.sound);assertTrue(a.vibrate)
  assertNull(AppointmentValidation.issue(a,now,zone))
 }
 @Test fun combinedModeRetainsConfirmedToneAndEnablesVibration() {
  val a=AppointmentAlertMode.SOUND_VIBRATION.applyTo(draft().copy(vibrate=false))
  assertEquals("content://tone/1",a.sound);assertTrue(a.vibrate);assertTrue(a.soundConfirmed)
 }
 @Test fun soundOnlyDisablesVibration() {
  val a=AppointmentAlertMode.SOUND.applyTo(draft())
  assertFalse(a.vibrate);assertEquals(draft().sound,a.sound)
 }
 @Test fun everyExistingSoundVibrationCombinationRoundTrips() {
  for(sound in listOf("silent","", "content://tone/1"))for(vibrate in listOf(false,true)) {
   val original=draft().copy(sound=sound,vibrate=vibrate)
   val mode=AppointmentAlertMode.from(sound,vibrate);val result=mode.applyTo(original)
   assertEquals(sound,result.sound);assertEquals(vibrate,result.vibrate)
  }
 }
 @Test fun switchingFromSilentToSoundCannotBypassToneConfirmation() {
  for(mode in listOf(AppointmentAlertMode.SOUND,AppointmentAlertMode.SOUND_VIBRATION)) {
   val a=mode.applyTo(draft().copy(sound="silent",soundConfirmed=true))
   assertFalse(a.soundConfirmed);assertEquals(AppointmentIssue.SOUND,AppointmentValidation.issue(a,now,zone))
  }
 }
 @Test fun changingModePreservesAppointmentDateTimeAndIdentity() {
  for(mode in AppointmentAlertMode.entries) {
   val original=draft();val result=mode.applyTo(original)
   assertEquals(original.id,result.id);assertEquals(original.epochDay,result.epochDay)
   assertEquals(original.minuteOfDay,result.minuteOfDay);assertEquals(original.repeat,result.repeat)
   assertEquals(original.notes,result.notes);assertEquals(original.revision,result.revision)
  }
 }
}
