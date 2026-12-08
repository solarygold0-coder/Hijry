package com.taqwim.ummalqura.ui

import androidx.compose.material3.*
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable

import com.taqwim.ummalqura.tr
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.taqwim.ummalqura.DesignTheme

@Composable
fun DesignThemePicker(selected: DesignTheme,dark: Boolean,onSelect: (DesignTheme)->Boolean) {
    var open by remember {mutableStateOf(false)}
    var error by remember {mutableStateOf(false)}
    DesignOutlinedCard(Modifier.fillMaxWidth()) {
        TextButton(onClick={open=true;error=false},modifier=Modifier.fillMaxWidth()) {
            Text(tr("ثيمات التصميم · ${selected.title}", "Design themes · ${selected.title}"),style=MaterialTheme.typography.titleMedium)
        }
    }
    val scroll=androidx.compose.foundation.lazy.rememberLazyListState()
    if(open)AppAlertDialog(onDismissRequest={open=false},title={Text(tr("ثيمات التصميم", "Design themes"))},text={
        Column(verticalArrangement=Arrangement.spacedBy(6.dp)) {
            if(error)Text(tr("تعذر حفظ الثيم، أعد المحاولة", "Could not save the theme. Try again."),color=MaterialTheme.colorScheme.error)
            androidx.compose.foundation.lazy.LazyColumn(Modifier.heightIn(max=440.dp).visibleScrollbar(scroll),state=scroll,
                verticalArrangement=Arrangement.spacedBy(6.dp)) {
                items(DesignTheme.entries.size) {index->
                    val theme=DesignTheme.entries[index]
                    val active=theme==selected;val cs=MaterialTheme.colorScheme
                    DesignCard(Modifier.fillMaxWidth().selectable(active,role=Role.RadioButton,onClick={
                        if(onSelect(theme))open=false else error=true
                    }),shape=designShape(12.dp),border=BorderStroke(if(active)2.dp else 1.dp,if(active)cs.primary else cs.outlineVariant)) {
                        Row(Modifier.padding(horizontal=8.dp,vertical=6.dp),verticalAlignment=Alignment.CenterVertically,
                            horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            ThemeThumbnail(theme,dark,Modifier.width(64.dp).height(54.dp))
                            Column(Modifier.weight(1f)) {
                                Text(theme.title,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.titleMedium)
                                Text(theme.subtitle,style=MaterialTheme.typography.bodyMedium)
                            }
                            RadioButton(active,onClick=null)
                        }
                    }
                }
            }
        }
    },confirmButton={TextButton(onClick={open=false}) {Text(tr("إغلاق", "Close"))}})

}
@Composable
private fun ThemeThumbnail(theme: DesignTheme,dark: Boolean,modifier: Modifier) {
    val cs=designColors(theme,dark)
    Canvas(modifier.background(cs.background)) {
        val w=size.width;val h=size.height
        val radius=when(theme) {DesignTheme.MINIMAL->0f;DesignTheme.ROYAL->3f;DesignTheme.LAVENDER,DesignTheme.SKY,DesignTheme.ROSE->12f;else->7f}
        fun panel(left: Float,top: Float,right: Float,bottom: Float,color: Color) {
            drawRoundRect(color,Offset(left,top),Size(right-left,bottom-top),CornerRadius(radius))
            if(theme==DesignTheme.ROYAL || theme==DesignTheme.MINIMAL)drawRoundRect(if(theme==DesignTheme.ROYAL)cs.tertiary else cs.outline,
                Offset(left,top),Size(right-left,bottom-top),CornerRadius(radius),style=androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
        }
        if (theme != DesignTheme.ROYAL) {
            when (theme) {
                DesignTheme.SKY -> {
                    for (i in 0..6) panel(w*(0.07f+i*0.125f), h*0.10f, w*(0.16f+i*0.125f), h*0.26f,
                        if (i == 3) cs.primary else cs.surfaceVariant)
                    panel(w*0.07f,h*0.34f,w*0.47f,h*0.66f,cs.primaryContainer)
                    panel(w*0.53f,h*0.34f,w*0.93f,h*0.66f,cs.primaryContainer)
                }
                DesignTheme.MINIMAL -> {
                    panel(w*0.08f,h*0.08f,w*0.92f,h*0.59f,cs.surfaceVariant)
                    for (i in 0..1) panel(w*0.15f,h*(0.17f+i*0.2f),w*0.84f,h*(0.22f+i*0.2f),cs.primary)
                    panel(w*0.38f,h*0.62f,w*0.92f,h*0.77f,cs.primary)
                }
                DesignTheme.ROSE -> {
                    panel(w*0.05f,h*0.04f,w*0.95f,h*0.59f,cs.surface)
                    for (y in listOf(0.11f, 0.43f)) for (i in 0..2) {
                        panel(w*(0.10f+i*0.27f),h*y,w*(0.35f+i*0.27f),h*(y+0.10f),cs.primaryContainer)
                    }
                    panel(w*0.33f,h*0.25f,w*0.67f,h*0.38f,cs.primary)
                    panel(w*0.08f,h*0.63f,w*0.47f,h*0.80f,cs.surface)
                    panel(w*0.53f,h*0.63f,w*0.92f,h*0.80f,cs.surface)
                }
                DesignTheme.LAVENDER -> {
                    panel(w*0.06f,h*0.08f,w*0.94f,h*0.74f,cs.surfaceVariant)
                    for (i in 0..1) for (j in 0..2) {
                        panel(w*(0.12f+j*0.24f), h*(0.21f+i*0.25f),
                            w*(0.30f+j*0.24f), h*(0.32f+i*0.25f), cs.primary)
                    }
                }
                DesignTheme.EMERALD -> {
                    panel(w*0.07f,h*0.08f,w*0.47f,h*0.27f,cs.primaryContainer)
                    panel(w*0.53f,h*0.08f,w*0.93f,h*0.27f,cs.primaryContainer)
                    for (i in 0..1) panel(w*0.07f,h*(0.33f+i*0.21f),w*0.93f,h*(0.49f+i*0.21f),cs.surfaceVariant)
                }
                else -> Unit
            }
            panel(w*0.09f,h*0.84f,w*0.91f,h*0.96f,cs.surfaceVariant)
            return@Canvas
        }
        val top=if(theme==DesignTheme.ROYAL)0.18f*h else 0f
        if(theme==DesignTheme.ROYAL)panel(4f,3f,w-4f,h*0.13f,cs.primary)
        panel(w*0.1f,top+h*0.07f,w*0.9f,top+h*0.20f,cs.primary)
        for(i in 0..1) {
            val y=top+h*(0.28f+i*0.24f)
            panel(w*0.08f,y,w*0.92f,y+h*0.19f,cs.surfaceVariant)
            for(j in 0..2)panel(w*(0.15f+j*0.24f),y+h*0.05f,w*(0.31f+j*0.24f),y+h*0.13f,cs.primary.copy(alpha=0.25f))
        }
        if(theme!=DesignTheme.ROYAL) {
            panel(if(theme in listOf(DesignTheme.LAVENDER,DesignTheme.SKY))w*0.1f else 0f,h*0.83f,if(theme in listOf(DesignTheme.LAVENDER,DesignTheme.SKY))w*0.9f else w,h,cs.surfaceVariant)
            for(i in 0..3)drawCircle(cs.primary,if(theme==DesignTheme.MINIMAL)2.5.dp.toPx() else 1.8.dp.toPx(),Offset(w*(0.19f+i*0.21f),h*0.91f))
        }
    }
}
