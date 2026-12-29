package com.smartcard.ai.ui.components

import android.Manifest
import kotlinx.coroutines.launch
import androidx.core.location.LocationManagerCompat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.smartcard.ai.data.model.CapturePlace
import com.smartcard.ai.ui.screens.scan.CaptureLocation

private const val explanation = "Automatic adds the place where you scan, anywhere in the world. Android may use a network service for place names. Gallery photos use embedded location when available. You can always edit the tag."

@Composable
internal fun LocationOptIn(firstScan: Boolean = false, onDone: () -> Unit = {}) {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(CaptureLocation.enabled(context) && CaptureLocation.permitted(context)) }
    fun finish(allow: Boolean) {
        if (!allow && !firstScan && !enabled) android.widget.Toast.makeText(context, "Allow approximate location in Android app settings to use automatic tags.", android.widget.Toast.LENGTH_LONG).show()
        enabled = allow
        CaptureLocation.setEnabled(context, allow)
        onDone()
    }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { finish(it) }
    fun choose(allow: Boolean) {
        if (allow && !CaptureLocation.permitted(context)) request.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
        else finish(allow)
    }
    if (firstScan) {
        AlertDialog(
            onDismissRequest = { finish(false) },
            icon = { Icon(Icons.Default.LocationOn, null) },
            title = { Text("Add location automatically?") },
            text = { Text("$explanation You can change this in Settings.") },
            confirmButton = { TextButton(onClick = { choose(true) }) { Text("Use automatic") } },
            dismissButton = { TextButton(onClick = { finish(false) }) { Text("Manual only") } }
        )
    } else {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = enabled, onClick = { if (!enabled) choose(true) },
                label = { Text("Automatic") }, leadingIcon = { Icon(Icons.Default.MyLocation, null) })
            FilterChip(selected = !enabled, onClick = { if (enabled) choose(false) },
                label = { Text("Manual") }, leadingIcon = { Icon(Icons.Default.Edit, null) })
        }
        Text(explanation, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun LocationEditor(encoded: String, allowCurrent: Boolean = false, onChange: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    var locating by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    fun locate() {
        val manager = context.getSystemService(android.location.LocationManager::class.java)
        if (manager == null || !LocationManagerCompat.isLocationEnabled(manager)) {
            message = "Turn on Location in Android settings, then try again."
            return
        }
        locating = true
        message = ""
        scope.launch {
            try {
                val result = CaptureLocation.lookup(context.applicationContext, null)
                if (result.isBlank()) message = "Couldn’t find a place. Check your connection and try again."
                else onChange(result)
            } finally {
                locating = false
            }
        }
    }
    var offer by remember { mutableStateOf(false) }
    if (offer) LocationOptIn(firstScan = true) {
        offer = false
        if (CaptureLocation.enabled(context) && CaptureLocation.permitted(context)) locate()
        else message = "Automatic tags need approximate location access."
    }
    Surface(enabled = !locating, onClick = { open = true }, shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth().animateContentSize()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Default.LocationOn, null)
            Column(Modifier.weight(1f)) {
                Text("Capture location", style = MaterialTheme.typography.labelLarge)
                AnimatedContent(encoded, label = "Location update") { value ->
                    Text(CapturePlace.decode(value).label.ifBlank { if (locating) "Finding location…" else "Optional · Tap to edit" },
                        style = MaterialTheme.typography.bodyMedium)
                }
            }
            Icon(Icons.Default.Edit, "Edit capture location")
        }
    }
    if (allowCurrent && encoded.isBlank()) {
        TextButton(enabled = !locating, onClick = {
            if (CaptureLocation.enabled(context) && CaptureLocation.permitted(context)) locate()
            else offer = true
        }) {
            Icon(Icons.Default.MyLocation, null)
            Spacer(Modifier.width(8.dp))
            Text("Use current location")
        }
        if (message.isNotBlank()) Text(message, style = MaterialTheme.typography.bodySmall)
    }
    if (!open) return
    var draft by remember(encoded) { mutableStateOf(CapturePlace.decode(encoded)) }
    AlertDialog(
        onDismissRequest = { open = false },
        title = { Text("Capture location") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Where you took the photo. The address printed on the card stays separate.")
                OutlinedTextField(draft.country, { draft = draft.copy(country = it) },
                    label = { Text("Country") }, singleLine = true)
                OutlinedTextField(draft.state, { draft = draft.copy(state = it) },
                    label = { Text("State, province or region") }, singleLine = true)
                OutlinedTextField(draft.district, { draft = draft.copy(district = it) },
                    label = { Text("District or county") }, singleLine = true)
                OutlinedTextField(draft.city, { draft = draft.copy(city = it) },
                    label = { Text("City or town") }, singleLine = true)
                if (encoded.isNotBlank()) TextButton(onClick = { onChange(""); open = false }) { Text("Remove location") }
            }
        },
        confirmButton = { TextButton(enabled = draft.encode().isNotEmpty(),
            onClick = { onChange(draft.encode()); open = false }) { Text("Apply") } },
        dismissButton = { TextButton(onClick = { open = false }) { Text("Cancel") } }
    )
}
