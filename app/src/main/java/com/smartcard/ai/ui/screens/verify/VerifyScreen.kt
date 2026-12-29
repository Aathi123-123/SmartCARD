package com.smartcard.ai.ui.screens.verify

import androidx.compose.foundation.layout.*
import com.smartcard.ai.ui.components.reveal
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.activity.compose.BackHandler
import com.smartcard.ai.data.model.CardCategory
import com.smartcard.ai.data.model.CardType
import com.smartcard.ai.ui.components.BlurWarningBanner
import com.smartcard.ai.ui.components.DuplicateDialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VerifyScreen(
    viewModel: VerifyViewModel,
    isQuickScan: Boolean,
    onSaveSuccess: (Long, Boolean) -> Unit,
    onRescanRequested: () -> Unit
) {
    val card by viewModel.cardState.collectAsState()
    val duplicates by viewModel.duplicates.collectAsState()
    val showDuplicateDialog by viewModel.showDuplicateDialog.collectAsState()
    val isBlurry by viewModel.isBlurry.collectAsState()

    val currentCard = card
    if (currentCard == null) {
        LaunchedEffect(Unit) { onRescanRequested() }
        return
    }
    BackHandler(enabled = viewModel.saving) {}

    if (showDuplicateDialog && duplicates.isNotEmpty()) {
        DuplicateDialog(
            duplicateCards = duplicates,
            onMerge = { viewModel.mergeDuplicates(duplicates.first().id) { id -> onSaveSuccess(id, isQuickScan) } },
            onSaveNew = { viewModel.saveCardDirectly(currentCard) { id -> onSaveSuccess(id, isQuickScan) } },
            onCancel = { viewModel.dismissDuplicateDialog() }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Review card", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(enabled = !viewModel.saving, onClick = onRescanRequested) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                shadowElevation = 8.dp,
                color = MaterialTheme.colorScheme.surface
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        enabled = !viewModel.saving,
                        onClick = onRescanRequested,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Photos")
                    }

                    Button(
                        enabled = !viewModel.saving,
                        onClick = {
                            viewModel.checkForDuplicatesAndSave { id ->
                                onSaveSuccess(id, isQuickScan)
                            }
                        },
                        modifier = Modifier.weight(1.5f),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isQuickScan) "Save & Next" else "Save card", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (isBlurry) {
                BlurWarningBanner(
                    onRetake = onRescanRequested
                )
            }

            if (viewModel.saveFailed) {
                Text("Couldn’t save the card. Check available storage and try again.", color = MaterialTheme.colorScheme.error)
            }
            if (currentCard.ocrRawText.isBlank()) {
                Text("No readable text found. Edit the photos or enter the details below.")
            }
            com.smartcard.ai.ui.components.LocationEditor(currentCard.capturePlace, allowCurrent = true) { place ->
                viewModel.updateCardField { it.copy(capturePlace = place) }
            }
            viewModel.photos.forEachIndexed { index, bitmap ->
                val label = if (index == 0) "Front" else "Back"
                Text(label, style = MaterialTheme.typography.titleMedium)
                Image(bitmap.asImageBitmap(), "$label of card", contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().reveal(bitmap, index).aspectRatio(bitmap.width.toFloat() / bitmap.height))
            }

            // Classification Pickers
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("AI Card Classification", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                    // Card type Selector
                    var typeExpanded by remember { mutableStateOf(false) }
                    ExposedDropdownMenuBox(
                        expanded = typeExpanded,
                        onExpandedChange = { typeExpanded = !typeExpanded }
                    ) {
                        OutlinedTextField(
                            value = currentCard.type.displayName,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Card Type") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = typeExpanded) },
                            modifier = Modifier.menuAnchor().fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        ExposedDropdownMenu(
                            expanded = typeExpanded,
                            onDismissRequest = { typeExpanded = false }
                        ) {
                            CardType.values().forEach { type ->
                                DropdownMenuItem(
                                    text = { Text(type.displayName) },
                                    onClick = {
                                        viewModel.updateCardField { it.copy(type = type) }
                                        typeExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    // Category Selector
                    var categoryExpanded by remember { mutableStateOf(false) }
                    ExposedDropdownMenuBox(
                        expanded = categoryExpanded,
                        onExpandedChange = { categoryExpanded = !categoryExpanded }
                    ) {
                        OutlinedTextField(
                            value = currentCard.category.displayName,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Category") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryExpanded) },
                            modifier = Modifier.menuAnchor().fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        ExposedDropdownMenu(
                            expanded = categoryExpanded,
                            onDismissRequest = { categoryExpanded = false }
                        ) {
                            CardCategory.values().forEach { cat ->
                                DropdownMenuItem(
                                    text = { Text(cat.displayName) },
                                    onClick = {
                                        viewModel.updateCardField { it.copy(category = cat) }
                                        categoryExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Editable Fields Section
            Text("Extracted Contact Information", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

            OutlinedTextField(
                value = currentCard.name,
                onValueChange = { val value = it; viewModel.updateCardField { c -> c.copy(name = value) } },
                label = { Text("Full name") },
                leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            OutlinedTextField(
                value = currentCard.company,
                onValueChange = { val value = it; viewModel.updateCardField { c -> c.copy(company = value) } },
                label = { Text("Company or organization") },
                leadingIcon = { Icon(Icons.Default.Business, contentDescription = null) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            val alternative = viewModel.alternateCompany
            if (alternative.isNotBlank() && !alternative.equals(currentCard.company, true)) {
                TextButton(onClick = {
                    viewModel.updateCardField { it.copy(company = alternative) }
                }) { Text("Use “$alternative” as company") }
            }

            OutlinedTextField(
                value = currentCard.designation,
                onValueChange = { val value = it; viewModel.updateCardField { c -> c.copy(designation = value) } },
                label = { Text("Job title") },
                leadingIcon = { Icon(Icons.Default.Work, contentDescription = null) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            OutlinedTextField(
                value = currentCard.phone,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                onValueChange = { val value = it; viewModel.updateCardField { c -> c.copy(phone = value) } },
                label = { Text("Phone number") },
                leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            OutlinedTextField(
                value = currentCard.whatsapp,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                onValueChange = { val value = it; viewModel.updateCardField { c -> c.copy(whatsapp = value) } },
                label = { Text("WhatsApp") },
                leadingIcon = { Icon(Icons.Default.Send, contentDescription = null) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            OutlinedTextField(
                value = currentCard.email,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                onValueChange = { val value = it; viewModel.updateCardField { c -> c.copy(email = value) } },
                label = { Text("Email address") },
                leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            OutlinedTextField(
                value = currentCard.website,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                onValueChange = { val value = it; viewModel.updateCardField { c -> c.copy(website = value) } },
                label = { Text("Website") },
                leadingIcon = { Icon(Icons.Default.Language, contentDescription = null) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            OutlinedTextField(
                value = currentCard.address,
                onValueChange = { val value = it; viewModel.updateCardField { c -> c.copy(address = value) } },
                label = { Text("Printed address") },
                leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            if (currentCard.productsOrServices.isNotEmpty()) {
                OutlinedTextField(
                    value = currentCard.productsOrServices,
                    onValueChange = { val value = it; viewModel.updateCardField { c -> c.copy(productsOrServices = value) } },
                    label = { Text("Products / Services") },
                    leadingIcon = { Icon(Icons.Default.ShoppingBag, contentDescription = null) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
            }

            if (currentCard.offerOrDiscount.isNotEmpty()) {
                OutlinedTextField(
                    value = currentCard.offerOrDiscount,
                    onValueChange = { val value = it; viewModel.updateCardField { c -> c.copy(offerOrDiscount = value) } },
                    label = { Text("Offer / Discount Details") },
                    leadingIcon = { Icon(Icons.Default.LocalOffer, contentDescription = null) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
            }

            OutlinedTextField(
                value = currentCard.notes,
                onValueChange = { val value = it; viewModel.updateCardField { c -> c.copy(notes = value) } },
                label = { Text("Notes (e.g. Met at Expo, Kochi)") },
                leadingIcon = { Icon(Icons.Default.Notes, contentDescription = null) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            if (currentCard.ocrRawText.isNotBlank()) {
                OutlinedTextField(
                    value = currentCard.ocrRawText,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Raw OCR Text (auto-detected)") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}
