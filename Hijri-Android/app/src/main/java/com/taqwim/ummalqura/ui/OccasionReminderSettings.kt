package com.taqwim.ummalqura.ui

import androidx.compose.material3.*
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable

import com.taqwim.ummalqura.tr
import android.app.TimePickerDialog
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.taqwim.ummalqura.*
import com.taqwim.ummalqura.appointments.AppointmentClock

@Composable
fun OccasionReminderSettings() {
    val context=LocalContext.current
    var enabled by remember {mutableStateOf(OccasionPreferences.enabled(context))}
    var minute by remember {mutableIntStateOf(OccasionPreferences.minute(context))}
    var error by remember {mutableStateOf(false)}
    val picker=remember {arrayOfNulls<TimePickerDialog>(1)}
    DisposableEffect(Unit) {onDispose {picker[0]?.dismiss()}}
    fun save(nextEnabled: Boolean=enabled,nextMinute: Int=minute) {
        if(OccasionPreferences.prefs(context).edit().putBoolean("enabled",nextEnabled).putInt("minute",nextMinute).commit()) {
            enabled=nextEnabled;minute=nextMinute;error=false;OccasionNotifications.refreshAsync(context)
        } else error=true
    }
    DesignCard(Modifier.fillMaxWidth(),shape=designShape(20.dp)) {
        Column(Modifier.padding(horizontal=10.dp,vertical=8.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text(tr("إشعارات الرواتب والمناسبات", "Salary and event notifications"),Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
                Switch(enabled,onCheckedChange={save(nextEnabled=it)})
            }
            Text(tr("قبل الصرف بيوم وفي يوم المناسبة", "One day before and on the date"),style=MaterialTheme.typography.bodyMedium)
            TextButton(enabled=enabled,onClick={
                picker[0]?.dismiss()
                picker[0]=TimePickerDialog(context,{_,h,m->save(nextMinute=h*60+m)},minute/60,minute%60,false).apply {show()}
            }) {Text(AppointmentClock.label(minute).localized())}
            if(error)Text(tr("تعذر حفظ إعدادات التنبيه", "Could not save notification settings"),color=MaterialTheme.colorScheme.error)
        }
    }
}
