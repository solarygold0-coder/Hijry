package com.taqwim.ummalqura.ui

import androidx.compose.material3.*
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.taqwim.ummalqura.DesignTheme

val LocalDesign=staticCompositionLocalOf {DesignTheme.ROYAL}

internal fun themeShape(theme: DesignTheme,radius: Dp): CornerBasedShape = when(theme) {
    DesignTheme.EMERALD->RoundedCornerShape(maxOf(radius,20.dp))
    DesignTheme.ROYAL->CutCornerShape(minOf(radius,8.dp))
    DesignTheme.MINIMAL->RoundedCornerShape(0.dp)
    DesignTheme.LAVENDER->RoundedCornerShape(maxOf(radius,24.dp))
    DesignTheme.SKY, DesignTheme.ROSE -> RoundedCornerShape(maxOf(radius, 28.dp))
}

@Composable
fun designShape(radius: Dp): Shape=themeShape(LocalDesign.current,radius)

@Composable
fun DesignCard(modifier: Modifier=Modifier,shape: Shape=MaterialTheme.shapes.medium,
    colors: CardColors=CardDefaults.cardColors(),border: BorderStroke?=null,
    content: @Composable ColumnScope.()->Unit) {
    val skin=LocalDesign.current;val cs=MaterialTheme.colorScheme
    val frame=border ?: when(skin) {
        DesignTheme.ROYAL->BorderStroke(1.2.dp,cs.tertiary)
        DesignTheme.MINIMAL->BorderStroke(1.dp,cs.outline)
        DesignTheme.ROSE -> BorderStroke(1.dp, Brush.linearGradient(listOf(
            Color(0xFFB57D76), Color(0xFFFFDAD1), Color(0xFFA26963),
        )))
        else->border
    }
    val container=ContrastColors.cardBackground(cs,if(skin==DesignTheme.MINIMAL || skin==DesignTheme.ROSE)cs.surface else colors.containerColor)
    val fill=CardDefaults.cardColors(containerColor=container,contentColor=ContrastColors.cardContent(cs,container))
    Card(modifier,shape=shape,colors=fill,border=frame,
        elevation=CardDefaults.cardElevation(defaultElevation=if(skin in listOf(DesignTheme.LAVENDER,DesignTheme.SKY,DesignTheme.ROSE))3.dp else 0.dp)) {
        if(skin==DesignTheme.ROYAL)HorizontalDivider(Modifier.padding(horizontal=12.dp),color=cs.tertiary.copy(alpha=0.45f))
        if(skin==DesignTheme.MINIMAL)HorizontalDivider(thickness=2.dp,color=cs.primary)
        content()
    }
}
@Composable
fun DesignOutlinedCard(modifier: Modifier=Modifier,shape: Shape=MaterialTheme.shapes.medium,
    colors: CardColors=CardDefaults.outlinedCardColors(),border: BorderStroke?=null,
    content: @Composable ColumnScope.()->Unit) = DesignCard(modifier,shape,colors,
        border ?: BorderStroke(1.dp,MaterialTheme.colorScheme.outlineVariant),content)

@Composable
fun designHeaderText(): Color=MaterialTheme.colorScheme.primary

@Composable
fun DesignBackdrop(content: @Composable ()->Unit) {
    val skin=LocalDesign.current;val cs=MaterialTheme.colorScheme
    Box(Modifier.fillMaxSize().background(cs.background)) {
        Canvas(Modifier.matchParentSize()) {
            when(skin) {
                DesignTheme.ROYAL->{
                    drawRect(Brush.verticalGradient(listOf(cs.secondary.copy(alpha=0.08f),Color.Transparent)))
                    val path=Path().apply {
                        val w=size.width; val h=size.height; val inset=8.dp.toPx(); val cut=16.dp.toPx()
                        moveTo(inset+cut,inset);lineTo(w-inset-cut,inset)
                        lineTo(w-inset,inset+cut);lineTo(w-inset,h-inset-cut)
                        lineTo(w-inset-cut,h-inset);lineTo(inset+cut,h-inset)
                        lineTo(inset,h-inset-cut);lineTo(inset,inset+cut);close()
                    }
                    drawPath(path,cs.tertiary.copy(alpha=0.18f),style=androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
                }
                DesignTheme.SKY,DesignTheme.EMERALD->{
                    drawRect(Brush.verticalGradient(listOf(Color.Transparent,cs.primaryContainer.copy(alpha=0.56f))))
                    for(i in 0..2)drawCircle(cs.primary.copy(alpha=0.12f),size.width*(0.35f+i*0.09f),
                        Offset(size.width*0.94f,size.height*0.085f),style=androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
                    if(skin!=DesignTheme.EMERALD)drawCircle(cs.primary.copy(alpha=0.07f),size.width*0.52f,Offset(0f,size.height*0.80f))
                }
                DesignTheme.ROSE -> {
                    drawRect(Brush.linearGradient(
                        0f to cs.primaryContainer,
                        0.23f to cs.background,
                        0.39f to cs.surface,
                        0.58f to cs.primaryContainer,
                        0.78f to cs.surface,
                        1f to cs.background,
                        end = Offset(size.width, size.height * 0.55f),
                    ))
                }
                DesignTheme.LAVENDER,DesignTheme.MINIMAL->Unit
            }
        }
        content()
    }
}

@Composable
fun DesignNavigation(titles: List<String>,icons: List<Int>,selected: Int,atTop: Boolean,onSelect: (Int)->Unit) {
    val skin=LocalDesign.current;val cs=MaterialTheme.colorScheme
    // Insets follow placement, independently of the selected theme.
    val safeInsets=WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal +
        (if(atTop)WindowInsetsSides.Top else WindowInsetsSides.Bottom))
    val floating=skin in listOf(DesignTheme.LAVENDER,DesignTheme.SKY,DesignTheme.ROSE)
    if(skin==DesignTheme.EMERALD || floating) {
        Surface(modifier=(if(floating)Modifier.padding(horizontal=10.dp,vertical=4.dp).windowInsetsPadding(safeInsets) else Modifier).testTag("design-navigation"),
            shape=if(floating)RoundedCornerShape(30.dp) else RoundedCornerShape(0.dp),
            shadowElevation=if(floating)6.dp else 0.dp) {
            NavigationBar(modifier=Modifier.heightIn(min=(80f+40f*(androidx.compose.ui.platform.LocalDensity.current.fontScale-1f).coerceAtLeast(0f)).dp),containerColor=when(skin) {
                    DesignTheme.LAVENDER -> androidx.compose.ui.graphics.lerp(cs.surface, cs.primaryContainer, 0.25f)
                    DesignTheme.SKY, DesignTheme.ROSE -> cs.surfaceContainerHigh
                    else -> cs.surfaceContainer
                },
                windowInsets=if(floating)WindowInsets(0,0,0,0) else safeInsets) {
                titles.forEachIndexed {i,title->NavigationBarItem(selected==i,{onSelect(i)},
                    icon={Icon(painterResource(icons[i]),title)},label={Text(title)},colors=NavigationBarItemDefaults.colors(
                        selectedIconColor=if(skin==DesignTheme.LAVENDER)cs.onPrimaryContainer else cs.onPrimary,
                        selectedTextColor=cs.primary,indicatorColor=if(skin==DesignTheme.LAVENDER)cs.primaryContainer else cs.primary,
                        unselectedIconColor=cs.onSurfaceVariant,unselectedTextColor=cs.onSurfaceVariant))}
            }
        }
    } else {
        Surface(modifier=Modifier.testTag("design-navigation"),color=cs.surface,tonalElevation=if(skin==DesignTheme.ROYAL)2.dp else 0.dp) {
            Row(Modifier.fillMaxWidth().windowInsetsPadding(safeInsets).padding(4.dp)) {
                titles.forEachIndexed {i,title->
                    val active=i==selected
                    Column(Modifier.weight(1f).clip(designShape(10.dp))
                        .background(if(active && skin==DesignTheme.ROYAL)cs.primaryContainer else Color.Transparent)
                        .selectable(active,role=Role.Tab,onClick={onSelect(i)}).heightIn(min=56.dp).padding(4.dp),
                        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
                        Icon(painterResource(icons[i]),title,Modifier.size(22.dp),tint=if(active)cs.primary else cs.onSurfaceVariant)
                        if(skin!=DesignTheme.MINIMAL || active)Text(title,style=MaterialTheme.typography.labelMedium,
                            fontWeight=if(active)FontWeight.Bold else FontWeight.Normal,color=if(active)cs.primary else cs.onSurface)
                        if(active)Box(Modifier.padding(top=3.dp).width(22.dp).height(3.dp).background(cs.primary))
                    }
                }
            }
        }
    }
}
