package com.smartcard.ai.ui.components

import androidx.compose.animation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.smartcard.ai.ocr.CardLanguage

@Composable
internal fun LanguagePicker() {
    val context = LocalContext.current
    var selected by remember { mutableStateOf(CardLanguage.selected(context)) }
    var open by remember { mutableStateOf(false) }
    Surface(onClick = { open = true }, color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Default.Translate,null)
            Column(Modifier.weight(1f)) {
                Text("Card language",style = MaterialTheme.typography.labelMedium)
                MotionLabel(selected.label)
            }
            Icon(Icons.Default.ExpandMore, "Choose language")
        }
    }
    if (open) AlertDialog(
        onDismissRequest = { open = false },
        title = { Text("Card language") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()).selectableGroup()) {
                Text("Automatic reads all six languages offline. Choose a language to use it for both sides and future scans.",
                    style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                for (item in CardLanguage.entries) {
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .selectable(item == selected,role = Role.RadioButton) {
                            selected = item
                            item.save(context)
                            open = false
                        }, verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected == item, onClick = null)
                        Spacer(Modifier.width(12.dp))
                        Text(item.label)
                    }
                }
            }
        }, confirmButton = { TextButton(onClick = { open = false }) { Text("Close") } })
}
