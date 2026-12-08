package com.taqwim.ummalqura.ui

import androidx.compose.material3.*
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.taqwim.ummalqura.*
import com.taqwim.ummalqura.appointments.*
import java.time.LocalDate
import java.time.ZoneId

/** A small editor for the usual Suhoor choices. Advanced schedules remain in Appointments. */
@Composable
internal fun SuhoorAlarmDialog(settings: FastingSettings,onClose: ()->Unit) {
    val c=LocalContext.current
    val original=remember {SuhoorAlarms.existing(c)}
    val draft=remember {original ?: SuhoorAlarms.draft(settings)}
    if(draft==null) {
        AppAlertDialog(onDismissRequest=onClose,title={Text(tr("منبّه السحور", "Suhoor alarm"))},
            text={Text(tr("تحقق من تاريخ الهاتف", "Check the phone date"))},
            confirmButton={TextButton(onClick=onClose) {Text(tr("إغلاق", "Close"))}})
        return
    }
    val id=rememberSaveable {draft.id}
    var day by rememberSaveable {mutableLongStateOf(draft.epochDay)}
    var minute by rememberSaveable {mutableIntStateOf(draft.minuteOfDay)}
    var repeatName by rememberSaveable {mutableStateOf(draft.repeat.name)}
    val defaultSound=remember {AppointmentStore.defaultSound(c)}
    var sound by rememberSaveable {mutableStateOf(draft.sound.takeIf {draft.soundConfirmed && it!="silent"} ?: defaultSound.orEmpty())}
    var confirmed by rememberSaveable {mutableStateOf((draft.soundConfirmed && draft.sound.isNotBlank() && draft.sound!="silent") || defaultSound!=null)}
    var modeName by rememberSaveable {mutableStateOf(AppointmentAlertMode.from(draft.sound,draft.vibrate).name)}
    var modeMenu by remember {mutableStateOf(false)}
    var repeatMenu by remember {mutableStateOf(false)}
    var error by remember {mutableStateOf<String?>(null)}
    val mode=AppointmentAlertMode.valueOf(modeName)
    val ringtone=rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {result->
        if(result.resultCode==android.app.Activity.RESULT_OK) {
            @Suppress("DEPRECATION")
            val uri=result.data?.getParcelableExtra<Uri>(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            if(uri!=null) {sound=uri.toString();confirmed=true;error=null}
        }
    }
    fun pickSound() {
        runCatching {ringtone.launch(Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
            .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE,RingtoneManager.TYPE_ALARM)
            .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT,false)
            .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT,true)
            .putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI,Uri.parse(sound.ifEmpty {RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM).toString()})))}
            .onFailure {error=tr("اختر النغمة من مواعيدي إذا لم يدعم الهاتف اختيارها هنا", "Choose the ringtone in Appointments if your phone cannot open the picker here")}
    }
    AppAlertDialog(onDismissRequest=onClose,title={Text(tr("منبّه السحور", "Suhoor alarm"))},text={
        Column(Modifier.fillMaxWidth().visibleVerticalScroll(),verticalArrangement=Arrangement.spacedBy(6.dp)) {
            Text(tr("اختر وقتًا قبل الفجر في منطقتك", "Choose a time before Fajr in your area"),style=MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick={TimePickerDialog(c,{_,h,m->minute=h*60+m},minute/60,minute%60,AppLanguage.isEnglish).show()},modifier=Modifier.fillMaxWidth()) {
                Text(AppointmentClock.label(minute))
            }
            TextButton(onClick={
                val date=LocalDate.ofEpochDay(day)
                DatePickerDialog(c,{_,y,m,d->day=LocalDate.of(y,m+1,d).toEpochDay()},date.year,date.monthValue-1,date.dayOfMonth).apply {
                    datePicker.minDate=Cal.minDate.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    datePicker.maxDate=Cal.maxDate.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                }.show()
            },modifier=Modifier.fillMaxWidth()) {Text(Cal.gregLabel(LocalDate.ofEpochDay(day)))}
            Box {
                OutlinedButton(onClick={modeMenu=true},modifier=Modifier.fillMaxWidth()) {Text(mode.label)}
                DropdownMenu(expanded=modeMenu,onDismissRequest={modeMenu=false}) {
                    AppointmentAlertMode.entries.forEach {choice->DropdownMenuItem(text={Text(choice.label)},onClick={modeName=choice.name;modeMenu=false})}
                }
            }
            if(mode.withSound) TextButton(onClick={pickSound()},modifier=Modifier.fillMaxWidth()) {
                Text(if(confirmed)tr("تغيير النغمة", "Change ringtone") else tr("اختيار النغمة", "Choose ringtone"))
            }
            Box {
                OutlinedButton(onClick={repeatMenu=true},modifier=Modifier.fillMaxWidth()) {Text(Repeat.valueOf(repeatName).label)}
                DropdownMenu(expanded=repeatMenu,onDismissRequest={repeatMenu=false}) {
                    (listOf(Repeat.NONE,Repeat.DAILY,Repeat.WEEKLY)+draft.repeat).distinct().forEach {choice->
                        DropdownMenuItem(text={Text(choice.label)},onClick={repeatName=choice.name;repeatMenu=false})
                    }
                }
            }
            Text(tr("التكرار المتقدم والحذف في مواعيدي", "Advanced repeat and deletion in Appointments"),style=MaterialTheme.typography.labelSmall)
            error?.let {Text(it,color=MaterialTheme.colorScheme.error)}
        }
    },confirmButton={Button(onClick={
        val value=mode.applyTo(draft.copy(id=id,epochDay=day,minuteOfDay=minute,repeat=Repeat.valueOf(repeatName),
            sound=sound,soundConfirmed=confirmed,notify=true,revision=maxOf(System.currentTimeMillis(),(original?.revision ?: 0)+1),
            excludedWeekdays=if(repeatName==Repeat.DAILY_EXCEPT.name)draft.excludedWeekdays else 0))
        val issue=AppointmentValidation.issue(value,System.currentTimeMillis(),ZoneId.systemDefault())
        if(issue!=null) {error=issue.message;if(issue==AppointmentIssue.SOUND)pickSound()}
        else if(AppointmentStore.save(c,value)) {
            runCatching {AppointmentScheduler.cancel(c,value.id);AppointmentScheduler.refreshAsync(c)}
            Toast.makeText(c,tr("تم حفظ منبّه السحور في مواعيدي", "Suhoor alarm saved in Appointments"),Toast.LENGTH_SHORT).show()
            onClose()
        } else error=tr("تعذر الحفظ؛ راجع المساحة وعدد المواعيد", "Could not save; check storage and appointment count")
    }) {Text(tr("حفظ", "Save"))}},dismissButton={TextButton(onClick=onClose) {Text(tr("إلغاء", "Cancel"))}})
}

@Composable
internal fun FinancialTaskHint() {
    Text(tr("اضغط البطاقة لإضافة مهمة أو عرض مهامها", "Tap this card to add a task or view its tasks"),
        modifier=Modifier.padding(horizontal=10.dp,vertical=4.dp),
        style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.primary)
}
