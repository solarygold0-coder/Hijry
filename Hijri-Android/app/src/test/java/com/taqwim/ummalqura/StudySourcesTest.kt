package com.taqwim.ummalqura
import org.json.JSONObject
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.URI
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[31])
class StudySourcesTest {
    private val now=Instant.parse("2026-12-01T10:00:00Z")
    private val url="https://www.spa.gov.sa/ar/N1234567"
    private fun page(title: String="تعليق الدراسة اليوم في تعليم عسير",body: String="تقرر تحويل الدراسة عن بعد في مدارس عسير اليوم",date: String="2026-12-01T08:00:00+03:00")=
        "<script type=\"application/ld+json\">"+JSONObject().put("@type","NewsArticle").put("headline",title).put("articleBody",body).put("datePublished",date).put("url",url)+"</script>"
    @Test fun officialStructuredArticleHasItsSourceAndRemoteType() {
        val n=StudySources.parse(EducationAuthority.ASEER,page(),url,now).notices.single()
        assertEquals(StudyDecision.REMOTE,n.decision);assertEquals(url,n.sourceUrl)
        assertEquals("2026-12-01",n.days.single().toString());assertEquals(now.toEpochMilli(),n.verifiedAt)
    }
    @Test fun regionNegationAndOldDatesCannotCreateAlerts() {
        assertTrue(StudySources.parse(EducationAuthority.RIYADH,page(),url,now).notices.isEmpty())
        assertTrue(StudySources.parse(EducationAuthority.ASEER,page(body="لا صحة لخبر تعليق الدراسة اليوم في عسير"),url,now).notices.isEmpty())
        assertTrue(StudySources.parse(EducationAuthority.ASEER,page(date="2025-12-01T08:00:00+03:00"),url,now).notices.isEmpty())
        assertTrue(StudySources.parse(EducationAuthority.ASEER,page(title="تعليق الدراسة اليوم في تعليم الرياض",body="قررت إدارة تعليم الرياض تعليق الدراسة اليوم. وتتوقع الأرصاد أمطارا على عسير"),url,now).notices.isEmpty())
        assertEquals(1,StudySources.parse(EducationAuthority.ASEER,page(date=""),url,now).unresolved)
    }
    @Test fun hostileHostsAndUserInfoAreRejected() {
        for(u in listOf("http://www.spa.gov.sa/ar","https://www.spa.gov.sa.evil.example/ar","https://user@www.spa.gov.sa/ar","https://127.0.0.1/","https://moe.gov.sa:444/"))assertFalse(u,StudySources.allowed(URI(u)))
        assertTrue(StudySources.allowed(URI(url)))
        assertTrue(StudySources.allowed(URI("https://www.moe.gov.sa/ar/updates-and-media/updates")))
    }
    @Test fun indexCandidatesDoNotFollowExternalLinks() {
        val html="<a href='/ar/N123'>تعليق الدراسة اليوم في عسير</a><a href='https://evil.example/'>تعليق الدراسة اليوم</a>"
        assertEquals(listOf("https://www.spa.gov.sa/ar/N123"),StudySources.candidates(html,URI("https://www.spa.gov.sa/ar")))
    }
}
