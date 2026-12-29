package com.smartcard.ai.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartcard.ai.data.repository.CardRepository
import com.smartcard.ai.export.ExportManager
import com.smartcard.ai.security.SecurityManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch


class SettingsViewModel(
    private val repository: CardRepository,
    private val securityManager: SecurityManager,
    private val exportManager: ExportManager
) : ViewModel() {

    val isPinSet = MutableStateFlow(securityManager.isPinSet())
    val isBiometricEnabled = MutableStateFlow(securityManager.isBiometricEnabled())
    val biometricsAvailable get() = securityManager.canAuthenticateWithBiometrics()

    fun verifyPin(pin: String) = securityManager.verifyPin(pin)

    fun setPin(pin: String) {
        securityManager.setPin(pin)
        isPinSet.value = true
    }

    fun clearPin() {
        setBiometricEnabled(false)
        securityManager.clearPin()
        isPinSet.value = false
    }

    fun setBiometricEnabled(enabled: Boolean) {
        securityManager.setBiometricEnabled(enabled)
        isBiometricEnabled.value = enabled
    }

    fun exportAllToCsv() {
        viewModelScope.launch {
            val allCards = repository.allCards.first()
            exportManager.share(allCards, true)
        }
    }

    fun exportAllToVCard() {
        viewModelScope.launch {
            val allCards = repository.allCards.first()
            exportManager.share(allCards, false)
        }
    }

    fun clearAllData(onCleared: () -> Unit) {
        viewModelScope.launch {
            repository.clearAllCards()
            onCleared()
        }
    }
}
