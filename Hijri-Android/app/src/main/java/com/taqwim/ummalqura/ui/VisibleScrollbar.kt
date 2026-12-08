package com.taqwim.ummalqura.ui

import androidx.compose.material3.*
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable

import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/** Fixed neutral chrome, separate from each design's decorative colours. */
internal val ScrollTrack=Color(0xFFF0F2F5)
internal val ScrollInk=Color(0xFF344054)
internal val ScrollBorder=Color(0xFF667085)
internal data class ScrollThumb(val top: Float,val height: Float)
internal fun scrollThumb(height: Float,visible: Float,progress: Float,minimum: Float): ScrollThumb {
    val h=height.coerceAtLeast(0f)
    val thumb=(h*visible.coerceIn(0f,1f)).coerceIn(minOf(minimum.coerceAtLeast(0f),h),h)
    return ScrollThumb((h-thumb)*progress.coerceIn(0f,1f),thumb)
}
internal fun Modifier.visibleScrollbar(state: ScrollState): Modifier = scrollRail {
    val max=state.maxValue
    Triple(state.canScrollBackward || state.canScrollForward,
        state.viewportSize.toFloat()/(state.viewportSize+max).coerceAtLeast(1),
        if(max>0)state.value.toFloat()/max else 0f)
}
internal fun Modifier.visibleScrollbar(state: LazyListState): Modifier = scrollRail {
    val info=state.layoutInfo
    val count=info.totalItemsCount
    val visible=info.visibleItemsInfo.sumOf {
        (minOf(it.offset+it.size,info.viewportEndOffset)-maxOf(it.offset,info.viewportStartOffset)).coerceAtLeast(0).toDouble()/it.size.coerceAtLeast(1)
    }.toFloat()
    val fraction=(visible/count.coerceAtLeast(1)).coerceIn(0f,1f)
    val first=info.visibleItemsInfo.firstOrNull()
    val offset=if(first!=null)state.firstVisibleItemScrollOffset.toFloat()/first.size.coerceAtLeast(1) else 0f
    val progress=when {
        !state.canScrollBackward->0f
        !state.canScrollForward->1f
        else->((state.firstVisibleItemIndex+offset)/(count-visible).coerceAtLeast(1f)).coerceIn(0f,1f)
    }
    Triple(state.canScrollBackward || state.canScrollForward,fraction,progress)
}
private fun Modifier.scrollRail(metrics: ()->Triple<Boolean,Float,Float>): Modifier = drawWithContent {
    drawContent()
    val (overflow,visible,progress)=metrics()
    if(overflow && size.height>0) {
        val width=8.dp.toPx();val inset=2.dp.toPx()
        val x=if(layoutDirection==LayoutDirection.Rtl)inset else size.width-width-inset
        val available=(size.height-2*inset).coerceAtLeast(0f)
        val thumb=scrollThumb(available,visible,progress,28.dp.toPx())
        val radius=CornerRadius(width/2)
        drawRoundRect(ScrollTrack,Offset(x,inset),Size(width,available),radius)
        drawRoundRect(ScrollBorder,Offset(x,inset),Size(width,available),radius,style=Stroke(1.dp.toPx()))
        drawRoundRect(ScrollInk,Offset(x+1.dp.toPx(),inset+thumb.top),Size((width-2.dp.toPx()).coerceAtLeast(1f),thumb.height),radius)
    }
}.padding(end=14.dp)

@androidx.compose.runtime.Composable
internal fun Modifier.visibleVerticalScroll(): Modifier {
    val state=androidx.compose.foundation.rememberScrollState()
    return visibleScrollbar(state).then(Modifier.verticalScrollCompat(state))
}
private fun Modifier.verticalScrollCompat(state: ScrollState)=this.then(Modifier.verticalScroll(state))
