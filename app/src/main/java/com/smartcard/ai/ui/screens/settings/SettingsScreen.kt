package com.smartcard.ai.ui.screens.settings

import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import com.smartcard.ai.ui.components.reveal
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
import androidx.compose.ui.Modifier
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.vector.ImageVector
import com.smartcard.ai.PinField
import com.smartcard.ai.ui.theme.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel
) {
    val context = LocalContext.current
    val isPinSet by viewModel.isPinSet.collectAsState()
    var policy by remember { mutableStateOf(false) }
    LaunchedEffect(isPinSet) {
        val window = (context as? android.app.Activity)?.window ?: return@LaunchedEffect
        val flag = android.view.WindowManager.LayoutParams.FLAG_SECURE
        if (isPinSet) window.addFlags(flag) else window.clearFlags(flag)
    }
    if (policy) {
        val content = remember { context.assets.open("privacy.txt").bufferedReader().use { it.readText() } }
        AlertDialog(onDismissRequest = { policy = false }, title = { Text("Privacy policy") },
            text = { Text(content, Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = { TextButton(onClick = { policy = false }) { Text("Close") } })
    }
    val isBiometricEnabled by viewModel.isBiometricEnabled.collectAsState()
    val theme = LocalThemeMode.current
    val choose = LocalSetTheme.current
    var showPinDialog by remember { mutableStateOf(false) }
    var removePin by remember { mutableStateOf(false) }
    var showClearDataConfirm by remember { mutableStateOf(false) }
    if (showPinDialog) {
        var current by remember { mutableStateOf("") }
        var pin by remember { mutableStateOf("") }
        var confirm by remember { mutableStateOf("") }
        var error by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text(if (isPinSet) "Change PIN" else "Set a PIN") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (isPinSet) PinField("Current PIN", current) { current = it; error = false }
                    PinField("New 4-digit PIN", pin) { pin = it }
                    PinField("Confirm PIN", confirm) { confirm = it }
                    if (error || (confirm.length == 4 && confirm != pin)) {
                        Text(if (error) "Incorrect current PIN" else "PINs don’t match", color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = pin.length == 4 && pin == confirm && (!isPinSet || current.length == 4),
                    onClick = {
                        if (isPinSet && !viewModel.verifyPin(current)) error = true
                        else {
                            viewModel.setPin(pin)
                            showPinDialog = false
                            Toast.makeText(context, "PIN saved", Toast.LENGTH_SHORT).show()
                        }
                    }
                ) { Text("Save PIN") }
            },
            dismissButton = { TextButton(onClick = { showPinDialog = false }) { Text("Cancel") } }
        )
    }

    if (removePin) {
        var current by remember { mutableStateOf("") }
        var invalid by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { removePin = false },
            title = { Text("Turn off app lock?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Your cards will open without a PIN or biometric check.")
                    PinField("Current PIN", current) {
                        current = it
                        invalid = false
                    }
                    if (invalid) Text("Incorrect PIN", color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = {
                Button(enabled = current.length == 4, onClick = {
                    if (viewModel.verifyPin(current)) {
                        viewModel.clearPin()
                        removePin = false
                    } else invalid = true
                }) { Text("Turn off") }
            },
            dismissButton = { TextButton(onClick = { removePin = false }) { Text("Cancel") } }
        )
    }

    if (showClearDataConfirm) {
        AlertDialog(
            onDismissRequest = { showClearDataConfirm = false },
            title = { Text("Delete all saved cards?") },
            text = { Text("This permanently removes your saved card records and notes. Copies you exported will remain.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearAllData {
                            showClearDataConfirm = false
                            Toast.makeText(context, "Cards deleted", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete cards")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDataConfirm = false }) { Text("Cancel") }
            }
        )
    }

    val colors = MaterialTheme.colorScheme
    Scaffold(topBar = { TopAppBar(title = { Text("Settings") }) }) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SettingsGroup("Appearance", Icons.Default.Palette) {
                Column(Modifier.selectableGroup()) {
                    ThemeMode.values().forEach { option ->
                        val selected = theme == option
                        val highlight by animateColorAsState(if (selected) colors.primaryContainer else colors.surface, label = "Theme selection")
                        Row(
                            Modifier.fillMaxWidth()
                                .background(highlight, RoundedCornerShape(14.dp))
                                .selectable(selected, role = Role.RadioButton) { choose(option) }
                                .heightIn(min = 52.dp).padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val icon = when (option) {
                                ThemeMode.SYSTEM -> Icons.Default.BrightnessAuto
                                ThemeMode.LIGHT -> Icons.Default.LightMode
                                ThemeMode.DARK -> Icons.Default.DarkMode
                            }
                            Icon(icon, null, tint = colors.primary)
                            Text(option.label, Modifier.weight(1f).padding(horizontal = 12.dp))
                            RadioButton(selected, onClick = null)
                        }
                    }
                }
            }
            SettingsGroup("App lock", Icons.Default.Lock) {
                Text(if (isPinSet) "Unlock when opening or returning to the app." else "Set a PIN to protect your saved cards.",
                    color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                FilledTonalButton(onClick = { showPinDialog = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(if (isPinSet) "Change PIN" else "Set a PIN")
                }
                if (isPinSet) {
                    TextButton(onClick = { removePin = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Turn off app lock")
                    }
                }
                val available = viewModel.biometricsAvailable
                val enabled = isPinSet && available
                Row(
                    Modifier.fillMaxWidth().toggleable(enabled && isBiometricEnabled, enabled = enabled,
                        role = Role.Switch, onValueChange = viewModel::setBiometricEnabled).heightIn(min = 56.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f).padding(end = 12.dp)) {
                        Text("Biometric unlock", fontWeight = FontWeight.Medium)
                        Text(when {
                            !available -> "Set up biometrics in device settings first."
                            !isPinSet -> "Set a PIN first."
                            else -> "Use your fingerprint or face."
                        }, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                    }
                    Switch(checked = enabled && isBiometricEnabled, enabled = enabled, onCheckedChange = null)
                }
            }
            SettingsGroup("Text recognition", Icons.Default.DocumentScanner) {
                com.smartcard.ai.ui.components.LanguagePicker()
            }
            SettingsGroup("Location tags", Icons.Default.LocationOn) {
                com.smartcard.ai.ui.components.LocationOptIn()
            }
            SettingsGroup("Privacy and sharing", Icons.Default.VerifiedUser) {
                TextButton(onClick = { policy = true }) { Text("Read privacy policy") }
                Text("Cards are scanned on this device. Exports include personal contact details. Choose a trusted app when sharing.",
                    style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                OutlinedButton(onClick = viewModel::exportAllToCsv, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text("Share cards as CSV")
                }
                OutlinedButton(onClick = viewModel::exportAllToVCard, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text("Share contacts as vCard")
                }
            }
            TextButton(onClick = { showClearDataConfirm = true },
                colors = ButtonDefaults.textButtonColors(contentColor = colors.error),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Icon(Icons.Default.DeleteOutline, null)
                Spacer(Modifier.width(8.dp))
                Text("Delete all saved cards")
            }
        }
    }
}

@Composable
private fun SettingsGroup(title: String, icon: ImageVector, content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth().reveal(title).animateContentSize()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold)
            }
            content()
        }
    }
}
