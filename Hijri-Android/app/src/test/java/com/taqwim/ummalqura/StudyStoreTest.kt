package com.taqwim.ummalqura

import android.app.job.JobScheduler
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[31])
class StudyStoreTest {
    private val c=ApplicationProvider.getApplicationContext<Context>()
    private val now=System.currentTimeMillis()
    private val item=StudyAnnouncement("a".repeat(64),"تعليق الدراسة اليوم",now,listOf(LocalDate.now(StudyAnnouncementParser.zone)),StudyDecision.SUSPENDED)
    @Before fun clear() {StudyStore.prefs(c).edit().clear().commit();OccasionPreferences.prefs(c).edit().clear().commit();c.getSystemService(JobScheduler::class.java).cancelAll()}
    @Test fun disabledByDefaultWithoutExtraPermissions() {assertFalse(StudyStore.settings(c).enabled);StudyUpdates.schedule(c);assertNull(c.getSystemService(JobScheduler::class.java).getPendingJob(StudyUpdates.JOB))}
    @Test fun oldRegionCannotOverwriteNewSelection() {
        StudyStore.saveSettings(c,EducationAuthority.RIYADH,true);val old=StudyStore.settings(c)
        StudyStore.saveSettings(c,EducationAuthority.JEDDAH,true)
        assertFalse(StudyStore.accept(c,old.token,StudyParseResult(listOf(item),0,1),now));assertTrue(StudyStore.snapshot(c).notices.isEmpty())
    }
    @Test fun disableInvalidatesInflightRequest() {
        StudyStore.saveSettings(c,EducationAuthority.RIYADH,true);val old=StudyStore.settings(c)
        StudyStore.saveSettings(c,EducationAuthority.RIYADH,false)
        assertFalse(StudyStore.accept(c,old.token,StudyParseResult(listOf(item),0,1),now))
    }
    @Test fun failuresPreserveCacheWithErrorStatus() {
        StudyStore.saveSettings(c,EducationAuthority.RIYADH,true);val s=StudyStore.settings(c)
        assertTrue(StudyStore.accept(c,s.token,StudyParseResult(listOf(item),1,6),now))
        StudyStore.state(c,s.token,"error")
        val snap=StudyStore.snapshot(c);assertEquals("error",snap.status);assertEquals(listOf(item),snap.notices);assertEquals(1,snap.unresolved)
    }
    @Test fun successfulEmptyResultReplacesOldDecision() {
        StudyStore.saveSettings(c,EducationAuthority.RIYADH,true);val s=StudyStore.settings(c)
        StudyStore.accept(c,s.token,StudyParseResult(listOf(item),0,1),now)
        StudyStore.accept(c,s.token,StudyParseResult(emptyList(),0,6),now+1)
        assertTrue(StudyStore.snapshot(c).notices.isEmpty());assertEquals("success",StudyStore.snapshot(c).status)
    }
    @Test fun corruptedSettingsAndCacheDoNotCrashScreen() {
        StudyStore.prefs(c).edit().putInt("authority",2).putString("enabled","bad").putString("checked_at","bad").putString("records","broken").commit()
        assertFalse(StudyStore.snapshot(c).settings.enabled)
        OccasionPreferences.prefs(c).edit().putInt("hidden_events",8).putBoolean("muted_events",true).commit()
        assertTrue(OccasionPreferences.hidden(c).isEmpty());assertTrue(OccasionPreferences.muted(c).isEmpty())
        OccasionPreferences.prefs(c).edit().putString("minute","bad").putString("enabled","bad").putString("TELECOM_bill_day","bad").putInt("TELECOM_bill_enabled",3).commit()
        assertEquals(540,OccasionPreferences.minute(c));assertTrue(OccasionPreferences.enabled(c));assertNotNull(OccasionPreferences.billDays(c))
    }
    @Test fun networkJobIsPersistentAndSeparateFromWeather() {
        StudyStore.saveSettings(c,EducationAuthority.RIYADH,true);StudyUpdates.schedule(c,true)
        val jobs=c.getSystemService(JobScheduler::class.java);val job=jobs.getPendingJob(StudyUpdates.JOB)!!
        assertTrue(job.isPersisted);assertEquals(30*60_000L,job.intervalMillis);assertEquals(android.app.job.JobInfo.NETWORK_TYPE_ANY,job.networkType)
        assertNotNull(jobs.getPendingJob(StudyUpdates.IMMEDIATE))
        StudyStore.saveSettings(c,EducationAuthority.RIYADH,false);StudyUpdates.schedule(c)
        assertNull(jobs.getPendingJob(StudyUpdates.JOB));assertNull(jobs.getPendingJob(StudyUpdates.IMMEDIATE))
    }
    @Test fun catalogAndNotificationDestinationIncludeStudyCard() {
        assertTrue(OccasionChoices.catalog().containsKey(STUDY_KEY))
        assertEquals(LaunchDestination.STUDY_UPDATES,LaunchDestination.fromIntent(android.content.Intent().putExtra("open_study_updates",true)))
    }
    private fun cache() {
        StudyStore.saveSettings(c,EducationAuthority.RIYADH,true)
        StudyStore.accept(c,StudyStore.settings(c).token,StudyParseResult(listOf(item),0,1),now)
    }
    @Test fun newAnnouncementPostedOnceAndOpensStudyPage() {
        cache();StudyNotifications.deliver(c,now)
        val m=c.getSystemService(android.app.NotificationManager::class.java)
        val n=m.activeNotifications.single {it.tag?.startsWith("study:")==true}
        assertEquals("إعلان دراسي • "+EducationAuthority.RIYADH.title,n.notification.extras.getString(android.app.Notification.EXTRA_TITLE))
        m.cancel(n.tag,n.id)
        StudyNotifications.deliver(c,now+1000)
        assertTrue(m.activeNotifications.isEmpty())
        assertTrue((StudyStore.prefs(c).all["sent"] as Set<*>).contains(item.id))
    }
    @Test fun mutedAndStaleOrFailedSourcesNeverSend() {
        cache();OccasionPreferences.saveEvent(c,STUDY_KEY,true,false);StudyNotifications.deliver(c,now)
        assertFalse(StudyStore.prefs(c).contains("sent"))
        OccasionPreferences.saveEvent(c,STUDY_KEY,true,true)
        StudyNotifications.deliver(c,now+3*3_600_000L)
        assertFalse(StudyStore.prefs(c).contains("sent"))
        StudyStore.state(c,StudyStore.settings(c).token,"error");StudyNotifications.deliver(c,now)
        assertFalse(StudyStore.prefs(c).contains("sent"))
    }
    @Test fun disablingChannelDoesNotConsumeFutureNotification() {
        cache();val m=c.getSystemService(android.app.NotificationManager::class.java)
        m.createNotificationChannel(android.app.NotificationChannel(StudyNotifications.CHANNEL,"study",android.app.NotificationManager.IMPORTANCE_NONE))
        StudyNotifications.deliver(c,now)
        assertFalse(StudyStore.prefs(c).contains("sent"))
    }
    @Test fun globalOccasionMuteIsRespected() {
        cache();OccasionPreferences.prefs(c).edit().putBoolean("enabled",false).commit()
        StudyNotifications.deliver(c,now);assertFalse(StudyStore.prefs(c).contains("sent"))
    }

    @Test fun studyNotificationExpiresAtTheEndOfItsLastCoveredDay() {
        cache();StudyNotifications.deliver(c,now)
        val n=c.getSystemService(android.app.NotificationManager::class.java).activeNotifications.single {it.tag?.startsWith("study:")==true}
        val end=item.days.single().plusDays(1).atStartOfDay(StudyAnnouncementParser.zone).toInstant().toEpochMilli()
        assertEquals((end-now).coerceIn(60_000L,8*86_400_000L),n.notification.timeoutAfter)
    }
    @Test fun successfulRefreshRemovesPreviouslyPostedDecisionThatIsNoLongerActive() {
        cache();StudyNotifications.deliver(c,now)
        val m=c.getSystemService(android.app.NotificationManager::class.java)
        assertTrue(m.activeNotifications.any {it.tag?.startsWith("study:")==true})
        StudyStore.accept(c,StudyStore.settings(c).token,StudyParseResult(emptyList(),0,1),now+1000)
        StudyNotifications.deliver(c,now+1000)
        assertFalse(m.activeNotifications.any {it.tag?.startsWith("study:")==true})
    }

}
