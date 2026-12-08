package com.taqwim.ummalqura
import org.junit.Assert.*
import org.junit.Test
import org.junit.Before
import java.time.*

class OccasionRemindersTest {
    private val zone=ZoneId.of("Asia/Riyadh")
    private val date=LocalDate.of(2026,10,19)
    private fun now(hour: Int=9,minute: Int=0)=date.atTime(hour,minute).atZone(zone).toInstant()
    @Before fun initialize() {Cal.initialize(java.io.FileInputStream("src/main/assets/ummalqura.bin"))}
    @Test fun alertsBeforePaymentButNotBeforeHoliday() {
        val p=OccasionCandidate("payment:SALARY","راتب",date.plusDays(1),true)
        val h=OccasionCandidate("holiday","عيد",date.plusDays(1))
        val result=OccasionReminderPlan.due(listOf(p,h),now(),zone,540)
        assertEquals(listOf(OccasionNotice(p,1)),result)
    }
    @Test fun alertsOnDayForPaymentsAndOccasions() {
        val events=listOf(OccasionCandidate("p","راتب",date,true),OccasionCandidate("h","عيد",date))
        assertEquals(events.map {OccasionNotice(it,0)},OccasionReminderPlan.due(events,now(),zone,540))
    }
    @Test fun waitsUntilChosenLocalTime() {
        val events=listOf(OccasionCandidate("h","عيد",date))
        assertTrue(OccasionReminderPlan.due(events,now(8,59),zone,540).isEmpty())
        assertEquals(1,OccasionReminderPlan.due(events,now(9),zone,540).size)
    }
    @Test fun reopeningLateStillDeliversOnlyToday() {
        val events=listOf(OccasionCandidate("old","قديم",date.minusDays(1),true),OccasionCandidate("today","اليوم",date))
        assertEquals(listOf("today"),OccasionReminderPlan.due(events,now(23,59),zone,540).map {it.event.id})
    }
    @Test fun deliveryKeysSeparatePhasesAndMonths() {
        val p=OccasionCandidate("payment:SALARY","راتب",date,true)
        assertNotEquals(OccasionNotice(p,0).deliveryKey,OccasionNotice(p,1).deliveryKey)
        assertNotEquals(OccasionNotice(p,0).deliveryKey,OccasionNotice(p.copy(date=date.plusMonths(1)),0).deliveryKey)
    }
    @Test fun nextCheckIncludesLaterTodayAndThenTomorrow() {
        assertEquals(now(),OccasionReminderPlan.nextCheck(now(8),zone,540))
        assertEquals(date.plusDays(1).atTime(9,0).atZone(zone).toInstant(),OccasionReminderPlan.nextCheck(now(),zone,540))
    }
    @Test fun dailyCheckUsesCivilTimeAcrossDstNotTwentyFourHours() {
        val dst=ZoneId.of("Europe/Berlin")
        val before=LocalDate.of(2026,3,28).atTime(10,0).atZone(dst).toInstant()
        assertEquals(LocalDate.of(2026,3,29).atTime(9,0).atZone(dst).toInstant(),OccasionReminderPlan.nextCheck(before,dst,540))
    }
    @Test fun salaryStableIdentitySurvivesMonthLabelChange() {
        val a=Cal.upcoming(date,400).first {it.id=="payment:SALARY"}
        val b=Cal.upcoming(date.plusMonths(1),400).first {it.id=="payment:SALARY"}
        assertEquals(a.id,b.id);assertNotEquals(a.name,b.name)
    }
    @Test fun orderSurvivesNewEntriesAndDiscardsStaleDuplicates() {
        assertEquals(listOf("salary","eid","new"),OccasionOrdering.merge(listOf("eid","salary","new"),listOf("salary","gone","salary","eid")))
        assertEquals(listOf("eid","salary"),OccasionOrdering.merge(listOf("eid","salary"),emptyList()))
    }
    @Test fun movingBothDirectionsPreservesEveryCategory() {
        val ids=listOf("a","b","c")
        assertEquals(listOf("b","c","a"),OccasionOrdering.move(ids,"a","c"))
        assertEquals(listOf("c","a","b"),OccasionOrdering.move(ids,"c","a"))
        assertEquals(ids,OccasionOrdering.move(ids,"missing","a"))
    }
    @Test fun setupRequiresEveryPermissionWithoutBypass() {
        for(mask in 0..7)assertEquals(mask==7,RequiredPermissions(mask and 1!=0,mask and 2!=0,mask and 4!=0).ready)
    }
    @Test fun duplicateCandidateCannotGenerateDuplicateNotification() {
        val e=OccasionCandidate("id","موعد",date)
        assertEquals(1,OccasionReminderPlan.due(listOf(e,e),now(),zone,540).size)
    }
    @Test fun chosenCompanyDayParticipatesInTomorrowReminder() {
        val payDate=CustomPayroll.next(date,20,PayWeekend.NONE)
        val e=OccasionCandidate("company:ARAMCO","أرامكو",payDate,true)
        assertEquals(1,OccasionReminderPlan.due(listOf(e),now(),zone,540).single().daysBefore)
    }
    @Test fun interruptedDeliveryRetriesInThirtyMinutesInsteadOfTomorrow() {
        assertEquals(now().plusSeconds(1800),OccasionReminderPlan.retryCheck(now(),zone,540,date.minusDays(1).toEpochDay()))
        assertEquals(date.plusDays(1).atTime(9,0).atZone(zone).toInstant(),
            OccasionReminderPlan.retryCheck(now(),zone,540,date.toEpochDay()))
    }
    @Test fun delayAcrossMidnightRecoversPreviousCivilDayBeforeTodaysTime() {
        assertEquals(listOf(date.minusDays(1)),OccasionReminderPlan.scanDates(now(0,5),zone,540,date.minusDays(2).toEpochDay()))
        assertTrue(OccasionReminderPlan.scanDates(now(0,5),zone,540,date.minusDays(1).toEpochDay()).isEmpty())
    }
    @Test fun initialInstallDoesNotReplayHistoricalEventsAndBacklogIsBounded() {
        assertTrue(OccasionReminderPlan.scanDates(now(8),zone,540,null).isEmpty())
        assertEquals(listOf(date),OccasionReminderPlan.scanDates(now(),zone,540,null))
        assertEquals(listOf(date.minusDays(2),date.minusDays(1),date),
            OccasionReminderPlan.scanDates(now(),zone,540,date.minusDays(300).toEpochDay()))
    }
}
