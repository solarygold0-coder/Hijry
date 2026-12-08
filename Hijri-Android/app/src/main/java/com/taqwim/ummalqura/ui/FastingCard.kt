package com.taqwim.ummalqura.ui

import androidx.compose.material3.*
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable

import android.app.TimePickerDialog
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.taqwim.ummalqura.*
import com.taqwim.ummalqura.appointments.AppointmentClock
import java.time.LocalDate

@Composable
fun FastingCard(today: LocalDate) {
    val context=LocalContext.current
    var settings by remember {mutableStateOf(FastingStore.load(context))}
    var suhoor by rememberSaveable {mutableStateOf(false)}
    val prefs=remember(context) {FastingStore.prefs(context)}
    DisposableEffect(prefs) {
        val listener=android.content.SharedPreferences.OnSharedPreferenceChangeListener {_,_->settings=FastingStore.load(context)}
        val occasions=OccasionPreferences.prefs(context)
        prefs.registerOnSharedPreferenceChangeListener(listener)
        occasions.registerOnSharedPreferenceChangeListener(listener)
        onDispose {prefs.unregisterOnSharedPreferenceChangeListener(listener);occasions.unregisterOnSharedPreferenceChangeListener(listener)}
    }
    val next=remember(today,settings) {FastingPlan.upcoming(today,settings,count=1).firstOrNull()}
    DesignCard(Modifier.fillMaxWidth().clickable(onClickLabel=tr("ضبط منبّه السحور", "Set Suhoor alarm")) {suhoor=true},shape=designShape(24.dp),
        colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surfaceVariant.copy(alpha=0.55f))) {
        Column(Modifier.padding(horizontal=10.dp,vertical=8.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text(tr("الصيام المستحب","Voluntary fasting"),Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
            }
            Text(tr("اضغط البطاقة لضبط منبّه السحور", "Tap this card to set a Suhoor alarm"),style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.primary)
            if(!settings.enabled)Text(tr("متوقف • اختر أنواع الصيام وفعّلها من الإعدادات","Disabled • choose fasting types and enable in settings"),style=MaterialTheme.typography.bodyMedium)
            else if(next==null)Text(tr("لا يوجد يوم مختار قريبًا","No selected fasting day ahead"))
            else {
                Surface(color=MaterialTheme.colorScheme.primaryContainer,
                    contentColor=MaterialTheme.colorScheme.onPrimaryContainer,shape=designShape(10.dp),modifier=Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(horizontal=10.dp,vertical=6.dp),verticalArrangement=Arrangement.spacedBy(3.dp)) {
                        Text(tr("نوع الصيام", "Fasting type"),style=MaterialTheme.typography.labelMedium)
                        next.typeLabels.forEach {label->Text(label.localized(),modifier=Modifier.fillMaxWidth(),style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)}
                    }
                }
                Text((Cal.weekdayName(next.date)+" • "+Cal.hijriLabel(next.date)).localized(),style=MaterialTheme.typography.bodyMedium)
                Text((tr("المتبقي: ","Remaining: ")+Cal.relativeDays(today,next.date)).localized(),color=MaterialTheme.colorScheme.primary)
            }
        }
    }
    if(suhoor)SuhoorAlarmDialog(settings) {suhoor=false}

}

@Composable
internal fun FastingSettingsDialog(initial: FastingSettings,today: LocalDate,onDismiss: ()->Unit,onSave: (FastingSettings)->Boolean) {
    val context=LocalContext.current
    var enabled by rememberSaveable {mutableStateOf(initial.enabled)}
    var types by rememberSaveable(stateSaver = listSaver<Set<FastingType>, String>(
        save = { selected -> selected.map { it.name } },
        restore = { saved -> saved.mapNotNull { name -> FastingType.entries.firstOrNull { it.name == name } }.toSet() }
    )) {mutableStateOf(initial.types)}
    var notifications by rememberSaveable {mutableStateOf(initial.notifications)}
    var dayBefore by rememberSaveable {mutableStateOf(initial.dayBefore)}
    var minute by rememberSaveable {mutableIntStateOf(initial.minute)}
    var mode by rememberSaveable {mutableStateOf(initial.soundMode.name)}
    var sound by rememberSaveable {mutableStateOf(initial.sound)}
    var popup by rememberSaveable {mutableStateOf(initial.popup)}
    var pilgrim by rememberSaveable {mutableStateOf(initial.pilgrim)}
    val currentHijri=Cal.hijri(today)
    var year by rememberSaveable {mutableIntStateOf(
        maxOf(initial.shawwalYear,currentHijri.year+if(currentHijri.month>10)1 else 0))}
    var shawwal by rememberSaveable(stateSaver = listSaver<Set<Int>, Int>(
        save = { it.toList() }, restore = { it.toSet() }
    )) {mutableStateOf(if(year==initial.shawwalYear)initial.shawwalDays else emptySet())}
    var error by remember {mutableStateOf(false)}
    val ringtone=rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {result->
        if(result.resultCode==android.app.Activity.RESULT_OK) {
            @Suppress("DEPRECATION")
            val uri=result.data?.getParcelableExtra<Uri>(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            if(uri!=null)sound=uri.toString()
        }
    }
    fun link(url: String) {runCatching {context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(url)))}.onFailure {error=true}}
    AppAlertDialog(onDismissRequest=onDismiss,title={Text(tr("إعدادات الصيام المستحب","Voluntary fasting settings"))},
        text={
            Column(Modifier.fillMaxWidth().visibleVerticalScroll(),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                SettingToggle(tr("تفعيل الصيام المستحب","Enable voluntary fasting"),enabled) {enabled=it}
                Text(tr("اختر الأيام والأنواع","Choose days and types"),style=MaterialTheme.typography.titleSmall)
                FastingType.entries.forEach {type->
                    Row(Modifier.fillMaxWidth().toggleable(value = type in types, role = Role.Checkbox, onValueChange = { checked -> types=if(checked)types+type else types-type }),
                        verticalAlignment=Alignment.CenterVertically) {
                        Checkbox(type in types,null)
                        Text(type.title)
                    }
                }
                SettingToggle(tr("أنا حاج • إيقاف تذكير يوم عرفة","I am on Hajj • skip Arafah reminders"),pilgrim) {pilgrim=it}
                if(FastingType.SHAWWAL in types) {
                    Text(tr("اختر ستة أيام من شوال","Choose six days of Shawwal"),style=MaterialTheme.typography.titleSmall)
                    Row(verticalAlignment=Alignment.CenterVertically) {
                        TextButton(enabled=year>currentHijri.year,onClick={year--;shawwal=emptySet()}) {Text("−")}
                        Text(year.toString().localized())
                        TextButton(enabled=year<Cal.H_MAX_YEAR,onClick={year++;shawwal=emptySet()}) {Text("+")}
                    }
                    val length=Cal.hijriMonthLength(year,10)
                    (2..length).chunked(4).forEach {row->
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(3.dp)) {
                            row.forEach {day->
                                FilterChip(selected=day in shawwal,onClick={
                                    shawwal=if(day in shawwal)shawwal-day else if(shawwal.size<6)shawwal+day else shawwal
                                },label={Text(day.localized())})
                            }
                        }
                    }
                    Text(tr("المحدد: ${shawwal.size} من 6. الاختيار لسنة ${year} ويُراجع كل سنة.",
                        "Selected: ${shawwal.size} of 6. These dates apply to ${year}; review them each year.").localized())
                }
                Text(tr("تقويم أم القرى للتذكير؛ تُراعى رؤية الهلال والإعلانات الشرعية.",
                    "Reminders use Umm al-Qura dates; follow moon sightings and official announcements."),
                    style=MaterialTheme.typography.bodyMedium)
                Text(tr("تُستثنى أيام رمضان والعيدان وأيام التشريق. وفي ذي الحجة تُعرض من الأيام البيض 14 و15 فقط.",
                    "Ramadan, Eid days and Tashriq days are excluded. In Dhul Hijjah, only white days 14 and 15 are shown."),
                    style=MaterialTheme.typography.bodyMedium)
                Text(tr("خيار شعبان خاص بالنصف الأول. من اعتاد الصيام أو وصله من أول الشهر له حكمه المبين في المصدر.",
                    "The Shaban option covers its first half. Habitual fasting and fasting continued from earlier in the month are explained in the source."),
                    style=MaterialTheme.typography.bodyMedium)
                HorizontalDivider()
                SettingToggle(tr("تذكير الصيام","Fasting reminders"),notifications) {notifications=it}
                SettingToggle(tr("التذكير في اليوم السابق","Remind the day before"),dayBefore) {dayBefore=it}
                Text(if(dayBefore)tr("التنبيه في اليوم السابق بالتوقيت المختار","Notify the day before at your chosen time")
                    else tr("التنبيه في يوم الصيام بالتوقيت المختار","Notify on the fasting day at your chosen time"))
                OutlinedButton(onClick={
                    TimePickerDialog(context,{_,h,m->minute=h*60+m},minute/60,minute%60,AppLanguage.isEnglish).show()
                }) {Text(tr("وقت التذكير • ","Reminder time • ")+AppointmentClock.label(minute))}
                SalaryTaskSound.entries.forEach {choice->
                    val label=when(choice) {
                        SalaryTaskSound.SOUND->tr("نغمة","Ringtone")
                        SalaryTaskSound.SILENT->tr("صامت","Silent")
                        SalaryTaskSound.VIBRATE->tr("اهتزاز","Vibration")
                    }
                    Row(Modifier.fillMaxWidth().selectable(selected = mode==choice.name, role = Role.RadioButton, onClick = { mode=choice.name }),verticalAlignment=Alignment.CenterVertically) {
                        RadioButton(mode==choice.name,null);Text(label)
                    }
                }
                if(mode==SalaryTaskSound.SOUND.name) {
                    val title=remember(sound) {runCatching {RingtoneManager.getRingtone(context,Uri.parse(sound))?.getTitle(context)}.getOrNull()
                        ?: tr("النغمة الافتراضية","Default ringtone")}
                    OutlinedButton(onClick={runCatching {
                        ringtone.launch(Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                            .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE,RingtoneManager.TYPE_NOTIFICATION)
                            .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT,false)
                            .putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI,Uri.parse(sound)))
                    }.onFailure {error=true}}) {Text(tr("اختيار النغمة • ","Choose ringtone • ")+title)}
                }
                SettingToggle(tr("إشعار منبثق أعلى الشاشة","Pop-up notification"),popup) {popup=it}
                Text(tr("تخضع الإشعارات لأذونات الهاتف وإعدادات عدم الإزعاج.",
                    "Delivery and pop-ups follow notification permissions and Do Not Disturb."),
                    style=MaterialTheme.typography.labelMedium)
                TextButton(onClick={runCatching {context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE,context.packageName))}.onFailure {error=true}}) {
                    Text(tr("إعدادات إشعارات الهاتف","Phone notification settings"))
                }
                Text(tr("المصادر الشرعية","Religious sources"),style=MaterialTheme.typography.titleSmall)
                TextButton(onClick={link("https://binbaz.org.sa/fatwas/10173/صوم-التطوع-والايام-التي-يستحب-صيامها")}) {
                    Text(tr("فتاوى ابن باز • صوم التطوع","Ibn Baz • voluntary fasting"))
                }
                TextButton(onClick={link("https://binbaz.org.sa/fatwas/12551/اذا-وافق-صيام-ايام-البيض-ايام-التشريق-فهل-يجوز-صيامها")}) {
                    Text(tr("أيام البيض وأيام التشريق","White days and Tashriq"))
                }
                TextButton(onClick={link("https://binbaz.org.sa/fatwas/11186/حكم-الصيام-بعد-منتصف-شعبان")}) {
                    Text(tr("الصيام في شعبان","Fasting in Shaban"))
                }
                if(error)Text(tr("تعذر حفظ الإعداد أو فتح الاختيار","Could not save settings or open your selection"),color=MaterialTheme.colorScheme.error)
            }
        },confirmButton={Button(enabled=!enabled || types.isNotEmpty(),onClick={
            error=!onSave(FastingSettings(enabled,types,notifications,dayBefore,minute,SalaryTaskSound.valueOf(mode),
                sound,popup,pilgrim,year,shawwal))
        }) {Text(tr("حفظ","Save"))}},
        dismissButton={TextButton(onClick=onDismiss) {Text(tr("إلغاء","Cancel"))}})
}

@Composable
private fun SettingToggle(label: String,value: Boolean,onChange: (Boolean)->Unit) {
    Row(Modifier.fillMaxWidth().toggleable(value = value, role = Role.Switch, onValueChange = onChange),verticalAlignment=Alignment.CenterVertically) {
        Text(label,Modifier.weight(1f))
        Switch(value,null)
    }
}

@Composable
internal fun FastingSettingsEntry(today: LocalDate) {
    val context=LocalContext.current
    var open by rememberSaveable {mutableStateOf(false)}
    OutlinedButton(onClick={open=true},modifier=Modifier.fillMaxWidth()) {Text(tr("إعدادات الصيام المستحب", "Voluntary fasting settings"))}
    if(open) FastingSettingsHost(today) {open=false}
}

@Composable
internal fun FastingSettingsHost(today: LocalDate,onClose: ()->Unit) {
    val context=LocalContext.current
    val settings=remember {FastingStore.load(context)}
    FastingSettingsDialog(settings,today,onDismiss=onClose) {value->
        val saved=FastingStore.save(context,value)
        if(saved) {FastingReminders.refresh(context);onClose()}
        saved
    }
}
