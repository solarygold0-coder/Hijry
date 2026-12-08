@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.taqwim.ummalqura.ui

import androidx.compose.material3.*
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable

import com.taqwim.ummalqura.tr
import com.taqwim.ummalqura.domain
import android.app.TimePickerDialog
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.res.painterResource
import com.taqwim.ummalqura.R
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.taqwim.ummalqura.Cal
import com.taqwim.ummalqura.CalMode
import com.taqwim.ummalqura.appointments.*
import kotlinx.coroutines.delay
import java.time.*
import java.util.UUID

private val appointmentWeekdays = listOf(DayOfWeek.SUNDAY, DayOfWeek.MONDAY, DayOfWeek.TUESDAY,
    DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY, DayOfWeek.SATURDAY)
private fun appointmentWeekdayName(day: DayOfWeek): String = domain(Cal.WEEKDAYS[day.value % 7])

@Composable
fun AppointmentsScreen(modifier: Modifier = Modifier, openNew: Boolean = false,
    onNewOpened: () -> Unit = {}, focusId: String? = null, active: Boolean = true,
    onFocusHandled: () -> Unit = {}) {
    val context=LocalContext.current
    var appointments by remember { mutableStateOf(AppointmentStore.all(context)) }
    var editorId by rememberSaveable { mutableStateOf<String?>(null) }
    var enableOnEdit by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var delete by remember { mutableStateOf<Appointment?>(null) }
    var deleteError by remember(delete?.id) { mutableStateOf(false) }
    var highlighted by rememberSaveable { mutableStateOf<String?>(null) }
    fun openNewEditor() { editorId=null; enableOnEdit=false; editing=true }
    LaunchedEffect(openNew) {
        if(openNew) { delete=null; openNewEditor(); onNewOpened() }
    }
    var detailsId by rememberSaveable { mutableStateOf<String?>(null) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val engine=remember { AppointmentScheduler.calendar(context) }
    val owner=LocalLifecycleOwner.current
    fun reload() { appointments=AppointmentStore.all(context) }
    DisposableEffect(owner) {
        val observer=LifecycleEventObserver { _,event -> if(event==Lifecycle.Event.ON_RESUME) reload() }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    var resumed by remember(owner) { mutableStateOf(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, _ ->
            resumed = owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(active, resumed, detailsId, editing, delete?.id) {
        if (!active || !resumed) return@LaunchedEffect
        val interval = if (detailsId != null && !editing && delete == null) 1_000L else 60_000L
        while (true) {
            now = System.currentTimeMillis()
            delay(interval - now % interval)
        }
    }
    val zone=ZoneId.systemDefault()
    val ordered=remember(appointments,now/60_000,zone) {
        appointments.sortedBy { runCatching { AppointmentTimes.nextEvent(it,now,zone,engine) }.getOrNull() ?: Long.MAX_VALUE }
    }
    fun persist(a: Appointment): Boolean {
        if(!runCatching { AppointmentStore.save(context,a) }.getOrDefault(false)) { Toast.makeText(context,tr("تعذر الحفظ أو تم بلوغ 100 موعد", "Could not save. The limit is 100 appointments."),Toast.LENGTH_LONG).show(); return false }
        runCatching {
            AppointmentScheduler.cancel(context,a.id)
            AppointmentScheduler.refreshAsync(context)
        }.onFailure { android.util.Log.e("Hijri","Appointment scheduling failed",it) }
        reload()
        return true
    }
    val scroll=androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(focusId, active) {
        if (focusId != null && active) {
            val index = ordered.indexOfFirst { it.id == focusId }
            if (index >= 0) {
                highlighted = focusId
                scroll.scrollToItem(index)
            }
            onFocusHandled()
        }
    }
    Column(modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(tr("مواعيدي", "Appointments"), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            TextButton(onClick = ::openNewEditor) { Text(tr("إضافة موعد", "Add appointment")) }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = scroll,
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (ordered.isEmpty()) item {
                Text(tr("لا توجد مواعيد محفوظة", "No saved appointments"), Modifier.padding(vertical = 12.dp))
            }
            items(ordered, key = { it.id }) { a ->
                val next = runCatching { AppointmentTimes.nextEvent(a,now,zone,engine) }.getOrNull()
                val dt = Instant.ofEpochMilli(next ?: a.atEventTime().let { event ->
                    LocalDate.ofEpochDay(event.epochDay).atTime(event.minuteOfDay / 60, event.minuteOfDay % 60)
                        .atZone(zone).toInstant().toEpochMilli()
                }).atZone(zone)
                DesignCard(
                    modifier = Modifier.fillMaxWidth().clickable { detailsId = a.id },
                    border = if (highlighted == a.id)
                        androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                ) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(a.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text((Cal.gregLabel(dt.toLocalDate()) + " · " + AppointmentClock.label(dt.hour * 60 + dt.minute)).localized(),
                                style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(if (next != null) a.repeat.label else tr("انتهى الموعد", "Appointment ended"),
                                style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Switch(checked = a.notify, onCheckedChange = { enabled ->
                            val needsSound = a.sound != "silent" && !a.soundConfirmed
                            val defaultSound = if (enabled && needsSound) AppointmentStore.defaultSound(context) else null
                            if (enabled && needsSound && defaultSound == null) {
                                editorId = a.id; enableOnEdit = true; editing = true
                            } else persist(a.copy(notify = enabled, sound = defaultSound ?: a.sound,
                                soundConfirmed = a.soundConfirmed || defaultSound != null,
                                revision = maxOf(System.currentTimeMillis(), a.revision + 1)))
                        })
                    }
                }
            }
        }
        LazyPageButtons(scroll)
    }
    appointments.firstOrNull { it.id == detailsId }?.let { a ->
        val next = runCatching { AppointmentTimes.nextEvent(a, now, zone, engine) }.getOrNull()
        val date = next?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() } ?: LocalDate.ofEpochDay(a.epochDay)
        val mode = AppointmentAlertMode.from(a.sound, a.vibrate)
        AppAlertDialog(onDismissRequest = { detailsId = null }, title = { Text(a.title) },
            text = {
                Column(Modifier.heightIn(max = 260.dp).visibleVerticalScroll(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(Cal.gregLabel(date).localized())
                    runCatching { Cal.hijriLabel(date) }.getOrNull()?.let { Text(it.localized()) }
                    Text(a.repeat.label + " · " + mode.label)
                    if (mode.withSound) Text(remember(context, a.sound) { appointmentSoundName(context, a.sound) })
                    if (a.repeat == Repeat.DAILY_EXCEPT) {
                        Text(appointmentWeekdays.filterNot { ExcludedWeekdays.contains(a.excludedWeekdays, it) }
                            .joinToString(tr("، ", ", "), transform = ::appointmentWeekdayName))
                    }
                    CountdownPanel(next, now)
                    if (a.notes.isNotBlank()) Text(a.notes)
                }
            },
            confirmButton = { TextButton(onClick = {
                detailsId = null; editorId = a.id; enableOnEdit = false; editing = true
            }) { Text(tr("تعديل", "Edit")) } },
            dismissButton = { TextButton(onClick = { detailsId = null; delete = a }) { Text(tr("حذف", "Delete")) } })
    }
    if(editing) AppointmentEditor(appointments.firstOrNull { it.id==editorId }?.let { if(enableOnEdit) it.copy(notify=true) else it },onDismiss={editing=false},onSave={ a ->
        val saved=persist(a)
        if(saved) {
            editing=false
            Toast.makeText(context,tr("تم حفظ الموعد", "Appointment saved"),Toast.LENGTH_SHORT).show()
        }
        saved
    })
    delete?.let { a -> AppAlertDialog(onDismissRequest={delete=null},title={Text(tr("حذف الموعد؟", "Delete appointment?"))},text={Column {
            Text(a.title)
            if (deleteError) Text(tr("تعذر حذف الموعد. أعد المحاولة.", "Could not delete the appointment. Try again."),
                color = MaterialTheme.colorScheme.error)
        }},
        confirmButton={TextButton(onClick={
            if (runCatching { AppointmentStore.delete(context, a.id, a.revision) }.getOrDefault(false)) {
                AppointmentScheduler.cancel(context, a.id)
                AppointmentScheduler.cleanupChannels(context, a.id)
                reload()
                delete = null
            } else deleteError = true
        }) { Text(tr("حذف", "Delete")) }},dismissButton={TextButton(onClick={delete=null}){Text(tr("إلغاء", "Cancel"))}}) }
}

@Composable
private fun CountdownPanel(event: Long?,now: Long) {
    if(event==null) {
        Text(tr("انتهى الموعد", "Appointment ended"),style=MaterialTheme.typography.titleMedium,
            color=MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    val seconds=((event-now).coerceAtLeast(0)+999)/1000
    val parts=listOf(seconds/86400 to tr("يوم", "Days"),seconds/3600%24 to tr("ساعة", "Hr"),seconds/60%60 to tr("دقيقة", "Min"),seconds%60 to tr("ثانية", "Sec"))
    val remaining = parts.map { (value, label) -> "${value.toString().localized()} $label" }.joinToString(" · ")
    Text(remaining, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
}

@Composable
internal fun WeekdayExclusions(excluded: Int, onChange: (Int) -> Unit) {
    Text(tr("حدد الأيام المستثناة من الرنين", "Select days to exclude"),
        style = MaterialTheme.typography.titleSmall)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        appointmentWeekdays.forEach { day ->
            FilterChip(selected = ExcludedWeekdays.contains(excluded, day),
                onClick = { onChange(ExcludedWeekdays.toggle(excluded, day)) },
                label = { Text(appointmentWeekdayName(day)) })
        }
    }
    val ringingDays = appointmentWeekdays.filterNot { ExcludedWeekdays.contains(excluded, it) }
    val summary = if (ringingDays.isEmpty()) tr("لا توجد أيام للرنين", "No ringing days")
        else tr("يرنّ في: ", "Rings on: ") +
            ringingDays.joinToString(tr("، ", ", "), transform = ::appointmentWeekdayName)
    Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
}

@Composable
internal fun AppointmentEditor(original: Appointment?,onDismiss: ()->Unit,onSave:(Appointment)->Boolean,
    initialDraft: Appointment?=null,heading: String?=null,description: String?=null) {
    val context=LocalContext.current
    val clockOwner=LocalLifecycleOwner.current
    var currentTime by remember { mutableStateOf(LocalTime.now()) }
    var clockActive by remember { mutableStateOf(clockOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) }
    val timePicker=remember { arrayOfNulls<TimePickerDialog>(1) }
    val timePickerTitle=remember { arrayOfNulls<android.widget.TextView>(1) }
    DisposableEffect(clockOwner) {
        val observer=LifecycleEventObserver { _,_ -> clockActive=clockOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) }
        clockOwner.lifecycle.addObserver(observer)
        onDispose { clockOwner.lifecycle.removeObserver(observer);timePicker[0]?.dismiss();timePicker[0]=null;timePickerTitle[0]=null }
    }
    LaunchedEffect(clockActive) {
        if(clockActive) while(true) {
            val now=LocalTime.now()
            currentTime=now
            timePickerTitle[0]?.text=tr("الوقت الحالي: ", "Current time: ")+AppointmentClock.label(now.hour*60+now.minute)
            delay(60_000L-System.currentTimeMillis()%60_000L)
        }
    }
    val seed=original ?: initialDraft
    val initial=remember(seed?.id) { AppointmentClock.initialDraftTime(LocalDateTime.now()) }
    var title by rememberSaveable { mutableStateOf(seed?.title ?: "") }
    var notes by rememberSaveable { mutableStateOf(seed?.notes ?: "") }
    var epoch by rememberSaveable { mutableLongStateOf(seed?.epochDay ?: initial.toLocalDate().coerceIn(Cal.minDate,Cal.maxDate).toEpochDay()) }
    var minute by rememberSaveable { mutableIntStateOf(seed?.minuteOfDay ?: initial.hour*60+initial.minute) }
    var hijri by rememberSaveable { mutableStateOf(false) }
    var repeatName by rememberSaveable { mutableStateOf((seed?.repeat ?: Repeat.NONE).name) }
    var excludedWeekdays by rememberSaveable { mutableIntStateOf(seed?.takeIf { it.repeat == Repeat.DAILY_EXCEPT }?.excludedWeekdays ?: 0) }
    val offsets=seed?.offsets?.takeIf { it.isNotEmpty() } ?: listOf(0)
    var notify by rememberSaveable { mutableStateOf(seed?.notify ?: true) }
    val defaultSound=remember { AppointmentStore.defaultSound(context) }
    var sound by rememberSaveable { mutableStateOf(seed?.takeIf {it.soundConfirmed && it.sound!="silent"}?.sound ?: defaultSound.orEmpty()) }
    var soundConfirmed by rememberSaveable { mutableStateOf(seed?.let {it.soundConfirmed && it.sound!="silent"}==true || defaultSound!=null) }
    var alertModeName by rememberSaveable {mutableStateOf(AppointmentAlertMode.from(seed?.sound ?: "",seed?.vibrate ?: true).name)}
    val alertMode=AppointmentAlertMode.valueOf(alertModeName)
    var pendingSound by rememberSaveable { mutableStateOf<String?>(null) }
    var soundRequired by rememberSaveable { mutableStateOf(false) }
    var saveAfterSound by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var showSavePrompt by rememberSaveable { mutableStateOf(false) }
    val draftId=rememberSaveable { seed?.id ?: UUID.randomUUID().toString() }
    var error by remember { mutableStateOf("") }
    var menu by remember { mutableStateOf(false) }
    val ringtone=rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if(result.resultCode!=android.app.Activity.RESULT_OK) saveAfterSound=false
        if(result.resultCode==android.app.Activity.RESULT_OK) {
            val uri=if(Build.VERSION.SDK_INT>=33) result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI,Uri::class.java)
                else @Suppress("DEPRECATION") (result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI) as? Uri)
            if(uri!=null) pendingSound=uri.toString()
            else {saveAfterSound=false;error=tr("اختر نغمة مسموعة للتنبيه الصوتي", "Choose an audible ringtone")}
        }
    }
    val customSound=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if(uri==null) saveAfterSound=false
        if(uri!=null) {
            val granted=runCatching { context.contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION); true }.getOrDefault(false)
            if(granted) pendingSound=uri.toString() else error=tr("تعذر الاحتفاظ بصلاحية الملف؛ اختر نغمة من الجهاز", "Could not keep access to the file. Choose a device ringtone.")
        }
    }
    fun chooseRingtone() {
        val picker=Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
            .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE,RingtoneManager.TYPE_ALL)
            .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT,false)
            .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT,false)
            .putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI,if(sound=="silent") null else Uri.parse(sound.ifEmpty {
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION).toString() }))
        runCatching { ringtone.launch(picker) }.onFailure { error=tr("تعذر فتح نغمات الجهاز؛ اختر ملفًا صوتيًا", "Could not open device ringtones. Choose an audio file.") }
    }
    fun submit(selectedSound: String=sound, confirmed: Boolean=soundConfirmed) {
        if(saving) return
        val repeat = Repeat.valueOf(repeatName)
        val appointment=Appointment(draftId,title.trim(),notes.trim(),epoch,minute,repeat,
            offsets.sorted(),notify,selectedSound,alertMode.withVibration,maxOf(System.currentTimeMillis(),(original?.revision ?: 0)+1),confirmed,
            excludedWeekdays = if (repeat == Repeat.DAILY_EXCEPT) excludedWeekdays else 0).let {alertMode.applyTo(it)}
        val issue=AppointmentValidation.issue(appointment,System.currentTimeMillis(),ZoneId.systemDefault())
        if(issue==AppointmentIssue.SOUND) {
            error=""; saveAfterSound=true; soundRequired=true
            return
        }
        if(issue!=null) { error=issue.message; return }
        saving=true
        if(!runCatching { onSave(appointment) }.getOrDefault(false)) {
            saving=false
            error=tr("تعذر حفظ الموعد. تحقق من مساحة التخزين أو احذف موعدًا إذا بلغ العدد 100 موعد، ثم أعد المحاولة.", "Could not save. Check storage or delete an appointment if you have reached the limit of 100, then try again.")
        }
    }
    AppDialog(onDismissRequest=onDismiss,properties=DialogProperties(usePlatformDefaultWidth=false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(horizontal=16.dp)) {
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                    TextButton(onClick=onDismiss){Text(tr("إلغاء", "Cancel"))}
                    Text(heading ?: if(original==null)tr("إضافة موعد", "Add appointment") else tr("تعديل الموعد", "Edit appointment"),Modifier.weight(1f),style=MaterialTheme.typography.titleLarge)
                    TextButton(enabled=!saving,onClick={submit()}){Text(if(saving) tr("جارٍ الحفظ", "Saving…") else tr("حفظ", "Save"),fontWeight=FontWeight.Bold)}
                }
                var section by rememberSaveable { mutableIntStateOf(0) }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(tr("الموعد", "Schedule"), tr("التكرار", "Repeat"), tr("التنبيه", "Alert")).forEachIndexed { index, label ->
                        FilterChip(selected = section == index, onClick = { section = index },
                            label = { Text(label) }, modifier = Modifier.weight(1f))
                    }
                }
                key(section) {
                PagedColumn(Modifier.weight(1f)) {
                    if (section == 0) {
                    description?.let {Text(it,style=MaterialTheme.typography.bodyMedium)}
                    OutlinedTextField(title,{title=it.take(80)},Modifier.fillMaxWidth(),label={Text(tr("اسم الموعد", "Appointment name"))},singleLine=true)
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected=hijri,onClick={hijri=true},label={Text(tr("هجري", "Hijri"))})
                        FilterChip(selected=!hijri,onClick={hijri=false},label={Text(tr("ميلادي", "Gregorian"))})
                    }
                    CalendarSpinner(LocalDate.ofEpochDay(epoch),if(hijri)CalMode.HIJRI else CalMode.GREGORIAN,LocalArabicDigits.current,
                        Modifier.fillMaxWidth(), compact = true) { epoch=it.toEpochDay() }
                    val selectedDate = LocalDate.ofEpochDay(epoch)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text((if (hijri) Cal.hijriLabel(selectedDate) else Cal.gregLabel(selectedDate)).localized(),
                            Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        TextButton(onClick = { epoch = LocalDate.now().coerceIn(Cal.minDate,Cal.maxDate).toEpochDay() }) {
                            Text(tr("تاريخ اليوم", "Today"))
                        }
                    }
                    Button(onClick={
                        timePicker[0]?.dismiss()
                        val picker=TimePickerDialog(context,{_,hour,min->minute=hour*60+min;showSavePrompt=true},minute/60,minute%60,false)
                        val now=LocalTime.now()
                        val titleView=android.widget.TextView(context).apply {
                            text=tr("الوقت الحالي: ", "Current time: ")+AppointmentClock.label(now.hour*60+now.minute)
                            textSize=20f;gravity=android.view.Gravity.CENTER
                            val pad=(16*resources.displayMetrics.density).toInt();setPadding(pad,pad,pad,pad)
                            layoutDirection=android.view.View.LAYOUT_DIRECTION_RTL
                        }
                        picker.setCustomTitle(titleView)
                        timePicker[0]=picker;timePickerTitle[0]=titleView
                        picker.setOnDismissListener { if(timePicker[0]===picker) {timePicker[0]=null;timePickerTitle[0]=null} }
                        picker.show()
                    },modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),contentPadding=PaddingValues(horizontal=12.dp,vertical=8.dp)) {
                        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                            Icon(painterResource(R.drawable.ic_appointment_clock),contentDescription=null,modifier=Modifier.size(30.dp))
                            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)) {
                                Text(tr("ضبط وقت المنبّه", "Set alarm time"),style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
                                Text(AppointmentClock.label(minute).localized(),fontSize=20.sp,fontWeight=FontWeight.Bold)
                            }
                            Text(tr("الآن ", "Now ") + AppointmentClock.label(currentTime.hour * 60 + currentTime.minute).localized(),
                                style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        listOf(false to tr("صباحًا", "AM"), true to tr("مساءً", "PM")).forEach { (afternoon, label) ->
                            FilterChip(
                                selected=(minute >= 720) == afternoon,
                                onClick={minute=AppointmentClock.withPeriod(minute,afternoon);showSavePrompt=true},
                                label={Text(label)}, modifier=Modifier.weight(1f))
                        }
                    }
                    }
                    if (section == 1) {
                    Box {
                        OutlinedButton(onClick={menu=true},modifier=Modifier.fillMaxWidth()){Text(tr("التكرار: ${Repeat.valueOf(repeatName).label} ▾", "Repeat: ${Repeat.valueOf(repeatName).label} ▾"))}
                        DropdownMenu(expanded=menu,onDismissRequest={menu=false}) {
                            Repeat.entries.forEach { r -> DropdownMenuItem(text={Text(r.label)},onClick={repeatName=r.name;menu=false}) }
                        }
                    }
                    if (repeatName == Repeat.DAILY_EXCEPT.name) {
                        WeekdayExclusions(excludedWeekdays) { excludedWeekdays = it }
                    }
                    }
                    if (section == 2) {
                    Row(verticalAlignment=Alignment.CenterVertically){Text(tr("إشعار الموعد", "Appointment alert"),Modifier.weight(1f));Switch(notify,{notify=it})}
                    if(notify) {
                        DesignOutlinedCard(Modifier.fillMaxWidth(),shape=designShape(18.dp)) {
                            Column(Modifier.padding(vertical=8.dp).selectableGroup()) {
                                Text(tr("نوع التنبيه", "Alert type"),Modifier.padding(horizontal=14.dp,vertical=6.dp),style=MaterialTheme.typography.titleMedium)
                                AppointmentAlertMode.entries.forEach {mode->
                                    Row(Modifier.fillMaxWidth().selectable(selected=alertMode==mode,role=Role.RadioButton,
                                        onClick={alertModeName=mode.name}).padding(horizontal=10.dp,vertical=2.dp),verticalAlignment=Alignment.CenterVertically) {
                                        RadioButton(selected=alertMode==mode,onClick=null)
                                        Text(mode.label,Modifier.weight(1f).padding(start=8.dp),style=MaterialTheme.typography.bodyLarge)
                                    }
                                }
                            }
                        }
                        if(alertMode.withSound)DesignOutlinedCard(Modifier.fillMaxWidth(),shape=designShape(18.dp)) {
                            Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                                Text(tr("نغمة الرنين", "Ringtone"),style=MaterialTheme.typography.titleMedium)
                                Text(if(soundConfirmed) remember(context,sound) { appointmentSoundName(context,sound) } else tr("اختر نغمة الرنين وأكدها", "Choose and confirm a ringtone"),
                                    style=MaterialTheme.typography.titleLarge,color=MaterialTheme.colorScheme.primary)
                                if(soundConfirmed) Text(tr("تم تأكيد النغمة", "Ringtone confirmed"),style=MaterialTheme.typography.labelMedium)
                                FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                                    TextButton(onClick={chooseRingtone()}){Text(tr("اختيار النغمة", "Choose ringtone"))}
                                    TextButton(onClick={runCatching { customSound.launch(arrayOf("audio/*")) }.onFailure {error=tr("تعذر فتح الملفات الصوتية", "Could not open audio files")}}){Text(tr("ملف صوتي", "Audio file"))}
                                }
                            }
                        }
                    }
                    OutlinedTextField(notes,{notes=it.take(500)},Modifier.fillMaxWidth(),label={Text(tr("ملاحظات (اختياري)", "Notes (optional)"))},minLines=2)
                    }
                }
                }
            }
        }
        if(showSavePrompt) AppAlertDialog(onDismissRequest={showSavePrompt=false},title={Text(tr("حفظ المنبّه", "Save alarm"))},
            text={Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
                Text(Cal.gregLabel(LocalDate.ofEpochDay(epoch)).localized(),style=MaterialTheme.typography.bodyLarge)
                Text(AppointmentClock.label(minute).localized(),style=MaterialTheme.typography.headlineSmall,
                    fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.primary)
                OutlinedTextField(title,{title=it.take(80)},Modifier.fillMaxWidth(),label={Text(tr("اسم الموعد", "Appointment name"))},singleLine=true)
            }},
            confirmButton={Button(enabled=!saving,onClick={showSavePrompt=false;submit()}) {Text(tr("حفظ المنبّه", "Save alarm"))}},
            dismissButton={TextButton(onClick={showSavePrompt=false}) {Text(tr("متابعة التعديل", "Keep editing"))}})
        if(error.isNotEmpty()) AppAlertDialog(onDismissRequest={error=""},title={Text(tr("لم يتم حفظ الموعد", "Appointment not saved"))},
            text={Text(error)},confirmButton={TextButton(onClick={error=""}){Text(tr("حسنًا", "OK"))}})
        if(soundRequired) AppAlertDialog(onDismissRequest={soundRequired=false;saveAfterSound=false},title={Text(tr("اختر نغمة الرنين", "Choose a ringtone"))},
            text={Text(tr("اختر نغمة مسموعة وأكدها مرة واحدة؛ ستُستخدم تلقائيًا للمواعيد الجديدة.", "Choose and confirm an audible ringtone once. It will be used for new appointments."))},
            confirmButton={TextButton(onClick={soundRequired=false;chooseRingtone()}){Text(tr("اختيار النغمة", "Choose ringtone"))}},
            dismissButton={TextButton(onClick={soundRequired=false;saveAfterSound=false}){Text(tr("رجوع", "Back"))}})
        pendingSound?.let { candidate ->
            AppointmentSoundConfirmation(candidate,onDismiss={pendingSound=null;saveAfterSound=false},onConfirm={
                val remembered=candidate=="silent" || runCatching { AppointmentStore.confirmDefaultSound(context,candidate) }.getOrDefault(false)
                pendingSound=null
                if(remembered) {
                    sound=candidate; soundConfirmed=true; error=""
                    val continueSave=saveAfterSound
                    saveAfterSound=false
                    if(continueSave) submit(candidate,true)
                } else {
                    saveAfterSound=false
                    error=tr("تعذر حفظ اختيار النغمة؛ تحقق من مساحة التخزين ثم أعد المحاولة.", "Could not save the ringtone. Check storage and try again.")
                }
            })
        }
    }
}

private fun appointmentSoundName(context: android.content.Context, sound: String): String {
    if(sound=="silent") return tr("صامت", "Silent")
    val uri=if(sound.isEmpty()) RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION) else Uri.parse(sound)
    val fileName=runCatching {
        context.contentResolver.query(uri,arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),null,null,null)?.use { cursor ->
            if(cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()
    val title=runCatching { RingtoneManager.getRingtone(context,uri)?.getTitle(context) }.getOrNull()
    return if(android.provider.DocumentsContract.isDocumentUri(context,uri)) fileName ?: title ?: tr("نغمة من الجهاز", "Device ringtone")
        else title ?: fileName ?: tr("نغمة من الجهاز", "Device ringtone")
}

@Composable
private fun AppointmentSoundConfirmation(sound: String,onDismiss: ()->Unit,onConfirm: ()->Unit) {
    val context=LocalContext.current
    val name=remember(sound) { appointmentSoundName(context,sound) }
    val preview=remember(sound) { if(sound=="silent") null else runCatching { RingtoneManager.getRingtone(context,Uri.parse(sound)) }.getOrNull() }
    DisposableEffect(preview) { onDispose { runCatching { preview?.stop() } } }
    AppAlertDialog(onDismissRequest=onDismiss,title={Text(tr("تأكيد نغمة الرنين", "Confirm ringtone"))},
        text={Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Text(name,style=MaterialTheme.typography.titleLarge,color=MaterialTheme.colorScheme.primary)
            if(sound!="silent") TextButton(onClick={runCatching { if(preview?.isPlaying==true) preview.stop() else preview?.play() }}) {Text(tr("استماع / إيقاف", "Play / Stop"))}
        }},
        confirmButton={TextButton(onClick=onConfirm){Text(tr("تأكيد النغمة", "Confirm ringtone"))}},
        dismissButton={TextButton(onClick=onDismiss){Text(tr("إلغاء", "Cancel"))}})
}
