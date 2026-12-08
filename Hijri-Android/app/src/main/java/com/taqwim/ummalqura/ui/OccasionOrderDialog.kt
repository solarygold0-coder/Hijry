package com.taqwim.ummalqura.ui

import androidx.compose.material3.*
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable

import com.taqwim.ummalqura.tr
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import com.taqwim.ummalqura.OccasionOrdering
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun OccasionOrderDialog(initial: List<String>,labels: Map<String,String>,onClose: ()->Unit,onSave: (List<String>)->Boolean) {
    var draft by remember {mutableStateOf(initial)}
    val current by rememberUpdatedState(draft)
    val list=rememberLazyListState()
    var dragId by remember {mutableStateOf<String?>(null)}
    var fingerY by remember {mutableFloatStateOf(0f)}
    var grabY by remember {mutableFloatStateOf(0f)}
    var error by remember {mutableStateOf(false)}
    val edge=with(LocalDensity.current) {56.dp.toPx()}
    fun reorderAtFinger() {
        val id=dragId ?: return
        val target=list.layoutInfo.visibleItemsInfo.firstOrNull {fingerY>=it.offset && fingerY<it.offset+it.size && it.key!=id} ?: return
        draft=OccasionOrdering.move(current,id,target.key.toString())
    }
    LaunchedEffect(dragId) {
        while(dragId!=null) {
            val bottom=list.layoutInfo.viewportEndOffset
            val amount=when {fingerY<edge -> -14f;fingerY>bottom-edge -> 14f;else->0f}
            if(amount!=0f) {list.scrollBy(amount);reorderAtFinger()}
            delay(24)
        }
    }
    AppDialog(onDismissRequest=onClose,properties=DialogProperties(usePlatformDefaultWidth=false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp)) {
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                    Text(tr("ترتيب المناسبات", "Reorder events"),style=MaterialTheme.typography.titleLarge)
                    TextButton(onClick=onClose) {Text(tr("إلغاء", "Cancel"))}
                }
                Text(tr("اسحب البطاقة مطولًا أو استخدم الأسهم", "Touch and hold to drag a card, or use the arrows"),style=MaterialTheme.typography.labelMedium)
                LazyColumn(state=list,modifier=Modifier.weight(1f).fillMaxWidth().visibleScrollbar(list).pointerInput(Unit) {
                    detectDragGesturesAfterLongPress(onDragStart={position->
                        val hit=list.layoutInfo.visibleItemsInfo.firstOrNull {position.y>=it.offset && position.y<it.offset+it.size}
                        if(hit!=null) {dragId=hit.key.toString();fingerY=position.y;grabY=position.y-hit.offset}
                    },onDragEnd={dragId=null},onDragCancel={dragId=null},onDrag={change,delta->
                        if(dragId!=null) {change.consume();fingerY+=delta.y;reorderAtFinger()}
                    })
                },verticalArrangement=Arrangement.spacedBy(8.dp),contentPadding=PaddingValues(vertical=12.dp)) {
                    itemsIndexed(draft,key={_,id->id}) {index,id->
                        val offset=if(dragId==id) fingerY-grabY-(list.layoutInfo.visibleItemsInfo.firstOrNull {it.key==id}?.offset ?: 0) else 0f
                        DesignCard(Modifier.testTag("event-order:$id").fillMaxWidth().heightIn(min=84.dp).zIndex(if(dragId==id)1f else 0f).offset {IntOffset(0,offset.roundToInt())},
                            shape=designShape(18.dp),colors=CardDefaults.cardColors(containerColor=if(dragId==id)MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)) {
                            Row(Modifier.fillMaxWidth().padding(horizontal=8.dp,vertical=8.dp),verticalAlignment=Alignment.CenterVertically) {
                                Text("≡",style=MaterialTheme.typography.headlineMedium,modifier=Modifier.padding(8.dp))
                                Text(labels[id] ?: id,Modifier.weight(1f))
                                TextButton(enabled=index>0,onClick={draft=OccasionOrdering.move(draft,id,draft[index-1])},modifier=Modifier.width(48.dp).semantics {contentDescription=tr("نقل ${labels[id]} للأعلى", "Move ${labels[id]} up")}) {Text("↑")}
                                TextButton(enabled=index<draft.lastIndex,onClick={draft=OccasionOrdering.move(draft,id,draft[index+1])},modifier=Modifier.width(48.dp).semantics {contentDescription=tr("نقل ${labels[id]} للأسفل", "Move ${labels[id]} down")}) {Text("↓")}
                            }
                        }
                    }
                }
                if(error)Text(tr("تعذر حفظ الترتيب", "Could not save the order"),color=MaterialTheme.colorScheme.error)
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    Button(onClick={if(onSave(draft))onClose() else error=true},modifier=Modifier.weight(1f)) {Text(tr("حفظ الترتيب", "Save order"))}
                    OutlinedButton(onClick={if(onSave(emptyList()))onClose() else error=true}) {Text(tr("الافتراضي", "Default"))}
                }
            }
        }
    }
}
