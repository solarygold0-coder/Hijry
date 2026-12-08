package com.taqwim.ummalqura.ui

import androidx.compose.material3.*
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable

import android.app.NotificationManager
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.taqwim.ummalqura.*
import java.util.UUID

/** The editor belongs to the screen, never to a recyclable LazyColumn item. */
internal val LocalSalaryTaskEditor = staticCompositionLocalOf<((SalaryTask) -> Unit)?> { null }

@Composable
internal fun SalaryTaskEditorHost(content: @Composable () -> Unit) {
    val context = LocalContext.current
    var payroll by rememberSaveable { mutableStateOf<String?>(null) }
    var taskId by rememberSaveable { mutableStateOf<String?>(null) }
    var newDraft by rememberSaveable { mutableStateOf(false) }
    var draftMinute by rememberSaveable { mutableIntStateOf(540) }
    val current = payroll?.let { event -> taskId?.let { id ->
        SalaryTasks.all(context).firstOrNull { it.id == id && it.payroll == event }
            ?: if(newDraft) SalaryTask(id=id, payroll=event, text="", minute=draftMinute) else null
    } }
    CompositionLocalProvider(LocalSalaryTaskEditor provides { task ->
        newDraft=SalaryTasks.all(context).none {it.id==task.id}
        payroll=task.payroll; taskId=task.id; draftMinute=task.minute
    }) { content() }
    if(current != null) SalaryTaskForm(current, onDismiss={taskId=null; payroll=null}) { task ->
        if(SalaryTasks.save(context,task)) {
            SalaryTaskReminders.refresh(context)
            taskId=null; payroll=null
            true
        } else false
    }
}

@Composable
fun SalaryTasksDialog(payroll: String, onDismiss: () -> Unit) {
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("المهام • ", "Tasks • ") + SalaryTasks.title(payroll)) },
        text = { Column(Modifier.visibleVerticalScroll()) { SalaryTasksPanel(payroll) } },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("إغلاق", "Close")) } },
    )
}

@Composable
fun SalaryTasksPanel(payroll: String) {
    val context = LocalContext.current
    var tasks by remember(payroll) { mutableStateOf(SalaryTasks.all(context).filter { it.payroll == payroll }) }
    val screenEditor = LocalSalaryTaskEditor.current
    val addTaskTarget = remember(payroll) { BringIntoViewRequester() }
    LaunchedEffect(payroll) {
        withFrameNanos { }
        addTaskTarget.bringIntoView()
    }
    DisposableEffect(context, payroll) {
        val preferences = SalaryTasks.prefs(context)
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if(key == null || key == "tasks") tasks=SalaryTasks.all(context).filter { it.payroll == payroll }
        }
        preferences.registerOnSharedPreferenceChangeListener(listener)
        onDispose { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    // Keep the editor identity as well as its fields across rotation/process recreation.
    var editingId by rememberSaveable(payroll) { mutableStateOf<String?>(null) }
    var draftId by rememberSaveable(payroll) { mutableStateOf<String?>(null) }
    var draftMinute by rememberSaveable(payroll) { mutableIntStateOf(540) }
    var error by remember { mutableStateOf(false) }
    fun reload() { tasks = SalaryTasks.all(context).filter { it.payroll == payroll } }
    val current = editingId?.let { id ->
        tasks.firstOrNull { it.id == id } ?: if (id == draftId)
            SalaryTask(id = id, payroll = payroll, text = "", minute = draftMinute) else null
    }
    if (current != null) {
        SalaryTaskForm(current, onDismiss = { editingId = null }) { value ->
            if (SalaryTasks.save(context,value)) {
                SalaryTaskReminders.refresh(context)
                reload()
                editingId = null
                true
            } else false
        }
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        HorizontalDivider()
        Text(tr("مهام هذه المناسبة", "Tasks for this event"), style = MaterialTheme.typography.titleSmall)
        Text(tr("تتكرر التنبيهات شهريًا حسب موعد هذه المناسبة وحدها.",
            "Reminders repeat monthly using only this event’s date."), style = MaterialTheme.typography.labelMedium)
        if (!context.getSystemService(NotificationManager::class.java).areNotificationsEnabled()) {
            TextButton(onClick = {
                runCatching { context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE,context.packageName)) }
            }) { Text(tr("تفعيل إشعارات المهام", "Enable task notifications")) }
        }
        if (payroll.startsWith("company:") && SalaryTasks.dates(context,payroll,java.time.LocalDate.now()).isEmpty()) {
            Text(tr("حدّد يوم الصرف في هذه البطاقة حتى تبدأ التنبيهات.",
                "Set this card’s payday to start reminders."))
        }
        if(payroll.startsWith("bill:") && SalaryTasks.dates(context,payroll,java.time.LocalDate.now()).isEmpty()) {
            Text(tr("حدّد موعد الفاتورة في المناسبات حتى تبدأ تنبيهات المهمة.", "Set the bill date in Events to start task reminders."))
        }
        if (tasks.isEmpty()) Text(tr("لا توجد مهام لهذه المناسبة", "No tasks for this event"))
        tasks.forEach { task ->
            Text(task.text, style = MaterialTheme.typography.bodyLarge)
            Text(task.offsets.sorted().joinToString(" • ") { SalaryTasks.timingLabel(payroll,it) },
                style = MaterialTheme.typography.bodyMedium)
            Text(tr("شهريًا • ", "Monthly • ") +
                com.taqwim.ummalqura.appointments.AppointmentClock.label(task.minute),
                style = MaterialTheme.typography.bodyMedium)
            Row {
                TextButton(onClick = { if(screenEditor != null) screenEditor(task) else editingId = task.id }) { Text(tr("تعديل", "Edit")) }
                TextButton(onClick = {
                    if (SalaryTasks.delete(context,task.id)) {
                        SalaryTaskReminders.refresh(context)
                        reload()
                    } else error = true
                }) { Text(tr("حذف", "Delete")) }
            }
        }
        Button(modifier=Modifier.bringIntoViewRequester(addTaskTarget),onClick = {
            draftId = UUID.randomUUID().toString()
            draftMinute = OccasionPreferences.minute(context)
            if(screenEditor != null) screenEditor(SalaryTask(id=draftId!!,payroll=payroll,text="",minute=draftMinute))
            else editingId = draftId
        }) {
            Text(tr("إضافة مهمة لهذه المناسبة", "Add a task for this event"))
        }
        if (error) Text(tr("تعذر حفظ التغيير", "Could not save changes"),color=MaterialTheme.colorScheme.error)
    }
}


@Composable
private fun SalaryTaskForm(task: SalaryTask, onDismiss: () -> Unit, onSave: (SalaryTask) -> Boolean) {
    val context = LocalContext.current
    var text by rememberSaveable(task.id) { mutableStateOf(task.text) }
    var before by rememberSaveable(task.id) { mutableStateOf(-1 in task.offsets) }
    var payday by rememberSaveable(task.id) { mutableStateOf(0 in task.offsets) }
    var after by rememberSaveable(task.id) { mutableStateOf(1 in task.offsets) }
    var mode by rememberSaveable(task.id) { mutableStateOf(task.soundMode.name) }
    var sound by rememberSaveable(task.id) { mutableStateOf(task.sound) }
    var popup by rememberSaveable(task.id) { mutableStateOf(task.popup) }
    var minute by rememberSaveable(task.id) { mutableIntStateOf(task.minute) }
    var error by remember { mutableStateOf(false) }
    val ringtone = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            @Suppress("DEPRECATION")
            val uri = result.data?.getParcelableExtra<Uri>(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            if (uri != null) sound = uri.toString()
        }
    }
    val chosenOffsets = buildSet { if (before) add(-1); if (payday) add(0); if (after) add(1) }
    AppDialog(onDismissRequest=onDismiss,
        properties=androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth=false)) {
        Surface(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
            Text(tr("مهمة • ", "Task • ")+SalaryTasks.title(task.payroll),style=MaterialTheme.typography.titleLarge)
            Column(Modifier.weight(1f).fillMaxWidth().visibleVerticalScroll(),
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(value=text,onValueChange={if(it.length<=500)text=it},
                    label={Text(tr("اكتب المهمة", "Write your task"))},modifier=Modifier.fillMaxWidth(),minLines=2)
                Text(tr("موعد التنبيه • يمكنك اختيار أكثر من يوم", "Reminder days • select one or more"))
                listOf(Triple(-1,before,{ value: Boolean -> before=value }),
                    Triple(0,payday,{ value: Boolean -> payday=value }),
                    Triple(1,after,{ value: Boolean -> after=value })).forEach { (offset,selected,change) ->
                    Row(Modifier.fillMaxWidth().toggleable(value = selected, role = Role.Checkbox, onValueChange = change),
                        verticalAlignment=Alignment.CenterVertically) {
                        Checkbox(selected,null)
                        Text(SalaryTasks.timingLabel(task.payroll,offset))
                    }
                }
                OutlinedButton(onClick = {
                    android.app.TimePickerDialog(context, { _, hour, selectedMinute ->
                        minute = hour * 60 + selectedMinute
                    }, minute / 60, minute % 60, AppLanguage.isEnglish).show()
                }) {
                    Text(tr("وقت المهمة • ", "Task time • ") +
                        com.taqwim.ummalqura.appointments.AppointmentClock.label(minute))
                }
                Text(tr("تتكرر شهريًا في الوقت المحفوظ حسب أيام التنبيه المحددة.",
                    "Repeats monthly at this saved time on the selected reminder days."),
                    style=MaterialTheme.typography.bodyMedium)
                Text(tr("الصوت", "Sound"))
                SalaryTaskSound.entries.forEach { choice ->
                    val label = when(choice) {
                        SalaryTaskSound.SOUND -> tr("نغمة", "Ringtone")
                        SalaryTaskSound.SILENT -> tr("صامت", "Silent")
                        SalaryTaskSound.VIBRATE -> tr("اهتزاز", "Vibration")
                    }
                    Row(Modifier.fillMaxWidth().selectable(selected = mode==choice.name, role = Role.RadioButton, onClick = { mode=choice.name }),verticalAlignment=Alignment.CenterVertically) {
                        RadioButton(mode==choice.name,null)
                        Text(label)
                    }
                }
                if (mode==SalaryTaskSound.SOUND.name) {
                    val title = remember(sound) { runCatching {
                        RingtoneManager.getRingtone(context,Uri.parse(sound))?.getTitle(context)
                    }.getOrNull() ?: tr("النغمة الافتراضية", "Default ringtone") }
                    OutlinedButton(onClick = {
                        runCatching {
                            ringtone.launch(Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                                .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE,RingtoneManager.TYPE_NOTIFICATION)
                                .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT,false)
                                .putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI,Uri.parse(sound)))
                        }.onFailure { error=true }
                    }) { Text(tr("اختيار النغمة • ", "Choose ringtone • ") + title) }
                }
                Text(tr("شكل الإشعار", "Notification display"))
                listOf(false to tr("إشعار عادي", "Standard notification"),
                    true to tr("إشعار منبثق أعلى الشاشة", "Pop-up notification")).forEach { (value,label) ->
                    Row(Modifier.fillMaxWidth().selectable(selected = popup==value, role = Role.RadioButton, onClick = { popup=value }),verticalAlignment=Alignment.CenterVertically) {
                        RadioButton(popup==value,null)
                        Text(label)
                    }
                }
                if (popup) Text(tr("الظهور المنبثق حسب إعدادات إشعارات الهاتف ووضع عدم الإزعاج. الفقاعة الدائمة مخصصة للمحادثات في أندرويد.",
                    "Pop-up visibility follows your phone’s notification and Do Not Disturb settings. Android reserves floating bubbles for conversations."),
                    style=MaterialTheme.typography.labelSmall)
                if (error) Text(tr("تعذر حفظ المهمة أو فتح اختيار النغمة", "Could not save the task or open the ringtone picker"),
                    color=MaterialTheme.colorScheme.error)
            }
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                Button(enabled=text.isNotBlank() && chosenOffsets.isNotEmpty(),onClick={
                    error=!onSave(task.copy(text=text.trim(),offsets=chosenOffsets,soundMode=SalaryTaskSound.valueOf(mode),
                        sound=sound,popup=popup,minute=minute,revision=UUID.randomUUID().toString()))
                }) {Text(tr("حفظ", "Save"))}
                TextButton(onClick=onDismiss) {Text(tr("إلغاء", "Cancel"))}
            }
        }
        }
    }
}
