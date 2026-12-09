package app.hijry.plus.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.hijry.plus.Settings
import app.hijry.plus.ThemeMode

private val Green = Color(0xFF0B6E4F)
private val GreenDark = Color(0xFF7DD8B0)
private val Gold = Color(0xFFB8860B)
private val GoldDark = Color(0xFFF2C14E)

private val Light = lightColorScheme(
    primary = Green, onPrimary = Color.White,
    primaryContainer = Color(0xFFCFF2E1), onPrimaryContainer = Color(0xFF00210F),
    secondary = Color(0xFF4E6357), secondaryContainer = Color(0xFFD0E8D9),
    tertiary = Gold, onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE6A8), onTertiaryContainer = Color(0xFF2A1F00),
    background = Color(0xFFF7FAF7), surface = Color(0xFFF7FAF7),
    surfaceContainer = Color(0xFFECF1ED), surfaceContainerHigh = Color(0xFFE5EBE7),
)

private val Dark = darkColorScheme(
    primary = GreenDark, onPrimary = Color(0xFF003824),
    primaryContainer = Color(0xFF005237), onPrimaryContainer = Color(0xFFCFF2E1),
    secondary = Color(0xFFB4CCBE), secondaryContainer = Color(0xFF364B3F),
    tertiary = GoldDark, onTertiary = Color(0xFF3F2E00),
    tertiaryContainer = Color(0xFF5B4300), onTertiaryContainer = Color(0xFFFFE6A8),
    background = Color(0xFF0F1512), surface = Color(0xFF0F1512),
    surfaceContainer = Color(0xFF1B211E), surfaceContainerHigh = Color(0xFF252B28),
)

private val AppTypography = Typography().let { t ->
    t.copy(
        displayLarge = t.displayLarge.copy(fontWeight = FontWeight.Bold, fontSize = 72.sp, lineHeight = 80.sp),
        headlineMedium = t.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
        titleLarge = t.titleLarge.copy(fontWeight = FontWeight.SemiBold),
    )
}

@Composable
fun HijriPlusTheme(settings: Settings, content: @Composable () -> Unit) {
    val dark = when (settings.theme) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val context = LocalContext.current
    val colors = when {
        settings.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> Dark
        else -> Light
    }
    MaterialTheme(colorScheme = colors, typography = AppTypography, content = content)
}
