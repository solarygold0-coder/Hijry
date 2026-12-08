package com.taqwim.ummalqura

import java.time.Instant

/** Dated official records only; a successful fetch is not proof every school is covered. */
internal object StudyPresentation {
    fun active(snapshot: StudySnapshot,now: Long=System.currentTimeMillis()): List<StudyAnnouncement> {
        if(!snapshot.settings.enabled || snapshot.settings.authority==null || snapshot.status !in setOf("success","checking","error") || now-snapshot.checkedAt !in 0..2*3_600_000L)return emptyList()
        val today=Instant.ofEpochMilli(now).atZone(StudyAnnouncementParser.zone).toLocalDate()
        val active=snapshot.notices.filter {it.published<=now && (it.verifiedAt==0L || now-it.verifiedAt in 0..2*3_600_000L)}
        return active.mapNotNull {n->
            val days=n.days.filter {day->day>=today && day<=today.plusDays(7) && (n.decision==StudyDecision.RESUMED || active.none {other->
                other.decision==StudyDecision.RESUMED && other.published>=n.published && day in other.days && covers(other,n)
            })}
            n.copy(days=days).takeIf {days.isNotEmpty()}
        }.sortedWith(compareBy<StudyAnnouncement> {it.days.minOrNull()}.thenByDescending {it.published})
    }
    // A return for one district must not erase another district's suspension.
    // Compare residual scope conservatively; unknown/different wording stays visible for review.
    private fun covers(resume: StudyAnnouncement, suspension: StudyAnnouncement): Boolean {
        fun scope(title: String): String {
            val s=OccasionSearch.normalize(title)
            if(listOf("جميع مدارس المنطقه","كافه مدارس المنطقه","جميع مدارس الاداره").any {it in s} &&
                listOf("باستثناء","بعض","فقط").none {it in s})return "*"
            val common=setOf("تقرر","تكون","استمرار","اعتماد","تحويل","تحويلها","الي","علي","من","تعليق","استيناف","عوده","انتظام","الدراسه","دراسه","التعليم","تعليم","الحضوري","الحضوريه","الحضور","عن","بعد","غدا","غد","اليوم","اعتبارا","يوم","قرار","دراسي")
            val weekdays=setOf("الاحد","الاثنين","الثلاثاء","الاربعاء","الخميس","الجمعه","السبت")
            return s.split(' ').filter {it !in common && it !in weekdays && it.any(Char::isLetter)}.joinToString(" ")
        }
        val r=scope(resume.title);val original=scope(suspension.title)
        return r=="*" || r==original
    }
    fun current(snapshot: StudySnapshot,now: Long=System.currentTimeMillis()): StudyAnnouncement? =
        active(snapshot,now).firstOrNull {it.decision!=StudyDecision.RESUMED}
}
