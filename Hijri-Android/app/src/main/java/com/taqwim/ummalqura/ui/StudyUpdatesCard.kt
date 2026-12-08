package com.taqwim.ummalqura.ui

import androidx.compose.material3.*
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable

import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.taqwim.ummalqura.*
import java.time.Instant
import java.time.format.DateTimeFormatter

@Composable
internal fun observeStudySnapshot(): State<StudySnapshot> {
    val c=LocalContext.current
    val state=remember(c) {mutableStateOf(StudyStore.snapshot(c))}
    DisposableEffect(c) {
        val p=StudyStore.prefs(c)
        val listener=SharedPreferences.OnSharedPreferenceChangeListener {_,_->state.value=StudyStore.snapshot(c)}
        p.registerOnSharedPreferenceChangeListener(listener)
        state.value=StudyStore.snapshot(c)
        onDispose {p.unregisterOnSharedPreferenceChangeListener(listener)}
    }
    return state
}
@Composable
fun StudyUpdatesSettingsCard() {
    val c=LocalContext.current
    val snap by observeStudySnapshot()
    val authority=snap.settings.authority
    var choosing by rememberSaveable {mutableStateOf(false)}
    var query by rememberSaveable {mutableStateOf("")}
    var error by remember {mutableStateOf(false)}
    var muted by remember {mutableStateOf(STUDY_KEY in OccasionPreferences.muted(c))}
    DisposableEffect(c) {
        val p=OccasionPreferences.prefs(c)
        val listener=SharedPreferences.OnSharedPreferenceChangeListener {_,_->muted=STUDY_KEY in OccasionPreferences.muted(c)}
        p.registerOnSharedPreferenceChangeListener(listener)
        onDispose {p.unregisterOnSharedPreferenceChangeListener(listener)}
    }
    fun save(a: EducationAuthority?,enabled: Boolean) {
        error=!StudyStore.saveSettings(c,a,enabled)
        if(!error) {StudyUpdates.schedule(c,refresh=enabled);choosing=false}
    }
    fun source() {authority?.let {a->error=runCatching {c.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(a.url)))}.isFailure}}
    if(choosing)EducationAuthorityDialog(authority,query,{query=it},{save(it,true)},{choosing=false})
    DesignCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Text(tr("تعليق الدراسة", "School announcements"),style=MaterialTheme.typography.titleLarge)
            Text(tr("تعليق الحضور • تعليم عن بُعد • عودة الحضور", "Attendance suspension • distance learning • return"),style=MaterialTheme.typography.bodyMedium)
            OutlinedButton(onClick={query="";choosing=true},modifier=Modifier.fillMaxWidth()) {
                Text(authority?.title ?: tr("اختر إدارة التعليم لتفعيل المتابعة", "Choose an authority to enable updates"))
            }
            if(authority!=null) {
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                    Text(tr("متابعة الإعلانات", "Check announcements"),modifier=Modifier.weight(1f))
                    Switch(checked=snap.settings.enabled,onCheckedChange={save(authority,it)})
                }
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                    Text(tr("تنبيه عند إعلان جديد", "Notify on new announcement"),modifier=Modifier.weight(1f))
                    Switch(checked=!muted,onCheckedChange={notify->
                        error=!OccasionPreferences.saveEvent(c,STUDY_KEY,STUDY_KEY !in OccasionPreferences.hidden(c),notify)
                        if(!error && notify)StudyUpdates.schedule(c,refresh=true)
                    })
                }
                if(!com.taqwim.ummalqura.appointments.AppointmentScheduler.allowed(c)) {
                    Text(tr("الإشعارات معطلة في إعدادات النظام.", "Notifications are disabled in Android settings."),color=MaterialTheme.colorScheme.error)
                    TextButton(onClick={error=runCatching {c.startActivity(Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,c.packageName))}.isFailure}) {Text(tr("إعدادات إشعارات التطبيق", "App notification settings"))}
                }
                val status=when {
                    !snap.settings.enabled->tr("المتابعة متوقفة", "Updates disabled")
                    snap.status=="checking"->tr("جارٍ التحقق من الموقع الرسمي…", "Checking the official website…")
                    snap.status=="error"->tr("تعذر التحقق الآن. قد تُعرض آخر بيانات موثّقة ضمن مدة صلاحيتها.", "Could not verify now. Recent verified results may still be shown.")
                    snap.status!="success"->tr("بانتظار الاتصال والتحقق من المصدر", "Waiting for connection and source check")
                    StudyPresentation.active(snap).isEmpty() && snap.unresolved>0->tr("رُصد إعلان يحتاج تحققًا من تاريخه. افتح المصدر للتأكد.", "An announcement needs date verification. Open the official source.")
                    StudyPresentation.active(snap).isEmpty()->tr("لم يُرصد إعلان ساري بتاريخ واضح ضمن آخر أخبار الموقع. هذا لا ينفي وجود قرار في قنوات أخرى.", "No active dated announcement found in the website’s latest news. Other channels may carry a decision.")
                    else->tr("إعلانات رُصدت في الموقع الرسمي", "Announcements found on the official website")
                }
                Text(tr("المتابعة لموقع إدارة التعليم ووزارة التعليم وواس، بحسب إمكانية قراءة المصدر. قد توجد قرارات في قنوات أخرى. لا نستنتج التعليق من الطقس.", "Checks the authority, Ministry of Education and SPA where readable. Other channels may carry decisions. Weather never implies suspension."),style=MaterialTheme.typography.bodySmall)
                Text(status,color=if(snap.status=="error")MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                val sourceStates=runCatching {org.json.JSONObject(StudyStore.prefs(c).getString("source_states","{}") ?: "{}")} .getOrDefault(org.json.JSONObject())
                com.taqwim.ummalqura.StudySources.sites.forEach {(key,site)->
                    Text(site.second+" · "+when(sourceStates.optString(key)) {
                        "partial"->tr("فُحص جزء من المصدر؛ تعذر إكمال بعض الأخبار", "Partially checked; some articles could not be verified")
                        "verified_format"->tr("فُحصت بيانات المصدر", "Source data checked")
                        "unreadable"->tr("تعذرت القراءة الآلية · راجع المصدر", "Automatic format unavailable · Review source")
                        else->tr("لم يتم التحقق من المصدر", "Source not verified")
                    },style=MaterialTheme.typography.bodySmall)
                    TextButton(onClick={runCatching {c.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(site.first)))}}) {Text(tr("فتح المصدر", "Open source")+" · "+site.second)}
                }
                if(snap.checkedAt>0)Text(tr("آخر تحقق ناجح: ", "Last successful check: ")+Instant.ofEpochMilli(snap.checkedAt).atZone(StudyAnnouncementParser.zone)
                    .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")),style=MaterialTheme.typography.labelMedium)
                if(snap.unresolved>0)Text(tr("إعلانات لم يتضح تاريخها: ${snap.unresolved} • راجع المصدر، لن يُرسل عنها تنبيه.", "Undated announcements: ${snap.unresolved} • Check source; no alert will be sent."),color=MaterialTheme.colorScheme.onSurfaceVariant)
                StudyPresentation.active(snap).forEach {notice->
                    HorizontalDivider()
                    Text(notice.decision.title,style=MaterialTheme.typography.titleMedium,color=MaterialTheme.colorScheme.primary)
                    Text(notice.title)
                    if(notice.verifiedAt>0)Text(tr("تحقق من الإعلان: ", "Announcement checked: ")+Instant.ofEpochMilli(notice.verifiedAt).atZone(StudyAnnouncementParser.zone).format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")),style=MaterialTheme.typography.labelMedium)
                    notice.sourceUrl?.let {url->TextButton(onClick={error=runCatching {c.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(url)))}.isFailure}) {Text(tr("مصدر الإعلان", "Announcement source"))}}
                    notice.days.forEach {day->Text(Cal.gregLabel(day)+" • "+Cal.relativeDays(java.time.LocalDate.now(StudyAnnouncementParser.zone),day))}
                    Text(tr("نُشر: ", "Published: ")+Instant.ofEpochMilli(notice.published).atZone(StudyAnnouncementParser.zone).toLocalDate(),style=MaterialTheme.typography.labelMedium)
                    Text(tr("تحقق من المدرسة والمرحلة والمحافظات المشمولة في نص القرار.", "Check the schools, stages and districts covered by the decision."),style=MaterialTheme.typography.bodySmall)
                }
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick={StudyUpdates.schedule(c,refresh=true)},enabled=snap.settings.enabled && snap.status!="checking") {Text(tr("تحديث", "Refresh"))}
                    TextButton(onClick={source()}) {Text(tr("المصدر الرسمي", "Official source"))}
                }
            }
            Text(tr("المتابعة من آخر أخبار موقع الإدارة الرسمي، وليست توقعًا من الطقس. الفحص الدوري يخضع لاتصال الإنترنت وقيود النظام.", "Checks the authority website’s latest news, not weather predictions. Periodic checks depend on network and Android scheduling."),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            if(error)Text(tr("تعذر تنفيذ الطلب. حاول مجددًا.", "Could not complete request. Try again."),color=MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
fun StudySettingsEntry() {
    var open by rememberSaveable {mutableStateOf(false)}
    DesignCard(Modifier.fillMaxWidth()) {
        TextButton(onClick={open=true},modifier=Modifier.fillMaxWidth()) {Text(tr("إعدادات تعليق الدراسة", "School announcement settings"))}
    }
    if(open)AppDialog(onDismissRequest={open=false},properties=androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth=false)) {
        Surface(Modifier.widthIn(max=560.dp).fillMaxWidth().fillMaxHeight(0.92f).safeDrawingPadding()) {
            Column(Modifier.fillMaxSize().padding(12.dp)) {
                TextButton(onClick={open=false}) {Text(tr("إغلاق", "Close"))}
                Column(Modifier.weight(1f).visibleVerticalScroll()) {StudyUpdatesSettingsCard()}
            }
        }
    }
}
