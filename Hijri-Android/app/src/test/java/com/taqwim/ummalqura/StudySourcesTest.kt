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
    private fun spaPage(vararg items: JSONObject,details: JSONObject?=null): String {
        val props=JSONObject().put("mainNews",org.json.JSONArray(items.toList()))
        if(details!=null)props.put("newsDetails",details)
        return "<script id=\"__NEXT_DATA__\" type=\"application/json\">"+JSONObject().put("props",JSONObject().put("pageProps",props))+"</script>"
    }
    private fun spaItem(uuid: String="N1234567",locale: String="ar",title: String="تعليق الدراسة اليوم في تعليم عسير",
        content: String?="تقرر تحويل الدراسة عن بعد في مدارس عسير اليوم",published: Long=Instant.parse("2026-12-01T05:00:00Z").epochSecond)=
        JSONObject().put("uuid",uuid).put("locale",locale).put("title",title).put("content",content ?: JSONObject.NULL).put("published_at",published)
    @Test fun spaNextDataNewsIsRead() {
        val n=StudySources.parse(EducationAuthority.ASEER,spaPage(spaItem()),"https://www.spa.gov.sa/ar",now).notices.single()
        assertEquals(StudyDecision.REMOTE,n.decision);assertEquals(url,n.sourceUrl)
        assertEquals("2026-12-01",n.days.single().toString())
    }
    @Test fun spaArticleDetailsAreReadToo() {
        val r=StudySources.parse(EducationAuthority.ASEER,spaPage(details=spaItem()),url,now)
        assertEquals(1,r.scanned);assertEquals(1,r.notices.size)
    }
    @Test fun spaItemsWithForeignIdsOrLanguageAreIgnored() {
        val r=StudySources.parse(EducationAuthority.ASEER,spaPage(spaItem(uuid="../evil"),spaItem(locale="en")),"https://www.spa.gov.sa/ar",now)
        assertEquals(0,r.scanned)
    }
    @Test fun spaImplausibleTimestampCountsAsUnresolved() {
        for(t in listOf(0L,-5L,7_258_118_401L)) {
            val r=StudySources.parse(EducationAuthority.ASEER,spaPage(spaItem(published=t)),"https://www.spa.gov.sa/ar",now)
            assertTrue(r.notices.isEmpty());assertEquals(1,r.unresolved)
        }
    }
    @Test fun nextDataIsOnlyTrustedOnSpa() {
        val r=StudySources.parse(EducationAuthority.ASEER,spaPage(spaItem()),"https://www.moe.gov.sa/ar/updates-and-media/updates",now)
        assertEquals(0,r.scanned)
    }
    @Test fun spaIndexCandidatesComeFromNextData() {
        assertEquals(listOf("https://www.spa.gov.sa/ar/N1234567"),StudySources.candidates(spaPage(spaItem()),URI("https://www.spa.gov.sa/ar")))
    }
    @Test fun indexPageIsNotItsOwnCandidate() {
        val html="<a href='/ar'>تعليق الدراسة اليوم في عسير</a><a href='/ar/N123'>تعليق الدراسة اليوم في عسير</a>"
        assertEquals(listOf("https://www.spa.gov.sa/ar/N123"),StudySources.candidates(html,URI("https://www.spa.gov.sa/ar")))
    }
    @Test fun indexCandidatesDoNotFollowExternalLinks() {
        val html="<a href='/ar/N123'>تعليق الدراسة اليوم في عسير</a><a href='https://evil.example/'>تعليق الدراسة اليوم</a>"
        assertEquals(listOf("https://www.spa.gov.sa/ar/N123"),StudySources.candidates(html,URI("https://www.spa.gov.sa/ar")))
    }
}
