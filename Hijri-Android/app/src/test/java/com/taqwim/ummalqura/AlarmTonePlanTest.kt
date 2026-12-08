package com.taqwim.ummalqura

import com.taqwim.ummalqura.appointments.AlarmTonePlan
import org.junit.Assert.*
import org.junit.Test

class AlarmTonePlanTest {
    @Test fun missingSystemToneLeavesAnIndependentLocalFallback() {
        assertEquals(listOf("content://tone/old","android.resource://app/1"),
            AlarmTonePlan.sources("content://tone/old",null,"android.resource://app/1"))
        assertEquals(listOf("android.resource://app/1"),
            AlarmTonePlan.sources("",null,"android.resource://app/1"))
    }
    @Test fun duplicateSelectedAndSystemToneIsNotRetried() {
        assertEquals(listOf("content://tone/1","android.resource://app/1"),
            AlarmTonePlan.sources("content://tone/1","content://tone/1","android.resource://app/1"))
    }
    @Test fun vibrationAndSilentAlarmsNeverUseFallbackAudio() {
        assertTrue(AlarmTonePlan.sources("silent","content://tone/1","android.resource://app/1").isEmpty())
    }
    @Test fun existingSetupCanRecoverAlarmPermissionsWithoutLocation() {
        val granted=RequiredPermissions(true,true,false)
        assertTrue(granted.alarmReady)
        assertFalse(granted.ready)
        assertFalse(granted.copy(notifications=false).alarmReady)
    }
}
