package com.smartcard.ai.ui.screens.home

import android.content.Intent
import com.smartcard.ai.ui.components.openCardAction
import com.smartcard.ai.ui.components.lagoon
import com.smartcard.ai.ui.components.glass
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smartcard.ai.data.model.CardCategory
import com.smartcard.ai.ui.components.CardItem
import com.smartcard.ai.ui.components.MetricBadge
import com.smartcard.ai.ui.components.SmartCardLogo

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onNavigateToScan: (Boolean) -> Unit,
    onNavigateToCards: (CardCategory?) -> Unit,
    onNavigateToDetail: (Long) -> Unit,
    onNavigateToSearch: () -> Unit
) {
    val context = LocalContext.current
    val totalCount by viewModel.totalCardsCount.collectAsState()
    val counts by viewModel.categoryCounts.collectAsState()
    val recentCards by viewModel.recentCards.collectAsState()
    val pendingFollowUps by viewModel.pendingFollowUps.collectAsState()

    val colors = MaterialTheme.colorScheme
    Scaffold(topBar = {
        TopAppBar(
            title = { SmartCardLogo(Modifier.width(172.dp)) },
            actions = {
                IconButton(onClick = onNavigateToSearch) {
                    Icon(Icons.Default.Search, contentDescription = "Search cards")
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.background)
        )
    }) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).lagoon(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Surface(modifier = Modifier.glass(26.dp, overlay = true), shape = RoundedCornerShape(26.dp), color = Color.Transparent, contentColor = Color.White) {
                    Column(
                        Modifier.fillMaxWidth().padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Wallet, null, tint = Color(0xFFA2F0DE))
                            Spacer(Modifier.width(10.dp))
                            Text("Your collection", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(if (totalCount == 1) "1 saved card" else "$totalCount saved cards",
                            style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        Button(
                            onClick = { onNavigateToScan(false) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFA2F0DE), contentColor = Color(0xFF003E39)),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                        ) {
                            Icon(Icons.Default.CameraAlt, null)
                            Spacer(Modifier.width(10.dp))
                            Text("Scan a card", fontWeight = FontWeight.Bold)
                        }
                        TextButton(
                            onClick = { onNavigateToScan(true) },
                            colors = ButtonDefaults.textButtonColors(contentColor = Color.White),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Collections, null)
                            Spacer(Modifier.width(10.dp))
                            Text("Scan multiple cards")
                        }
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricBadge("Products", counts[CardCategory.PRODUCTS] ?: 0, Icons.Default.Inventory2, colors.primary,
                        { onNavigateToCards(CardCategory.PRODUCTS) }, Modifier.weight(1f))
                    MetricBadge("Leads", counts[CardCategory.POTENTIAL_CUSTOMERS] ?: 0, Icons.Default.Work, colors.secondary,
                        { onNavigateToCards(CardCategory.POTENTIAL_CUSTOMERS) }, Modifier.weight(1f))
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricBadge("Ads", counts[CardCategory.ADVERTISEMENTS] ?: 0, Icons.Default.Campaign, colors.tertiary,
                        { onNavigateToCards(CardCategory.ADVERTISEMENTS) }, Modifier.weight(1f))
                    MetricBadge("Services", counts[CardCategory.SERVICES] ?: 0, Icons.Default.ShoppingBag, colors.primary,
                        { onNavigateToCards(CardCategory.SERVICES) }, Modifier.weight(1f))
                }
            }

            // Pending Follow-Ups Alert
            if (pendingFollowUps.isNotEmpty()) {
                item {
                    Surface(
                        color = colors.tertiaryContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.NotificationsActive,
                                    contentDescription = null,
                                    tint = colors.onTertiaryContainer
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Pending Follow-ups (${pendingFollowUps.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.onTertiaryContainer
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            pendingFollowUps.take(2).forEach { card ->
                                Text(
                                    text = "• ${card.name} (${card.company}): ${card.followUpNote.ifEmpty { "Follow up today" }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onTertiaryContainer,
                                    modifier = Modifier
                                        .clickable { onNavigateToDetail(card.id) }
                                        .heightIn(min = 48.dp).padding(vertical = 10.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Recent Cards Section
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Recent cards",
                        modifier = Modifier.weight(1f).semantics { heading() },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(onClick = { onNavigateToCards(null) }) {
                        Text("See all")
                    }
                }
            }

            if (recentCards.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 140.dp)
                            .background(
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                RoundedCornerShape(16.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                Icons.Default.QrCodeScanner,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                "No cards scanned yet",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "Scan a card to add it here",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(recentCards, key = { it.id }) { card ->
                    CardItem(
                        card = card,
                        onClick = { onNavigateToDetail(card.id) },
                        onCallClick = {
                            if (card.phone.isNotEmpty()) {
                                val intent = Intent(Intent.ACTION_DIAL, Uri.fromParts("tel",card.phone.filter { it.isDigit() || it == '+' },null))
                                context.openCardAction(intent)
                            }
                        },
                        onWhatsAppClick = {
                            val waNumber = card.whatsapp.ifEmpty { card.phone }
                            if (waNumber.isNotEmpty()) {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://api.whatsapp.com/send?phone=${waNumber.filter(Char::isDigit)}"))
                                context.openCardAction(intent)
                            }
                        },
                        onEmailClick = {
                            if (card.email.isNotEmpty()) {
                                val intent = Intent(Intent.ACTION_SENDTO, Uri.fromParts("mailto",card.email.trim(),null))
                                context.openCardAction(intent)
                            }
                        }
                    )
                }
            }


        }
    }
}
