package com.smartcard.ai.ui.screens.cards

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartcard.ai.data.model.CardCategory
import com.smartcard.ai.data.model.CardEntity
import com.smartcard.ai.data.repository.CardRepository
import com.smartcard.ai.export.ExportManager
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class CardsViewModel(
    private val repository: CardRepository,
    private val exportManager: ExportManager
) : ViewModel() {

    val selectedCategory = MutableStateFlow<CardCategory?>(null)
    val searchQuery = MutableStateFlow("")

    @OptIn(ExperimentalCoroutinesApi::class)
    val cards: StateFlow<List<CardEntity>> = combine(selectedCategory, searchQuery) { category, query ->
        Pair(category, query)
    }.flatMapLatest { (category, query) ->
        if (query.isNotBlank()) {
            repository.searchCards(query).map { cards -> cards.filter { category == null || it.category == category } }
        } else if (category != null) {
            repository.getCardsByCategory(category)
        } else {
            repository.allCards
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun selectCategory(category: CardCategory?) {
        selectedCategory.value = category
    }

    fun exportAsCsv(cardsToExport: List<CardEntity>) {
        viewModelScope.launch {
            exportManager.share(cardsToExport, true)
        }
    }

    fun exportAsVCard(cardsToExport: List<CardEntity>) {
        viewModelScope.launch {
            exportManager.share(cardsToExport, false)
        }
    }
}
