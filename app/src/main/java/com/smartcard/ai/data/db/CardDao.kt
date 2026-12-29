package com.smartcard.ai.data.db

import androidx.room.*
import com.smartcard.ai.data.model.CardCategory
import com.smartcard.ai.data.model.CardEntity
import com.smartcard.ai.data.model.CardType
import kotlinx.coroutines.flow.Flow

@Dao
interface CardDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCard(card: CardEntity): Long

    @Update
    suspend fun updateCard(card: CardEntity)

    @Delete
    suspend fun deleteCard(card: CardEntity)

    @Query("SELECT * FROM cards WHERE id = :id")
    fun getCardById(id: Long): Flow<CardEntity?>

    @Query("SELECT * FROM cards WHERE id = :id")
    suspend fun getCardByIdDirect(id: Long): CardEntity?

    @Query("SELECT * FROM cards ORDER BY dateAdded DESC")
    fun getAllCards(): Flow<List<CardEntity>>

    @Query("SELECT * FROM cards ORDER BY dateAdded DESC LIMIT :limit")
    fun getRecentCards(limit: Int = 10): Flow<List<CardEntity>>

    @Query("SELECT * FROM cards WHERE category = :category ORDER BY dateAdded DESC")
    fun getCardsByCategory(category: CardCategory): Flow<List<CardEntity>>

    @Query("SELECT * FROM cards WHERE type = :type ORDER BY dateAdded DESC")
    fun getCardsByType(type: CardType): Flow<List<CardEntity>>

    @Query("""
        SELECT * FROM cards
        WHERE name LIKE '%' || :query || '%'
        OR company LIKE '%' || :query || '%'
        OR designation LIKE '%' || :query || '%'
        OR phone LIKE '%' || :query || '%'
        OR whatsapp LIKE '%' || :query || '%'
        OR email LIKE '%' || :query || '%'
        OR website LIKE '%' || :query || '%'
        OR address LIKE '%' || :query || '%'
        OR location LIKE '%' || :query || '%'
        OR capturePlace LIKE '%' || :query || '%'
        OR notes LIKE '%' || :query || '%'
        OR productsOrServices LIKE '%' || :query || '%'
        OR offerOrDiscount LIKE '%' || :query || '%'
        OR ocrRawText LIKE '%' || :query || '%'
        OR tags LIKE '%' || :query || '%'
        ORDER BY dateAdded DESC
    """)
    fun searchCards(query: String): Flow<List<CardEntity>>

    @Query("""
        SELECT * FROM cards
        WHERE (LENGTH(:phone) > 3 AND phone LIKE '%' || :phone || '%')
        OR (LENGTH(:email) > 3 AND LOWER(email) = LOWER(:email))
        OR (LENGTH(:name) > 3 AND LENGTH(:company) > 3 AND LOWER(name) = LOWER(:name) AND LOWER(company) = LOWER(:company))
        OR (LENGTH(:website) > 4 AND LOWER(website) = LOWER(:website))
    """)
    suspend fun findDuplicates(
        phone: String,
        email: String,
        name: String,
        company: String,
        website: String
    ): List<CardEntity>

    @Query("SELECT COUNT(*) FROM cards")
    fun getTotalCardsCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM cards WHERE type = :type")
    fun getCountByType(type: CardType): Flow<Int>

    @Query("SELECT COUNT(*) FROM cards WHERE category = :category")
    fun getCountByCategory(category: CardCategory): Flow<Int>

    @Query("SELECT COUNT(*) FROM cards WHERE followUpDate IS NOT NULL AND isFollowUpCompleted = 0")
    fun getPendingFollowUpsCount(): Flow<Int>

    @Query("SELECT * FROM cards WHERE followUpDate IS NOT NULL AND isFollowUpCompleted = 0 ORDER BY followUpDate ASC")
    fun getPendingFollowUps(): Flow<List<CardEntity>>

    @Query("DELETE FROM cards")
    suspend fun clearAllCards()

    @Query("SELECT EXISTS(SELECT 1 FROM cards WHERE frontImagePath = :path OR backImagePath = :path)")
    suspend fun referencesPhoto(path: String): Boolean
}
