package com.taqwim.ummalqura
import org.junit.Test
import org.junit.Assert.*
import java.time.*
class StudyQualityTest {
    @Test fun requestsQuestionsAndNegationNeverBecomeConfirmedDecisions() {
        for(t in listOf("هل تقرر تحويل الدراسة عن بعد غدا","مطالبات تعليق الدراسة غدا","نطالب بتعليق الدراسة غدا","عدم تحويل الدراسة عن بعد غدا","لن تكون الدراسة عن بعد غدا"))assertNull(t,StudyAnnouncementParser.decision(t))
        assertEquals(StudyDecision.REMOTE,StudyAnnouncementParser.decision("تقرر استمرار الدراسة عبر منصة مدرستي غدا"))
        assertEquals(StudyDecision.REMOTE,StudyAnnouncementParser.decision("تستمر الدراسة عن بعد غدا"))
    }
    @Test fun expiredAndCancelledRecordsAreNotActiveNotifications() {
        val now=Instant.parse("2026-11-30T10:00:00Z").toEpochMilli()
        val today=LocalDate.of(2026,11,30)
        fun notice(id: String,kind: StudyDecision,day: LocalDate,published: Long)=StudyAnnouncement(id,"قرار",published,listOf(day),kind)
        val expired=notice("past",StudyDecision.SUSPENDED,today.minusDays(1),now-5000)
        val cancelled=notice("cancelled",StudyDecision.SUSPENDED,today,now-2000)
        val resume=notice("resume",StudyDecision.RESUMED,today,now-1000)
        val s=StudySnapshot(StudySettings(EducationAuthority.ASEER,true,"r"),listOf(expired,cancelled,resume),now,now,"success",0,3)
        assertEquals(listOf("resume"),StudyPresentation.active(s,now).map {it.id})
        assertNull(StudyPresentation.current(s,now))
    }
    @Test fun partialReturnDoesNotCancelAnotherDistrict() {
        val now=Instant.parse("2026-11-30T10:00:00Z").toEpochMilli()
        val today=LocalDate.of(2026,11,30)
        val suspension=StudyAnnouncement("s","تعليق الدراسة اليوم في أبها",now-2000,listOf(today),StudyDecision.SUSPENDED)
        val elsewhere=StudyAnnouncement("r","استئناف الدراسة الحضورية اليوم في خميس مشيط",now-1000,listOf(today),StudyDecision.RESUMED)
        val s=StudySnapshot(StudySettings(EducationAuthority.ASEER,true,"r"),listOf(suspension,elsewhere),now,now,"success",0,2)
        assertEquals("s",StudyPresentation.current(s,now)?.id)
        val same=elsewhere.copy(title="استئناف الدراسة الحضورية اليوم في أبها")
        assertNull(StudyPresentation.current(s.copy(notices=listOf(suspension,same)),now))
    }

    @Test fun refreshingAnotherSourceDoesNotRenewAnOldNotice() {
        val now=Instant.parse("2026-12-01T10:00:00Z").toEpochMilli()
        val n=StudyAnnouncement("a","تعليق الدراسة اليوم في عسير",now-4*3_600_000L,listOf(LocalDate.of(2026,12,1)),StudyDecision.SUSPENDED,"https://www.spa.gov.sa/ar/N1",now-3*3_600_000L)
        val s=StudySnapshot(StudySettings(EducationAuthority.ASEER,true,"r"),listOf(n),now,now,"success",0,1)
        assertTrue(StudyPresentation.active(s,now).isEmpty())
    }

}
