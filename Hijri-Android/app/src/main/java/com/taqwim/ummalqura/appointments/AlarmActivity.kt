package com.taqwim.ummalqura.appointments

import com.taqwim.ummalqura.AppLanguage
import com.taqwim.ummalqura.tr
import com.taqwim.ummalqura.ui.visibleVerticalScroll
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.taqwim.ummalqura.ui.TaqwimTheme
import kotlinx.coroutines.delay
import java.time.*
import java.time.format.DateTimeFormatter

class AlarmActivity: ComponentActivity() {
    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(AppLanguage.localizedContext(newBase))
    }

    private var token by mutableStateOf<String?>(null)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState);token=intent.getStringExtra("token")
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window,window.decorView).apply {
            show(WindowInsetsCompat.Type.systemBars())
            isAppearanceLightStatusBars=false
            isAppearanceLightNavigationBars=false
        }
        setContent {
            val ring by AlarmRingingService.active.collectAsState()
            LaunchedEffect(ring?.token,token) {if(ring==null || ring?.token!=token)finish()}
            val current=ring?.takeIf {it.token==token}
            if(current!=null) {
                SideEffect {
                    if(current.muted)window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    else window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
                BackHandler {AlarmRingingService.control(this,AlarmRingingService.MUTE,current.token);finish()}
                val prefs=remember {appearancePreferences()}
                val design=com.taqwim.ummalqura.DesignTheme.fromId(prefs?.getString("design_theme",null))
                val dark=when(prefs?.getString("appearance","theme") ?: "theme") {
                    "light"->false;"dark"->true;"theme"->design.prefersDark;else->androidx.compose.foundation.isSystemInDarkTheme()
                }
                SideEffect {WindowCompat.getInsetsController(window,window.decorView).apply {isAppearanceLightStatusBars=!dark;isAppearanceLightNavigationBars=!dark}}
                TaqwimTheme(dark=dark,design=design) {
                    CompositionLocalProvider(LocalLayoutDirection provides if (AppLanguage.isEnglish) LayoutDirection.Ltr else LayoutDirection.Rtl) {
                        AlarmSurface(current) {AlarmRingingService.control(this,it,current.token)}
                    }
                }
            }
        }
    }
    override fun onNewIntent(intent: android.content.Intent) {super.onNewIntent(intent);setIntent(intent);token=intent.getStringExtra("token")}
    /**
     * Appearance settings live in credential-encrypted storage, which throws until the first
     * unlock after a restart. This screen is direct-boot aware, so a locked phone keeps the
     * default design instead of crashing while the alarm rings.
     */
    private fun appearancePreferences(): android.content.SharedPreferences? =
        if(getSystemService(android.os.UserManager::class.java).isUserUnlocked)
            runCatching {getSharedPreferences("settings",MODE_PRIVATE)}.getOrNull()
        else null
}
@Composable
private fun AlarmSurface(ring: RingingAlarm,action: (String)->Unit) {
    var confirmDelete by rememberSaveable(ring.token) {mutableStateOf(false)}
    var now by remember {mutableStateOf(LocalTime.now())}
    LaunchedEffect(Unit) {while(true) {now=LocalTime.now();delay(1000)}}
    val event=remember(ring.event) {Instant.ofEpochMilli(ring.event).atZone(ZoneId.systemDefault())}
    Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal=14.dp,vertical=6.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f).fillMaxWidth().visibleVerticalScroll(),horizontalAlignment=Alignment.CenterHorizontally,
                verticalArrangement=Arrangement.spacedBy(6.dp)) {
            Text(tr("هجري", "Hijri"),style=MaterialTheme.typography.titleLarge,color=MaterialTheme.colorScheme.primary)
            Text(AppointmentClock.label(now.hour*60+now.minute),fontSize=32.sp,fontWeight=FontWeight.Light)
            Text(if(ring.muted)tr("تم كتم المنبّه", "Alarm muted") else if(ring.soundUnavailable)tr("تعذّر تشغيل صوت المنبّه", "Alarm sound unavailable") else if(ring.offset>0)tr("تنبيه قبل الموعد", "Advance reminder") else tr("حان موعدك", "Your appointment is due"),style=MaterialTheme.typography.titleMedium,color=MaterialTheme.colorScheme.primary)
            Card(Modifier.fillMaxWidth(),shape=RoundedCornerShape(26.dp)) {
                Column(Modifier.fillMaxWidth().padding(10.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(4.dp)) {
                    Text(ring.appointment.title,style=MaterialTheme.typography.headlineMedium,maxLines=3,fontWeight=FontWeight.Bold)
                    Text(event.format(DateTimeFormatter.ofPattern(tr("EEEE، d / M / yyyy", "EEEE, d MMM yyyy"),AppLanguage.locale)))
                    Text(AppointmentClock.label(event.hour*60+event.minute),style=MaterialTheme.typography.titleLarge)
                }
            }
            }
            Button(onClick={action(AlarmRingingService.STOP)},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),colors=ButtonDefaults.buttonColors(containerColor=MaterialTheme.colorScheme.errorContainer,contentColor=MaterialTheme.colorScheme.onErrorContainer)) {
                Text(tr("إيقاف المنبّه", "Stop alarm"),fontSize=17.sp,fontWeight=FontWeight.Bold)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(enabled = !ring.muted, onClick = { action(AlarmRingingService.MUTE) },
                    modifier = Modifier.weight(1f)) {
                    Text(if (ring.muted) tr("تم الكتم", "Muted") else tr("كتم", "Mute"))
                }
                OutlinedButton(onClick = { action(AlarmRingingService.SNOOZE) }, modifier = Modifier.weight(1f)) {
                    Text(tr("غفوة 10 دقائق", "Snooze 10 min"))
                }
            }
            TextButton(onClick={confirmDelete=true},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),
                colors=ButtonDefaults.textButtonColors(contentColor=MaterialTheme.colorScheme.error)) {
                Text(tr("حذف المنبّه", "Delete alarm"),fontSize=18.sp)
            }
        }
    }
    if(confirmDelete) {
        AlertDialog(
            onDismissRequest={if(!ring.deleting)confirmDelete=false},
            title={Text(tr("حذف المنبّه؟", "Delete alarm?"))},
            text={
                Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    Text(tr("سيُحذف الموعد «${ring.appointment.title}» وتُلغى جميع تنبيهاته القادمة.", "“${ring.appointment.title}” and all its upcoming alerts will be deleted."))
                    if(ring.deleteFailed)Text(tr("تعذّر حذف المنبّه. حاول مرة أخرى.", "Could not delete the alarm. Try again."),color=MaterialTheme.colorScheme.error)
                }
            },
            confirmButton={
                TextButton(enabled=!ring.deleting,onClick={action(AlarmRingingService.DELETE)},
                    colors=ButtonDefaults.textButtonColors(contentColor=MaterialTheme.colorScheme.error)) {
                    Text(if(ring.deleting) tr("جارٍ الحذف…", "Deleting…") else tr("حذف", "Delete"))
                }
            },
            dismissButton={TextButton(enabled=!ring.deleting,onClick={confirmDelete=false}) {Text(tr("إلغاء", "Cancel"))}}
        )
    }
}
