package com.taqwim.ummalqura.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.taqwim.ummalqura.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun WidgetSettingsEntry() {
    var open by rememberSaveable {mutableStateOf(false)}
    OutlinedButton(onClick={open=true},modifier=Modifier.fillMaxWidth()) {
        Text(tr("تخصيص محتوى الويدجت", "Customize widget content"))
    }
    if(open)WidgetSettingsDialog {open=false}
}

@Composable
internal fun WidgetSettingsDialog(onClose: ()->Unit) {
    val context=LocalContext.current
    val initial=remember {WidgetPreferences.read(context)}
    var keys by rememberSaveable {mutableStateOf(initial.fields.joinToString(",") {it.key})}
    var city by rememberSaveable {mutableStateOf(initial.city)}
    var background by rememberSaveable {mutableStateOf(initial.darkBackground)}
    var error by remember {mutableStateOf(false)}
    var busy by remember {mutableStateOf(false)}
    val fields=WidgetField.entries.filter {it.key in keys.split(',')}.toSet()
    val options=WidgetOptions(fields,city,background)
    var preview by remember {mutableStateOf<Map<WidgetField,String>>(emptyMap())}
    val scope=rememberCoroutineScope()
    LaunchedEffect(options) {preview=withContext(Dispatchers.IO) {runCatching {WidgetContent.rows(context,options)}.getOrDefault(emptyMap())}}
    AppAlertDialog(onDismissRequest={if(!busy)onClose()},title={Text(tr("محتوى الويدجت", "Widget content"))},text={
        Column(Modifier.heightIn(max=480.dp).visibleVerticalScroll(),verticalArrangement=Arrangement.spacedBy(6.dp)) {
            Text(tr("اختر ما يظهر في جميع نسخ الويدجت على هاتفك.", "Choose what appears in every Hijri widget on this phone."))
            WidgetField.entries.forEach {field ->
                WidgetChoice(field.label,field in fields,!busy) {checked ->
                    keys=(if(checked)fields+field else fields-field).joinToString(",") {it.key};error=false
                }
            }
            if(WidgetField.WEATHER in fields) {
                WidgetChoice(tr("إظهار اسم المدينة مع الطقس", "Show city with weather"),city,!busy) {city=it}
                Text(tr("يستخدم موقع الطقس المحفوظ. فعّل الطقس وحدد موقعك من إعداداته عند الحاجة.", "Uses your saved weather location. Enable weather and choose your location in its settings if needed."),style=MaterialTheme.typography.bodySmall)
            }
            WidgetChoice(tr("خلفية داكنة لقراءة أوضح", "Dark background for readability"),background,!busy) {background=it}
            Text(tr("المعاينة", "Preview"),style=MaterialTheme.typography.titleSmall)
            Surface(color=if(background)Color(0xE6202933) else MaterialTheme.colorScheme.surfaceVariant,shape=MaterialTheme.shapes.medium) {
                Column(Modifier.fillMaxWidth().padding(10.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(3.dp)) {
                    preview.forEach {(_,text)->Text(text,color=if(background)Color.White else MaterialTheme.colorScheme.onSurfaceVariant)}
                }
            }
            Text(tr("اختيار عناصر كثيرة يحتاج مساحة أكبر. اضغط الويدجت مطولًا على الشاشة الرئيسية وكبّره لتظهر كلها. المعاينة تعرض المحتوى ولا تمثل حجم الويدجت الفعلي.", "More items need more space. Touch and hold the home-screen widget and resize it to show everything. This preview shows content, not the actual widget size."),style=MaterialTheme.typography.bodySmall)
            if(fields.isEmpty())Text(tr("اختر عنصرًا واحدًا على الأقل", "Choose at least one item"),color=MaterialTheme.colorScheme.error)
            if(error)Text(tr("تعذر حفظ إعدادات الويدجت", "Could not save widget settings"),color=MaterialTheme.colorScheme.error)
        }
    },confirmButton={TextButton(enabled=fields.isNotEmpty() && !busy,onClick={
        busy=true
        scope.launch {
            val saved=withContext(Dispatchers.IO) {runCatching {WidgetPreferences.save(context,options)}.getOrDefault(false)}
            busy=false;if(saved)onClose() else error=true
        }
    }) {Text(tr("حفظ", "Save"))}},dismissButton={TextButton(enabled=!busy,onClick=onClose) {Text(tr("إلغاء", "Cancel"))}})
}

@Composable
private fun WidgetChoice(label: String,checked: Boolean,enabled: Boolean,onChange: (Boolean)->Unit) {
    Row(Modifier.fillMaxWidth().toggleable(checked,enabled=enabled,role=Role.Checkbox,onValueChange=onChange).heightIn(min=48.dp),verticalAlignment=Alignment.CenterVertically) {
        Checkbox(checked,onCheckedChange=null,enabled=enabled)
        Text(label,Modifier.weight(1f).padding(start=6.dp))
    }
}
