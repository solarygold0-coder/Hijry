package com.taqwim.ummalqura.ui

import androidx.compose.material3.*
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable

import com.taqwim.ummalqura.tr
import android.Manifest
import android.app.NotificationManager
import android.media.AudioManager
import android.content.*
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.taqwim.ummalqura.*
import com.taqwim.ummalqura.appointments.*

internal fun alarmPermissionStatus(c: Context): RequiredPermissions {
    val channel=c.getSystemService(NotificationManager::class.java).getNotificationChannel(AlarmRingingService.CHANNEL)
    return RequiredPermissions(
        AppointmentScheduler.allowed(c) && channel?.importance!=NotificationManager.IMPORTANCE_NONE,
        AppointmentScheduler.exact(c))
}

private fun permissionStatus(c: Context,requireLocation: Boolean): RequiredPermissions =
    alarmPermissionStatus(c).copy(preciseLocation=!requireLocation ||
        (com.taqwim.ummalqura.weather.PreciseWeatherLocation.fine(c) && com.taqwim.ummalqura.weather.PreciseWeatherLocation.enabled(c)))

private fun alarmVolumeOn(c: Context) =
    c.getSystemService(AudioManager::class.java).getStreamVolume(AudioManager.STREAM_ALARM)>0

@Composable
fun PermissionsSetup(requireLocation: Boolean = true,onComplete: ()->Boolean) {
    val context=LocalContext.current
    val owner=LocalLifecycleOwner.current
    var status by remember {mutableStateOf(permissionStatus(context,requireLocation))}
    var volumeOn by remember {mutableStateOf(alarmVolumeOn(context))}
    var error by remember {mutableStateOf<String?>(null)}
    val prefs=remember(context) {context.getSharedPreferences("settings",Context.MODE_PRIVATE)}
    val request=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {status=permissionStatus(context,requireLocation)}
    val locationRequest=rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {status=permissionStatus(context,requireLocation)}
    DisposableEffect(owner) {
        val observer=LifecycleEventObserver {_,event->if(event==Lifecycle.Event.ON_RESUME) {status=permissionStatus(context,requireLocation);volumeOn=alarmVolumeOn(context)}}
        owner.lifecycle.addObserver(observer)
        onDispose {owner.lifecycle.removeObserver(observer)}
    }
    fun open(intent: Intent) {
        runCatching {context.startActivity(intent)}.onFailure {
            runCatching {context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:${context.packageName}")))}
                .onFailure {error=tr("تعذر فتح إعدادات النظام", "Could not open system settings")}
        }
    }
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(20.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
            Text(tr("إعداد هجري", "Set up Hijri"),style=MaterialTheme.typography.headlineMedium)
            Text(tr("فعّل الأذونات المطلوبة لإكمال الإعداد", "Enable the required permissions to finish setup"),style=MaterialTheme.typography.bodyLarge)
            Column(Modifier.weight(1f).visibleVerticalScroll(),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                PermissionCard(tr("الإشعارات", "Notifications"),tr("لتنبيهات المواعيد والرواتب والمناسبات", "For appointment, salary and event alerts"),status.notifications) {
                    if(Build.VERSION.SDK_INT>=33 && ContextCompat.checkSelfPermission(context,Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED && !prefs.getBoolean("asked_notification_47",false)) {
                        prefs.edit().putBoolean("asked_notification_47",true).apply()
                        request.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else open(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,context.packageName))
                }
                PermissionCard(tr("المنبّه الدقيق", "Exact alarms"),tr("لتحسين الالتزام بوقت المنبه. من دونه يستخدم المجدول توقيتًا تقريبيًا وقد يتأخر التنبيه وفق قيود النظام.", "Improves alarm timing. Without it, the scheduler uses approximate timing and Android may delay reminders."),status.exactAlarms) {
                    if(Build.VERSION.SDK_INT>=31)open(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:${context.packageName}")))
                }
                Text(tr(
                    "يظهر المنبّه بإشعار النظام مع أزرار الإيقاف والكتم والغفوة. اضغط الإشعار لفتح تفاصيله.",
                    "Alarms use a system notification with Stop, Mute and Snooze actions. Tap it to open alarm details.",
                ), style = MaterialTheme.typography.bodyMedium)
                if(!volumeOn)PermissionCard(tr("صوت المنبّه منخفض إلى الصفر", "Alarm volume is set to zero"),tr("ارفع مستوى صوت المنبّه من إعدادات الصوت لسماع الرنين.", "Raise the alarm volume in sound settings to hear the ringtone."),false,tr("إعدادات الصوت", "Sound settings")) {
                    open(Intent(Settings.ACTION_SOUND_SETTINGS))
                }
                if(requireLocation)PermissionCard(tr("الموقع الدقيق والطقس", "Precise location and weather"),tr("لتحديد موقع الطقس. تُرسل الإحداثيات إلى Open-Meteo لجلب التوقعات؛ فحص الخلفية يستخدم آخر موقع محفوظ.", "Your coordinates are sent to Open-Meteo for forecasts. Background checks use the last saved location."),status.preciseLocation) {
                    if(!com.taqwim.ummalqura.weather.PreciseWeatherLocation.fine(context)) {
                        if(!prefs.getBoolean("asked_location_48",false)) {
                            prefs.edit().putBoolean("asked_location_48",true).apply()
                            locationRequest.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION))
                        } else open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:${context.packageName}")))
                    } else open(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                }
                RightsEntry()
                TextButton(onClick={open(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))}) {Text(tr("إعدادات تشغيل التطبيق في الخلفية", "Background app settings"))}
            }
            error?.let {Text(it,color=MaterialTheme.colorScheme.error)}
            Button(enabled=status.ready,onClick={
                status=permissionStatus(context,requireLocation)
                if(status.ready && !onComplete())error=tr("تعذر حفظ الإعداد", "Could not save the setting")
            },modifier=Modifier.fillMaxWidth().heightIn(min=52.dp)) {Text(tr("ابدأ استخدام التطبيق", "Get started"))}
        }
    }
}
@Composable
private fun PermissionCard(title: String,description: String,granted: Boolean,actionLabel: String=tr("تفعيل", "Enable"),onEnable: ()->Unit) {
    DesignOutlinedCard(Modifier.fillMaxWidth(),shape=designShape(20.dp)) {
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
            Text(title,style=MaterialTheme.typography.titleMedium)
            Text(description,style=MaterialTheme.typography.bodyMedium)
            if(granted)Text(tr("مفعّل ✓", "Enabled ✓"),color=MaterialTheme.colorScheme.primary)
            else Button(onClick=onEnable) {Text(actionLabel)}
        }
    }
}
