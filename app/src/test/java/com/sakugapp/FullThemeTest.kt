// SPDX-License-Identifier: GPL-3.0-only
package com.sakugapp

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.sakugapp.data.AppSettings
import com.sakugapp.data.AppTheme
import com.sakugapp.ui.appColors
import com.sakugapp.ui.artistColor
import com.sakugapp.ui.copyrightColor
import org.junit.Assert.*
import org.junit.Test

class FullThemeTest {
    private fun contrast(a: Color, b: Color): Float {
        val x = a.luminance()
        val y = b.luminance()
        return (maxOf(x, y) + .05f) / (minOf(x, y) + .05f)
    }

    @Test fun threeThemesUseTheirOwnBackgroundsAndReadableText() {
        val backgrounds = mapOf(
            AppTheme.FRAME to Color(0xFF111111),
            AppTheme.MIST to Color(0xFFF7F8F6),
            AppTheme.CUT to Color(0xFFF4EFE5),
        )
        for ((theme, background) in backgrounds) {
            val colors = appColors(theme)
            assertEquals(background, colors.background)
            val pairs = listOf(
                colors.onBackground to colors.background,
                colors.onSurface to colors.surface,
                colors.onSurfaceVariant to colors.surfaceContainerHigh,
                colors.primary to colors.surface,
                colors.onPrimary to colors.primary,
                colors.onPrimaryContainer to colors.primaryContainer,
                colors.onSecondary to colors.secondary,
                colors.onSecondaryContainer to colors.secondaryContainer,
                colors.onTertiaryContainer to colors.tertiaryContainer,
                colors.onErrorContainer to colors.errorContainer,
                colors.inversePrimary to colors.inverseSurface,
                artistColor(theme.isLight) to colors.surface,
                copyrightColor(theme.isLight) to colors.surface,
            )
            for ((text, surface) in pairs) {
                assertTrue("$theme text contrast ${contrast(text, surface)}", contrast(text, surface) >= 4.5f)
            }
        }
    }

    @Test fun mistIsDefaultAndFixedPlaybackDefaultsAreIndependent() {
        val settings = AppSettings()
        assertEquals(AppTheme.MIST, settings.theme)
        assertTrue(settings.gestures && settings.screenshot && settings.loop && settings.muted && settings.mobilePreview)
        assertFalse(settings.wifiImages)
    }
}
