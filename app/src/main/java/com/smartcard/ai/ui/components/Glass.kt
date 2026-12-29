package com.smartcard.ai.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
internal fun Modifier.glass(radius: Dp, overlay: Boolean = false): Modifier {
    val colors = MaterialTheme.colorScheme
    val dark = overlay || colors.surface.luminance() < .5f
    val shape = RoundedCornerShape(radius)
    val fill = when {
        overlay -> listOf(Color(0xD126424F), Color(0xBF061620), Color(0xD00D3236))
        dark -> listOf(Color(0xCA284448), colors.surface.copy(alpha = .82f))
        else -> listOf(Color(0xF5FFFFFF), Color(0x99F3FFFF))
    }
    val rim = listOf(Color.White.copy(alpha = if (dark) .48f else .98f),
        Color.White.copy(alpha = .10f), colors.primary.copy(alpha = .25f))
    return background(Brush.linearGradient(fill), shape)
        .border(1.dp, Brush.linearGradient(rim), shape)
}

@Composable
internal fun Modifier.lagoon(): Modifier {
    val colors = MaterialTheme.colorScheme
    return background(Brush.linearGradient(listOf(colors.primaryContainer, colors.background,
        colors.secondaryContainer.copy(alpha = .55f))))
}
