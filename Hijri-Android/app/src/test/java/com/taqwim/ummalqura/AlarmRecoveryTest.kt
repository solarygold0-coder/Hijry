package com.taqwim.ummalqura
import com.taqwim.ummalqura.appointments.*
import org.junit.Assert.*
import org.junit.Test
import java.time.*

class AlarmRecoveryTest {
    private val a=Appointment("id","موعد",epochDay=20000,minuteOfDay=780,revision=11)
    private val saved=ReminderTrigger(1_000_000,1_000_000,0)
    @Test fun rebootConvertsDueAlarmToMissedNotice() {
        assertTrue(AlarmRecovery.missed(a,saved,1_000_001,0,true))
    }
    @Test fun futureAlarmRemainsScheduledAfterBoot() {
        assertFalse(AlarmRecovery.missed(a,saved,999_999,0,true))
    }
    @Test fun deliveredAlarmCannotReplay() {
        assertFalse(AlarmRecovery.missed(a,saved,2_000_000,1_000_000,true))
    }
    @Test fun removedOffsetsAndDisabledAlarmsAreIgnored() {
        assertFalse(AlarmRecovery.missed(a.copy(notify=false),saved,2_000_000,0,true))
        assertFalse(AlarmRecovery.missed(a,saved.copy(offset=5),2_000_000,0,true))
    }
    @Test fun normalDeliveryAllowsBriefDelayButNotStaleAudio() {
        assertFalse(AlarmRecovery.missed(a,saved,1_010_000,0,false))
        assertTrue(AlarmRecovery.missed(a,saved,1_180_001,0,false))
    }
    @Test fun chosenDateAndTimeRemainLinkedAfterReloadAndReschedule() {
        val cal=CoreCal(java.io.FileInputStream("src/main/assets/ummalqura.bin"))
        val zone=ZoneId.of("Asia/Riyadh")
        val today=LocalDate.of(2026,10,18)
        val selected=today.plusWeeks(1)
        val stored=a.copy(epochDay=selected.toEpochDay(),minuteOfDay=20*60+15)
        val restored=stored.copy()
        val now=today.atTime(10,0).atZone(zone).toInstant().toEpochMilli()
        val trigger=AppointmentTimes.nextTrigger(restored,now,zone,cal)!!
        assertEquals(selected.atTime(20,15).atZone(zone).toInstant().toEpochMilli(),trigger.triggerMillis)
        assertEquals(trigger,AppointmentTimes.nextTrigger(restored,now+60000,zone,cal))
        assertFalse(AlarmRecovery.missed(restored,trigger,now,0,true))
    }
}
