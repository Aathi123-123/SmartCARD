package com.smartcard.ai.data.model

/** The phone's capture place is independent of the postal address read by OCR. */
data class CapturePlace(
    val country: String = "",
    val state: String = "",
    val district: String = "",
    val city: String = ""
) {
    private fun levels() = listOf(country, state, district, city)
    val label get() = levels().filter { it.isNotBlank() }.distinctBy { it.lowercase() }.joinToString(" › ")
    // Countries differ in administrative levels. Group by city when no district is supplied.
    val group get() = if (district.isBlank()) label else copy(city = "").label

    fun encode(): String {
        val parts = levels().map { it.replace('|', ' ').trim() }
        return if (parts.all { it.isBlank() }) "" else parts.joinToString("|")
    }

    companion object {
        fun decode(value: String): CapturePlace {
            val parts = value.split('|')
            return if (parts.size == 4) CapturePlace(parts[0], parts[1], parts[2], parts[3]) else CapturePlace()
        }
    }
}

internal fun byLocation(cards: List<CardEntity>): List<CardEntity> {
    val places = cards.associate { it.capturePlace to CapturePlace.decode(it.capturePlace) }
    return cards.sortedWith(compareBy<CardEntity> { it.capturePlace.isBlank() }
        .thenBy { places.getValue(it.capturePlace).group.lowercase() }
        .thenBy { places.getValue(it.capturePlace).city.lowercase() }
        .thenByDescending { it.dateAdded }.thenByDescending { it.id })
}
