package com.smartcard.ai.data.repository

import com.smartcard.ai.data.db.CardDao
import com.smartcard.ai.data.model.CardCategory
import com.smartcard.ai.data.model.CardEntity
import com.smartcard.ai.data.model.CardType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import java.io.File

class CardRepository(private val cardDao: CardDao, private val context: android.content.Context? = null) {
    private suspend fun cleanPhotos(cards: List<CardEntity>) = withContext(Dispatchers.IO) {
        val app = context ?: return@withContext
        val directory = File(app.filesDir, "card_images").canonicalFile
        for (path in cards.flatMap { listOf(it.frontImagePath, it.backImagePath) }.distinct()) {
            if (path.isBlank() || cardDao.referencesPhoto(path)) continue
            val file = File(path)
            if (file.parentFile == directory && file.isFile) file.delete()
        }
    }
    val allCards: Flow<List<CardEntity>> = cardDao.getAllCards()
    val recentCards: Flow<List<CardEntity>> = cardDao.getRecentCards(10)
    val pendingFollowUps: Flow<List<CardEntity>> = cardDao.getPendingFollowUps()
    val totalCardsCount: Flow<Int> = cardDao.getTotalCardsCount()
    val pendingFollowUpsCount: Flow<Int> = cardDao.getPendingFollowUpsCount()

    fun getCardsByCategory(category: CardCategory): Flow<List<CardEntity>> {
        return cardDao.getCardsByCategory(category)
    }

    fun getCardsByType(type: CardType): Flow<List<CardEntity>> {
        return cardDao.getCardsByType(type)
    }

    fun getCountByType(type: CardType): Flow<Int> {
        return cardDao.getCountByType(type)
    }

    fun searchCards(query: String): Flow<List<CardEntity>> {
        return cardDao.searchCards(query)
    }

    fun getCardById(id: Long): Flow<CardEntity?> {
        return cardDao.getCardById(id)
    }

    suspend fun getCardByIdDirect(id: Long): CardEntity? {
        return cardDao.getCardByIdDirect(id)
    }

    suspend fun insertCard(card: CardEntity): Long {
        return cardDao.insertCard(card)
    }

    suspend fun updateCard(card: CardEntity) {
        val old = cardDao.getCardByIdDirect(card.id)
        cardDao.updateCard(card)
        if (old != null && (old.frontImagePath != card.frontImagePath || old.backImagePath != card.backImagePath))
            cleanPhotos(listOf(old))
    }

    suspend fun deleteCard(card: CardEntity) {
        cardDao.deleteCard(card)
        cleanPhotos(listOf(card))
    }

    suspend fun findDuplicates(card: CardEntity): List<CardEntity> {
        return cardDao.findDuplicates(
            phone = card.phone.replace(Regex("[^0-9+]"), ""),
            email = card.email.trim(),
            name = card.name.trim(),
            company = card.company.trim(),
            website = card.website.trim()
        ).filter { it.id != card.id }
    }

    suspend fun clearAllCards() {
        val previous = allCards.first()
        cardDao.clearAllCards()
        cleanPhotos(previous)
        context?.let { app ->
            val reminders = com.smartcard.ai.notification.FollowUpNotificationManager(app)
            previous.filter { it.followUpDate != null }.forEach { reminders.cancelFollowUp(it.id) }
        }
    }
}
