package com.taqwim.ummalqura.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

/** Compare rendered (composited) colours, rather than alpha-free RGB values. */
object ContrastColors {
    fun ratio(foreground: Color,background: Color): Double {
        val f=foreground.compositeOver(background).luminance().toDouble()
        val b=background.luminance().toDouble()
        return (maxOf(f,b)+0.05)/(minOf(f,b)+0.05)
    }
    fun readable(preferred: Color,backgrounds: List<Color>,minimum: Double=4.6): Color {
        val opaque=preferred.compositeOver(backgrounds.first()).copy(alpha=1f)
        fun worst(color: Color)=backgrounds.minOf {ratio(color,it)}
        if(worst(opaque)>=minimum)return opaque
        val endpoint=if(worst(Color.Black)>=worst(Color.White))Color.Black else Color.White
        var low=0f;var high=1f
        repeat(24) {
            val middle=(low+high)/2f
            if(worst(lerp(opaque,endpoint,middle))>=minimum)high=middle else low=middle
        }
        return lerp(opaque,endpoint,high).copy(alpha=1f)
    }
    fun outline(scheme: ColorScheme)=readable(scheme.onSurfaceVariant.copy(alpha=0.65f),
        listOf(scheme.surface,scheme.surfaceVariant,scheme.primaryContainer),3.05)
    fun cardBackground(scheme: ColorScheme,color: Color)=color.compositeOver(scheme.surface).copy(alpha=1f)
    fun cardContent(scheme: ColorScheme,background: Color)=readable(scheme.onSurface,listOf(background))
}
