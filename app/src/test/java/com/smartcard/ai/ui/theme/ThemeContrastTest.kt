package com.smartcard.ai.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeContrastTest {
    private fun checkPair(text: Color, background: Color) {
        val a = text.luminance()
        val b = background.luminance()
        val ratio = (maxOf(a, b) + 0.05f) / (minOf(a, b) + 0.05f)
        assertTrue("Insufficient contrast ($ratio) for $text on $background", ratio >= 4.5f)
    }

    @Test fun textOnSurfacesAndControls() {
        for (scheme in listOf(Lagoon, Midnight)) with(scheme) {
            checkPair(onPrimary, primary)
            checkPair(onSecondary, secondary)
            checkPair(onTertiary, tertiary)
            checkPair(onPrimaryContainer, primaryContainer)
            checkPair(onSecondaryContainer, secondaryContainer)
            checkPair(onTertiaryContainer, tertiaryContainer)
            checkPair(onBackground, background)
            checkPair(onSurface, surface)
            checkPair(onSurfaceVariant, surfaceVariant)
            for (foreground in listOf(primary, secondary, tertiary, onSurfaceVariant)) {
                checkPair(foreground, surface)
                checkPair(foreground, background)
            }
        }
    }
}
