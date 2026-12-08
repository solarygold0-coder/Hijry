package com.taqwim.ummalqura

import org.junit.Assert.*
import org.junit.Test
import java.time.*

class StudyPresentationTest {
    private val now=Instant.parse("2026-11-29T10:00:00Z").toEpochMilli()
    private val today=LocalDate.of(2026,11,29)
    private val settings=StudySettings(EducationAuthority.RIYADH,true,"test")
    private fun notice(kind: StudyDecision=StudyDecision.SUSPENDED,published: Long=now,day: LocalDate=today)=StudyAnnouncement("a".repeat(64),"قرار دراسي",published,listOf(day),kind)
    private fun snap(vararg notices: StudyAnnouncement)=StudySnapshot(settings,notices.toList(),now,now,"success",0,6)
    @Test fun noAnnouncementMeansNoCard() {assertNull(StudyPresentation.current(snap(),now))}
    @Test fun suspendedAndRemoteRemainDistinct() {
        assertEquals(StudyDecision.SUSPENDED,StudyPresentation.current(snap(notice()),now)?.decision)
        assertEquals(StudyDecision.REMOTE,StudyPresentation.current(snap(notice(StudyDecision.REMOTE)),now)?.decision)
    }
    @Test fun latestReturnAnnouncementHidesOldSuspension() {
        assertNull(StudyPresentation.current(snap(notice(published=now-1000),notice(StudyDecision.RESUMED)),now))
    }
    @Test fun pastAndFuturePublicationNeverAppearAsCurrentDecision() {
        assertNull(StudyPresentation.current(snap(notice(day=today.minusDays(1))),now))
        assertNull(StudyPresentation.current(snap(notice(published=now+1)),now))
    }
    @Test fun disabledStaleOrUnknownSourceCannotShowAnActiveCard() {
        val s=snap(notice())
        assertNull(StudyPresentation.current(s.copy(settings=settings.copy(enabled=false)),now))
        assertNull(StudyPresentation.current(s.copy(settings=settings.copy(authority=null)),now))
        assertNull(StudyPresentation.current(s.copy(checkedAt=now-3*3_600_000L),now))
    }
    @Test fun transientFailureKeepsOnlyStillFreshVerifiedDecisions() {
        val recent = snap(notice()).copy(status = "error")
        assertNotNull(StudyPresentation.current(recent, now))
        assertNull(StudyPresentation.current(recent.copy(checkedAt = now - 7_200_001L), now))
    }

    @Test fun tomorrowDecisionAppearsBeforeItsDay() {
        assertNotNull(StudyPresentation.current(snap(notice(day=today.plusDays(1))),now))
    }
    @Test fun checkingDoesNotFlashAwayAStillFreshVerifiedDecision() {
        val current=snap(notice())
        assertNotNull(StudyPresentation.current(current.copy(status="checking"),now))
        assertNull(StudyPresentation.current(current.copy(status="checking",checkedAt=now-3*3_600_000L),now))
    }

    @Test fun returnTomorrowDoesNotEraseTodaysSuspension() {
        val suspension=notice(published=now-1000)
        val resume=notice(StudyDecision.RESUMED,day=today.plusDays(1))
        assertEquals(StudyDecision.SUSPENDED,StudyPresentation.current(snap(suspension,resume),now)?.decision)
    }

}
