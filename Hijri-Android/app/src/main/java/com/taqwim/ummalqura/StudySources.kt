package com.taqwim.ummalqura

import android.content.Context
import org.json.*
import java.net.URI
import java.net.HttpURLConnection
import java.time.*
import java.security.MessageDigest

internal object StudySources {
    val sites get()=linkedMapOf(
        "moe" to ("https://www.moe.gov.sa/ar/updates-and-media/updates" to tr("وزارة التعليم", "Ministry of Education")),
        "spa" to ("https://www.spa.gov.sa/ar" to tr("وكالة الأنباء السعودية واس", "Saudi Press Agency"))
    )
    fun allowed(uri: URI): Boolean = uri.scheme=="https" && uri.userInfo==null && uri.port in listOf(-1,443) &&
        uri.host?.lowercase() in setOf("www.moe.gov.sa","moe.gov.sa","www.spa.gov.sa","spa.gov.sa")
    fun articleUrl(value: String?): String?=runCatching {value?.takeIf {allowed(URI(it))}}.getOrNull()
    /** Same canonical article has the same identity when found in an index or detail page. */
    private fun canonicalUrl(o: JSONObject,base: String): String {
        val page=URI(base)
        val raw=o.optString("url").ifBlank {
            o.optJSONObject("mainEntityOfPage")?.optString("@id").orEmpty()
        }
        val chosen=runCatching {page.resolve(raw).normalize()}.getOrNull()
            ?.takeIf {allowed(it) && it.host.removePrefix("www.").equals(page.host.removePrefix("www."),true)} ?: page
        val query=chosen.rawQuery?.split('&')?.filterNot {
            val key=it.substringBefore('=').lowercase(java.util.Locale.ROOT)
            key.startsWith("utm_") || key in setOf("gclid","fbclid")
        }?.joinToString("&")?.takeIf {it.isNotEmpty()}
        // Preserve path/query escaping while dropping fragments and tracking-only query items.
        return chosen.toString().substringBefore('#').substringBefore('?')+(query?.let {"?$it"} ?: "")
    }
    private fun scopedDecision(a: EducationAuthority,headline: String,body: String): StudyDecision? {
        val text="$headline $body"
        if(a.excludedFrom(text) || StudyAnnouncementParser.deniesDecision(text))return null
        val headlineKind=StudyAnnouncementParser.decision(headline)
        // A question/guide headline is not made definite by a quoted sentence in its body.
        if(headlineKind==null && Regex("(?:^| )(?:هل|دليل|حقيقه|احتمال|شائعه)(?: |$)")
            .containsMatchIn(OccasionSearch.normalize(headline)))return null
        val clauses=(listOf(headline)+body.split(Regex("[.!؟؛\n]"))).filter {it.isNotBlank()}
        val scoped=clauses.mapNotNull {clause->
            val kind=StudyAnnouncementParser.decision(clause) ?: return@mapNotNull null
            val context=StudyAnnouncementParser.decisionContext(clause)
            val nationwide=Regex("(?:الدراسه|الحضور|التعليم الحضوري)(?: اليوم| غدا| غد| يوم| عن| بعد| الحضوريه| عبر| منصه| مدرستي){0,10} (?:في )?(?:جميع مدارس المملكه|جميع مناطق المملكه)(?: |$)").containsMatchIn(context)
            if(a.mentionsDecisionRegion(context) || nationwide)kind else null
        }.toMutableList()
        if(scoped.isEmpty())return null
        // An unqualified body can clarify remote learning only when the headline binds the area.
        if(headlineKind!=null && a.mentionsDecisionRegion(StudyAnnouncementParser.decisionContext(headline))) {
            for(clause in body.split(Regex("[.!؟؛\n]"))) {
                val kind=StudyAnnouncementParser.decision(clause) ?: continue
                val other=EducationAuthority.entries.any {it!=a && it.mentionsRegion(clause)}
                if(!other && !EducationAuthority.entries.any {it.mentionsRegion(clause)})scoped.add(kind)
            }
        }
        val kinds=scoped.toSet()
        if(StudyDecision.RESUMED in kinds && kinds.size>1)return null
        return when {
            StudyDecision.REMOTE in kinds->StudyDecision.REMOTE
            kinds.size==1->kinds.single()
            else->null
        }
    }
    private val scripts=Regex("<script\\b[^>]*type\\s*=\\s*[\"']application/ld\\+json[\"'][^>]*>(.*?)</script\\s*>",setOf(RegexOption.IGNORE_CASE,RegexOption.DOT_MATCHES_ALL))
    private val nextData=Regex("<script\\b[^>]*\\bid\\s*=\\s*[\"']__NEXT_DATA__[\"'][^>]*>(.*?)</script\\s*>",setOf(RegexOption.IGNORE_CASE,RegexOption.DOT_MATCHES_ALL))
    private val articleTypes=listOf("NewsArticle","Article")
    private fun objects(html: String,base: URI): List<JSONObject> {
        require(html.length<=2_000_000)
        val out=mutableListOf<JSONObject>()
        fun walk(value: Any?,depth: Int) {
            if(depth>12 || out.size>=400)return
            when(value) {
                is JSONObject->{out.add(value);value.keys().forEach {walk(value.opt(it),depth+1)}}
                is JSONArray->for(i in 0 until minOf(value.length(),200))walk(value.opt(i),depth+1)
            }
        }
        scripts.findAll(html).take(20).forEach {runCatching {walk(JSONTokener(it.groupValues[1]).nextValue(),0)}}
        val articles=out.filter {it.optString("@type") in articleTypes}
        if(base.host.removePrefix("www.")!="spa.gov.sa")return articles
        return articles+spaArticles(html)
    }
    /**
     * The Saudi Press Agency site is rendered by Next.js and carries its news in __NEXT_DATA__
     * rather than JSON-LD. Map its Arabic items to the same NewsArticle shape the parser reads.
     */
    private fun spaArticles(html: String): List<JSONObject> {
        val props=runCatching {
            nextData.find(html)?.groupValues?.get(1)?.let {JSONObject(it).getJSONObject("props").getJSONObject("pageProps")}
        }.getOrNull() ?: return emptyList()
        val list=props.optJSONArray("mainNews")
        val details=props.optJSONObject("newsDetails")?.let {listOf(it)} ?: emptyList()
        val items=details+(0 until minOf(list?.length() ?: 0,100)).mapNotNull {list?.optJSONObject(it)}
        val newsId=Regex("N[0-9]{1,15}")
        return items.mapNotNull {item->
            val id=item.optString("uuid")
            if(!newsId.matches(id) || item.optString("locale")!="ar")return@mapNotNull null
            val seconds=item.optLong("published_at",0)
            JSONObject().put("@type","NewsArticle").put("url","https://www.spa.gov.sa/ar/$id")
                .put("headline",item.optString("title"))
                .put("articleBody",if(item.isNull("content"))"" else item.optString("content"))
                // An implausible timestamp leaves the date empty, so the item counts as unresolved.
                .put("datePublished",if(seconds in 1 until 7_258_118_401L)Instant.ofEpochSecond(seconds).toString() else "")
        }
    }
    private fun plain(text: String)=android.text.Html.fromHtml(text,android.text.Html.FROM_HTML_MODE_LEGACY).toString().replace(Regex("\\s+")," ").trim()
    fun parse(a: EducationAuthority,html: String,url: String,now: Instant): StudyParseResult {
        require(allowed(URI(url)))
        var unresolved=0;var scanned=0
        val found=mutableListOf<StudyAnnouncement>()
        for(o in objects(html,URI(url))) {
            val type=o.optString("@type")
            if(type !in articleTypes)continue
            scanned++
            val headline=plain(o.optString("headline")).take(260)
            val body=plain(o.optString("articleBody")).take(6_000)
            val text="$headline $body"
            val n=OccasionSearch.normalize(text)
            if(("جامع" in n || "التدريب" in n) && "مدارس" !in n)continue
            val kind=scopedDecision(a,headline,body) ?: continue
            val published=runCatching {OffsetDateTime.parse(o.optString("datePublished")).toInstant()}.getOrNull()
                ?: runCatching {Instant.parse(o.optString("datePublished"))}.getOrNull()
            if(published==null) {unresolved++;continue}
            if(published>now.plusSeconds(300) || published<now.minusSeconds(14*86_400L))continue
            val day=published.atZone(StudyAnnouncementParser.zone).toLocalDate()
            val days=StudyAnnouncementParser.dates(headline,day).ifEmpty {StudyAnnouncementParser.dates(text,day)}
            val today=now.atZone(StudyAnnouncementParser.zone).toLocalDate()
            if(days.isEmpty()) {unresolved++;continue}
            if(days.none {it>=today && it<=today.plusDays(7)})continue
            val canonical=canonicalUrl(o,url)
            val id=MessageDigest.getInstance("SHA-256").digest("${a.slug}|$canonical|$headline|$days|$kind".toByteArray()).joinToString("") {"%02x".format(it)}
            found.add(StudyAnnouncement(id,headline,published.toEpochMilli(),days,kind,canonical,now.toEpochMilli()))
        }
        return StudyParseResult(found.distinctBy {it.id},unresolved,scanned)
    }
    fun candidates(html: String,base: URI): List<String> {
        require(allowed(base) && html.length<=2_000_000)
        val links=mutableListOf<String>()
        for(o in objects(html,base)) {
            if(o.optString("@type") in articleTypes) {
                val title=o.optString("headline")
                if(StudyAnnouncementParser.decision(title)!=null)articleUrl(o.optString("url"))?.let {links.add(it)}
            }
        }
        val anchors=Regex("<a\\b[^>]*href\\s*=\\s*[\"']([^\"']+)[\"'][^>]*>(.*?)</a\\s*>",setOf(RegexOption.IGNORE_CASE,RegexOption.DOT_MATCHES_ALL))
        anchors.findAll(html).take(600).forEach {m->
            if(StudyAnnouncementParser.decision(plain(m.groupValues[2]))!=null)runCatching {
                val target=base.resolve(m.groupValues[1]).normalize()
                if(allowed(target) && target.host.equals(base.host,true))links.add(target.toString())
            }
        }
        // The index page itself is not an article to follow.
        return links.distinct().filter {URI(it).path!=base.path}.take(3)
    }
    private fun fetch(c: Context,url: String,deadline: Long): Pair<String,String> {
        var uri=URI(url)
        repeat(3) {
            check(android.os.SystemClock.elapsedRealtime()<deadline && !Thread.currentThread().isInterrupted)
            require(allowed(uri))
            val connection=uri.toURL().openConnection() as HttpURLConnection
            connection.instanceFollowRedirects=false;connection.connectTimeout=2_000;connection.readTimeout=2_000
            connection.setRequestProperty("User-Agent",appUserAgent(c))
            try {
                if(connection.responseCode in listOf(301,302,303,307,308)) {uri=uri.resolve(connection.getHeaderField("Location") ?: error("Missing redirect"))}
                else {
                    check(connection.responseCode==200);require(connection.contentLengthLong<=2_000_000L)
                    val html=connection.inputStream.use {input->
                        val out=java.io.ByteArrayOutputStream();val bytes=ByteArray(8192)
                        while(true) {check(android.os.SystemClock.elapsedRealtime()<deadline && !Thread.currentThread().isInterrupted);val n=input.read(bytes);if(n<0)break;require(out.size()+n<=2_000_000);out.write(bytes,0,n)}
                        out.toString("UTF-8")
                    }
                    return html to uri.toString()
                }
            } finally {connection.disconnect()}
        }
        error("Redirect limit")
    }
    fun collect(c: Context,a: EducationAuthority,now: Instant,deadline: Long=android.os.SystemClock.elapsedRealtime()+16_000L): Pair<List<StudyParseResult>,Map<String,String>> =
        collectFrom(a,now,deadline) {url,limit->fetch(c,url,limit)}

    /** Partial transport success must not invalidate the last verified notice from this source. */
    internal fun collectFrom(a: EducationAuthority,now: Instant,deadline: Long,fetchPage: (String,Long)->Pair<String,String>): Pair<List<StudyParseResult>,Map<String,String>> {
        val results=mutableListOf<StudyParseResult>();val states=linkedMapOf<String,String>()
        for((key,site) in sites) {
            if(Thread.currentThread().isInterrupted || android.os.SystemClock.elapsedRealtime()>=deadline)break
            runCatching {
                val (index,url)=fetchPage(site.first,deadline)
                val direct=parse(a,index,url,now)
                if(direct.scanned>0)results.add(direct)
                var parsed=direct.scanned>0
                var partial=false
                for(link in candidates(index,URI(url))) {
                    if(Thread.currentThread().isInterrupted || android.os.SystemClock.elapsedRealtime()>=deadline) {partial=true;break}
                    runCatching {
                        val (page,actual)=fetchPage(link,deadline)
                        val result=parse(a,page,actual,now)
                        if(result.scanned>0) {results.add(result);parsed=true} else partial=true
                    }.onFailure {partial=true}
                }
                states[key]=when {partial->"partial";parsed->"verified_format";else->"unreadable"}
            }.onFailure {states[key]="unavailable"}
        }
        return results to states
    }
}
