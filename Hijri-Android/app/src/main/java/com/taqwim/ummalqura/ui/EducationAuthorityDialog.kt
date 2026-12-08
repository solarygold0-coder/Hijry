package com.taqwim.ummalqura.ui

import androidx.compose.material3.*
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.taqwim.ummalqura.*
import kotlinx.coroutines.launch

@Composable
internal fun EducationAuthorityDialog(selected: EducationAuthority?,query: String,onQuery: (String)->Unit,
    onSelect: (EducationAuthority)->Unit,onClose: ()->Unit) {
    val results=EducationAuthority.entries.filter {OccasionSearch.matches(it.searchText,query)}
    val list=rememberLazyListState();val scope=rememberCoroutineScope()
    LaunchedEffect(query) {list.scrollToItem(0)}
    AppDialog(onDismissRequest=onClose,properties=DialogProperties(usePlatformDefaultWidth=false)) {
        Surface(Modifier.widthIn(max=560.dp).fillMaxWidth().fillMaxHeight(0.92f)
            .safeDrawingPadding().imePadding().padding(10.dp),shape=MaterialTheme.shapes.large) {
            Column(Modifier.fillMaxSize().padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Text(tr("اختر إدارة التعليم", "Choose education authority"),Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
                    TextButton(onClick=onClose) {Text(tr("إغلاق", "Close"))}
                }
                OutlinedTextField(value=query,onValueChange={onQuery(it.take(80))},modifier=Modifier.fillMaxWidth(),
                    label={Text(tr("بحث المنطقة أو الإدارة", "Find region or authority"))},singleLine=true)
                if(results.isEmpty())Text(tr("لا توجد إدارة مطابقة", "No matching authority"))
                LazyColumn(Modifier.weight(1f).fillMaxWidth().visibleScrollbar(list).testTag("education-list"),state=list,
                    verticalArrangement=Arrangement.spacedBy(4.dp)) {
                    items(results,key={it.name}) {a->
                        OutlinedButton(onClick={onSelect(a)},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) {
                            Text((if(a==selected)"✓ " else "")+a.title)
                        }
                    }
                }
                val first=if(results.isEmpty())0 else list.firstVisibleItemIndex+1
                val last=(list.layoutInfo.visibleItemsInfo.lastOrNull()?.index?.plus(1) ?: first).coerceAtMost(results.size)
                Surface(color=ScrollTrack,contentColor=ScrollInk,shape=androidx.compose.foundation.shape.RoundedCornerShape(10.dp),border=BorderStroke(1.dp,ScrollBorder)) {
                    Column(Modifier.fillMaxWidth().padding(6.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                        Text(tr("المعروض $first–$last من ${results.size}", "Showing $first–$last of ${results.size}"),style=MaterialTheme.typography.labelMedium)
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                            TextButton(enabled=list.canScrollBackward,onClick={scope.launch {list.animateScrollToItem((list.firstVisibleItemIndex-3).coerceAtLeast(0))}},
                                colors=ButtonDefaults.textButtonColors(contentColor=ScrollInk,disabledContentColor=androidx.compose.ui.graphics.Color(0xFF596579))) {Text(tr("↑ أعلى", "↑ Up"))}
                            TextButton(enabled=list.canScrollForward,onClick={scope.launch {list.animateScrollToItem((list.firstVisibleItemIndex+3).coerceAtMost(results.lastIndex))}},
                                colors=ButtonDefaults.textButtonColors(contentColor=ScrollInk,disabledContentColor=androidx.compose.ui.graphics.Color(0xFF596579))) {Text(tr("المزيد بالأسفل ↓", "More below ↓"))}
                        }
                    }
                }
            }
        }
    }
}
