package com.smartcard.ai.ui.screens.detail

import android.content.Intent
import com.smartcard.ai.ui.components.openCardAction
import androidx.compose.animation.animateContentSize
import com.smartcard.ai.ui.components.reveal
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.smartcard.ai.ui.components.CardTypeBadge
import com.smartcard.ai.ui.components.CategoryChip
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CardDetailScreen(
    cardId: Long,
    viewModel: CardDetailViewModel,
    onNavigateBack: () -> Unit,
    onEditRequested: (Long) -> Unit
) {
    val context = LocalContext.current
    val permission = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { allowed ->
        if (!allowed) Toast.makeText(context, "Follow-ups will still appear in SmartCard.", Toast.LENGTH_SHORT).show()
    }
    val cardState by viewModel.card.collectAsState()

    LaunchedEffect(cardId) {
        viewModel.loadCard(cardId)
    }

    if (cardState == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val card = cardState!!

    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showFollowUpPicker by remember { mutableStateOf(false) }
    var isEditing by remember(card.id) { mutableStateOf(false) }
    var editName by remember(card.id) { mutableStateOf(card.name) }
    var editCompany by remember(card.id) { mutableStateOf(card.company) }
    var editDesignation by remember(card.id) { mutableStateOf(card.designation) }
    var editPhone by remember(card.id) { mutableStateOf(card.phone) }
    var editWhatsapp by remember(card.id) { mutableStateOf(card.whatsapp) }
    var editEmail by remember(card.id) { mutableStateOf(card.email) }
    var editWebsite by remember(card.id) { mutableStateOf(card.website) }
    var editPlace by remember(card.id) { mutableStateOf(card.capturePlace) }
    var editAddress by remember(card.id) { mutableStateOf(card.address) }
    var editProductsOrServices by remember(card.id) { mutableStateOf(card.productsOrServices) }
    var editOfferOrDiscount by remember(card.id) { mutableStateOf(card.offerOrDiscount) }
    var editEventDetails by remember(card.id) { mutableStateOf(card.eventDetails) }
    var editNotes by remember(card.id) { mutableStateOf(card.notes) }

    fun startEditing() {
        editName = card.name
        editCompany = card.company
        editDesignation = card.designation
        editPhone = card.phone
        editWhatsapp = card.whatsapp
        editEmail = card.email
        editWebsite = card.website
        editPlace = card.capturePlace
        editAddress = card.address
        editProductsOrServices = card.productsOrServices
        editOfferOrDiscount = card.offerOrDiscount
        editEventDetails = card.eventDetails
        editNotes = card.notes
        isEditing = true
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Card") },
            text = { Text("Are you sure you want to delete this card? This action cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deleteCard { onNavigateBack() }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Follow-up Date Picker Dialog
    if (showFollowUpPicker) {
        var noteText by remember { mutableStateOf(card.followUpNote) }

        AlertDialog(
            onDismissRequest = { showFollowUpPicker = false },
            title = { Text("Schedule Follow-up Reminder") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Select follow-up timing:", style = MaterialTheme.typography.bodyMedium)

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = false,
                            onClick = {
                                val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 0); set(Calendar.HOUR_OF_DAY, 18); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0) }
                                if (cal.timeInMillis <= System.currentTimeMillis()) {
                                    Toast.makeText(context, "6 PM has passed. Choose another day.", Toast.LENGTH_SHORT).show()
                                    return@FilterChip
                                }
                                viewModel.setFollowUpDate(cal.timeInMillis, noteText.ifEmpty { "Follow up today" })
                                showFollowUpPicker = false
                            },
                            label = { Text("Today 6 PM") }
                        )
                        FilterChip(
                            selected = false,
                            onClick = {
                                val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1); set(Calendar.HOUR_OF_DAY, 10); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0) }
                                viewModel.setFollowUpDate(cal.timeInMillis, noteText.ifEmpty { "Follow up tomorrow" })
                                showFollowUpPicker = false
                            },
                            label = { Text("Tomorrow 10 AM") }
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = false,
                            onClick = {
                                val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 7); set(Calendar.HOUR_OF_DAY, 10); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0) }
                                viewModel.setFollowUpDate(cal.timeInMillis, noteText.ifEmpty { "Follow up next week" })
                                showFollowUpPicker = false
                            },
                            label = { Text("Next Week") }
                        )
                    }

                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it },
                        label = { Text("Follow-up note") },
                        placeholder = { Text("e.g. Call regarding quotation") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showFollowUpPicker = false }) {
                    Text("Close")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(card.name.ifEmpty { card.company }, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.shareCard(card) }) {
                        Icon(Icons.Default.Share, contentDescription = "Share")
                    }
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                    }
                }
            )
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
            // Card Image Header
            listOf(card.frontImagePath, card.backImagePath).forEachIndexed { index, path ->
                if (path.isBlank() || !File(path).exists()) return@forEachIndexed
                val side = if (index == 0) "Front" else "Back"
                if (card.backImagePath.isNotEmpty()) Text(side, style = MaterialTheme.typography.titleMedium)
                AsyncImage(
                    model = File(path),
                    contentDescription = "$side of card",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Quick Action Buttons Grid (Call, WhatsApp, Email, Website, Maps, Follow-up)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                maxItemsInEachRow = 3,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                if (card.phone.isNotEmpty()) {
                    DetailActionButton(
                        icon = Icons.Default.Phone,
                        label = "Call",
                        color = MaterialTheme.colorScheme.primary,
                        onClick = {
                            val intent = Intent(Intent.ACTION_DIAL, Uri.fromParts("tel",card.phone.filter { it.isDigit() || it == '+' },null))
                            context.openCardAction(intent)
                        }
                    )
                }

                if (card.whatsapp.isNotBlank() || card.phone.isNotBlank()) DetailActionButton(
                    icon = Icons.Default.Chat,
                    label = "WhatsApp",
                    color = MaterialTheme.colorScheme.primary,
                    onClick = {
                        val number = card.whatsapp.ifEmpty { card.phone }
                        if (number.isNotEmpty()) {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://api.whatsapp.com/send?phone=${number.filter(Char::isDigit)}"))
                            context.openCardAction(intent)
                        } else {
                            Toast.makeText(context, "No phone number available for WhatsApp", Toast.LENGTH_SHORT).show()
                        }
                    }
                )

                if (card.email.isNotEmpty()) {
                    DetailActionButton(
                        icon = Icons.Default.Email,
                        label = "Email",
                        color = MaterialTheme.colorScheme.secondary,
                        onClick = {
                            val intent = Intent(Intent.ACTION_SENDTO, Uri.fromParts("mailto",card.email.trim(),null))
                            context.openCardAction(intent)
                        }
                    )
                }

                if (card.website.isNotEmpty()) {
                    DetailActionButton(
                        icon = Icons.Default.Language,
                        label = "Website",
                        color = MaterialTheme.colorScheme.secondary,
                        onClick = {
                            val url = if (!card.website.startsWith("http")) "https://${card.website}" else card.website
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                            context.openCardAction(intent)
                        }
                    )
                }

                if (card.address.isNotEmpty()) {
                    DetailActionButton(
                        icon = Icons.Default.Map,
                        label = "Maps",
                        color = MaterialTheme.colorScheme.primary,
                        onClick = {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=${Uri.encode(card.address)}"))
                            context.openCardAction(intent)
                        }
                    )
                }

                DetailActionButton(
                    icon = Icons.Default.Alarm,
                    label = "Remind",
                    color = MaterialTheme.colorScheme.tertiary,
                    onClick = {
                        if (android.os.Build.VERSION.SDK_INT >= 33 &&
                            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
                            android.content.pm.PackageManager.PERMISSION_GRANTED) {
                            permission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                        }
                        showFollowUpPicker = true
                    }
                )
            }

            // Classification & Badges
            FlowRow(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CardTypeBadge(type = card.type)
                CategoryChip(category = card.category)
            }

            // Follow-up status card
            if (card.followUpDate != null) {
                Surface(
                    color = if (card.isFollowUpCompleted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.tertiaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (card.isFollowUpCompleted) "Follow-up Completed" else "Follow-up Scheduled",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (card.isFollowUpCompleted) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            val dateStr = SimpleDateFormat("EEE, dd MMM yyyy hh:mm a", Locale.getDefault()).format(Date(card.followUpDate!!))
                            Text(text = "$dateStr • ${card.followUpNote}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (!card.isFollowUpCompleted) {
                            TextButton(onClick = { viewModel.markFollowUpCompleted() }) {
                                Text("Done", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Detail Fields Breakdown
            Card(
                modifier = Modifier.fillMaxWidth().animateContentSize().reveal(card.id),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(if (isEditing) "Edit" else "Contact details", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                        if (isEditing) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = { isEditing = false }) {
                                    Text("Cancel")
                                }
                                Button(
                                    onClick = {
                                        viewModel.updateCard {
                                            it.copy(
                                                name = editName,
                                                company = editCompany,
                                                designation = editDesignation,
                                                phone = editPhone,
                                                whatsapp = editWhatsapp,
                                                email = editEmail,
                                                website = editWebsite,
                                                capturePlace = editPlace,
                                                address = editAddress,
                                                productsOrServices = editProductsOrServices,
                                                offerOrDiscount = editOfferOrDiscount,
                                                eventDetails = editEventDetails,
                                                notes = editNotes
                                            )
                                        }
                                        isEditing = false
                                        Toast.makeText(context, "Contact details updated", Toast.LENGTH_SHORT).show()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                                ) {
                                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Save")
                                }
                            }
                        } else {
                            TextButton(onClick = { startEditing() }) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit", modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Edit")
                            }
                        }
                    }

                    if (isEditing) {
                        com.smartcard.ai.ui.components.LocationEditor(editPlace) { editPlace = it }
                        OutlinedTextField(
                            value = editName,
                            onValueChange = { editName = it },
                            label = { Text("Name") },
                            leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        OutlinedTextField(
                            value = editCompany,
                            onValueChange = { editCompany = it },
                            label = { Text("Company") },
                            leadingIcon = { Icon(Icons.Default.Business, contentDescription = null) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        OutlinedTextField(
                            value = editDesignation,
                            onValueChange = { editDesignation = it },
                            label = { Text("Designation") },
                            leadingIcon = { Icon(Icons.Default.Work, contentDescription = null) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = editPhone,
                                onValueChange = { editPhone = it },
                                label = { Text("Phone") },
                                leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            )
                            OutlinedTextField(
                                value = editWhatsapp,
                                onValueChange = { editWhatsapp = it },
                                label = { Text("WhatsApp") },
                                leadingIcon = { Icon(Icons.Default.Send, contentDescription = null) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            )
                        }
                        OutlinedTextField(
                            value = editEmail,
                            onValueChange = { editEmail = it },
                            label = { Text("Email") },
                            leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        OutlinedTextField(
                            value = editWebsite,
                            onValueChange = { editWebsite = it },
                            label = { Text("Website") },
                            leadingIcon = { Icon(Icons.Default.Language, contentDescription = null) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        OutlinedTextField(
                            value = editAddress,
                            onValueChange = { editAddress = it },
                            label = { Text("Address") },
                            leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        OutlinedTextField(
                            value = editProductsOrServices,
                            onValueChange = { editProductsOrServices = it },
                            label = { Text("Products / Services") },
                            leadingIcon = { Icon(Icons.Default.ShoppingBag, contentDescription = null) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        OutlinedTextField(
                            value = editOfferOrDiscount,
                            onValueChange = { editOfferOrDiscount = it },
                            label = { Text("Offers / Discounts") },
                            leadingIcon = { Icon(Icons.Default.LocalOffer, contentDescription = null) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        OutlinedTextField(
                            value = editEventDetails,
                            onValueChange = { editEventDetails = it },
                            label = { Text("Event Info") },
                            leadingIcon = { Icon(Icons.Default.Event, contentDescription = null) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        OutlinedTextField(
                            value = editNotes,
                            onValueChange = { editNotes = it },
                            label = { Text("Notes") },
                            leadingIcon = { Icon(Icons.Default.Notes, contentDescription = null) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                    } else {
                        if (card.name.isNotEmpty()) DetailRow(icon = Icons.Default.Person, title = "Name", value = card.name)
                        if (card.company.isNotEmpty()) DetailRow(icon = Icons.Default.Business, title = "Company", value = card.company)
                        if (card.designation.isNotEmpty()) DetailRow(icon = Icons.Default.Work, title = "Designation", value = card.designation)
                        if (card.phone.isNotEmpty()) DetailRow(icon = Icons.Default.Phone, title = "Phone", value = card.phone)
                        if (card.whatsapp.isNotEmpty()) DetailRow(icon = Icons.Default.Send, title = "WhatsApp", value = card.whatsapp)
                        if (card.email.isNotEmpty()) DetailRow(icon = Icons.Default.Email, title = "Email", value = card.email)
                        if (card.website.isNotEmpty()) DetailRow(icon = Icons.Default.Language, title = "Website", value = card.website)
                        if (card.capturePlace.isNotEmpty()) DetailRow(Icons.Default.Place, "Capture location",
                            com.smartcard.ai.data.model.CapturePlace.decode(card.capturePlace).label)
                        if (card.address.isNotEmpty()) DetailRow(icon = Icons.Default.LocationOn, title = "Address", value = card.address)
                        if (card.productsOrServices.isNotEmpty()) DetailRow(icon = Icons.Default.ShoppingBag, title = "Products / Services", value = card.productsOrServices)
                        if (card.offerOrDiscount.isNotEmpty()) DetailRow(icon = Icons.Default.LocalOffer, title = "Offers / Discounts", value = card.offerOrDiscount)
                        if (card.eventDetails.isNotEmpty()) DetailRow(icon = Icons.Default.Event, title = "Event Info", value = card.eventDetails)
                        if (card.notes.isNotEmpty()) DetailRow(icon = Icons.Default.Notes, title = "Notes", value = card.notes)
                    }
                }
            }

            // Raw OCR Text Expandable
            var showOcrText by remember { mutableStateOf(false) }
            Card(
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().clickable { showOcrText = !showOcrText },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Raw OCR Text", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Icon(
                            imageVector = if (showOcrText) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null
                        )
                    }
                    if (showOcrText) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = card.ocrRawText.ifEmpty { "No OCR text extracted" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
fun DetailActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    color: Color,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable { onClick() }
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(color.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = color, modifier = Modifier.size(24.dp))
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(text = label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun DetailRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, value: String) {
    Row(Modifier.reveal(title), verticalAlignment = Alignment.Top) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp).padding(top = 2.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(text = title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(text = value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        }
    }
}
