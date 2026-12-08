package com.taqwim.ummalqura.ui

import com.taqwim.ummalqura.DesignTheme
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val AppTypography = Typography(
    headlineMedium = TextStyle(fontSize = 24.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold),
    titleLarge = TextStyle(fontSize = 19.sp, lineHeight = 25.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 21.sp),
    bodyMedium = TextStyle(fontSize = 13.sp, lineHeight = 18.sp),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
)

/** true = show digits as ٠١٢٣ instead of 0123. */
val LocalArabicDigits = compositionLocalOf { false }

/** Calendar digit size in sp, saved by the app settings. */
internal const val DefaultNumberSize = 19f
val LocalNumberSize = compositionLocalOf { DefaultNumberSize }

@Composable
fun TaqwimTheme(dark: Boolean = isSystemInDarkTheme(), design: DesignTheme = DesignTheme.ROYAL, content: @Composable () -> Unit) {
    val scheme=designColors(design,dark)
    val typography=themeTypography(design)
    val shape=themeShape(design,16.dp)
    androidx.compose.runtime.CompositionLocalProvider(LocalDesign provides design, androidx.compose.material3.LocalContentColor provides scheme.onBackground) {
        MaterialTheme(colorScheme=scheme,typography=typography,
            shapes=Shapes(extraSmall=shape,small=shape,medium=shape,large=shape,extraLarge=shape),content=content)
    }
}

fun String.toArabicDigits(): String = buildString(length) {
    for (c in this@toArabicDigits) append(if (c in '0'..'9') ('٠' + (c - '0')) else c)
}

@Composable
fun String.localized(): String = if (LocalArabicDigits.current) toArabicDigits() else this

@Composable
fun Int.localized(): String = toString().localized()

private data class ThemeShades(val bg: Long,val card: Long,val ink: Long,val primary: Long,val selected: Long)
private fun shades(design: DesignTheme,dark: Boolean): ThemeShades = when(design) {
    DesignTheme.ROYAL -> if(dark) ThemeShades(0xFF0C1426,0xFF172440,0xFFFFF4DB,0xFFE9C887,0xFF302B31)
        else ThemeShades(0xFFF2F3F8,0xFFFFFCF6,0xFF202943,0xFF775819,0xFFF1E2C3)
    DesignTheme.EMERALD -> if(dark) ThemeShades(0xFF0E2119,0xFF162D23,0xFFEBFAEF,0xFFABE3BA,0xFF234937)
        else ThemeShades(0xFFEFF6ED,0xFFFBFFF8,0xFF142C23,0xFF226048,0xFFD8EBDB)
    DesignTheme.MINIMAL -> if(dark) ThemeShades(0xFF151515,0xFF202020,0xFFF1F0ED,0xFFE5E2DF,0xFF343332)
        else ThemeShades(0xFFF5F3EF,0xFFFAF9F6,0xFF1C1C1D,0xFF202023,0xFFE7E3DE)
    DesignTheme.LAVENDER -> if(dark) ThemeShades(0xFF1E2730,0xFF2C353F,0xFFF4F2F8,0xFFD5C0F3,0xFF514369)
        else ThemeShades(0xFFF5EEFF,0xFFFCF8FF,0xFF29203D,0xFF5D368F,0xFFEADCFB)
    DesignTheme.SKY -> if(dark) ThemeShades(0xFF101E38,0xFF192D4A,0xFFEBF4FF,0xFFB0D6FF,0xFF273E62)
        else ThemeShades(0xFFEDF5FF,0xFFFBFDFF,0xFF1B315A,0xFF2457A1,0xFFDBEAFF)
    DesignTheme.ROSE -> if (dark) ThemeShades(0xFF26131D, 0xFF3B202D, 0xFFFFEAF0, 0xFFFFB7CD, 0xFF552538)
        else ThemeShades(0xFFFFE7ED, 0xFFFFF0F3, 0xFF431027, 0xFF99103E, 0xFFFAC9D7)
}

fun designColors(design: DesignTheme,dark: Boolean): androidx.compose.material3.ColorScheme {
    val colors=shades(design,dark)
    val bg=Color(colors.bg)
    val card=Color(colors.card)
    val selected=Color(colors.selected)
    val surfaces=listOf(bg,card,selected)
    val primary=ContrastColors.readable(Color(colors.primary),surfaces,7.0)
    val ink=ContrastColors.readable(Color(colors.ink),surfaces,7.0)
    val onPrimary=ContrastColors.readable(if(dark)bg else Color.White,listOf(primary),7.0)
    val secondary=if(design==DesignTheme.ROYAL) {
        if(dark)Color(0xFFBCD4FF) else Color(0xFF243C69)
    } else primary
    val accent=if(design==DesignTheme.ROYAL)primary else secondary
    val base=if(dark)darkColorScheme() else lightColorScheme()
    val palette=base.copy(primary=primary,onPrimary=onPrimary,primaryContainer=selected,onPrimaryContainer=ink,
        secondary=secondary,onSecondary=ContrastColors.readable(onPrimary,listOf(secondary),7.0),secondaryContainer=selected,onSecondaryContainer=ink,
        tertiary=accent,onTertiary=ContrastColors.readable(onPrimary,listOf(accent),7.0),tertiaryContainer=selected,onTertiaryContainer=ink,
        background=bg,onBackground=ink,surface=card,onSurface=ink,surfaceVariant=selected,onSurfaceVariant=ink,
        surfaceContainerLowest=bg,surfaceContainerLow=card,surfaceContainer=card,
        surfaceContainerHigh=selected,surfaceContainerHighest=selected)
    val outline=ContrastColors.outline(palette)
    val error=ContrastColors.readable(base.error,surfaces,4.6)
    return palette.copy(outline=outline,outlineVariant=outline,surfaceTint=primary,
        error=error,onError=ContrastColors.readable(base.onError,listOf(error),4.6),
        onErrorContainer=ContrastColors.readable(base.onErrorContainer,listOf(base.errorContainer),4.6))
}

internal fun themeTypography(design: DesignTheme): Typography {
    val font=if(design==DesignTheme.ROYAL)androidx.compose.ui.text.font.FontFamily.Serif else androidx.compose.ui.text.font.FontFamily.SansSerif
    return AppTypography.copy(
        displayLarge=AppTypography.displayLarge.copy(fontFamily=font),displayMedium=AppTypography.displayMedium.copy(fontFamily=font),displaySmall=AppTypography.displaySmall.copy(fontFamily=font),
        headlineLarge=AppTypography.headlineLarge.copy(fontFamily=font),headlineMedium=AppTypography.headlineMedium.copy(fontFamily=font),headlineSmall=AppTypography.headlineSmall.copy(fontFamily=font),
        titleLarge=AppTypography.titleLarge.copy(fontFamily=font),titleMedium=AppTypography.titleMedium.copy(fontFamily=font),titleSmall=AppTypography.titleSmall.copy(fontFamily=font),
        bodyLarge=AppTypography.bodyLarge.copy(fontFamily=font),bodyMedium=AppTypography.bodyMedium.copy(fontFamily=font),bodySmall=AppTypography.bodySmall.copy(fontFamily=font),
        labelLarge=AppTypography.labelLarge.copy(fontFamily=font),labelMedium=AppTypography.labelMedium.copy(fontFamily=font),labelSmall=AppTypography.labelSmall.copy(fontFamily=font))
}
