package com.taqwim.ummalqura.ui

import androidx.compose.material3.*
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable

import com.taqwim.ummalqura.tr
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.taqwim.ummalqura.*
import androidx.compose.runtime.saveable.rememberSaveable
import java.time.LocalDate

@Composable
fun OccasionVisibilitySettings(today: LocalDate) {
    val context=LocalContext.current
    var show by remember {mutableStateOf(false)}
    var ordering by rememberSaveable {mutableStateOf(false)}
    var hidden by remember {mutableStateOf(OccasionPreferences.hidden(context))}
    var muted by remember {mutableStateOf(OccasionPreferences.muted(context))}
    var error by remember {mutableStateOf(false)}
    DisposableEffect(context) {
        val p=OccasionPreferences.prefs(context)
        val listener=android.content.SharedPreferences.OnSharedPreferenceChangeListener {_,_->
            hidden=OccasionPreferences.hidden(context);muted=OccasionPreferences.muted(context)
        }
        p.registerOnSharedPreferenceChangeListener(listener)
        onDispose {p.unregisterOnSharedPreferenceChangeListener(listener)}
    }
    val events=remember {OccasionChoices.catalog().toList()}
    fun save(id: String,visible: Boolean=id !in hidden,notify: Boolean=id !in muted) {
        if(OccasionPreferences.saveEvent(context,id,visible,notify)) {
            hidden=OccasionPreferences.hidden(context);muted=OccasionPreferences.muted(context);error=false
            OccasionNotifications.refreshAsync(context)
        } else error=true
    }
    DesignCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal=10.dp,vertical=8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Text(tr("المناسبات والإشعارات", "Events and notifications"),style=MaterialTheme.typography.titleMedium)
            OccasionReminderSettings()
            Text(tr("الإظهار والإشعار مستقلان. يمكنك ترتيب جميع المناسبات، حتى المخفية أو غير الظاهرة حاليًا.", "Visibility and alerts are independent. Reorder all events, including hidden or currently inactive ones."),style=MaterialTheme.typography.bodyMedium)
            OutlinedButton(onClick={ordering=true},modifier=Modifier.fillMaxWidth()) {Text(tr("ترتيب المناسبات", "Reorder events"))}
            OutlinedButton(onClick={show=true},modifier=Modifier.fillMaxWidth()) {Text(tr("تخصيص ظهور المناسبات وإشعاراتها", "Choose which events to show and notify you about"))}
        }
    }
    if(ordering) {
        val labels=remember(today,context) {
            buildMap {
                put(STUDY_KEY,tr("تعليق الدراسة", "School announcements"))
                put("fasting",tr("الصيام المستحب","Voluntary fasting"))
                put("season",tr("الموسم والمنازل", "Seasons and lunar mansions"))
                CompanyPay.entries.forEach {put("company:${it.name}",it.title)}
                Cal.upcoming(today,400,OccasionPreferences.schoolCalendar(context),OccasionPreferences.billDays(context))
                    .forEach {putIfAbsent(it.id,it.name.substringBefore(" • "))}
                OccasionChoices.catalog().forEach {(id,title)->putIfAbsent(id,title)}
            }
        }
        val initial=remember(labels,context) {OccasionOrdering.merge(labels.keys.toList(),OccasionPreferences.order(context))}
        OccasionOrderDialog(initial,labels,onClose={ordering=false}) {order->OccasionPreferences.saveOrder(context,order)}
    }
    val scroll=androidx.compose.foundation.lazy.rememberLazyListState()
    if(show)AppAlertDialog(onDismissRequest={show=false},title={Text(tr("تخصيص المناسبات", "Customize events"))},text={
        Column {
            if(error)Text(tr("تعذر حفظ الاختيار", "Could not save your choice"),color=MaterialTheme.colorScheme.error)
            LazyColumn(Modifier.heightIn(max=440.dp).visibleScrollbar(scroll),state=scroll,verticalArrangement=Arrangement.spacedBy(8.dp)) {
                items(events,key={it.first}) {(id,title)->
                    Column(Modifier.testTag("event-controls:$id")) {
                        Text(title,style=MaterialTheme.typography.titleSmall)
                        Row(verticalAlignment=Alignment.CenterVertically) {
                            Text(tr("إظهار المناسبة", "Show event"),Modifier.weight(1f));Switch(id !in hidden,{save(id,visible=it)})
                        }
                        Row(verticalAlignment=Alignment.CenterVertically) {
                            Text(tr("إشعار المناسبة", "Event alert"),Modifier.weight(1f));Switch(id !in muted,{save(id,notify=it)})
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    },confirmButton={TextButton(onClick={show=false}) {Text(tr("تم", "Done"))}})
}
