package com.smartcard.ai.ui.screens.scan

import android.graphics.Bitmap
import android.graphics.Matrix
import android.net.Uri
import androidx.compose.runtime.*
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartcard.ai.ocr.OcrEngine
import com.smartcard.ai.ocr.OcrProcessResult
import kotlinx.coroutines.*
import java.io.File
import kotlin.math.roundToInt

internal data class Crop(val left: Float = 0f, val top: Float = 0f, val right: Float = 1f, val bottom: Float = 1f) {
    fun rotated() = Crop(1f - bottom, left, 1f - top, right)
}

internal data class Photo(val original: Bitmap, val turns: Int = 0, val crop: Crop = Crop(),
    val beforeStraightening: Bitmap? = null) {
    fun rotate() = copy(turns = (turns + 1) % 4, crop = crop.rotated())

    fun render(): Bitmap {
        val bounds = (turns until 4).fold(crop) { area, _ -> area.rotated() }
        val x = (bounds.left * original.width).roundToInt().coerceIn(0, original.width - 1)
        val y = (bounds.top * original.height).roundToInt().coerceIn(0, original.height - 1)
        val w = (bounds.right * original.width).roundToInt().coerceIn(x + 1, original.width) - x
        val h = (bounds.bottom * original.height).roundToInt().coerceIn(y + 1, original.height) - y
        return Bitmap.createBitmap(original, x, y, w, h, Matrix().apply { postRotate(turns * 90f) }, true)
    }
}

class ScanViewModel(private val engine: OcrEngine) : ViewModel() {
    internal var front by mutableStateOf<Photo?>(null)
    internal var back by mutableStateOf<Photo?>(null)
    internal var reverse by mutableStateOf(false)
    internal var cameraOpen by mutableStateOf(true)
    internal var auto by mutableStateOf(true)
    internal var busy by mutableStateOf<String?>(null)
    internal var error by mutableStateOf<String?>(null)
    internal var result by mutableStateOf<OcrProcessResult?>(null)
    internal var current: Photo?
        get() = if (reverse) back else front
        set(value) { if (reverse) back = value else front = value }

    internal fun cancelCamera(): Boolean {
        if (front == null) return false
        if (back == null) reverse = false
        cameraOpen = false
        return true
    }

    private var place: Deferred<String>? = null

    internal fun load(context: android.content.Context, uri: Uri, crop: Crop = Crop(), temporary: File? = null,
        outline: CardOutline? = null) {
        if (temporary == null && uri.scheme != "content") { error = "Choose a gallery photo."; return }
        busy = "Opening photo…"
        val app = context.applicationContext
        val lookup = if (reverse) null else viewModelScope.async {
            CaptureLocation.lookup(app, if (temporary == null) uri else null)
        }
        viewModelScope.launch {
            try {
                val source = engine.imageProcessor.load(uri)
                val card = withContext(Dispatchers.Default) { outline?.straighten(source) }
                current = if (card == null) Photo(source, crop = crop) else Photo(card, beforeStraightening = source)
                if (lookup != null) {
                    place?.cancel()
                    place = lookup
                }
                cameraOpen = false
            } catch (e: Exception) {
                lookup?.cancel()
                if (e is CancellationException) throw e
                error = "Couldn’t open that photo. Try again."
                auto = false
            } finally {
                temporary?.delete()
                busy = null
            }
        }
    }

    internal fun review() {
        val first = front ?: return
        if (busy != null) return
        busy = "Reading your card…"
        viewModelScope.launch {
            try {
                val reading = withContext(Dispatchers.Default) { engine.processCard(first.render(), back?.render()) }
                if (place?.isActive == true) busy = "Finding capture location…"
                result = reading.copy(capturePlace = withTimeoutOrNull(8500) { place?.await() }.orEmpty())
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                error = "Couldn’t read the photo. Adjust the crop or retake it."
            } finally {
                busy = null
            }
        }
    }
}
