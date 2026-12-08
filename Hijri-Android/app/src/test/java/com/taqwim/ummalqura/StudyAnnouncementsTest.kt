package com.taqwim.ummalqura

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.json.JSONObject
import java.time.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[31])
class StudyAnnouncementsTest {
    private val day=LocalDate.of(2026,11,29)
    private val now=Instant.parse("2026-11-29T10:00:00Z")
    private fun page(title: String,published: String="2026-11-28T21:30:00Z",context: String="Riyadh",extra: String="") : String {
        val article=JSONObject().put("pageTitle",title).put("ArticleStartDate",published).put("Modified","2026-11-29T10:00:00Z")
        if(extra.isNotEmpty())article.put("Created",extra)
        val props=JSONObject().put("contextUrl",context).put("newsList",org.json.JSONArray().put(article))
        return "<script id=\"__NEXT_DATA__\" type=\"application/json\">"+JSONObject().put("props",JSONObject().put("pageProps",props))+"</script>"
    }
    private fun parse(html: String)=StudyAnnouncementParser.parse(EducationAuthority.RIYADH,html,now)
    @Test fun tomorrowUsesSaudiPublicationDay() {
        val n=parse(page("تقرر تحويل الدراسة عن بعد غداً")).notices.single()
        assertEquals(listOf(day.plusDays(1)),n.days);assertEquals(StudyDecision.REMOTE,n.decision)
    }
    @Test fun oldTomorrowDoesNotRollForwardWithModifiedDate() {
        assertTrue(parse(page("تعليق الدراسة غداً","2026-11-25T09:00:00Z")).notices.isEmpty())
    }
    @Test fun missingPublicationNeverUsesModified() {
        assertEquals(1,parse(page("تعليق الدراسة غداً","")).unresolved)
    }
    @Test fun createdFallbackIsAllowed() {
        assertEquals(1,parse(page("تعليق الدراسة غداً","",extra="2026-11-29T07:00:00Z")).notices.size)
    }
    @Test fun ambiguousDecisionGetsNoAlert() {
        for(t in listOf("احتمال تعليق الدراسة غداً","لا تعليق للدراسة غداً","دليل تحويل الدراسة عن بعد","حقيقة تعليق الدراسة غداً","توقع تعليق الدراسة غداً","لن يتم تعليق الدراسة غداً","في حال تعليق الدراسة غداً"))
            assertTrue(t,parse(page(t)).notices.isEmpty())
    }
    @Test fun unknownTargetDateIsVisibleAsUnresolvedOnly() {
        val p=parse(page("تعليق الدراسة بسبب الأمطار"));assertTrue(p.notices.isEmpty());assertEquals(1,p.unresolved)
    }
    @Test fun contradictoryWeekdayIsRejected() {
        assertTrue(StudyAnnouncementParser.dates("غدا الخميس",day).isEmpty())
    }
    @Test fun contradictoryExplicitDateIsRejected() {
        assertTrue(StudyAnnouncementParser.dates("غداً 2026/12/01",day).isEmpty())
    }
    @Test fun explicitArabicDigitsAccepted() {
        assertEquals(listOf(day.plusDays(1)),StudyAnnouncementParser.dates("الاثنين ٣٠/١١/٢٠٢٦",day))
    }
    @Test fun consecutiveNamedDaysAccepted() {
        assertEquals(listOf(day.plusDays(3),day.plusDays(4)),StudyAnnouncementParser.dates("الأربعاء والخميس",day))
    }
    @Test fun futurePublicationNotAccepted() {
        assertTrue(parse(page("تعليق الدراسة غدا","2026-11-30T07:00:00Z")).notices.isEmpty())
    }
    @Test fun returnToAttendanceHasDifferentType() {
        assertEquals(StudyDecision.RESUMED,parse(page("استئناف الدراسة الحضورية غدا")).notices.single().decision)
    }
    @Test fun wrongAuthorityRejected() {
        assertThrows(IllegalArgumentException::class.java) {parse(page("تعليق الدراسة غدا",context="Jeddah"))}
    }
    @Test fun changedPageSchemaIsFailureNotEmptySuccess() {
        assertThrows(IllegalArgumentException::class.java) {parse("<html>maintenance</html>")}
    }
    @Test fun sourceUrlsCannotRedirectToOtherHostOrRegion() {
        val a=EducationAuthority.RIYADH
        assertTrue(StudyAnnouncementParser.allowedUrl(a,java.net.URI(a.url)))
        for(u in listOf("http://sites.moe.gov.sa/riyadh/","https://sites.moe.gov.sa.evil.test/riyadh/","https://sites.moe.gov.sa/jeddah/","https://attacker@sites.moe.gov.sa/riyadh/","https://sites.moe.gov.sa/riyadh/../jeddah/"))
            assertFalse(u,StudyAnnouncementParser.allowedUrl(a,java.net.URI(u)))
    }
    @Test fun stableIdentityAvoidsDuplicateAlerts() {
        val html=page("تعليق الدراسة غداً")
        assertEquals(parse(html).notices.single().id,parse(html).notices.single().id)
    }
    @Test fun remoteTomorrowIsNotTheDayAfterTomorrow() {
        assertEquals(listOf(day.plusDays(1)),StudyAnnouncementParser.dates("الدراسة عن بعد غدًا",day))
        assertEquals(listOf(day.plusDays(2)),StudyAnnouncementParser.dates("تعليق الدراسة بعد غد",day))
        assertEquals(listOf(day.plusDays(1)),StudyAnnouncementParser.dates("تعليق الدراسة غدٍ",day))
    }

}
