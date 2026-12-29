package com.smartcard.ai.ui.components

import androidx.compose.animation.*
import androidx.compose.foundation.background
import com.smartcard.ai.data.model.CapturePlace
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.smartcard.ai.data.model.CardCategory
import com.smartcard.ai.data.model.CardEntity
import com.smartcard.ai.data.model.CardType
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardItem(
    card: CardEntity,
    onClick: () -> Unit,
    onCallClick: () -> Unit,
    onWhatsAppClick: () -> Unit,
    onEmailClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val title = card.name.ifBlank { card.company.ifBlank { card.email.ifBlank { card.phone.ifBlank { "Untitled card" } } } }
    Surface(onClick = onClick, modifier = modifier.fillMaxWidth().padding(vertical = 5.dp).glass(20.dp),
        shape = RoundedCornerShape(20.dp), color = Color.Transparent) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(60.dp).clip(RoundedCornerShape(14.dp)).background(colors.primaryContainer),
                    contentAlignment = Alignment.Center) {
                    if (androidx.compose.runtime.remember(card.frontImagePath) {
                        card.frontImagePath.isNotBlank() && File(card.frontImagePath).exists()
                    }) {
                        AsyncImage(model = File(card.frontImagePath), contentDescription = null,
                            contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    } else {
                        Text(title.take(1).uppercase(), style = MaterialTheme.typography.headlineSmall,
                            color = colors.onPrimaryContainer, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (card.company.isNotBlank() && title != card.company) {
                        Text(card.company, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    if (card.designation.isNotBlank()) {
                        Text(card.designation, color = colors.primary, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Icon(Icons.Default.ChevronRight, null, tint = colors.onSurfaceVariant)
            }
            AnimatedVisibility(card.capturePlace.isNotBlank()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.LocationOn, "Captured in", Modifier.size(17.dp), tint = colors.primary)
                    AnimatedContent(card.capturePlace, label = "Card location") { value ->
                        Text(CapturePlace.decode(value).label, color = colors.primary,
                            style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    CardTypeBadge(card.type)
                    if (card.phone.isNotBlank() && title != card.phone) {
                        Text(card.phone, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                }
                if (card.phone.isNotBlank()) IconButton(onClick = onCallClick) {
                    Icon(Icons.Default.Phone, "Call $title", tint = colors.primary)
                }
                if (card.whatsapp.isNotBlank() || card.phone.isNotBlank()) IconButton(onClick = onWhatsAppClick) {
                    Icon(Icons.Default.Chat, "Message $title on WhatsApp", tint = colors.primary)
                }
                if (card.email.isNotBlank()) IconButton(onClick = onEmailClick) {
                    Icon(Icons.Default.Email, "Email $title", tint = colors.secondary)
                }
            }
        }
    }
}

@Composable
fun CardTypeBadge(type: CardType) {
    val colors = MaterialTheme.colorScheme
    val background = when (type) {
        CardType.ADVERTISEMENT, CardType.EVENT, CardType.RESTAURANT -> colors.tertiaryContainer
        CardType.PRODUCT, CardType.EDUCATION, CardType.REAL_ESTATE -> colors.secondaryContainer
        CardType.OTHER -> colors.surfaceVariant
        else -> colors.primaryContainer
    }
    Surface(color = background, shape = RoundedCornerShape(10.dp)) {
        Text(type.displayName, style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
    }
}

@Composable
fun CategoryChip(category: CardCategory?, isSelected: Boolean = false, onClick: (() -> Unit)? = null) {
    val label = category?.displayName ?: "All cards"
    if (onClick != null) {
        FilterChip(selected = isSelected, onClick = onClick, label = { Text(label) },
            modifier = Modifier.heightIn(min = 48.dp), shape = RoundedCornerShape(16.dp))
    } else {
        Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(10.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(8.dp))
        }
    }
}

@Composable
fun MetricBadge(
    title: String,
    count: Int,
    icon: ImageVector,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = Color.Transparent,
        modifier = modifier.glass(16.dp)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun BlurWarningBanner(onRetake: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Check the photo",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Some text may be hard to read.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
            }
            TextButton(onClick = onRetake) {
                Text("Retake", color = MaterialTheme.colorScheme.onTertiaryContainer, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun DuplicateDialog(
    duplicateCards: List<CardEntity>,
    onMerge: () -> Unit,
    onSaveNew: () -> Unit,
    onCancel: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.People,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Possible Duplicate Found")
            }
        },
        text = {
            Column {
                Text("We found existing card(s) with matching contact info:")
                Spacer(modifier = Modifier.height(8.dp))
                duplicateCards.forEach { card ->
                    Text(
                        text = "• ${card.name} (${card.company}) - ${card.phone.ifEmpty { card.email }}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text("Would you like to merge the new information or save as a new card?")
            }
        },
        confirmButton = {
            Button(onClick = onMerge) {
                Text("Merge")
            }
        },
        dismissButton = {
            Row {
                OutlinedButton(onClick = onSaveNew) {
                    Text("Save New")
                }
                Spacer(modifier = Modifier.width(8.dp))
                TextButton(onClick = onCancel) {
                    Text("Cancel")
                }
            }
        }
    )
}
