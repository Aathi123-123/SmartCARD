package com.smartcard.ai.data.db

import androidx.room.TypeConverter
import com.smartcard.ai.data.model.CardCategory
import com.smartcard.ai.data.model.CardType

class Converters {
    @TypeConverter
    fun fromCardType(type: CardType): String = type.name

    @TypeConverter
    fun toCardType(value: String): CardType = CardType.fromString(value)

    @TypeConverter
    fun fromCardCategory(category: CardCategory): String = category.name

    @TypeConverter
    fun toCardCategory(value: String): CardCategory = CardCategory.fromString(value)

    @TypeConverter
    fun fromListString(list: List<String>): String = list.joinToString(";;;")

    @TypeConverter
    fun toListString(value: String): List<String> {
        if (value.isBlank()) return emptyList()
        return value.split(";;;").map { it.trim() }.filter { it.isNotEmpty() }
    }
}
