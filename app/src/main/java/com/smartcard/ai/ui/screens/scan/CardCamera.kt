package com.smartcard.ai.ui.screens.scan

import android.os.SystemClock
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import java.util.concurrent.Executors

internal data class Framing(val hint: SteadyCardDetector.Hint, val crop: Crop?, val progress: Float,
    val outline: CardOutline?)

/** CameraX gives all three use cases the same visible crop, including on tall phones. */
@Composable
internal fun CardCamera(
    modifier: Modifier, guide: Crop, tall: Crop, auto: Boolean, torch: Boolean,
    onReady: (ImageCapture?) -> Unit, onHint: (Framing) -> Unit,
    onError: () -> Unit
) {
    val owner = LocalLifecycleOwner.current
    var view by remember { mutableStateOf<PreviewView?>(null) }
    var camera by remember { mutableStateOf<Camera?>(null) }
    val hint by rememberUpdatedState(onHint)
    val ready by rememberUpdatedState(onReady)
    val failure by rememberUpdatedState(onError)
    AndroidView(modifier = modifier, factory = { context ->
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
            view = this
        }
    })
    LaunchedEffect(camera, torch) { camera?.cameraControl?.enableTorch(torch) }
    val previewView = view ?: return
    DisposableEffect(owner, previewView, guide, tall, auto) {
        val main = ContextCompat.getMainExecutor(previewView.context)
        val executor = Executors.newSingleThreadExecutor()
        val future = ProcessCameraProvider.getInstance(previewView.context)
        var provider: ProcessCameraProvider? = null
        var active = true
        val preview = Preview.Builder().build()
        val capture = ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build()
        val analysis = ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
        var wideDetector = SteadyCardDetector()
        var tallDetector = SteadyCardDetector()
        var preferTall = false
        val pixels = IntArray(SteadyCardDetector.W * SteadyCardDetector.H)
        fun track(frame: ImageProxy, vertical: Boolean, now: Long): Framing {
            val detector = if (vertical) tallDetector else wideDetector
            val area = if (vertical) tall else guide
            sample(frame, area, vertical, pixels)
            val state = detector.update(pixels, now)
            return Framing(state, detector.bounds?.toPreview(area, vertical), detector.progress,
                detector.outline?.toPreview(area, vertical))
        }
        val resumed = java.util.concurrent.atomic.AtomicBoolean(false)
        val observer = androidx.lifecycle.LifecycleEventObserver { _, _ ->
            resumed.set(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
        }
        owner.lifecycle.addObserver(observer)
        var last = 0L
        val bind = Runnable {
            if (!active) return@Runnable
            try {
                val viewport = requireNotNull(previewView.viewPort)
                val source = future.get()
                provider = source
                val rotation = previewView.display.rotation
                preview.targetRotation = rotation
                capture.targetRotation = rotation
                analysis.targetRotation = rotation
                preview.setSurfaceProvider(previewView.surfaceProvider)
                val group = UseCaseGroup.Builder().setViewPort(viewport).addUseCase(preview).addUseCase(capture)
                if (auto) {
                    analysis.setAnalyzer(executor) { frame ->
                        try {
                            val now = SystemClock.elapsedRealtime()
                            if (resumed.get() && now - last >= 80) {
                                if (now - last > 500) {
                                    wideDetector = SteadyCardDetector()
                                    tallDetector = SteadyCardDetector()
                                }
                                last = now
                                val first = track(frame, preferTall, now)
                                val framing = if (first.hint != SteadyCardDetector.Hint.ALIGN) first else {
                                    val other = track(frame, !preferTall, now)
                                    if (other.hint != SteadyCardDetector.Hint.ALIGN) preferTall = !preferTall
                                    other
                                }
                                main.execute { if (active && resumed.get()) hint(framing) }
                            }
                        } finally {
                            frame.close()
                        }
                    }
                    group.addUseCase(analysis)
                }
                camera = source.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, group.build())
                ready(capture)
            } catch (_: Exception) {
                failure()
            }
        }
        future.addListener({ if (active) previewView.post(bind) }, main)
        onDispose {
            active = false
            owner.lifecycle.removeObserver(observer)
            previewView.removeCallbacks(bind)
            analysis.clearAnalyzer()
            provider?.unbind(preview, capture, analysis)
            executor.shutdown()
            ready(null)
            camera = null
        }
    }
}

private fun sample(frame: ImageProxy, guide: Crop, transpose: Boolean, pixels: IntArray) {
    val plane = frame.planes[0]
    val bytes = plane.buffer
    val rect = frame.cropRect
    val rotation = frame.imageInfo.rotationDegrees
    val w = SteadyCardDetector.W
    val h = SteadyCardDetector.H
    val margin = SteadyCardDetector.MARGIN
    for (i in pixels.indices) {
        val a = (i % w - margin).toFloat() / (w - margin * 2)
        val b = (i / w - margin).toFloat() / (h - margin * 2)
        val x = guide.left + (if (transpose) b else a) * (guide.right - guide.left)
        val y = guide.top + (if (transpose) a else b) * (guide.bottom - guide.top)
        val u = when (rotation) { 90 -> y; 180 -> 1f - x; 270 -> 1f - y; else -> x }
        val v = when (rotation) { 90 -> 1f - x; 180 -> 1f - y; 270 -> x; else -> y }
        val col = rect.left + (u * rect.width()).toInt().coerceIn(0, rect.width() - 1)
        val row = rect.top + (v * rect.height()).toInt().coerceIn(0, rect.height() - 1)
        pixels[i] = bytes.get(row * plane.rowStride + col * plane.pixelStride).toInt() and 255
    }
}



internal fun Crop.toPreview(guide: Crop, transpose: Boolean): Crop {
    val margin = SteadyCardDetector.MARGIN
    fun normalized(fraction: Float, length: Int) = (fraction * length - margin) / (length - 2 * margin)
    fun x(value: Float) = (guide.left + (guide.right - guide.left) *
        normalized(value, if (transpose) SteadyCardDetector.H else SteadyCardDetector.W)).coerceIn(0f, 1f)
    fun y(value: Float) = (guide.top + (guide.bottom - guide.top) *
        normalized(value, if (transpose) SteadyCardDetector.W else SteadyCardDetector.H)).coerceIn(0f, 1f)
    return if (transpose) Crop(x(top), y(left), x(bottom), y(right))
        else Crop(x(left), y(top), x(right), y(bottom))
}
