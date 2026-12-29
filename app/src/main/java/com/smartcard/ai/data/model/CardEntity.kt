package com.smartcard.ai.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class CardType(val displayName: String) {
    BUSINESS("Business Card"),
    ADVERTISEMENT("Advertisement Card"),
    SERVICE("Service Card"),
    PRODUCT("Product Card"),
    RESTAURANT("Restaurant Card"),
    REAL_ESTATE("Real Estate Card"),
    HEALTHCARE("Doctor / Clinic Card"),
    EDUCATION("Education Card"),
    EVENT("Event Card"),
    OTHER("Other Card");

    companion object {
        fun fromString(value: String): CardType {
            return values().firstOrNull { it.name.equals(value, ignoreCase = true) || it.displayName.equals(value, ignoreCase = true) }
                ?: OTHER
        }
    }
}

enum class CardCategory(val displayName: String) {
    CUSTOMERS("Customers"),
    POTENTIAL_CUSTOMERS("Potential Customers"),
    SUPPLIERS("Suppliers"),
    PARTNERS("Partners"),
    SERVICES("Services"),
    PRODUCTS("Products"),
    ADVERTISEMENTS("Advertisements"),
    RESTAURANTS("Restaurants"),
    REAL_ESTATE("Real Estate"),
    HEALTHCARE("Healthcare"),
    EDUCATION("Education"),
    EVENTS("Events"),
    OTHER("Other");

    companion object {
        fun fromString(value: String): CardCategory {
            return values().firstOrNull { it.name.equals(value, ignoreCase = true) || it.displayName.equals(value, ignoreCase = true) }
                ?: OTHER
        }
    }
}

@Entity(tableName = "cards")
data class CardEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val type: CardType = CardType.BUSINESS,
    val name: String = "",
    val company: String = "",
    val designation: String = "",
    val phone: String = "",
    val whatsapp: String = "",
    val email: String = "",
    val website: String = "",
    val address: String = "",
    val location: String = "",
    @androidx.room.ColumnInfo(defaultValue = "''")
    val capturePlace: String = "",
    val category: CardCategory = CardCategory.POTENTIAL_CUSTOMERS,
    val customCategory: String = "",
    val tags: List<String> = emptyList(),
    val notes: String = "",
    val frontImagePath: String = "",
    val backImagePath: String = "",
    val dateAdded: Long = System.currentTimeMillis(),
    val followUpDate: Long? = null,
    val followUpNote: String = "",
    val isFollowUpCompleted: Boolean = false,
    val ocrRawText: String = "",
    val socialLinks: List<String> = emptyList(),
    val offerOrDiscount: String = "",
    val productsOrServices: String = "",
    val eventDetails: String = "",
    val isCloudSynced: Boolean = false
)
