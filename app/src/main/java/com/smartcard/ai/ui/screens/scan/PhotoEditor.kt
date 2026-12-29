package com.smartcard.ai.ui.screens.scan

import android.graphics.Bitmap
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import com.smartcard.ai.ui.components.labelChange
import android.graphics.Matrix
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun PhotoEditor(vm: ScanViewModel, close: () -> Unit) {
    val photo = vm.current ?: return
    val crop = photo.crop
    var preview by remember(photo.original) { mutableStateOf(photo.beforeStraightening != null || crop != Crop()) }
    val canvasHeight = (LocalConfiguration.current.screenHeightDp * .47f).dp.coerceIn(224.dp, 520.dp)
    val image = remember(photo.original, photo.turns) {
        val source = photo.original
        val scale = minOf(1f, 1000f / maxOf(source.width, source.height))
        val transform = Matrix().apply { setScale(scale, scale); postRotate(90f * photo.turns) }
        Bitmap.createBitmap(source, 0, 0, source.width, source.height, transform, true)
    }
    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Edit photo") },
                navigationIcon = { IconButton(onClick = close) { Icon(Icons.Default.Close, "Discard scan") } },
                actions = { TextButton(onClick = { preview = false; vm.current = Photo(photo.beforeStraightening ?: photo.original) }) { Text("Reset") } })
        },
        bottomBar = {
            Surface {
                Button(onClick = vm::review, modifier = Modifier.fillMaxWidth().padding(16.dp).heightIn(min = 50.dp)) {
                    AnimatedContent(vm.back != null, transitionSpec = { labelChange() }, label = "Photo count") { both ->
                        Text(if (both) "Review both sides" else "Review one side")
                    }
                }
            }
        }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(selected = !vm.reverse, onClick = { vm.reverse = false }, label = { Text("Front") })
                if (vm.back == null) {
                    OutlinedButton(onClick = { vm.reverse = true; vm.cameraOpen = true }) {
                        Icon(Icons.Default.Add, null)
                        Text("Add back")
                    }
                } else {
                    FilterChip(selected = vm.reverse, onClick = { vm.reverse = true }, label = { Text("Back") })
                }
            }
            val bitmap = remember(image) { image.asImageBitmap() }
            val side = if (vm.reverse) "Back photo" else "Front photo"
            Box(Modifier.fillMaxWidth().animateContentSize(tween(240)), contentAlignment = Alignment.Center) {
                key(photo.original, photo.turns, preview) {
                    Box(Modifier.photoEntrance(vm.reverse), contentAlignment = Alignment.Center) {
                        if (preview) {
                            val result = remember(photo) { photo.render().asImageBitmap() }
                            Image(result, "Cropped $side", modifier = Modifier.heightIn(max = canvasHeight)
                                .aspectRatio(result.width.toFloat() / result.height))
                        } else {
                            Box(Modifier.fillMaxWidth().height(canvasHeight).background(Color(0xFF081820), RoundedCornerShape(18.dp))
                                .padding(14.dp), contentAlignment = Alignment.Center) {
                                CropFrame(bitmap, crop, side) { changed -> vm.current = photo.copy(crop = changed) }
                            }
                        }
                    }
                }
            }
            Text(if (preview) "This is the photo that will be saved." else
                "Drag corners or edges to crop. Drag inside to move.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                FilledTonalButton(onClick = { preview = !preview }, contentPadding = PaddingValues(horizontal = 12.dp)) {
                    Icon(if (preview) Icons.Default.Crop else Icons.Default.Check, null)
                    Text(if (preview) " Crop" else " Apply crop")
                }
                TextButton(onClick = { vm.current = photo.rotate() }) {
                    Icon(Icons.Default.RotateRight, null)
                    Text(" Rotate")
                }
                TextButton(onClick = { vm.cameraOpen = true }) {
                    Icon(Icons.Default.CameraAlt, null)
                    Text(" Retake")
                }
            }
            com.smartcard.ai.ui.components.LanguagePicker()
            AnimatedVisibility(vm.reverse, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                TextButton(onClick = { vm.reverse = false; vm.back = null }) {
                    Text("Remove back photo", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun Modifier.photoEntrance(reverse: Boolean): Modifier {
    val phase = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(Unit) { phase.animateTo(1f, tween(220)) }
    return graphicsLayer {
        alpha = phase.value
        translationX = (1f - phase.value) * (if (reverse) 12.dp else (-12).dp).toPx()
    }
}
