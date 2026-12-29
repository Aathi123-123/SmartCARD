package com.smartcard.ai.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartcard.ai.data.model.CardCategory
import com.smartcard.ai.data.model.CardEntity
import kotlinx.coroutines.flow.map
import com.smartcard.ai.data.repository.CardRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class HomeViewModel(private val repository: CardRepository) : ViewModel() {

    val totalCardsCount: StateFlow<Int> = repository.totalCardsCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val categoryCounts = repository.allCards.map { cards -> cards.groupingBy { it.category }.eachCount() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val recentCards: StateFlow<List<CardEntity>> = repository.recentCards
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pendingFollowUps: StateFlow<List<CardEntity>> = repository.pendingFollowUps
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
}
