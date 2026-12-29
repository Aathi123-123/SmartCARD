package com.smartcard.ai.ui.components

import androidx.compose.animation.*
import androidx.compose.runtime.Composable
import androidx.compose.material3.Text

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

internal fun labelChange() = (fadeIn(tween(160, 55)) +
    slideInVertically(tween(210)) { it / 4 }) togetherWith
    (fadeOut(tween(95)) + slideOutVertically(tween(115)) { -it / 5 })

@Composable
internal fun MotionLabel(value: String) {
    AnimatedContent(value, transitionSpec = { labelChange() }, label = "Label change") { Text(it) }
}

// Compose observes the device animation-duration scale, including disabled animations.
internal fun Modifier.reveal(key: Any, index: Int = 0) = composed {
    val progress = remember(key) { Animatable(0f) }
    LaunchedEffect(key) {
        progress.animateTo(1f, tween(220, index.coerceIn(0, 4) * 30, FastOutSlowInEasing))
    }
    graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * 12.dp.toPx()
    }
}
