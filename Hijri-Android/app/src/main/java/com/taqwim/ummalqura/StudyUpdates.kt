package com.taqwim.ummalqura

import android.app.*
import android.app.job.*
import android.content.*
import android.os.*
import androidx.core.app.NotificationCompat
import com.taqwim.ummalqura.appointments.AppointmentScheduler
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URI
import java.time.*
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.Future

internal const val STUDY_KEY="study_suspension"
data class StudySettings(val authority: EducationAuthority?,val enabled: Boolean,val revision: String) {
    val token get()="${authority?.slug}|$enabled|$revision"
}
data class StudySnapshot(val settings: StudySettings,val notices: List<StudyAnnouncement>,val checkedAt: Long,val attempt: Long,
    val status: String,val unresolved: Int,val scanned: Int)

object StudyStore {
    fun prefs(c: Context)=c.getSharedPreferences("study_updates",Context.MODE_PRIVATE)
    @Synchronized fun settings(c: Context): StudySettings {
        val p=prefs(c).all
        val a=runCatching {EducationAuthority.valueOf(p["authority"] as? String ?: "")}.getOrNull()
        return StudySettings(a,p["enabled"] as? Boolean ?: false,p["revision"] as? String ?: "")
    }
    @Synchronized fun saveSettings(c: Context,a: EducationAuthority?,enabled: Boolean): Boolean {
        val old=settings(c);val edit=prefs(c).edit().putString("authority",a?.name)
            .putBoolean("enabled",enabled && a!=null).putString("revision",UUID.randomUUID().toString()).putString("status","waiting")
        if(a!=old.authority)edit.remove("records").remove("checked_at").remove("cache_authority").remove("unresolved").remove("scanned")
        val saved=edit.commit()
        if(saved)StudyNotifications.cancel(c)
        return saved
    }
    @Synchronized fun snapshot(c: Context,now: Long=System.currentTimeMillis()): StudySnapshot {
        val p=prefs(c).all;val s=settings(c);val today=Instant.ofEpochMilli(now).atZone(StudyAnnouncementParser.zone).toLocalDate()
        val records=mutableListOf<StudyAnnouncement>()
        if(p["cache_authority"]==s.authority?.name)runCatching {
            val a=JSONArray(p["records"] as? String ?: "[]")
            for(i in 0 until minOf(a.length(),30))runCatching {
                val o=a.getJSONObject(i);val ds=o.getJSONArray("days")
                require(ds.length() in 1..8)
                val days=(0 until ds.length()).map {LocalDate.ofEpochDay(ds.getLong(it))}
                val item=StudyAnnouncement(o.getString("id"),o.getString("title"),o.getLong("published"),days,StudyDecision.valueOf(o.getString("decision")),StudySources.articleUrl(o.optString("source")),o.optLong("verified",0))
                require(item.id.matches(Regex("[a-f0-9]{64}")) && item.title.length in 1..260)
                if(days.any {it>=today && it<=today.plusDays(7)})records.add(item)
            }
        }
        return StudySnapshot(s,records,p["checked_at"] as? Long ?: 0,p["attempt"] as? Long ?: 0,
            p["status"] as? String ?: "waiting",p["unresolved"] as? Int ?: 0,p["scanned"] as? Int ?: 0)
    }
    @Synchronized internal fun started(c: Context,token: String): Boolean {
        if(settings(c).token!=token)return false
        return prefs(c).edit().putLong("attempt",System.currentTimeMillis()).putString("status","checking").commit()
    }
    @Synchronized internal fun state(c: Context,token: String,status: String) {
        if(settings(c).token==token)prefs(c).edit().putString("status",status).commit()
    }
    @Synchronized internal fun accept(c: Context,token: String,result: StudyParseResult,now: Long): Boolean {
        val s=settings(c);if(s.token!=token || !s.enabled || s.authority==null)return false
        val array=JSONArray()
        result.notices.forEach {array.put(JSONObject().put("id",it.id).put("title",it.title).put("published",it.published)
            .put("days",JSONArray(it.days.map(LocalDate::toEpochDay))).put("decision",it.decision.name).put("source",it.sourceUrl ?: JSONObject.NULL).put("verified",it.verifiedAt))}
        return prefs(c).edit().putString("records",array.toString()).putString("cache_authority",s.authority.name)
            .putLong("checked_at",now).putString("status","success").putInt("unresolved",result.unresolved).putInt("scanned",result.scanned).commit()
    }
}
internal object StudyNotifications {
    const val CHANNEL="hijri_study_updates_v1"
    fun cancel(c: Context) {
        val m=c.getSystemService(NotificationManager::class.java)
        m.activeNotifications.filter {it.tag?.startsWith("study:")==true}.forEach {m.cancel(it.tag,it.id)}
    }
    fun deliver(c: Context,now: Long=System.currentTimeMillis())=synchronized(OccasionPreferences) {synchronized(StudyStore) inner@{
        val snap=StudyStore.snapshot(c,now);val a=snap.settings.authority ?: return@inner
        // The app may keep showing recently verified notices while a check fails, but a failed
        // check must not trigger a new alert.
        if(!snap.settings.enabled || snap.status=="error" || !OccasionPreferences.enabled(c) || now-snap.checkedAt !in 0..2*3_600_000L || !AppointmentScheduler.allowed(c) || STUDY_KEY in OccasionPreferences.muted(c))return@inner
        val m=c.getSystemService(NotificationManager::class.java)
        if(m.getNotificationChannel(CHANNEL)==null)m.createNotificationChannel(NotificationChannel(CHANNEL,tr("إعلانات الدراسة","School announcements"),NotificationManager.IMPORTANCE_DEFAULT))
        if(m.getNotificationChannel(CHANNEL)?.importance==NotificationManager.IMPORTANCE_NONE)return@inner
        val p=StudyStore.prefs(c)
        val history=(p.all["sent"] as? Set<*>)?.filterIsInstance<String>()?.toMutableSet() ?: mutableSetOf()
        val open=PendingIntent.getActivity(c,4922,Intent(c,MainActivity::class.java).putExtra("open_study_updates",true)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val active=StudyPresentation.active(snap,now).sortedBy {it.published}
        val activeTags=active.map {"study:${a.slug}:${it.id}"}.toSet()
        m.activeNotifications.filter {it.tag?.startsWith("study:${a.slug}:")==true && it.tag !in activeTags}.forEach {m.cancel(it.tag,it.id)}
        for(n in active) {
            if(n.id in history)continue
            val source=PendingIntent.getActivity(c,4923,Intent(Intent.ACTION_VIEW,android.net.Uri.parse(n.sourceUrl ?: a.url)),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val notice=NotificationCompat.Builder(c,CHANNEL).setSmallIcon(R.drawable.ic_calendar)
                .setContentTitle(tr("إعلان دراسي • ","School announcement • ")+a.title).setContentText(n.decision.title+" • "+n.title).setSubText(n.decision.title)
                .setStyle(NotificationCompat.BigTextStyle().bigText(n.decision.title+" • "+n.title)).setContentIntent(open).setAutoCancel(true)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE).setCategory(NotificationCompat.CATEGORY_EVENT)
                .setTimeoutAfter((n.days.maxOrNull()!!.plusDays(1).atStartOfDay(StudyAnnouncementParser.zone).toInstant().toEpochMilli()-now).coerceIn(60_000L,8*86_400_000L))
                .addAction(R.drawable.ic_calendar,tr("المصدر الرسمي","Official source"),source).build()
            val posted=runCatching {m.notify("study:${a.slug}:${n.id}",4922,notice)}.isSuccess
            if(posted) {
                history.add(n.id)
                // Bounded dedupe history; never mark an unsuccessful post as delivered.
                p.edit().putStringSet("sent",history.toList().takeLast(240).toSet()).commit()
            }
        }
    }}
}
internal object StudyRepository {
    fun refresh(c: Context,settings: StudySettings) {
        val a=settings.authority ?: return
        check(settings.enabled && StudyStore.settings(c).token==settings.token)
        val old=StudyStore.snapshot(c)
        if(old.status=="success" && System.currentTimeMillis()-old.checkedAt in 0..30_000L)return
        check(StudyStore.started(c,settings.token))
        try {
            Cal.initialize(c.assets.open("ummalqura.bin"))
            val now=Instant.now()
            val deadline=android.os.SystemClock.elapsedRealtime()+24_000L
            val results=mutableListOf<StudyParseResult>()
            val states=linkedMapOf<String,String>()
            runCatching {fetchAuthority(c,a,deadline)}.mapCatching {StudyAnnouncementParser.parse(a,it,now)}
                .onSuccess {results.add(it);states["authority"]="verified_format"}.onFailure {states["authority"]="unavailable"}
            val extra=StudySources.collect(c,a,now,deadline)
            results.addAll(extra.first);states.putAll(extra.second)
            check(!Thread.currentThread().isInterrupted)
            synchronized(StudyStore) {
                if(StudyStore.settings(c).token==settings.token)StudyStore.prefs(c).edit().putString("source_states",JSONObject(states as Map<*,*>).toString()).commit()
            }
            if(results.isEmpty())throw java.io.IOException("No verified source available")
            val retained=old.notices.filter {n->
                val key=when {n.sourceUrl==null->"authority";n.sourceUrl.contains("spa.gov.sa")->"spa";else->"moe"}
                val verified=if(n.verifiedAt>0)n.verifiedAt else old.checkedAt
                states[key]!="verified_format" && now.toEpochMilli()-verified in 0..2*3_600_000L
            }.map {if(it.verifiedAt>0)it else it.copy(verifiedAt=old.checkedAt)}
            val notices=(results.flatMap {it.notices}.map {it.copy(verifiedAt=now.toEpochMilli())}+retained).distinctBy {OccasionSearch.normalize(it.title)+"|"+it.days+"|"+it.decision}.sortedByDescending {it.published}.take(30)
            StudyStore.accept(c,settings.token,StudyParseResult(notices,results.sumOf {it.unresolved},results.sumOf {it.scanned}),System.currentTimeMillis())
        } catch(e: Exception) {
            StudyStore.state(c,settings.token,if(Thread.currentThread().isInterrupted)"waiting" else "error")
            throw e
        }
    }
    private fun fetchAuthority(c: Context,a: EducationAuthority,deadline: Long): String {
            var uri=URI(a.url);var html: String?=null
            for(redirect in 0..3) {
                check(android.os.SystemClock.elapsedRealtime()<deadline && !Thread.currentThread().isInterrupted)
                require(StudyAnnouncementParser.allowedUrl(a,uri))
                val connection=uri.toURL().openConnection() as HttpURLConnection
                connection.instanceFollowRedirects=false;connection.connectTimeout=4_000;connection.readTimeout=5_000
                connection.setRequestProperty("User-Agent",appUserAgent(c));connection.setRequestProperty("Accept","text/html")
                try {
                    val code=connection.responseCode
                    if(code in listOf(301,302,303,307,308)) {uri=uri.resolve(connection.getHeaderField("Location") ?: error("Missing redirect"));continue}
                    if(code!=200)throw java.io.IOException("Official source unavailable")
                    require(connection.contentLengthLong<=2_000_000)
                    val bytes=connection.inputStream.use {input->
                        val out=java.io.ByteArrayOutputStream();val buffer=ByteArray(8192)
                        while(true) {check(android.os.SystemClock.elapsedRealtime()<deadline && !Thread.currentThread().isInterrupted);val n=input.read(buffer);if(n<0)break;require(out.size()+n<=2_000_000);out.write(buffer,0,n)}
                        out.toByteArray()
                    }
                    html=bytes.toString(Charsets.UTF_8);break
                } finally {connection.disconnect()}
            }
            return html ?: error("Redirect limit")
    }
}
object StudyUpdates {
    internal const val JOB=4920
    internal const val IMMEDIATE=4921
    fun schedule(c: Context,refresh: Boolean=false) {
        val jobs=c.getSystemService(JobScheduler::class.java);val s=StudyStore.settings(c)
        if(!s.enabled || s.authority==null) {jobs.cancel(JOB);jobs.cancel(IMMEDIATE);return}
        val existing=jobs.getPendingJob(JOB)
        if(existing==null || !existing.isPersisted || existing.intervalMillis!=30*60_000L) {
            jobs.schedule(JobInfo.Builder(JOB,ComponentName(c,StudyUpdateJob::class.java)).setPersisted(true)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(30*60_000L,15*60_000L).build())
        }
        if(refresh || System.currentTimeMillis()-StudyStore.snapshot(c).checkedAt>30*60_000L)request(c,s)
    }
    private fun request(c: Context,s: StudySettings) {
        val jobs=c.getSystemService(JobScheduler::class.java)
        val old=jobs.getPendingJob(IMMEDIATE)
        if(old?.extras?.getString("token")==s.token)return
        if(old!=null)jobs.cancel(IMMEDIATE)
        val extras=PersistableBundle().apply {putString("token",s.token)}
        jobs.schedule(JobInfo.Builder(IMMEDIATE,ComponentName(c,StudyUpdateJob::class.java)).setExtras(extras)
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setBackoffCriteria(60_000,JobInfo.BACKOFF_POLICY_EXPONENTIAL).build())
    }
}
class StudyUpdateJob: JobService() {
    private val executor=Executors.newSingleThreadExecutor();private val handler=Handler(Looper.getMainLooper())
    private class Work(val params: JobParameters,val settings: StudySettings,var future: Future<*>?=null)
    private val active=mutableMapOf<Int,Work>()
    override fun onStartJob(params: JobParameters): Boolean {
        val s=StudyStore.settings(this);if(!s.enabled || s.authority==null)return false
        active.remove(params.jobId)?.future?.cancel(true)
        val work=Work(params,s);active[params.jobId]=work
        work.future=executor.submit {
            val result=runCatching {StudyRepository.refresh(this,s)}
            handler.post {
                if(active[params.jobId]===work) {
                    active.remove(params.jobId)
                    if(result.isSuccess)runCatching {StudyNotifications.deliver(this)}
                    val retry=result.exceptionOrNull() is java.io.IOException && StudyStore.settings(this).token==s.token
                    jobFinished(params,retry)
                }
            }
        }
        return true
    }
    override fun onStopJob(params: JobParameters): Boolean {
        active[params.jobId]?.takeIf {it.params===params}?.let {
            active.remove(params.jobId);it.future?.cancel(true);StudyStore.state(this,it.settings.token,"waiting")
        }
        return StudyStore.settings(this).enabled
    }
    override fun onDestroy() {active.values.forEach {it.future?.cancel(true)};active.clear();executor.shutdownNow();super.onDestroy()}
}
