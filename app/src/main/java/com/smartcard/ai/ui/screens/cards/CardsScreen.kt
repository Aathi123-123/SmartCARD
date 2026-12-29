package com.smartcard.ai.ui.screens.cards

import android.content.Intent
import com.smartcard.ai.ui.components.openCardAction
import androidx.compose.animation.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.smartcard.ai.data.model.CapturePlace
import com.smartcard.ai.data.model.byLocation
import com.smartcard.ai.ui.components.reveal
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.smartcard.ai.data.model.CardCategory
import com.smartcard.ai.ui.components.CardItem
import com.smartcard.ai.ui.components.CategoryChip

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun CardsScreen(
    viewModel: CardsViewModel,
    initialCategory: CardCategory?,
    onNavigateToDetail: (Long) -> Unit,
    onNavigateToScan: () -> Unit
) {
    val context = LocalContext.current
    val matches by viewModel.cards.collectAsState()
    var grouped by rememberSaveable { mutableStateOf(true) }
    var selectedPlace by rememberSaveable { mutableStateOf<String?>(null) }
    var placeMenu by remember { mutableStateOf(false) }
    val list = rememberLazyListState()
    val places = remember(matches) {
        matches.map { CapturePlace.decode(it.capturePlace).group }.distinct()
            .sortedWith(compareBy<String> { it.isBlank() }.thenBy { it.lowercase() })
    }
    val cards = remember(matches, grouped, selectedPlace) {
        val visible = matches.filter { selectedPlace == null || CapturePlace.decode(it.capturePlace).group == selectedPlace }
        if (grouped) byLocation(visible) else visible
    }
    val sections = remember(cards, grouped) {
        cards.groupBy { if (grouped) CapturePlace.decode(it.capturePlace).group else "" }
    }
    val selectedCategory by viewModel.selectedCategory.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()

    LaunchedEffect(initialCategory) {
        viewModel.selectCategory(initialCategory)
    }

    LaunchedEffect(grouped, selectedPlace, searchQuery, selectedCategory) { list.scrollToItem(0) }

    var showExportMenu by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    AnimatedContent(cards.size, label = "Matching cards") { count ->
                        Text("Cards ($count)", fontWeight = FontWeight.Bold)
                    }
                },
                actions = {
                    IconButton(onClick = { showExportMenu = true }) {
                        Icon(Icons.Default.IosShare, contentDescription = "Export")
                    }
                    DropdownMenu(
                        expanded = showExportMenu,
                        onDismissRequest = { showExportMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Export to CSV") },
                            leadingIcon = { Icon(Icons.Default.TableChart, contentDescription = null) },
                            onClick = {
                                showExportMenu = false
                                viewModel.exportAsCsv(cards)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Export to vCard (.vcf)") },
                            leadingIcon = { Icon(Icons.Default.ContactPhone, contentDescription = null) },
                            onClick = {
                                showExportMenu = false
                                viewModel.exportAsVCard(cards)
                            }
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onNavigateToScan,
                containerColor = MaterialTheme.colorScheme.primary
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Card")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Quick Filter Search Bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { viewModel.searchQuery.value = it },
                label = { Text("Search cards or locations") },
                singleLine = true,
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.searchQuery.value = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear")
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                shape = RoundedCornerShape(12.dp)
            )

            Row(Modifier.padding(horizontal = 16.dp).fillMaxWidth().reveal("location"),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    FilledTonalButton(onClick = { placeMenu = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Icon(Icons.Default.Place, null)
                        Spacer(Modifier.width(6.dp))
                        Text(selectedPlace?.substringAfterLast(" › ")?.ifBlank { "Untagged" } ?: "All places",
                            Modifier.weight(1f), maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        Icon(Icons.Default.ArrowDropDown, null)
                    }
                    DropdownMenu(placeMenu, onDismissRequest = { placeMenu = false }) {
                        DropdownMenuItem(text = { Text("All places") }, onClick = { selectedPlace = null; placeMenu = false })
                        places.forEach { name ->
                            DropdownMenuItem(text = { Text(name.ifBlank { "Untagged" }) },
                                onClick = { selectedPlace = name; placeMenu = false })
                        }
                    }
                }
                FilterChip(selected = grouped, onClick = { grouped = !grouped },
                    modifier = Modifier.heightIn(min = 48.dp).animateContentSize(),
                    leadingIcon = { Icon(Icons.Default.Sort, null) },
                    label = { AnimatedContent(grouped, label = "Sort order") { byPlace ->
                        Text(if (byPlace) "By location" else "Newest")
                    } })
            }

            // Category Horizontal Filter Chips Bar
            LazyRow(
                modifier = Modifier.reveal("categories", 1)
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    CategoryChip(
                        category = null,
                        isSelected = selectedCategory == null,
                        onClick = { viewModel.selectCategory(null) }
                    )
                }
                items(CardCategory.values()) { category ->
                    CategoryChip(
                        category = category,
                        isSelected = selectedCategory == category,
                        onClick = { viewModel.selectCategory(category) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Card List
            if (cards.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.FolderOpen,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            "No cards found",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "Try clearing filters or scan a new card",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = list,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp)
                ) {
                    sections.forEach { (place, rows) ->
                        if (grouped) item(key = "place:$place") {
                            Row(Modifier.fillMaxWidth().animateItemPlacement().reveal(place)
                                .padding(vertical = 12.dp).semantics { heading() },
                                verticalAlignment = Alignment.CenterVertically) {
                                Text(place.ifBlank { "Untagged" }, Modifier.weight(1f),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary)
                                AnimatedContent(rows.size, label = "Group size") { size ->
                                    Text("$size", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                        items(rows, key = { it.id }) { card ->
                            CardItem(
                                modifier = Modifier.animateItemPlacement(),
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
    }
}
