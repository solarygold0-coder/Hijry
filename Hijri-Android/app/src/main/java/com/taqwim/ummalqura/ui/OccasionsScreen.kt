package com.taqwim.ummalqura.ui

import androidx.compose.material3.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable

import com.taqwim.ummalqura.AppSearch
import com.taqwim.ummalqura.SearchFeature
import com.taqwim.ummalqura.STUDY_KEY
import com.taqwim.ummalqura.StudyStore
import com.taqwim.ummalqura.StudyPresentation
import com.taqwim.ummalqura.tr
import com.taqwim.ummalqura.OccasionSearch
import com.taqwim.ummalqura.R
import com.taqwim.ummalqura.domain
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.BorderStroke
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.shape.RoundedCornerShape
import com.taqwim.ummalqura.SchoolCalendar
import com.taqwim.ummalqura.SchoolHolidays
import com.taqwim.ummalqura.OccasionNotifications
import android.content.Intent
import android.net.Uri
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.platform.LocalContext
import com.taqwim.ummalqura.OccasionPreferences
import com.taqwim.ummalqura.OccasionOrdering
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import android.content.SharedPreferences
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import com.taqwim.ummalqura.TraditionalSeasons
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.taqwim.ummalqura.CompanyPay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.taqwim.ummalqura.BillKind
import com.taqwim.ummalqura.CalMode
import com.taqwim.ummalqura.Cal
import java.time.LocalDate

private data class OccasionCardEntry(val id: String,val occasion: com.taqwim.ummalqura.UpcomingOccasion?=null)

internal fun occasionCardKey(id: String, date: LocalDate) = "$id@$date"

@Composable
fun OccasionsScreen(modifier: Modifier = Modifier, today: LocalDate, focusKey: String? = null,
    active: Boolean = true, onFocusHandled: () -> Unit = {}, onSearchFeature: (String,Int)->Unit = {_,_->}) {
    SalaryTaskEditorHost {
        OccasionsContent(modifier,today,focusKey,active,onFocusHandled,onSearchFeature)
    }
}

@Composable
private fun OccasionsContent(modifier: Modifier, today: LocalDate, focusKey: String?,
    active: Boolean, onFocusHandled: () -> Unit, onSearchFeature: (String,Int)->Unit) {
    val context=LocalContext.current
    var schoolCalendar by remember {mutableStateOf(OccasionPreferences.schoolCalendar(context))}
    var schoolOptions by rememberSaveable {mutableStateOf(false)}
    var schoolError by remember {mutableStateOf(false)}
    var billDays by remember {mutableStateOf(OccasionPreferences.billDays(context))}
    var editingBill by rememberSaveable {mutableStateOf(false)}
    val list = remember(today,schoolCalendar,billDays) { Cal.upcoming(today,400,schoolCalendar,billDays) }
    val periods = remember(today) { TraditionalSeasons.timeline(today) }
    var showMansions by rememberSaveable { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme
    var savedOrder by remember(context) {mutableStateOf(OccasionPreferences.order(context))}
    var hidden by remember(context) {mutableStateOf(OccasionPreferences.hidden(context))}
    DisposableEffect(context) {
        val preferences=OccasionPreferences.prefs(context)
        val listener=SharedPreferences.OnSharedPreferenceChangeListener { _,key ->
            if(key==null || key=="order")savedOrder=OccasionPreferences.order(context)
            if(key==null || key=="hidden_events")hidden=OccasionPreferences.hidden(context)
        }
        preferences.registerOnSharedPreferenceChangeListener(listener)
        savedOrder=OccasionPreferences.order(context)
        hidden=OccasionPreferences.hidden(context)
        onDispose {preferences.unregisterOnSharedPreferenceChangeListener(listener)}
    }
    val study by observeStudySnapshot()
    val studyNow by androidx.compose.runtime.produceState(System.currentTimeMillis(),active) {
        while(active) {value=System.currentTimeMillis();kotlinx.coroutines.delay(60_000)}
    }
    val decision=StudyPresentation.current(study,studyNow)
    val defaultCards=(if(decision!=null)listOf(OccasionCardEntry(STUDY_KEY)) else emptyList())+listOf(OccasionCardEntry("fasting"),OccasionCardEntry("season"))+CompanyPay.entries.map {OccasionCardEntry("company:${it.name}")}+list.map {OccasionCardEntry(it.id,it)}
    val ids=OccasionOrdering.merge(defaultCards.map {it.id},savedOrder)
    val rank=ids.withIndex().associate {it.value to it.index}
    val cards=(if(savedOrder.isEmpty())defaultCards else defaultCards.sortedBy {rank[it.id] ?: Int.MAX_VALUE}).filterNot {it.id in hidden}
    var query by rememberSaveable {mutableStateOf("")}
    var searchOpen by rememberSaveable {mutableStateOf(false)}
    val searching=OccasionSearch.normalize(query).isNotEmpty()
    val focusRequester=remember {FocusRequester()}
    val focusManager=LocalFocusManager.current
    fun closeSearch() {query="";searchOpen=false;focusManager.clearFocus()}
    val matchingPeriods=if(searching)periods.filter {
        OccasionSearch.matches(domain(it.name)+" "+domain(it.season)+" "+it.quarter.title,query)
    } else emptyList()
    fun searchName(entry: OccasionCardEntry): String = when {
            entry.id==STUDY_KEY -> tr("تعليق الدراسة تعليم عن بعد عودة الحضور", "School suspension distance learning attendance")+" "+study.settings.authority?.title.orEmpty()+" "+study.notices.joinToString(" ") {it.title}
            entry.id=="fasting" -> tr("الصيام المستحب", "Recommended fasting")
            entry.id=="season" -> tr("المواسم والمنازل والطقس", "Seasons mansions and weather")
            entry.id.startsWith("company:") -> CompanyPay.valueOf(entry.id.substringAfter(":")).title
            else -> entry.occasion?.name.orEmpty()
        }
    val visibleCards=if(!searching)cards else defaultCards.filter {entry->
        OccasionSearch.matches(searchName(entry),query) || (entry.id=="season" && matchingPeriods.isNotEmpty())
    }
    val suggestions=OccasionSearch.suggestions(defaultCards.map {entry->
        if(entry.id==STUDY_KEY)tr("تعليق الدراسة", "School suspension") else searchName(entry)
    }+periods.map {domain(it.name)}+com.taqwim.ummalqura.OccasionChoices.catalog().values+AppSearch.features().map {it.title},query)
    val visiblePeriods=if(searching)matchingPeriods else if(showMansions)periods else emptyList()
    val features=if(searching)AppSearch.findFeatures(query) else emptyList()
    val otherEvents=if(searching)AppSearch.unavailable(query,defaultCards.map {it.id}.toSet()) else emptyMap()
    var inspectEvent by rememberSaveable {mutableStateOf<String?>(null)}
    var revealError by remember {mutableStateOf(false)}
    val resultCount=features.size+otherEvents.size+visibleCards.size+if(visibleCards.any {it.id=="season"})visiblePeriods.size else 0
    val listState = rememberLazyListState()
    LaunchedEffect(query) {if(searching)listState.scrollToItem(0)}
    BackHandler(enabled=searchOpen && active) {closeSearch()}
    var taskCard by rememberSaveable { mutableStateOf<String?>(null) }
    var highlighted by rememberSaveable { mutableStateOf<String?>(null) }
    val latestFocusKey by rememberUpdatedState(focusKey)
    val latestFocusHandled by rememberUpdatedState(onFocusHandled)
    // Navigation is a one-shot request, independent of typing and search visibility.
    LaunchedEffect(focusKey, active) {
        val requested=focusKey ?: return@LaunchedEffect
        if(!active)return@LaunchedEffect
        closeSearch()
        try {
            val target=cards.indexOfFirst {card->(card.id==STUDY_KEY && requested==STUDY_KEY) || card.occasion?.let {occasionCardKey(it.id,it.date)}==requested}
            if(target>=0) {
                if(com.taqwim.ummalqura.SalaryTasks.isFinancial(cards[target].id)) taskCard=cards[target].id
                val extra=if(showMansions && cards.take(target).any {it.id=="season"})periods.size else 0
                // The bill and school buttons precede the cards. Weather adds a row if season is hidden.
                val leading=if("season" in hidden)3 else 2
                highlighted=requested
                androidx.compose.runtime.withFrameNanos { }
                listState.scrollToItem(leading+target+extra)
            }
        } finally {
            // A cancelled old scroll must not erase a newer navigation request.
            if(latestFocusKey==requested)latestFocusHandled()
        }
    }
    if(schoolOptions)AppAlertDialog(onDismissRequest={schoolOptions=false},title={Text(tr("التقويم المدرسي ${SchoolHolidays.YEAR}", "School calendar ${SchoolHolidays.YEAR}"))},text={
        Column {
            SchoolCalendar.entries.forEach {option->
                TextButton(onClick={
                    if(OccasionPreferences.saveSchoolCalendar(context,option)) {
                        schoolCalendar=option;schoolError=false;schoolOptions=false;OccasionNotifications.refreshAsync(context)
                    } else schoolError=true
                }) {Text((if(option==schoolCalendar)"✓ " else "")+option.title)}
            }
            TextButton(onClick={runCatching {context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://www.moe.gov.sa/ar/education/generaleducation/Pages/academicCalendar.aspx")))}}) {Text(tr("تقويم وزارة التعليم", "Ministry of Education calendar"))}
            if(schoolError)Text(tr("تعذر حفظ الاختيار", "Could not save your choice"),color=cs.error)
        }
    },confirmButton={TextButton(onClick={schoolOptions=false}) {Text(tr("تم", "Done"))}})
    if (editingBill) {
        val telecom = BillKind.TELECOM
        BillReminderOptions(telecom, billDays[telecom], onClose = { editingBill = false }) { day, enabled ->
            if (OccasionPreferences.saveBill(context, telecom, day, enabled)) {
                billDays = billDays + (telecom to if (enabled) day else null)
                editingBill = false
                OccasionNotifications.refreshAsync(context)
                true
            } else false
        }
    }
    inspectEvent?.let {id->
        val name=com.taqwim.ummalqura.OccasionChoices.catalog()[id] ?: id
        AppAlertDialog(onDismissRequest={inspectEvent=null},title={Text(name)},text={Column {Text(
            if(id in hidden)tr("هذه المناسبة مخفية من الإعدادات. يمكنك إظهارها دون تفعيل إشعاراتها تلقائيًا.", "This event is hidden in Settings. Showing it will preserve its notification choice.")
            else tr("المناسبة موجودة في التطبيق. قد لا يكون لها تاريخ قادم في النطاق الحالي؛ راجع إعدادات المناسبات.", "This event exists in the app. A future date may be outside the current range; review event settings."))
            if(id in hidden)TextButton(onClick={
                val saved=OccasionPreferences.saveEvent(context,id,true,id !in OccasionPreferences.muted(context))
                if(saved) {inspectEvent=null;revealError=false} else revealError=true
            }) {Text(tr("إظهار المناسبة", "Show event"))}
            if(revealError)Text(tr("تعذر حفظ الاختيار", "Could not save choice"),color=cs.error)
        }},
            confirmButton={TextButton(onClick={inspectEvent=null;onSearchFeature("visibility",3)}) {Text(tr("إعدادات المناسبات", "Event settings"))}},
            dismissButton={TextButton(onClick={inspectEvent=null}) {Text(tr("إغلاق", "Close"))}})
    }
    BoxWithConstraints(modifier.imePadding()) {
    // With the keyboard open on a small phone and a large font, a full-size field and the
    // navigation bar can leave the results no room. Below this height the field drops its
    // floating label (the placeholder stays), limits its own font growth and the page
    // buttons step aside.
    val compact=maxHeight<220.dp
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=if(compact)2.dp else 8.dp)) {
            if(searchOpen) {
                val density=LocalDensity.current
                CompositionLocalProvider(LocalDensity provides if(compact)Density(density.density,minOf(density.fontScale,1.3f)) else density) {
                OutlinedTextField(value=query,onValueChange={query=it.take(120)},
                    modifier=Modifier.fillMaxWidth().heightIn(min=if(compact)48.dp else 64.dp).focusRequester(focusRequester),singleLine=true,
                    label=if(compact)null else ({Text(tr("بحث المناسبات والخصائص", "Search events and features"),maxLines=1,overflow=TextOverflow.Ellipsis)}),
                    placeholder={Text(if(compact)tr("بحث المناسبات والخصائص", "Search events and features") else tr("خاصية أو مناسبة، حتى المخفية", "Feature or event, including hidden items"),maxLines=1,overflow=TextOverflow.Ellipsis)},
                    leadingIcon={IconButton(onClick={closeSearch()}) {
                        Icon(painterResource(if(com.taqwim.ummalqura.AppLanguage.isEnglish)R.drawable.ic_chevron_left else R.drawable.ic_chevron_right),
                            contentDescription=tr("إغلاق البحث", "Close search"))
                    }},
                    trailingIcon={if(query.isNotEmpty())IconButton(onClick={query=""}) {
                        Icon(painterResource(R.drawable.ic_close),contentDescription=tr("مسح البحث", "Clear search"))
                    }},
                    keyboardOptions=KeyboardOptions(imeAction=ImeAction.Search),
                    keyboardActions=KeyboardActions(onSearch={focusManager.clearFocus()}),
                    shape=designShape(16.dp))
                }
                LaunchedEffect(active) {if(active)focusRequester.requestFocus()}

            } else {
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    Text(tr("المناسبات القادمة", "Upcoming events"),modifier=Modifier.weight(1f),
                        style=MaterialTheme.typography.titleLarge,maxLines=1,overflow=TextOverflow.Ellipsis)
                    FilledTonalButton(onClick={searchOpen=true},contentPadding=PaddingValues(horizontal=12.dp,vertical=8.dp)) {
                        Icon(painterResource(R.drawable.ic_search),contentDescription=null,modifier=Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp));Text(tr("بحث", "Search"))
                    }
                }
            }
        }
        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            state = listState,
            contentPadding = PaddingValues(horizontal=12.dp, vertical=8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
        if(searchOpen && suggestions.isNotEmpty())item(key="search-suggestions") {
            androidx.compose.foundation.layout.Row(
                Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()),
                horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                suggestions.forEach {suggestion->
                    SuggestionChip(onClick={query=suggestion;focusManager.clearFocus()},label={Text(suggestion,maxLines=1,overflow=TextOverflow.Ellipsis)},modifier=Modifier.widthIn(max=240.dp))
                }
            }
        }
        if(searching)item(key="search-count") {
            Text(tr("النتائج: ", "Results: ")+resultCount.localized(),style=MaterialTheme.typography.labelMedium,color=cs.onSurfaceVariant)
        }
        if(!searching) {
        item {
            TextButton(onClick = { editingBill = true }) {
                Text(tr("تذكير فاتورة الاتصالات", "Telecom bill reminder"))
            }
        }
        item {
            Column {
                OutlinedButton(onClick={schoolOptions=true},modifier=Modifier.fillMaxWidth()) {
                    Text(tr("الإجازات المدرسية • ", "School holidays • ")+schoolCalendar.title)
                }
                if (SchoolHolidays.all(schoolCalendar).lastOrNull()?.date?.let { today > it } == true) {
                    Text(tr("انتهت تغطية التقويم المدرسي المضمّن. راجع تقويم وزارة التعليم للسنة التالية.",
                        "The included school calendar has ended. Check the Ministry of Education calendar for the next year."),
                        style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if("season" in hidden)item(key="weather") {WeatherCard()}
        }
        if(searching && resultCount==0)item(key="no-search-results") {
            DesignCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    Text(tr("لا توجد مناسبة مطابقة", "No matching events"),style=MaterialTheme.typography.titleMedium)
                    Text(tr("جرّب كتابة جزء آخر من اسم المناسبة.", "Try another part of the event name."),color=cs.onSurfaceVariant)
                    TextButton(onClick={query=""}) {Text(tr("مسح البحث", "Clear search"))}
                }
            }
        }
        items(features,key={"feature-${it.id}"}) {feature->
            OutlinedCard(onClick={if(feature.id=="tasks")query=tr("رواتب", "salary") else onSearchFeature(feature.id,feature.page)},modifier=Modifier.fillMaxWidth()) {
                Column(Modifier.padding(10.dp)) {
                    Text(feature.title,style=MaterialTheme.typography.titleSmall)
                    if(AppSearch.inactive(context,feature.id))Text(tr("مخفية أو غير مفعّلة في الإعدادات", "Hidden or disabled in Settings"),color=cs.primary,style=MaterialTheme.typography.labelSmall)
                    Text(tr("خاصية في التطبيق · فتح", "App feature · Open"),style=MaterialTheme.typography.labelSmall)
                }
            }
        }
        items(otherEvents.toList(),key={"catalog-${it.first}"}) {(id,name)->
            OutlinedCard(onClick={inspectEvent=id},modifier=Modifier.fillMaxWidth()) {
                Column(Modifier.padding(10.dp)) {
                    Text(name)
                    Text(if(id in hidden)tr("مخفية من الإعدادات", "Hidden in Settings") else tr("ضمن دليل المناسبات", "In the event catalog"),color=cs.primary,style=MaterialTheme.typography.labelMedium)
                }
            }
        }
        for(entry in visibleCards) {
            val id=entry.id
            if(searching && id in hidden) {
                item(key="hidden-${entry.occasion?.let {occasionCardKey(id,it.date)} ?: id}") {
                    OutlinedCard(onClick={inspectEvent=id},modifier=Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(10.dp)) {
                            Text(com.taqwim.ummalqura.OccasionChoices.catalog()[id] ?: searchName(entry))
                            Text(tr("مخفية من الإعدادات · اضغط للمراجعة", "Hidden in Settings · Tap to review"),color=cs.primary)
                        }
                    }
                }
            } else if(id==STUDY_KEY) {
                item(key=STUDY_KEY) {decision?.let {StudyDecisionCard(it,study.settings.authority!!,today)}}
            } else if(id=="fasting") {
                item(key="fasting") {FastingCard(today)}
            } else if(id=="season") {
                item(key="season") {SeasonCard(periods,today,showMansions) {showMansions=!showMansions}}
                if(visiblePeriods.isNotEmpty()) items(visiblePeriods,key={"mansion-${it.start}"}) {MansionCard(it,today)}
            } else if(id.startsWith("company:")) {
                val company=CompanyPay.valueOf(id.substringAfter(":"))
                item(key=id) {CompanyPayrollCard(company,today)}
            } else item(key=occasionCardKey(id, entry.occasion!!.date)) {
            val o=entry.occasion!!
            DesignCard(
                shape = designShape(24.dp),
                border = if (highlighted == occasionCardKey(o.id, o.date)) BorderStroke(2.dp, cs.primary) else null,
                colors = CardDefaults.cardColors(containerColor = cs.surfaceVariant.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth().then(
                    if (com.taqwim.ummalqura.SalaryTasks.isFinancial(o.id)) Modifier.clickable(
                        onClickLabel = tr("فتح مهام هذه المناسبة", "Open this event’s tasks"),
                    ) { focusManager.clearFocus(); taskCard = if (taskCard == o.id) null else o.id } else Modifier,
                ),
            ) {
                Row(Modifier.padding(horizontal=10.dp, vertical=8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(shape = designShape(18.dp), color = cs.primaryContainer, modifier = Modifier.widthIn(min=54.dp, max=66.dp).heightIn(min=50.dp)) {
                        Column(Modifier.padding(horizontal=4.dp, vertical=5.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            Text(o.date.dayOfMonth.localized(), style = MaterialTheme.typography.titleLarge, color = cs.onPrimaryContainer, textAlign = TextAlign.Center)
                            Text(Cal.monthName(CalMode.GREGORIAN, o.date.monthValue).localized(), style = MaterialTheme.typography.labelMedium, color = cs.onPrimaryContainer, textAlign = TextAlign.Center)
                        }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        if(o.id.startsWith("school:"))Text(tr("إجازة مدرسية • ${SchoolHolidays.YEAR}", "School holiday • ${SchoolHolidays.YEAR}"),style=MaterialTheme.typography.labelMedium,color=cs.primary)
                        Text(o.name, style = MaterialTheme.typography.titleMedium)
                        Text(Cal.hijriLabel(o.date).localized(), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                        Text(Cal.weekdayName(o.date),style=MaterialTheme.typography.bodyMedium,color=cs.onSurfaceVariant)
                        o.endDate?.takeIf {it!=o.date}?.let {end->Text((tr("حتى ", "Until ")+Cal.gregLabel(end)).localized(),style=MaterialTheme.typography.bodyMedium,color=cs.onSurfaceVariant)}
                        val current=o.endDate?.let {today>=o.date && today<=it}==true
                        val remaining=if(current)tr("الإجازة مستمرة • تنتهي ", "Break in progress • ends ")+Cal.relativeDays(today,o.endDate!!) else tr("المتبقي: ", "Remaining: ")+Cal.relativeDays(today,o.date)
                        Text(remaining.localized(),fontSize=LocalNumberSize.current.sp,
                            lineHeight=(LocalNumberSize.current+6f).sp,fontWeight=FontWeight.Bold,color=cs.primary)
                    }
                }
                if(com.taqwim.ummalqura.SalaryTasks.isFinancial(o.id))FinancialTaskHint()
                if (taskCard == o.id && com.taqwim.ummalqura.SalaryTasks.isFinancial(o.id)) {
                    androidx.compose.runtime.key(o.id) { SalaryTasksPanel(o.id) }
                }
            }
        }
        }
    }
    // While space is this short (typically the keyboard is open) the list scrolls by touch;
    // the page buttons return with the space.
    if(!compact)LazyPageButtons(listState)
    }
    }
}
