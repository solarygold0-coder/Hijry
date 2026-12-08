package com.taqwim.ummalqura

import android.app.*
import android.content.*
import androidx.core.app.NotificationCompat
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[26,31,36])
class FastingVisibilityTest {
    private val c=RuntimeEnvironment.getApplication()
    private val choice=FastingSettings(enabled=true,types=setOf(FastingType.MONDAY,FastingType.THURSDAY),minute=1234)
    @Before fun setup() {
        Cal.initialize(c.assets.open("ummalqura.bin"))
        FastingStore.prefs(c).edit().clear().commit();OccasionPreferences.prefs(c).edit().clear().commit()
        if(android.os.Build.VERSION.SDK_INT>=33)shadowOf(c).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
    }
    @Test fun oldNotificationChoiceSurvivesUpgradeUntilExplicitlyChanged() {
        FastingStore.prefs(c).edit().putBoolean("notifications",false).commit()
        assertFalse(FastingStore.load(c).notifications);assertTrue(FASTING_KEY in OccasionPreferences.muted(c))
        assertTrue(OccasionPreferences.saveEvent(c,FASTING_KEY,true,true))
        assertTrue(FastingStore.load(c).notifications);assertFalse(FASTING_KEY in OccasionPreferences.muted(c))
    }
    @Test fun hidingKeepsScheduleNotificationChoiceAndFastingPreferences() {
        FastingStore.save(c,choice);FastingReminders.check(c)
        val before=FastingStore.load(c)
        val alarms=c.getSystemService(AlarmManager::class.java)
        val pending=shadowOf(alarms).scheduledAlarms.map {it.operation}
        assertTrue(pending.isNotEmpty())
        OccasionPreferences.saveEvent(c,FASTING_KEY,false,true)
        assertTrue(FASTING_KEY in OccasionPreferences.hidden(c));assertFalse(FASTING_KEY in OccasionPreferences.muted(c))
        assertEquals(before,FastingStore.load(c));assertEquals(pending,shadowOf(alarms).scheduledAlarms.map {it.operation})
    }
    @Test fun mutingCancelsOnlyFastingAndCannotBeUndoneByBackgroundCheck() {
        FastingStore.save(c,choice);FastingReminders.check(c)
        val manager=c.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("fixture","fixture",NotificationManager.IMPORTANCE_DEFAULT))
        fun post(tag: String,id: Int) {manager.notify(tag,id,NotificationCompat.Builder(c,"fixture").setSmallIcon(R.drawable.ic_calendar).build())}
        post("fasting",7501);post("other",99)
        OccasionPreferences.saveEvent(c,FASTING_KEY,true,false)
        assertFalse(FastingStore.load(c).notifications);assertFalse(FASTING_KEY in OccasionPreferences.hidden(c))
        assertTrue(manager.activeNotifications.none {it.tag=="fasting"});assertTrue(manager.activeNotifications.any {it.tag=="other"})
        FastingReminders.check(c)
        assertTrue(shadowOf(c.getSystemService(AlarmManager::class.java)).scheduledAlarms.isEmpty())
        assertTrue(manager.activeNotifications.none {it.tag=="fasting"})
    }
    @Test fun bothEditorsShareOneChoiceAndKeepVisibilityIndependent() {
        FastingStore.save(c,choice)
        OccasionPreferences.saveEvent(c,FASTING_KEY,false,false)
        assertFalse(FastingStore.load(c).notifications)
        FastingStore.save(c,FastingStore.load(c).copy(notifications=true))
        assertTrue(FASTING_KEY in OccasionPreferences.hidden(c));assertFalse(FASTING_KEY in OccasionPreferences.muted(c))
        OccasionPreferences.saveEvent(c,FASTING_KEY,true,true)
        FastingStore.save(c,FastingStore.load(c).copy(notifications=false))
        assertFalse(FASTING_KEY in OccasionPreferences.hidden(c));assertTrue(FASTING_KEY in OccasionPreferences.muted(c))
        assertEquals(choice.types,FastingStore.load(c).types);assertEquals(choice.minute,FastingStore.load(c).minute)
    }
    @Test fun catalogIncludesEveryConfigurableSpecialEventAndRetainsHiddenOrder() {
        val ids=OccasionChoices.catalog().keys.toList()
        for(id in listOf(FASTING_KEY,STUDY_KEY,"season",BillKind.TELECOM.id))assertTrue(id, id in ids)
        val moved=OccasionOrdering.move(ids,BillKind.TELECOM.id,FASTING_KEY)
        OccasionPreferences.saveOrder(c,moved)
        OccasionPreferences.saveEvent(c,BillKind.TELECOM.id,false,false)
        assertEquals(moved,OccasionPreferences.order(c))
        OccasionPreferences.saveEvent(c,BillKind.TELECOM.id,true,true)
        assertEquals(moved,OccasionOrdering.merge(ids,OccasionPreferences.order(c)))
    }
    @Test fun masterEventMuteStopsFastingWithoutChangingItsIndividualChoice() {
        FastingStore.save(c,choice)
        OccasionPreferences.prefs(c).edit().putBoolean("enabled",false).commit()
        FastingReminders.check(c)
        assertTrue(FastingStore.load(c).notifications)
        assertTrue(shadowOf(c.getSystemService(AlarmManager::class.java)).scheduledAlarms.isEmpty())
        OccasionPreferences.prefs(c).edit().putBoolean("enabled",true).commit()
        FastingReminders.check(c)
        assertTrue(shadowOf(c.getSystemService(AlarmManager::class.java)).scheduledAlarms.isNotEmpty())
    }

}
