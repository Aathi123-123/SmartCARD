package com.smartcard.ai.ui.screens.scan

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/** Values are fractions of the displayed photo, independent of density and letterboxing. */
internal data class CropDrag(val start: Crop, val horizontal: Int, val vertical: Int) {
    fun move(dx: Float, dy: Float): Crop = with(start) {
        if (horizontal == 0 && vertical == 0) {
            val x = dx.coerceIn(-left, 1f - right)
            val y = dy.coerceIn(-top, 1f - bottom)
            return Crop(left + x, top + y, right + x, bottom + y)
        }
        Crop(
            if (horizontal < 0) (left + dx).coerceIn(0f, (right - .1f).coerceAtLeast(0f)) else left,
            if (vertical < 0) (top + dy).coerceIn(0f, (bottom - .1f).coerceAtLeast(0f)) else top,
            if (horizontal > 0) (right + dx).coerceIn((left + .1f).coerceAtMost(1f), 1f) else right,
            if (vertical > 0) (bottom + dy).coerceIn((top + .1f).coerceAtMost(1f), 1f) else bottom
        )
    }

    companion object {
        fun hit(crop: Crop, x: Float, y: Float, tx: Float, ty: Float): CropDrag? {
            if (x !in crop.left - tx..crop.right + tx || y !in crop.top - ty..crop.bottom + ty) return null
            fun axis(p: Float, low: Float, high: Float, tolerance: Float): Int {
                val radius = minOf(tolerance, (high - low) * .32f)
                return when {
                    abs(p - low) <= radius -> -1
                    abs(p - high) <= radius -> 1
                    else -> 0
                }
            }
            return CropDrag(crop, axis(x, crop.left, crop.right, tx), axis(y, crop.top, crop.bottom, ty))
        }
    }
}

@Composable
internal fun CropFrame(image: ImageBitmap, crop: Crop, label: String, change: (Crop) -> Unit) {
    val current by rememberUpdatedState(crop)
    val update by rememberUpdatedState(change)
    var dragging by remember(image) { mutableStateOf(false) }
    val grid by animateFloatAsState(if (dragging) .9f else .32f, label = "Crop guides")
    Image(image, label, Modifier.aspectRatio(image.width.toFloat() / image.height)
        .semantics {
            customActions = listOf(
                CustomAccessibilityAction("Tighten crop") {
                    val next = CropDrag(crop, -1, -1).move(.025f, .025f)
                    change(CropDrag(next, 1, 1).move(-.025f, -.025f)); true
                },
                CustomAccessibilityAction("Expand crop") {
                    val next = CropDrag(crop, -1, -1).move(-.025f, -.025f)
                    change(CropDrag(next, 1, 1).move(.025f, .025f)); true
                },
                CustomAccessibilityAction("Use full photo") { change(Crop()); true }
            )
        }
        .pointerInput(image) {
            awaitEachGesture {
                val down = awaitFirstDown()
                val width = size.width.toFloat()
                val height = size.height.toFloat()
                val radius = 26.dp.toPx()
                val drag = CropDrag.hit(current, down.position.x / width, down.position.y / height,
                    radius / width, radius / height) ?: return@awaitEachGesture
                down.consume()
                dragging = true
                try {
                    while (true) {
                        val point = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!point.pressed) break
                        point.consume()
                        val delta = point.position - down.position
                        update(drag.move(delta.x / width, delta.y / height))
                    }
                } finally {
                    dragging = false
                }
            }
        }
        .drawWithContent {
            val l = crop.left * size.width
            val r = crop.right * size.width
            val t = crop.top * size.height
            val b = crop.bottom * size.height
            clipRect(l, t, r, b) { this@drawWithContent.drawContent() }
            val mint = Color(0xFF74E3CF)
            for (i in 1..2) {
                val x = l + (r - l) * i / 3
                val y = t + (b - t) * i / 3
                drawLine(Color.White.copy(alpha = grid), Offset(x, t), Offset(x, b), 1.dp.toPx())
                drawLine(Color.White.copy(alpha = grid), Offset(l, y), Offset(r, y), 1.dp.toPx())
            }
            drawRect(Color.Black.copy(alpha = .55f), Offset(l, t), Size(r - l, b - t), style = Stroke(3.dp.toPx()))
            drawRect(mint, Offset(l, t), Size(r - l, b - t), style = Stroke(1.5.dp.toPx()))
            val arm = minOf(18.dp.toPx(), (b - t) / 4, (r - l) / 4)
            for (x in listOf(l,r)) for (y in listOf(t,b)) {
                val corner = Offset(x, y)
                val dx = if (x == l) arm else -arm
                val dy = if (y == t) arm else -arm
                drawLine(Color.White, corner, Offset(x + dx, y), 4.dp.toPx(), StrokeCap.Round)
                drawLine(Color.White, corner, Offset(x, y + dy), 4.dp.toPx(), StrokeCap.Round)
                drawCircle(Color(0xFF003E39), 6.dp.toPx(), corner)
                drawCircle(mint, 4.dp.toPx(), corner)
            }
        })
}
