package com.taqwim.ummalqura.ui

import androidx.compose.material3.*
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable

import com.taqwim.ummalqura.AppLanguage
import com.taqwim.ummalqura.tr
import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.taqwim.ummalqura.weather.*
import kotlinx.coroutines.*
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WeatherCard() {
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    val owner=LocalLifecycleOwner.current
    var enabled by remember {mutableStateOf(WeatherStore.enabled(context))}
    var position by remember {mutableStateOf(WeatherStore.position(context))}
    var locationAccess by remember {mutableStateOf(PreciseWeatherLocation.allowed(context))}
    var weather by remember {mutableStateOf(WeatherStore.snapshot(context))}
    var loading by remember {mutableStateOf(false)}
    var error by remember {mutableStateOf<String?>(null)}
    var options by remember {mutableStateOf(false)}
    var pendingLocate by remember {mutableStateOf(false)}
    var task by remember {mutableStateOf<Job?>(null)}
    var now by remember {mutableLongStateOf(System.currentTimeMillis())}
    LaunchedEffect(enabled) {while(enabled) {now=System.currentTimeMillis();delay(60_000)}}
    val cs=MaterialTheme.colorScheme
    fun refresh(force: Boolean,relocate: Boolean) {
        if(loading)return
        task=scope.launch {
            loading=true;error=null
            try {
                val previous=position
                if(relocate || previous==null) {
                    if(PreciseWeatherLocation.allowed(context) && PreciseWeatherLocation.enabled(context)) {
                        val found=PreciseWeatherLocation.capture(context)
                        if(found!=null) {
                            check(WeatherStore.savePosition(context,found))
                            position=found;enabled=true;weather=WeatherStore.snapshot(context)
                        } else if(previous==null || relocate) kotlin.error(tr("تعذر الحصول على موقع حديث", "Could not get an updated location"))
                        else error=tr("تعذر تحديث الموقع؛ الطقس لآخر موقع محفوظ", "Could not update location. Showing weather for the last saved location.")
                    } else if(previous==null || relocate) kotlin.error(tr("فعّل الموقع وحدد الإذن أولًا", "Turn on location and grant permission first"))
                }
                val result=withContext(Dispatchers.IO) {
                    WeatherRepository.refresh(context,force).also {WeatherUpdates.notifyIfNeeded(context,it)}
                }
                weather=result
            } catch(e: CancellationException) {throw e}
            catch(_: Exception) {error=tr("تعذر تحديث الموقع أو الطقس. تحقق من الإنترنت وخدمة الموقع ثم أعد المحاولة.", "Could not update location or weather. Check your internet and location settings, then try again.")}
            finally {loading=false;WeatherUpdates.schedule(context)}
        }
    }
    fun openLocationSettings() {
        pendingLocate=true
        runCatching {context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))}.onFailure {error=tr("تعذر فتح إعدادات الموقع", "Could not open location settings")}
    }
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if(PreciseWeatherLocation.allowed(context)) {
            if(PreciseWeatherLocation.enabled(context))refresh(true,true) else openLocationSettings()
        }
        else error=tr("إذن الموقع غير مفعّل. يمكنك تفعيله من إعدادات التطبيق.", "Location permission is off. You can enable it in app settings.")
    }
    fun locate() {
        if(!PreciseWeatherLocation.allowed(context) || !PreciseWeatherLocation.fine(context))
            permission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION))
        else if(!PreciseWeatherLocation.enabled(context))openLocationSettings()
        else refresh(true,true)
    }
    DisposableEffect(context) {
        val prefs=WeatherStore.prefs(context)
        val listener=android.content.SharedPreferences.OnSharedPreferenceChangeListener {_,key->
            if (key == "cache_updated_at") scope.launch {
                val updated = withContext(Dispatchers.IO) { WeatherStore.snapshot(context) }
                if (enabled && updated != null && updated.positionKey == position?.key &&
                    updated.fetchedAt >= (weather?.fetchedAt ?: 0L)) {
                    weather = updated
                    now = System.currentTimeMillis()
                    error = null
                }
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose {prefs.unregisterOnSharedPreferenceChangeListener(listener)}
    }
    DisposableEffect(owner) {
        val observer=LifecycleEventObserver {_,event->
            if(event==Lifecycle.Event.ON_RESUME) {
                locationAccess=PreciseWeatherLocation.allowed(context)
                weather=WeatherStore.snapshot(context)
                if(pendingLocate && PreciseWeatherLocation.allowed(context) && PreciseWeatherLocation.enabled(context)) {
                    pendingLocate=false;refresh(true,true)
                } else if (enabled && position != null) refresh(false,false)
            }
            if(event==Lifecycle.Event.ON_STOP)task?.cancel()
        }
        owner.lifecycle.addObserver(observer)
        onDispose {owner.lifecycle.removeObserver(observer);task?.cancel()}
    }
    LaunchedEffect(Unit) {if(enabled)refresh(false,false)}
    DesignOutlinedCard(Modifier.fillMaxWidth(),shape=designShape(16.dp),colors=CardDefaults.outlinedCardColors(containerColor=cs.surface.copy(alpha=0.85f))) {
        Column(Modifier.padding(horizontal=10.dp,vertical=4.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                Text(position?.displayCity?.let {tr("الطقس • $it", "Weather • $it")} ?: tr("الطقس", "Weather"),Modifier.weight(1f),
                    style=MaterialTheme.typography.titleSmall,fontWeight=FontWeight.Bold,maxLines=1,
                    overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                TextButton(onClick={options=true}) {Text(tr("خيارات", "Options"))}
            }
            if(enabled && position!=null && !locationAccess)Text(tr("الطقس لآخر موقع محفوظ؛ إذن الموقع غير ممنوح. حدّث الموقع من الخيارات عند الحاجة.", "Weather uses your last saved location; location permission is not granted. Update the location in Options when needed."),style=MaterialTheme.typography.bodySmall,color=cs.onSurfaceVariant)
            if(enabled)TextButton(onClick={runCatching {context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://open-meteo.com/"))) }},contentPadding=PaddingValues(0.dp)) {
                Text("Open-Meteo · CAMS",style=MaterialTheme.typography.labelSmall)
            }
            if(!enabled) {
                Button(enabled=!loading,onClick={locate()}) {Text(tr("تفعيل الطقس", "Enable weather"))}
            } else {
                val w=weather?.takeIf {it.fresh(now)}
                val todayForecast=w?.let {WeatherForecast.today(it,now)}
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    WeatherTemperature(tr("الصغرى", "Low"),todayForecast?.minimum,Modifier.weight(1f))
                    WeatherTemperature(tr("الكبرى", "High"),todayForecast?.maximum,Modifier.weight(1f))
                }
                w?.let {snapshot->
                    val current=WeatherForecast.current(snapshot,now)
                    WeatherConditionLine(tr("الآن: ", "Now: ")+current.title,current)
                    WeatherForecast.tomorrow(snapshot,now)?.let {forecast->
                        WeatherConditionLine(tr("غدًا: ", "Tomorrow: ")+forecast.condition.title+" • "+forecast.temperatures,forecast.condition)
                    }
                }

            }
            if(enabled)weather?.let {w->
                Text((if(w.fresh(now))tr("تحديث: ", "Updated: ") else tr("آخر تحديث: ", "Last updated: "))+weatherUpdatedTime(w.fetchedAt),
                    style=MaterialTheme.typography.labelSmall,color=cs.onSurfaceVariant)
            }
            if(loading)LinearProgressIndicator(Modifier.fillMaxWidth())
            error?.let {TextButton(onClick={if (position == null) locate() else refresh(true,false)}) {Text(tr("إعادة المحاولة", "Try again"),color=cs.error)}}
        }
    }
    if(options)WeatherOptions(onClose={options=false},onRefresh={refresh(true,false)},onLocate={locate()},loading=loading,onEnabled={next->
        enabled=next
        if(!next)task?.cancel() else if(position!=null)refresh(false,false) else locate()
    })
}
@Composable
private fun WeatherOptions(onClose: ()->Unit,onRefresh: ()->Unit,onLocate: ()->Unit,loading: Boolean,onEnabled: (Boolean)->Unit) {
    val context=LocalContext.current
    val prefs=remember {WeatherStore.prefs(context)}
    var enabled by remember {mutableStateOf(WeatherStore.enabled(context))}
    var alerts by remember {mutableStateOf(prefs.getBoolean("alerts",true))}
    var tomorrow by remember {mutableStateOf(prefs.getBoolean("tomorrow_enabled",true))}
    var tomorrowMinute by remember {mutableIntStateOf(prefs.getInt("tomorrow_minute",1080).coerceIn(0,1439))}
    var risks by remember {mutableStateOf(WeatherRisk.entries.associateWith {prefs.getBoolean("risk_${it.name}",true)})}
    var error by remember {mutableStateOf(false)}
    var previewStatus by remember {mutableStateOf<String?>(null)}
    var backgroundTick by remember {mutableLongStateOf(System.currentTimeMillis())}
    LaunchedEffect(Unit) {while(true) {delay(2_000);backgroundTick=System.currentTimeMillis()}}
    fun write(key: String,value: Boolean,updated: ()->Unit) {
        if(prefs.edit().putBoolean(key,value).commit()) {updated();WeatherUpdates.schedule(context)} else error=true
    }
    AppAlertDialog(onDismissRequest=onClose,title={Text(tr("الطقس والتنبيهات", "Weather and alerts"))},text={
        Column(Modifier.heightIn(max=440.dp).visibleVerticalScroll(),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically) {Text(tr("عرض الطقس", "Show weather"),Modifier.weight(1f));Switch(enabled,{next->write("enabled",next) {enabled=next;onEnabled(next)}})}
            Row(verticalAlignment=Alignment.CenterVertically) {Text(tr("تنبيهات الظواهر الجوية", "Weather alerts"),Modifier.weight(1f));Switch(alerts,{next->write("alerts",next) {alerts=next}})}
            Row(verticalAlignment=Alignment.CenterVertically) {Text(tr("إشعار توقعات الغد", "Tomorrow’s forecast notification"),Modifier.weight(1f));Switch(tomorrow,{next->write("tomorrow_enabled",next) {tomorrow=next}})}
            TextButton(onClick={
                android.app.TimePickerDialog(context,{_,hour,minute->
                    val next=hour*60+minute
                    if(prefs.edit().putInt("tomorrow_minute",next).commit()) {tomorrowMinute=next;WeatherUpdates.schedule(context)} else error=true
                },tomorrowMinute/60,tomorrowMinute%60,false).show()
            }) {Text(tr("موعد توقعات الغد: ", "Tomorrow’s forecast at: ")+java.time.LocalTime.of(tomorrowMinute/60,tomorrowMinute%60)
                .format(java.time.format.DateTimeFormatter.ofPattern("h:mm a",AppLanguage.locale)))}
            TextButton(onClick={runCatching {context.startActivity(Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE,context.packageName).putExtra(Settings.EXTRA_CHANNEL_ID,WeatherUpdates.CHANNEL))}}) {Text(tr("إعدادات إشعارات الطقس", "Weather notification settings"))}
            if(backgroundTick>0) {
                val allowed=com.taqwim.ummalqura.appointments.AppointmentScheduler.allowed(context)
                val exact=com.taqwim.ummalqura.appointments.AppointmentScheduler.exact(context)
                val power=context.getSystemService(android.os.PowerManager::class.java)
                if(!power.isIgnoringBatteryOptimizations(context.packageName))TextButton(onClick={
                    runCatching {context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))}
                        .onFailure {previewStatus=tr("تعذر فتح إعدادات البطارية", "Could not open battery settings")}
                }) {Text(tr("إعدادات تشغيل الطقس أثناء توفير الطاقة", "Weather settings for battery saver"))}
                else Text(tr("استثناء توفير الطاقة مفعّل", "Battery optimization exception enabled"),style=MaterialTheme.typography.labelSmall)
                Text(if(allowed)tr("إذن الإشعارات مفعّل", "Notification permission granted") else tr("إذن الإشعارات غير مفعّل", "Notification permission missing"),style=MaterialTheme.typography.labelMedium)
                if(!exact)TextButton(onClick={runCatching {context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:${context.packageName}")))}}) {Text(tr("تفعيل الموعد الدقيق لإشعار الطقس", "Allow exact timing for the weather notification"))}
                val hazardChecked = prefs.getLong("hazard_checked", 0)
                if (alerts && hazardChecked > 0) {
                    val result = when (prefs.getString("hazard_result", null)) {
                        "sent" -> tr("أُرسل تنبيه", "Alert sent")
                        "blocked" -> tr("الإشعارات محظورة", "Notifications blocked")
                        "no_forecast" -> tr("لا تتوفر توقعات حديثة", "No recent forecast")
                        else -> tr("لا يوجد تنبيه جديد", "No new alert")
                    }
                    Text(tr("آخر فحص للحالات بالخلفية: ", "Last background hazard check: ") +
                        weatherUpdatedTime(hazardChecked) + " • " + result, style = MaterialTheme.typography.labelSmall)
                }
                val checked=prefs.getLong("notice_checked",0)
                if(checked>0)Text(tr("آخر فحص للإشعار بالخلفية: ", "Last background notification check: ")+weatherUpdatedTime(checked)+if(prefs.getBoolean("notice_posted",false))tr(" • أُرسل", " • Sent") else tr(" • لم يُرسل؛ تحقق من الإذن والقناة وحداثة التوقع", " • Not sent. Check permissions, the channel and forecast freshness."),style=MaterialTheme.typography.labelSmall)
            }
            Text(tr("تحديث تلقائي يقارب ٣٠ دقيقة عند توفر الإنترنت، وفق قيود النظام.", "Updates about every 30 minutes when online, subject to system limits."),style=MaterialTheme.typography.labelMedium)
            WeatherRisk.entries.forEach {risk->Row(verticalAlignment=Alignment.CenterVertically) {
                Text(risk.title,Modifier.weight(1f));Checkbox(checked=risks[risk]==true,onCheckedChange={next->write("risk_${risk.name}",next) {risks=risks+(risk to next)}})
            }}
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                TextButton(enabled=!loading,onClick=onRefresh) {Text(tr("تحديث الطقس", "Update weather"))}
                TextButton(enabled=!loading,onClick=onLocate) {Text(tr("تحديث الموقع", "Update location"))}
            }
            TextButton(onClick={runCatching {context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:${context.packageName}")))}}) {Text(tr("أذونات الموقع", "Location permissions"))}
            TextButton(onClick={runCatching {context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))}}) {Text(tr("قيود البطارية والتحديث بالخلفية", "Battery limits and background updates"))}
            TextButton(onClick={runCatching {context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:${context.packageName}")))}}) {Text(tr("إعدادات التطبيق في النظام", "System app settings"))}
            Text(tr("في جالكسي: اجعل البطارية غير مقيّدة وأزل هجري من التطبيقات في السكون.", "On Galaxy, set battery use to Unrestricted and remove Hijri from Sleeping apps."),style=MaterialTheme.typography.labelSmall)
            val lastBackground=prefs.getLong("background_success",0)
            if(lastBackground>0)Text(tr("آخر تحديث بالخلفية: ", "Last background update: ")+weatherUpdatedTime(lastBackground),style=MaterialTheme.typography.labelSmall)
            if(prefs.getBoolean("schedule_error",false) || prefs.getBoolean("notice_schedule_error",false) || prefs.getBoolean("hazard_schedule_error",false) || prefs.getBoolean("immediate_schedule_error",false))Text(tr("تعذر تفعيل التحديث التلقائي", "Could not enable automatic updates"),color=MaterialTheme.colorScheme.error)
            Text(tr("الطقس: Open-Meteo • الغبار: CAMS", "Weather: Open-Meteo • Dust: CAMS"),style=MaterialTheme.typography.labelMedium)
            Text(tr("يُرسل الموقع لجلب التوقعات. التنبيهات تستخدم آخر موقع محفوظ، وليست إنذارات رسمية.", "Location is sent to fetch forecasts. Alerts use the last saved location and are not official warnings."),style=MaterialTheme.typography.labelSmall)
            TextButton(onClick={runCatching {context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://www.ncm.gov.sa/ar/early-warning")))}}) {Text(tr("إنذارات الأرصاد الرسمية", "Official weather warnings"))}
            if(error)Text(tr("تعذر حفظ الإعداد", "Could not save the setting"),color=MaterialTheme.colorScheme.error)
        }
    },confirmButton={TextButton(onClick=onClose) {Text(tr("تم", "Done"))}})
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeatherTemperature(label: String,value: Double?,modifier: Modifier=Modifier) {
    Surface(modifier,shape=designShape(14.dp),color=MaterialTheme.colorScheme.surfaceVariant.copy(alpha=0.45f)) {
        FlowRow(Modifier.fillMaxWidth().padding(vertical=5.dp,horizontal=6.dp),
            horizontalArrangement=Arrangement.spacedBy(6.dp,Alignment.CenterHorizontally),
            verticalArrangement=Arrangement.Center) {
            Text(label,Modifier.align(Alignment.CenterVertically),style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
            Text((value?.roundToInt()?.toString() ?: "—")+tr("°م", "°C"),Modifier.align(Alignment.CenterVertically),fontSize=20.sp,fontWeight=FontWeight.Bold,
                color=MaterialTheme.colorScheme.primary,maxLines=1)
        }
    }
}

private fun weatherUpdatedTime(time: Long): String = java.time.Instant.ofEpochMilli(time)
    .atZone(java.time.ZoneId.systemDefault()).format(java.time.format.DateTimeFormatter.ofPattern(tr("d/M، h:mm a", "d/M, h:mm a"),AppLanguage.locale))

@Composable
private fun WeatherConditionLine(text: String,condition: WeatherCondition) {
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(WeatherArtwork.resource(condition.symbol)),
            contentDescription=condition.title,modifier=Modifier.size(28.dp),
            colorFilter=androidx.compose.ui.graphics.ColorFilter.tint(MaterialTheme.colorScheme.primary))
        Text(text,Modifier.weight(1f),style=MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun WeatherSettingsEntry() {
    val context=LocalContext.current
    var show by remember {mutableStateOf(false)}
    fun openWeather() {
        show=false
        context.startActivity(Intent(context,com.taqwim.ummalqura.MainActivity::class.java)
            .putExtra("open_occasions",true).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
    }
    OutlinedButton(onClick={show=true},modifier=Modifier.fillMaxWidth()) {Text(tr("الطقس وإشعاراته", "Weather notifications"))}
    if(show)WeatherOptions(onClose={show=false;com.taqwim.ummalqura.HijriWidgetProvider.requestRefresh(context)},onRefresh={WeatherUpdates.requestNow(context)},onLocate={openWeather()},loading=false,
        onEnabled={enabled->if(enabled && WeatherStore.position(context)==null)openWeather() else WeatherUpdates.requestNow(context)})
}
