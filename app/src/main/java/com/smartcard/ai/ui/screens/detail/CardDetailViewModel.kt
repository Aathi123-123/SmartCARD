package com.smartcard.ai.ui.screens.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartcard.ai.data.model.CardEntity
import com.smartcard.ai.data.repository.CardRepository
import com.smartcard.ai.export.ExportManager
import com.smartcard.ai.notification.FollowUpNotificationManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class CardDetailViewModel(
    private val repository: CardRepository,
    private val exportManager: ExportManager,
    private val followUpNotificationManager: FollowUpNotificationManager
) : ViewModel() {

    private val _card = MutableStateFlow<CardEntity?>(null)
    val card: StateFlow<CardEntity?> = _card

    fun loadCard(id: Long) {
        viewModelScope.launch {
            repository.getCardById(id).collect {
                _card.value = it
            }
        }
    }

    fun setFollowUpDate(timestamp: Long, note: String) {
        val current = _card.value ?: return
        val updated = current.copy(
            followUpDate = timestamp,
            followUpNote = note,
            isFollowUpCompleted = false
        )
        viewModelScope.launch {
            repository.updateCard(updated)
            followUpNotificationManager.scheduleFollowUp(updated)
        }
    }

    fun updateCard(transform: (CardEntity) -> CardEntity) {
        val current = _card.value ?: return
        val updated = transform(current)
        viewModelScope.launch {
            repository.updateCard(updated)
        }
    }

    fun markFollowUpCompleted() {
        val current = _card.value ?: return
        val updated = current.copy(isFollowUpCompleted = true)
        viewModelScope.launch {
            repository.updateCard(updated)
            followUpNotificationManager.cancelFollowUp(current.id)
        }
    }

    fun shareCard(card: CardEntity) {
        viewModelScope.launch { exportManager.share(listOf(card), false) }
    }

    fun deleteCard(onDeleted: () -> Unit) {
        val current = _card.value ?: return
        viewModelScope.launch {
            followUpNotificationManager.cancelFollowUp(current.id)
            repository.deleteCard(current)
            onDeleted()
        }
    }
}
