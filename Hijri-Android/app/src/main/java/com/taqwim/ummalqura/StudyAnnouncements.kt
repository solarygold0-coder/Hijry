package com.taqwim.ummalqura

import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.security.MessageDigest
import java.time.*

/** Authority links published by the Ministry directory; no weather-based suspension inference. */
enum class EducationAuthority(val slug: String,private val arabic: String,private val english: String) {
    NORTH("north","الحدود الشمالية","Northern Borders"), JOUF("jouf","الجوف","Al Jouf"),
    TABUK("tabuk","تبوك","Tabuk"), HAIL("hail","حائل","Hail"), EASTERN("sharqia","المنطقة الشرقية","Eastern Region"),
    AHSA("ahsaa","الأحساء","Al Ahsa"), RIYADH("riyadh","الرياض","Riyadh"), QASSIM("qassim","القصيم","Qassim"),
    MADINAH("madinah","المدينة المنورة","Madinah"), MAKKAH("makkah","مكة المكرمة","Makkah"),
    TAIF("taif","الطائف","Taif"), JEDDAH("jeddah","جدة","Jeddah"), BAHA("baha","الباحة","Al Baha"),
    ASEER("aseer","عسير","Aseer"), NAJRAN("najran","نجران","Najran"), JAZAN("jazan","جازان","Jazan");
    val title get()=tr("تعليم $arabic","$english Education")
    val searchText: String get()="$arabic $english $slug تعليم إدارة التعليم منطقة education region authority "+when(this) {
        ASEER->"أبها خميس مشيط abha khamis mushait asir جنوب المنطقة الجنوبية southern south"
        JAZAN->"جيزان jizan جنوب المنطقة الجنوبية southern south"
        NAJRAN,BAHA->"جنوب المنطقة الجنوبية southern south"
        NORTH,JOUF,TABUK,HAIL->"شمال northern north"
        EASTERN,AHSA->"شرق eastern east"
        else->""
    }
    fun mentionsSchoolRegion(text: String): Boolean {
        val s=OccasionSearch.normalize(text)
        val n=Regex.escape(OccasionSearch.normalize(arabic))
        return Regex("(?:تعليم|التعليم|مدارس|مدارس تعليم)(?: بمنطقه| بمحافظه| منطقه| محافظه)? "+n+"(?: |$)").containsMatchIn(s)
    }
    /** Direct scope words, not an incidental mention of weather in the region. */
    fun mentionsDecisionRegion(text: String): Boolean {
        val s=OccasionSearch.normalize(text)
        val n=Regex.escape(OccasionSearch.normalize(arabic))
        val timing="(?:اليوم|غدا|غد|يوم|صباحا|مساء|الاحد|الاثنين|الثلاثاء|الاربعاء|الخميس|الجمعه|السبت|الحضوريه|الحضوري|عن|بعد|عبر|منصه|مدرستي|[0-9٠-٩]+)"
        return mentionsSchoolRegion(s) || Regex("(?:الدراسه|الحضور|التعليم الحضوري|التعليم عن بعد)(?: "+timing+"){0,10} (?:في|بمنطقه|بمحافظه) "+n+"(?: |$)").containsMatchIn(s)
    }
    fun excludedFrom(text: String): Boolean {
        val s=OccasionSearch.normalize(text)
        return Regex("(?:باستثناء|ما عدا|عدا|يستثني|لا يشمل)(.*?)(?:[.!؟؛]|$)").findAll(s)
            .any {mentionsRegion(it.groupValues[1])}
    }
    fun mentionsRegion(text: String): Boolean {
        val s=OccasionSearch.normalize(text)
        return listOf(arabic,english).any {name->
            val n=OccasionSearch.normalize(name)
            Regex("(?:^| )"+Regex.escape(n)+"(?: |$)").containsMatchIn(s)
        }
    }
    val url get()="https://sites.moe.gov.sa/$slug/"
}
enum class StudyDecision { REMOTE, SUSPENDED, RESUMED;
    val title get()=when(this) {
        REMOTE->tr("تحويل إلى التعليم عن بُعد","Switch to distance learning")
        SUSPENDED->tr("تعليق الحضور","In-person attendance suspended")
        RESUMED->tr("عودة الحضور","In-person attendance resumed")
    }
}
data class StudyAnnouncement(val id: String,val title: String,val published: Long,val days: List<LocalDate>,val decision: StudyDecision,val sourceUrl: String?=null,val verifiedAt: Long=0)
data class StudyParseResult(val notices: List<StudyAnnouncement>,val unresolved: Int,val scanned: Int)

internal object StudyAnnouncementParser {
    val zone: ZoneId=ZoneId.of("Asia/Riyadh")
    private val script=Regex("<script\\b[^>]*\\bid\\s*=\\s*[\"']__NEXT_DATA__[\"'][^>]*>(.*?)</script\\s*>",setOf(RegexOption.IGNORE_CASE,RegexOption.DOT_MATCHES_ALL))
    private val datePattern=Regex("(?<!\\d)(\\d{1,4})[/-](\\d{1,2})[/-](\\d{1,4})(?!\\d)")
    private val week=listOf("الاحد","الاثنين","الثلاثاء","الاربعاء","الخميس","الجمعه","السبت")
    fun allowedUrl(authority: EducationAuthority,url: URI): Boolean {
        val u=url.normalize()
        return u.scheme=="https" && u.host=="sites.moe.gov.sa" && u.userInfo==null && u.port in listOf(-1,443) &&
            u.path.trim('/').substringBefore('/').equals(authority.slug,true)
    }
    /** Causal weather explanation is not part of the geographical decision scope. */
    fun decisionContext(text: String): String {
        val s=OccasionSearch.normalize(text)
        return Regex("(?:^| )(?:بسبب|بناء علي|استنادا الي|نظرا ل|وفق تقارير|جراء)(?: |$)")
            .find(s)?.let {s.substring(0,it.range.first).trim()} ?: s
    }
    fun deniesDecision(text: String): Boolean {
        val s=OccasionSearch.normalize(text)
        return listOf("شائعه","حقيقه","نفي","ينفي","تنفي","عدم تعليق","لا تعليق","لم يصدر","لم يتقرر","لن تعلق","لم تعلق","لن يتم","لم يتم","لا يوجد","لا صحه","الغاء تعليق","عدم تحويل","لا تحويل","لن تكون","لن تتحول","لم تقرر")
            .any {Regex("(?:^| )و?"+Regex.escape(it)+"(?: |$)").containsMatchIn(s)}
    }
    fun decision(title: String): StudyDecision? {
        if(deniesDecision(title))return null
        val s=decisionContext(title)
        if(listOf("دليل","دليلك","اليه","الاليه","ضوابط","احتمال","احتمالات","في حال","في حاله","صلاحيات","صلاحيه","مطالبه","مطالبات","يطالب","يطالبون","هل سيتم","هل تم","هل تعلق","هل الدراسه","مقترح","نطالب","نناشد")
            .any {Regex("(?:^| )و?"+Regex.escape(it)+"(?: |$)").containsMatchIn(s)})return null
        // Match an uncertainty word; do not reject the unrelated word "المتوقعة".
        if(Regex("(?:^| )(?:هل|توقع|توقعات|يتوقع|نتوقع|متوقع)(?: |$)").containsMatchIn(s))return null
        if(listOf("استيناف الدراسه الحضوريه","عوده الدراسه الحضوريه","استيناف التعليم الحضوري","انتظام الدراسه الحضوريه").any {it in s})return StudyDecision.RESUMED
        if("الدراسه" !in s && "التعليم" !in s)return null
        if(("عن بعد" in s || "عبر منصه مدرستي" in s) && listOf("تحويل","تقرر","تكون","اعتماد","استمرار","تستمر","تواصل").any {it in s})return StudyDecision.REMOTE
        if("تعليق الدراسه" in s || "تعليق الحضور" in s || "تعليق التعليم الحضوري" in s)return StudyDecision.SUSPENDED
        return null
    }
    fun dates(title: String,published: LocalDate): List<LocalDate> {
        val raw=buildString {title.forEach {c->append(when(c) {in '٠'..'٩'->'0'+(c-'٠');in '۰'..'۹'->'0'+(c-'۰');else->c})}}
        val s=OccasionSearch.normalize(raw)
        val explicit=linkedSetOf<LocalDate>()
        val matches=datePattern.findAll(raw).toList()
        for(m in matches) {
            val a=m.groupValues[1].toInt();val b=m.groupValues[2].toInt();val c=m.groupValues[3].toInt()
            val y=if(a>=1000)a else c;val d=if(a>=1000)c else a
            val value=runCatching {when(y) {in 1300..1600->Cal.fromHijri(y,b,d);in 1882..2200->LocalDate.of(y,b,d);else->null}}.getOrNull() ?: return emptyList()
            explicit.add(value)
        }
        val relative=linkedSetOf<LocalDate>()
        // "عن بعد غداً" means remote tomorrow, not "the day after tomorrow".
        val timing=s.replace("عن بعد", " ")
        val afterTomorrow=Regex("(?:^| )بعد غدا?(?= |$)")
        if(afterTomorrow.containsMatchIn(timing))relative.add(published.plusDays(2))
        val rest=timing.replace(afterTomorrow," ")
        if(Regex("(?:^| )غدا?(?: |$)").containsMatchIn(rest))relative.add(published.plusDays(1))
        if(Regex("(?:^| )اليوم(?: |$)").containsMatchIn(rest))relative.add(published)
        if(explicit.isNotEmpty() && relative.isNotEmpty() && explicit!=relative)return emptyList()
        var result=if(explicit.isNotEmpty())explicit.toList() else relative.toList()
        val weekdays=week.withIndex().filter {Regex("(?:^| )و?${it.value}(?: |$)").containsMatchIn(s)}.map {it.index}
        if(result.isEmpty() && weekdays.isNotEmpty())result=weekdays.map {w->
            val start=if(("القادم" in s || "المقبل" in s) && published.dayOfWeek.value%7==w)1 else 0
            (start..7).map {published.plusDays(it.toLong())}.first {it.dayOfWeek.value%7==w}
        }
        if(weekdays.isNotEmpty() && (result.map {it.dayOfWeek.value%7}.toSet()!=weekdays.toSet()))return emptyList()
        return result.distinct().sorted().takeIf {it.size in 1..8 && it.all {d->!d.isBefore(published) && d<=published.plusDays(7)}} ?: emptyList()
    }
    private fun plain(s: String)=s.replace(Regex("<[^>]*>")," ").replace("&quot;","\"").replace("&amp;","&").replace("&#39;","'")
        .replace("&nbsp;"," ").replace(Regex("[\\u200B-\\u200F\\u202A-\\u202E\\u2066-\\u2069]"),"").trim().take(260)
    private fun published(s: String): Instant?=runCatching {Instant.parse(s)}.getOrNull()
        ?:runCatching {OffsetDateTime.parse(s).toInstant()}.getOrNull()
        ?:runCatching {LocalDate.parse(s).atStartOfDay(zone).toInstant()}.getOrNull()
    fun parse(authority: EducationAuthority,html: String,now: Instant): StudyParseResult {
        require(html.length<=2_000_000)
        val json=script.find(html)?.groupValues?.get(1) ?: throw IllegalArgumentException("Unsupported official page")
        val p=JSONObject(json).getJSONObject("props").getJSONObject("pageProps")
        require(p.optString("contextUrl").trim('/').equals(authority.slug,true)) {"Wrong education authority"}
        require(p.optJSONArray("newsList")!=null || p.optJSONArray("announcementsList")!=null) {"Unsupported official page"}
        val today=now.atZone(zone).toLocalDate();val result=mutableListOf<StudyAnnouncement>();var unresolved=0;var scanned=0
        for(key in listOf("newsList","announcementsList")) {
            val a=p.optJSONArray(key) ?: JSONArray()
            for(i in 0 until minOf(a.length(),100)) {
                val o=a.optJSONObject(i) ?: continue;scanned++
                val title=plain(o.optString("pageTitle").ifBlank {o.optString("Title")})
                val kind=decision(title) ?: continue
                // Never use Modified: it can make a years-old "tomorrow" look current.
                val time=published(o.optString("ArticleStartDate").ifBlank {o.optString("Created")} )
                if(time==null) {unresolved++;continue}
                if(time>now.plusSeconds(300) || time<now.minusSeconds(14*86400))continue
                val days=dates(title,time.atZone(zone).toLocalDate())
                if(days.isEmpty()) {unresolved++;continue}
                if(days.none {it>=today && it<=today.plusDays(7)})continue
                val identity="${authority.slug}|${time.toEpochMilli()}|${OccasionSearch.normalize(title)}|${days.joinToString()}"
                val id=MessageDigest.getInstance("SHA-256").digest(identity.toByteArray()).joinToString("") {"%02x".format(it)}
                result.add(StudyAnnouncement(id,title,time.toEpochMilli(),days,kind))
            }
        }
        return StudyParseResult(result.distinctBy {it.id}.sortedByDescending {it.published}.take(30),unresolved,scanned)
    }
}
