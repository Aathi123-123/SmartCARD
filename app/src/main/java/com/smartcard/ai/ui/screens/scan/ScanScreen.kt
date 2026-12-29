package com.smartcard.ai.ui.screens.scan

import android.Manifest
import androidx.compose.animation.*
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import com.smartcard.ai.ui.components.glass
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.LinearEasing
import com.smartcard.ai.ui.components.labelChange
import com.smartcard.ai.ui.components.MotionLabel
import com.smartcard.ai.ui.components.LocationOptIn
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.smartcard.ai.ocr.OcrProcessResult
import java.io.File

@Composable
fun ScanScreen(
    viewModel: ScanViewModel,
    isQuickScan: Boolean,
    onCardProcessed: (OcrProcessResult, Boolean) -> Unit,
    onNavigateBack: () -> Unit
) {
    val vm = viewModel
    val context = LocalContext.current
    var discard by remember { mutableStateOf(false) }
    fun goBack() {
        if (vm.busy != null) return
        if (vm.cameraOpen) {
            if (!vm.cancelCamera()) onNavigateBack()
        } else discard = true
    }
    BackHandler { goBack() }
    LaunchedEffect(vm.result) {
        vm.result?.let {
            vm.result = null
            onCardProcessed(it, isQuickScan)
        }
    }
    LaunchedEffect(vm.error) {
        vm.error?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            vm.error = null
        }
    }
    if (discard) AlertDialog(
        onDismissRequest = { discard = false },
        title = { Text("Discard this scan?") },
        text = { Text("Your unsaved photos and edits will be lost.") },
        confirmButton = { TextButton(onClick = onNavigateBack) { Text("Discard") } },
        dismissButton = { TextButton(onClick = { discard = false }) { Text("Keep editing") } }
    )
    if (vm.busy != null) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator()
            Spacer(Modifier.height(16.dp))
            MotionLabel(vm.busy.orEmpty())
        }
    } else if (vm.cameraOpen) {
        CaptureScreen(vm, isQuickScan, ::goBack)
    } else {
        PhotoEditor(vm, ::goBack)
    }
}

@Composable
private fun CaptureScreen(vm: ScanViewModel, batch: Boolean, goBack: () -> Unit) {
    val context = LocalContext.current
    var permission by remember { mutableStateOf(ContextCompat.checkSelfPermission(context,
        Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    var picking by remember { mutableStateOf(false) }
    var taking by remember { mutableStateOf(false) }
    var capture by remember { mutableStateOf<ImageCapture?>(null) }
    var torch by remember { mutableStateOf(false) }
    var framing by remember { mutableStateOf<Framing?>(null) }
    var failed by remember { mutableStateOf(false) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permission = it }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) {
        picking = false
        it?.let { uri -> vm.load(context, uri) }
    }
    LaunchedEffect(Unit) { if (!permission) request.launch(Manifest.permission.CAMERA) }
    BackHandler(enabled = taking) {}
    val side = if (vm.reverse) "Back" else "Front"
    if (!permission || failed) {
        Column(Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)) {
            Text("$side photo", style = MaterialTheme.typography.headlineSmall)
            Text(if (failed) "Camera unavailable. Try again or choose a photo."
                else "Allow camera access or choose an existing card photo.")
            Button(onClick = { if (permission) failed = false else request.launch(Manifest.permission.CAMERA) }) {
                Text(if (permission) "Try again" else "Allow camera access")
            }
            OutlinedButton(onClick = { gallery.launch("image/*") }) { Text("Choose from gallery") }
            TextButton(onClick = goBack) { Text("Go back") }
        }
        return
    }

    var offerTags by remember { mutableStateOf(!CaptureLocation.asked(context)) }
    if (offerTags && !vm.reverse) {
        LocationOptIn(firstScan = true) { offerTags = false }
        return
    }
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
        val width = minOf(maxWidth * 0.82f, maxHeight * 0.69f)
        val height = width / 1.65f
        val dx = (width / maxWidth) / 2
        val dy = (height / maxHeight) / 2
        val guide = Crop(0.5f - dx, 0.5f - dy, 0.5f + dx, 0.5f + dy)
        val halfTallWidth = height / maxWidth / 2
        val halfTallHeight = width / maxHeight / 2
        val tall = Crop(.5f - halfTallWidth, .5f - halfTallHeight, .5f + halfTallWidth, .5f + halfTallHeight)
        fun shoot(crop: Crop, outline: CardOutline?) {
            val camera = capture ?: return
            if (taking || picking || vm.busy != null) return
            taking = true
            val file = File(context.cacheDir, "scan_" + System.nanoTime() + ".jpg")
            camera.takePicture(ImageCapture.OutputFileOptions.Builder(file).build(),
                ContextCompat.getMainExecutor(context), object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(result: ImageCapture.OutputFileResults) {
                        vm.load(context, Uri.fromFile(file), crop, file, outline)
                    }
                    override fun onError(exception: ImageCaptureException) {
                        file.delete()
                        taking = false
                        vm.auto = false
                        vm.error = "Capture failed. Try the shutter or gallery."
                    }
                })
        }
        if (!picking) CardCamera(Modifier.fillMaxSize(), guide, tall, vm.auto, torch,
            onReady = { capture = it },
            onHint = {
                if (!taking) framing = it
                if (it.hint == SteadyCardDetector.Hint.CAPTURE && vm.auto && it.crop != null) shoot(it.crop, it.outline)
            },
            onError = {
                if (vm.auto) {
                    vm.auto = false
                    vm.error = "Auto capture unavailable. Use the shutter."
                } else failed = true
            })
        val detected = framing?.crop?.takeIf { vm.auto }
        // Keep the aiming reticle independent of noisy edge estimates. Only the
        // shutter shows acquisition progress. The photo still uses the fitted edges.
        val holding = detected != null && (framing?.progress ?: 0f) > 0f
        val stroke = Color(0xFF74E3CF)
        var portraitGuide by remember { mutableStateOf(false) }
        val target = if (portraitGuide) tall else guide
        Row(Modifier.align(Alignment.TopCenter).fillMaxWidth().statusBarsPadding().padding(12.dp)
            .glass(28.dp, overlay = true).padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            IconButton(enabled = !taking, onClick = goBack) { Icon(Icons.Default.ArrowBack, "Go back", tint = Color.White) }
            Text(if (batch) "Batch · $side" else "$side photo", color = Color.White)
            IconButton(enabled = !taking, onClick = { portraitGuide = !portraitGuide }) {
                Icon(Icons.Default.ScreenRotation, "Rotate card guide", tint = Color.White)
            }
            IconButton(enabled = !taking, onClick = { torch = !torch }) {
                Icon(if (torch) Icons.Default.FlashOn else Icons.Default.FlashOff,
                    if (torch) "Turn flash off" else "Turn flash on", tint = Color.White)
            }
        }
        Canvas(Modifier.fillMaxSize()) {
            val origin = Offset(target.left * size.width, target.top * size.height)
            val area = Size((target.right - target.left) * size.width, (target.bottom - target.top) * size.height)
            val radius = CornerRadius(12.dp.toPx())
            drawRoundRect(Color.Black.copy(alpha = .3f), origin, area, radius, Stroke(4.dp.toPx()))
            drawRoundRect(stroke, origin, area, radius, Stroke(2.5.dp.toPx()))
        }
        Column(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(12.dp)
            .glass(22.dp, overlay = true).padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            val guidance = when {
                taking -> "Taking photo…"
                !vm.auto -> "Tap the shutter when ready"
                holding -> "Hold steady…"
                vm.reverse -> "Flip the card and align all four edges"
                else -> "Center the card with all edges visible"
            }
            AnimatedContent(guidance, transitionSpec = { labelChange() }, label = "Camera guidance") { message ->
                Text(message, color = Color.White, style = MaterialTheme.typography.bodyMedium)
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly) {
                IconButton(enabled = !taking, onClick = { framing = null; picking = true; gallery.launch("image/*") }) {
                    Icon(Icons.Default.PhotoLibrary, "Choose from gallery", tint = Color.White)
                }
                IconButton(onClick = { shoot(detected ?: Crop(), framing?.outline?.takeIf { detected != null }) }, enabled = capture != null && !taking,
                    modifier = Modifier.size(70.dp).semantics { contentDescription = "Take a card photo" }) {
                    val progress by animateFloatAsState(if (taking) 1f else framing?.progress ?: 0f,
                        tween(110, easing = LinearEasing), label = "Stable frame duration")
                    if (vm.auto) CircularProgressIndicator(progress = { progress },
                        modifier = Modifier.size(68.dp), color = stroke, trackColor = Color.White.copy(alpha = .20f), strokeWidth = 3.dp)
                    Box(Modifier.size(60.dp).border(3.dp, Color.White, CircleShape)
                        .padding(6.dp).background(Color.White, CircleShape))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Switch(vm.auto, enabled = !taking, onCheckedChange = { vm.auto = it; framing = null },
                        modifier = Modifier.semantics { contentDescription = "Automatic capture" })
                    Text("Auto", color = Color.White, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
