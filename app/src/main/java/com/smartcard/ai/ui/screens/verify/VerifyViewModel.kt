package com.smartcard.ai.ui.screens.verify

import android.graphics.Bitmap
import androidx.compose.runtime.*
import com.smartcard.ai.ocr.ImageProcessor
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartcard.ai.data.model.CardEntity
import com.smartcard.ai.data.repository.CardRepository
import com.smartcard.ai.notification.FollowUpNotificationManager
import com.smartcard.ai.ocr.OcrProcessResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class VerifyViewModel(
    private val repository: CardRepository,
    private val followUpNotificationManager: FollowUpNotificationManager,
    private val images: ImageProcessor
) : ViewModel() {

    private val _cardState = MutableStateFlow<CardEntity?>(null)
    val cardState: StateFlow<CardEntity?> = _cardState

    private val _duplicates = MutableStateFlow<List<CardEntity>>(emptyList())
    val duplicates: StateFlow<List<CardEntity>> = _duplicates

    private val _showDuplicateDialog = MutableStateFlow(false)
    val showDuplicateDialog: StateFlow<Boolean> = _showDuplicateDialog

    private val _isBlurry = MutableStateFlow(false)
    val isBlurry: StateFlow<Boolean> = _isBlurry

    var photos by mutableStateOf<List<Bitmap>>(emptyList())
        private set
    var saving by mutableStateOf(false)
        private set
    var saveFailed by mutableStateOf(false)
        private set

    private var lastReading: CardEntity? = null
    var alternateCompany by mutableStateOf("")
        private set

    fun setInitialOcrResult(ocrResult: OcrProcessResult) {
        alternateCompany = ocrResult.alternateCompany
        photos = listOfNotNull(ocrResult.processedImage.bitmap, ocrResult.backImage?.bitmap)
        saveFailed = false
        _isBlurry.value = ocrResult.processedImage.isBlurry || ocrResult.backImage?.isBlurry == true
        val info = ocrResult.extractedInfo
        val classif = ocrResult.classification

        val next = CardEntity(
            type = classif.cardType,
            name = info.name,
            company = info.company,
            designation = info.designation,
            phone = info.phone,
            whatsapp = info.whatsapp,
            email = info.email,
            website = info.website,
            address = info.address,
            location = info.location,
            capturePlace = ocrResult.capturePlace,
            category = classif.suggestedCategory,
            tags = info.tags,
            ocrRawText = ocrResult.rawText,
            socialLinks = info.socialLinks,
            offerOrDiscount = info.offerOrDiscount,
            productsOrServices = info.productsOrServices,
            eventDetails = info.eventDetails
        )
        // Going back to crop or add a side should not undo manual corrections.
        val edited = _cardState.value
        val original = lastReading
        lastReading = next
        _cardState.value = if (edited == null || original == null) next else next.copy(
            type = if (edited.type != original.type) edited.type else next.type,
            category = if (edited.category != original.category) edited.category else next.category,
            name = if (edited.name != original.name) edited.name else next.name,
            company = if (edited.company != original.company) edited.company else next.company,
            designation = if (edited.designation != original.designation) edited.designation else next.designation,
            phone = if (edited.phone != original.phone) edited.phone else next.phone,
            whatsapp = if (edited.whatsapp != original.whatsapp) edited.whatsapp else next.whatsapp,
            email = if (edited.email != original.email) edited.email else next.email,
            website = if (edited.website != original.website) edited.website else next.website,
            address = if (edited.address != original.address) edited.address else next.address,
            capturePlace = if (edited.capturePlace != original.capturePlace) edited.capturePlace else next.capturePlace,
            productsOrServices = if (edited.productsOrServices != original.productsOrServices) edited.productsOrServices else next.productsOrServices,
            offerOrDiscount = if (edited.offerOrDiscount != original.offerOrDiscount) edited.offerOrDiscount else next.offerOrDiscount,
            notes = edited.notes
        )
    }

    fun updateCardField(transform: (CardEntity) -> CardEntity) {
        _cardState.value = _cardState.value?.let { old ->
            val edited = transform(old)
            if (old.company == edited.company) edited else {
                val tags = edited.tags - ("#" + old.company.replace(" ", ""))
                val newTag = edited.company.filterNot(Char::isWhitespace)
                edited.copy(tags = if (newTag.isEmpty()) tags else (tags + "#$newTag").distinct())
            }
        }
    }

    fun checkForDuplicatesAndSave(onSaveCompleted: (Long) -> Unit) {
        val currentCard = _cardState.value ?: return
        viewModelScope.launch {
            val dupes = repository.findDuplicates(currentCard)
            if (dupes.isNotEmpty()) {
                _duplicates.value = dupes
                _showDuplicateDialog.value = true
            } else {
                saveCardDirectly(currentCard, onSaveCompleted)
            }
        }
    }

    private fun persist(card: CardEntity, merge: Boolean, onSaved: (Long) -> Unit) {
        if (saving) return
        saving = true
        saveFailed = false
        val sides = photos
        viewModelScope.launch {
            val id = try {
                withContext(Dispatchers.IO) {
                    val files = mutableListOf<File>()
                    try {
                        for (side in sides) files.add(images.save(side))
                        val record = card.copy(
                            frontImagePath = files.firstOrNull()?.absolutePath ?: card.frontImagePath,
                            backImagePath = files.getOrNull(1)?.absolutePath ?: card.backImagePath
                        )
                        if (merge) {
                            repository.updateCard(record)
                            record.id
                        } else repository.insertCard(record)
                    } catch (e: Exception) {
                        files.forEach { it.delete() }
                        throw e
                    }
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                saveFailed = true
                _showDuplicateDialog.value = false
                return@launch
            } finally {
                saving = false
            }
            if (!merge && card.followUpDate != null) followUpNotificationManager.scheduleFollowUp(card.copy(id = id))
            _showDuplicateDialog.value = false
            photos = emptyList()
            onSaved(id)
        }
    }

    fun saveCardDirectly(card: CardEntity, onSaveCompleted: (Long) -> Unit) {
        persist(card, false, onSaveCompleted)
    }

    fun mergeDuplicates(existingCardId: Long, onSaveCompleted: (Long) -> Unit) {
        viewModelScope.launch {
            val currentCard = _cardState.value ?: return@launch
            val existing = repository.getCardByIdDirect(existingCardId) ?: return@launch

            val merged = existing.copy(
                name = currentCard.name.ifEmpty { existing.name },
                company = currentCard.company.ifEmpty { existing.company },
                designation = currentCard.designation.ifEmpty { existing.designation },
                phone = currentCard.phone.ifEmpty { existing.phone },
                whatsapp = currentCard.whatsapp.ifEmpty { existing.whatsapp },
                email = currentCard.email.ifEmpty { existing.email },
                website = currentCard.website.ifEmpty { existing.website },
                address = currentCard.address.ifEmpty { existing.address },
                capturePlace = currentCard.capturePlace.ifBlank { existing.capturePlace },
                notes = (existing.notes + "\n" + currentCard.notes).trim(),
                ocrRawText = currentCard.ocrRawText.ifBlank { existing.ocrRawText },
                tags = (existing.tags + currentCard.tags).distinct()
            )
            persist(merged, true, onSaveCompleted)
        }
    }

    fun dismissDuplicateDialog() {
        _showDuplicateDialog.value = false
    }
}
