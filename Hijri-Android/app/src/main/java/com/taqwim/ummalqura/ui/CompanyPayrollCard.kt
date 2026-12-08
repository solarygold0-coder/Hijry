package com.taqwim.ummalqura.ui

import androidx.compose.material3.*
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable

import com.taqwim.ummalqura.tr
import android.content.Context
import android.widget.NumberPicker
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.taqwim.ummalqura.*
import java.time.LocalDate

@Composable
fun CompanyPayrollCard(company: CompanyPay,today: LocalDate) {
    val context=LocalContext.current
    val prefs=remember(context) {com.taqwim.ummalqura.appointments.AlarmStorage.prefs(context,"company_payroll")}
    var day by remember(company) {mutableIntStateOf((prefs.all[company.name+"_day"] as? Int ?: 0).takeIf {it in 1..31} ?: 0)}
    var weekend by remember(company) {mutableStateOf(runCatching {PayWeekend.valueOf(prefs.getString(company.name+"_weekend","NONE")!!)}.getOrDefault(PayWeekend.NONE))}
    var taskExpanded by rememberSaveable(company.name) { mutableStateOf(false) }
    var editing by rememberSaveable(company.name) {mutableStateOf(false)}
    val cs=MaterialTheme.colorScheme
    DesignCard(Modifier.fillMaxWidth().clickable(
        onClickLabel = tr("فتح مهام هذه المناسبة", "Open this event’s tasks"),
    ) { taskExpanded = !taskExpanded },shape=designShape(24.dp),colors=CardDefaults.cardColors(containerColor=cs.surfaceVariant.copy(alpha=0.55f))) {
        Column(Modifier.padding(horizontal=10.dp,vertical=8.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
            Text(company.title,style=MaterialTheme.typography.titleMedium)
            if(day in 1..31) {
                val next=CustomPayroll.next(today,day,weekend)
                Text((Cal.gregLabel(next)+" • "+Cal.hijriLabel(next)).localized(),style=MaterialTheme.typography.bodyMedium)
                Text((tr("المتبقي: ", "Remaining: ")+Cal.relativeDays(today,next)).localized(),fontSize=(LocalNumberSize.current+2f).sp,
                    fontWeight=FontWeight.Bold,color=cs.primary)
                Text(tr("حسب موعدك المحفوظ", "Based on your saved date"),style=MaterialTheme.typography.labelMedium,color=cs.onSurfaceVariant)
            } else Text(tr("حدّد يوم الصرف حسب جهة عملك", "Choose your employer’s payday"),style=MaterialTheme.typography.bodyMedium)
            TextButton(onClick={editing=true}) {Text(if(day==0)tr("تحديد يوم الصرف", "Set payday") else tr("تعديل يوم الصرف", "Edit payday"))}
            FinancialTaskHint()
            if (taskExpanded) SalaryTasksPanel("company:${company.name}")
        }
    }
    if(editing) {
        var selected by rememberSaveable(company.name) {mutableIntStateOf(if(day in 1..31)day else 1)}
        var policy by rememberSaveable(company.name) {mutableStateOf(weekend.name)}
        var error by remember {mutableStateOf(false)}
        AppAlertDialog(onDismissRequest={editing=false},title={Text(company.title)},text={
            Column(Modifier.visibleVerticalScroll(),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Text(tr("يوم الصرف من كل شهر ميلادي", "Day of each Gregorian month"))
                DayOfMonthControl(selected) {selected=it}
                Text(tr("إذا وافق الجمعة أو السبت", "If it falls on Friday or Saturday"))
                PayWeekend.entries.forEach {p->
                    Row {RadioButton(selected=policy==p.name,onClick={policy=p.name});TextButton(onClick={policy=p.name}){Text(p.title)}}
                }
                if(error)Text(tr("تعذر حفظ يوم الصرف", "Could not save payday"),color=MaterialTheme.colorScheme.error)
            }
        },confirmButton={Button(onClick={
            if(prefs.edit().putInt(company.name+"_day",selected).putString(company.name+"_weekend",policy).commit()) {
                day=selected;weekend=PayWeekend.valueOf(policy);editing=false
                OccasionNotifications.refreshAsync(context)
                SalaryTaskReminders.refresh(context)
            } else error=true
        }) {Text(tr("حفظ", "Save"))}},dismissButton={TextButton(onClick={editing=false}) {Text(tr("إلغاء", "Cancel"))}})
    }
}
