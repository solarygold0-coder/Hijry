package com.taqwim.ummalqura

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[31])
class StudyAudit572Test {
    private val now=Instant.parse("2026-12-01T10:00:00Z")
    private val article="https://www.spa.gov.sa/ar/N1234567"
    private fun page(title: String,body: String="",url: String=article): String =
        "<script type=\"application/ld+json\">"+JSONObject().put("@type","NewsArticle")
            .put("headline",title).put("articleBody",body).put("datePublished","2026-12-01T08:00:00+03:00")
            .put("url",url)+"</script>"
    private fun parse(title: String,body: String="")=StudySources.parse(EducationAuthority.ASEER,page(title,body),article,now)

    @Test fun mentionOfWeatherDoesNotTransferAnotherRegionsDecision() {
        for(headline in listOf("أمطار على عسير وتعليق الدراسة اليوم في تعليم الرياض", "أمطار في عسير وتعليق الدراسة اليوم في تعليم الرياض"))
            assertTrue(headline,parse(headline,"قررت إدارة تعليم الرياض تعليق الدراسة اليوم").notices.isEmpty())
        assertTrue(parse("تعليق الدراسة اليوم في تعليم الرياض","تقرر تعليق الدراسة اليوم في مدارس الرياض بسبب أمطار في عسير").notices.isEmpty())
    }
    @Test fun explicitExclusionPreventsNationalOrRegionalAlert() {
        assertTrue(parse("تعليق الدراسة اليوم في جميع مناطق المملكة باستثناء عسير").notices.isEmpty())
        assertTrue(parse("تعليق الدراسة اليوم في جميع مدارس المملكة","تقرر تعليق الدراسة اليوم في جميع مدارس المملكة ما عدا تعليم عسير").notices.isEmpty())
    }
    @Test fun weatherExplanationDoesNotTurnAConfirmedDecisionIntoAnUncertainty() {
        val result=parse("تعليق الدراسة اليوم في تعليم عسير","تقرر تحويل الدراسة عن بعد في مدارس عسير اليوم بناء على تقارير الأرصاد والأمطار المتوقعة")
        assertEquals(StudyDecision.REMOTE,result.notices.single().decision)
        assertEquals(StudyDecision.REMOTE,StudyAnnouncementParser.decision("تقرر تحويل الدراسة عن بعد اليوم بسبب توقعات الأمطار"))
        assertNull(StudyAnnouncementParser.decision("توقع تعليق الدراسة غدا"))
        assertEquals(StudyDecision.REMOTE,StudyAnnouncementParser.decision("تنفيذ قرار تحويل الدراسة عن بعد اليوم"))
        assertEquals(StudyDecision.REMOTE,StudyAnnouncementParser.decision("تقرر تحويل الدراسة عن بعد اليوم في الظروف الحالية"))
    }
    @Test fun questionsDenialsAndConflictingTypesRemainUnconfirmed() {
        assertTrue(parse("هل تعلق الدراسة اليوم في تعليم عسير","تقرر تعليق الدراسة اليوم في تعليم عسير").notices.isEmpty())
        assertTrue(parse("تعليق الدراسة اليوم في تعليم عسير","لا صحة لخبر تعليق الدراسة اليوم في تعليم عسير").notices.isEmpty())
        assertTrue(parse("تعليق الدراسة اليوم في تعليم عسير","تقرر استئناف الدراسة الحضورية اليوم في تعليم عسير").notices.isEmpty())
    }
    @Test fun directDecisionScopeAndUnqualifiedRemoteClarificationAreAccepted() {
        assertEquals(StudyDecision.SUSPENDED,parse("تعليق الدراسة اليوم في عسير").notices.single().decision)
        assertEquals(StudyDecision.REMOTE,parse("تعليق الدراسة اليوم في تعليم عسير","تقرر تحويل الدراسة عن بعد اليوم").notices.single().decision)
        assertEquals(StudyDecision.SUSPENDED,parse("تعليق الدراسة اليوم في جميع مدارس المملكة").notices.single().decision)
    }
    @Test fun canonicalArticleIdentityIsStableAcrossIndexAndArticleFetch() {
        val html=page("تعليق الدراسة اليوم في تعليم عسير",url=article+"?utm_source=home#content")
        val fromIndex=StudySources.parse(EducationAuthority.ASEER,html,"https://www.spa.gov.sa/ar",now).notices.single()
        val fromPage=StudySources.parse(EducationAuthority.ASEER,html,article,now).notices.single()
        assertEquals(article,fromIndex.sourceUrl);assertEquals(fromIndex.id,fromPage.id)
    }
    @Test fun foreignCanonicalCannotReplaceTheTrustedSource() {
        val html=page("تعليق الدراسة اليوم في تعليم عسير",url="https://evil.example/article")
        assertEquals(article,StudySources.parse(EducationAuthority.ASEER,html,article,now).notices.single().sourceUrl)
    }
    @Test fun failedDecisionCandidateIsPartialEvenWhenIndexContainsAnUnrelatedArticle() {
        val index=page("خبر عام لا يخص الدراسة",url="https://www.spa.gov.sa/ar/Nother")+
            "<a href='/ar/Ncandidate'>تعليق الدراسة اليوم في تعليم عسير</a>"
        val result=StudySources.collectFrom(EducationAuthority.ASEER,now,android.os.SystemClock.elapsedRealtime()+60_000) {url,_->
            if(url=="https://www.spa.gov.sa/ar")index to url else throw IOException("offline")
        }
        assertEquals("partial",result.second["spa"])
        assertEquals("unavailable",result.second["moe"])
    }
    @Test fun unreadableDecisionDetailDoesNotBecomeACompleteSourceSuccess() {
        val index="<a href='/ar/Ncandidate'>تعليق الدراسة اليوم في تعليم عسير</a>"
        val result=StudySources.collectFrom(EducationAuthority.ASEER,now,android.os.SystemClock.elapsedRealtime()+60_000) {url,_->
            when(url) {
                "https://www.spa.gov.sa/ar"->index to url
                "https://www.spa.gov.sa/ar/Ncandidate"->"<html>maintenance</html>" to url
                else->throw IOException("offline")
            }
        }
        assertEquals("partial",result.second["spa"])
    }
}
