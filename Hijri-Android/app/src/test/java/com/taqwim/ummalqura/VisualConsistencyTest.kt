package com.taqwim.ummalqura

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.font.FontFamily
import com.taqwim.ummalqura.ui.*
import org.junit.Assert.*
import org.junit.Test

class VisualConsistencyTest {
    @Test fun allTypographyRolesFollowTheDesignFont() {
        for(theme in DesignTheme.entries) {
            val t=themeTypography(theme)
            val expected=if(theme==DesignTheme.ROYAL)FontFamily.Serif else FontFamily.SansSerif
            listOf(t.displayLarge,t.displayMedium,t.displaySmall,t.headlineLarge,t.headlineMedium,t.headlineSmall,
                t.titleLarge,t.titleMedium,t.titleSmall,t.bodyLarge,t.bodyMedium,t.bodySmall,t.labelLarge,t.labelMedium,t.labelSmall)
                .forEach {assertEquals(theme.id,expected,it.fontFamily)}
        }
    }
    @Test fun errorAndSeasonTextRemainReadableOnActualSurfaces() {
        for(theme in DesignTheme.entries)for(dark in listOf(false,true)) {
            val c=designColors(theme,dark)
            for(bg in listOf(c.surface,c.background,c.surfaceVariant,c.primaryContainer))
                assertTrue("${theme.id}/$dark/error",ContrastColors.ratio(c.error,bg)>=4.5)
            assertTrue(ContrastColors.ratio(c.onError,c.error)>=4.5)
            assertTrue(ContrastColors.ratio(c.onErrorContainer,c.errorContainer)>=4.5)
            assertEquals(c.primary,c.surfaceTint)
            for(q in TraditionalSeasons.Quarter.entries) {
                val accent=seasonAccent(q,c)
                for(bg in listOf(c.surface,ContrastColors.cardBackground(c,accent.copy(alpha=0.07f)),
                    ContrastColors.cardBackground(c,accent.copy(alpha=0.10f)),
                    ContrastColors.cardBackground(c,accent.copy(alpha=0.13f))))
                    assertTrue("${theme.id}/$dark/$q/season=${ContrastColors.ratio(accent,bg)}",ContrastColors.ratio(accent,bg)>=4.5)
            }
        }
    }
    @Test fun scrollChromeUsesAReadableFixedPairInAllThemes() {
        assertTrue(ContrastColors.ratio(ScrollInk,ScrollTrack)>=7.0)
        assertTrue(ContrastColors.ratio(ScrollBorder,ScrollTrack)>=3.0)
        for(theme in DesignTheme.entries)for(dark in listOf(false,true)) {
            val c=designColors(theme,dark)
            // A fixed outlined track separates the thumb from every app background.
            assertEquals(1f,ScrollTrack.alpha,0f)
            assertTrue(ContrastColors.ratio(ScrollBorder,ScrollTrack)>=3.0)
        }
    }
    @Test fun scrollThumbReachesBothEndsWithoutVanishingOrCrossingViewport() {
        for(h in listOf(0f,10f,80f,300f))for(visible in listOf(0f,0.1f,0.9f,1f))for(p in listOf(0f,0.5f,1f)) {
            val t=scrollThumb(h,visible,p,28f)
            assertTrue(t.top>=0);assertTrue(t.height>=0);assertTrue(t.top+t.height<=h+0.001f)
            if(h>0)assertTrue(t.height>=minOf(h,28f))
            if(p==0f)assertEquals(0f,t.top,0.001f)
            if(p==1f)assertEquals(h,t.top+t.height,0.001f)
        }
    }
}
