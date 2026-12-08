package com.taqwim.ummalqura.ui

import androidx.compose.material3.*
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable

import com.taqwim.ummalqura.tr
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.taqwim.ummalqura.R
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

private const val IntroDurationMillis = 2_000

@Composable
internal fun LaunchIntro(onFinished: () -> Unit) {
    var zoomIn by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (zoomIn) 1f else 0.64f,
        animationSpec = tween(IntroDurationMillis, easing = FastOutSlowInEasing),
        label = "launchTitleZoom"
    )
    // Keep the launch duration independent of the system's animation-speed preference.
    LaunchedEffect(Unit) {
        zoomIn = true
        delay(IntroDurationMillis.toLong())
        onFinished()
    }
    DesignBackdrop {
        BoxWithConstraints(
            Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            val fontSize = (maxWidth.value * 0.11f).coerceIn(28f, 48f).sp
            val imageWidth = minOf(maxWidth, 420.dp, maxHeight * 0.65f * (1536f / 1352f))
            Column(
                Modifier.graphicsLayer { scaleX = scale; scaleY = scale },
                verticalArrangement = Arrangement.spacedBy(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Image(
                    painter = painterResource(R.drawable.welcome_saudi),
                    contentDescription = tr("خريطة المملكة العربية السعودية بالشهادة والسيف",
                        "Map of Saudi Arabia with the shahada and sword"),
                    modifier = Modifier.size(imageWidth, imageWidth * (1352f / 1536f))
                        .clip(RoundedCornerShape(12.dp)).background(Color.White),
                    contentScale = ContentScale.Fit,
                )
                Text(
                    text = tr("هجري وأكثر", "Hijri & More"),
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.headlineMedium,
                    fontSize = fontSize,
                    lineHeight = fontSize * 1.24f,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
