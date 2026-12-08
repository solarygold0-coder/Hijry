package com.taqwim.ummalqura

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.taqwim.ummalqura.ui.designColors
import com.taqwim.ummalqura.ui.ContrastColors
import androidx.compose.ui.graphics.lerp
import org.junit.Assert.*
import org.junit.Test

class ThemeContrastTest {
    @Test fun themeChoicesAndSavedThemeUpgradesRemainStable() {
        assertEquals(6,DesignTheme.entries.size)
        assertEquals(6,DesignTheme.entries.map {it.id}.distinct().size)
        for(theme in DesignTheme.entries)assertEquals(theme,DesignTheme.fromId(theme.id))
        assertEquals(DesignTheme.ROYAL,DesignTheme.fromId(null))
        assertEquals(DesignTheme.MINIMAL,DesignTheme.fromId("paper"))
        assertEquals(DesignTheme.LAVENDER,DesignTheme.fromId("aurora"))
    }

    private fun ratio(fg: Color,bg: Color): Double {
        val a=fg.compositeOver(bg).luminance().toDouble();val b=bg.luminance().toDouble()
        return (maxOf(a,b)+0.05)/(minOf(a,b)+0.05)
    }
    @Test fun enabledTextAcrossAllFiveLightAndDarkSchemes() {
        val failures=mutableListOf<String>()
        for(theme in DesignTheme.entries)for(dark in listOf(false,true)) {
            val c=designColors(theme,dark)
            val pairs=listOf("body" to (c.onSurface to c.surface),"muted" to (c.onSurfaceVariant to c.surfaceVariant),
                "button" to (c.onPrimary to c.primary),"secondaryButton" to (c.onSecondary to c.secondary),
                "accentButton" to (c.onTertiary to c.tertiary),"selected" to (c.onPrimaryContainer to c.primaryContainer),
                "secondarySelected" to (c.onSecondaryContainer to c.secondaryContainer),
                "tertiarySelected" to (c.onTertiaryContainer to c.tertiaryContainer),
                "link" to (c.primary to c.surface),"linkOnCard" to (c.primary to c.surfaceVariant),
                "pickerSelected" to (c.onPrimaryContainer to c.primaryContainer.copy(alpha=0.65f).compositeOver(c.surface)))
            for((name,pair) in pairs) {
                val contrast=ratio(pair.first,pair.second)
                if(contrast<4.5)failures.add("${theme.id}/$dark/$name=$contrast")
            }
        }
        assertTrue(failures.joinToString("\n"),failures.isEmpty())
    }
    @Test fun activeControlOutlinesStayVisibleOnTheirSurfaces() {
        val failures=mutableListOf<String>()
        for(theme in DesignTheme.entries)for(dark in listOf(false,true)) {
            val c=designColors(theme,dark)
            for(bg in listOf(c.surface,c.surfaceVariant,c.primaryContainer)) {
                val contrast=ratio(c.outlineVariant,bg)
                if(contrast<3.0)failures.add("${theme.id}/$dark/outline=$contrast")
            }
        }
        assertTrue(failures.joinToString("\n"),failures.isEmpty())
    }
    @Test fun translucentCardsResolveToOpaqueReadablePairs() {
        for(theme in DesignTheme.entries)for(dark in listOf(false,true)) {
            val c=designColors(theme,dark)
            for(fill in listOf(c.surface,c.surfaceVariant.copy(alpha=0.55f),c.primaryContainer.copy(alpha=0.35f),c.primaryContainer,c.surfaceContainerLow,c.surface.copy(alpha=0.85f))) {
                val bg=ContrastColors.cardBackground(c,fill)
                val fg=ContrastColors.cardContent(c,bg)
                assertEquals(1f,bg.alpha,0f)
                assertEquals(1f,fg.alpha,0f)
                assertTrue("${theme.id}/$dark/card",ratio(fg,bg)>=4.5)
            }
        }
    }
    @Test fun calendarHeaderAndGlassCardStayReadable() {
        for(theme in DesignTheme.entries)for(dark in listOf(false,true)) {
            val c=designColors(theme,dark)
            assertTrue("${theme.id}/$dark/header",ratio(c.primary,c.background)>=4.5)
            if(theme==DesignTheme.LAVENDER)for(step in 0..10) {
                val bg=lerp(c.surface,c.primaryContainer,step/10f)
                assertTrue("${theme.id}/$dark/glass",ratio(c.onSurface,bg)>=4.5)
            }
        }
    }
    @Test fun selectedNavigationAndWheelBordersHaveVisibleContrast() {
        for(theme in DesignTheme.entries)for(dark in listOf(false,true)) {
            val c=designColors(theme,dark)
            for(bg in listOf(c.surface,c.surfaceVariant,c.primaryContainer.copy(alpha=0.65f).compositeOver(c.surface)))
                assertTrue("${theme.id}/$dark/selection",ratio(c.primary,bg)>=3.0)
            assertTrue(ratio(c.onPrimary,c.primary)>=4.5)
        }
    }
    @Test fun inheritedBlackOrTransparentTextCanBeRecoveredForDarkCards() {
        for(dark in listOf(false,true)) {
            val c=designColors(DesignTheme.LAVENDER,dark)
            val incorrect=if(dark)Color.Black else Color.White
            assertTrue(ratio(incorrect,c.surface)<4.5)
            val recovered=ContrastColors.readable(incorrect.copy(alpha=0.5f),listOf(c.surface))
            assertTrue(ratio(recovered,c.surface)>=4.5)
        }
    }
    @Test fun bodyAndEventTextReachHigherContrastInEveryTheme() {
        for(theme in DesignTheme.entries)for(dark in listOf(false,true)) {
            val colors=designColors(theme,dark)
            for(background in listOf(colors.background,colors.surface,colors.primaryContainer)) {
                assertTrue("${theme.id}/$dark/body",ratio(colors.onSurface,background)>=6.99)
                assertTrue("${theme.id}/$dark/link",ratio(colors.primary,background)>=6.99)
            }
        }
    }

}
