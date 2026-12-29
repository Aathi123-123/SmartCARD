package com.smartcard.ai.ocr

import com.smartcard.ai.data.model.*
import org.junit.Assert.*
import org.junit.Test

class CapturePlaceTest {
    @Test fun worldwideTagsDoNotInferCountriesFromNames() {
        for (place in listOf(
            CapturePlace("Brazil", "São Paulo", "", "Campinas"),
            CapturePlace("Japan", "高知県", "", "高知市"),
            CapturePlace("United Kingdom", "England", "Devon", "Exeter"),
            CapturePlace("Kenya", "", "Nairobi", "Nairobi"),
            CapturePlace("الإمارات", "", "", "دبي"),
            CapturePlace(city = "Kochi"),
            CapturePlace("India", "Kerala", "Kozhikode (Calicut)", "")
        )) assertEquals(place, CapturePlace.decode(place.encode()))
    }

    @Test fun displayOnlyAvailableLevels() {
        assertEquals("Canada › Québec › Montréal", CapturePlace("Canada", "Québec", "", "Montréal").group)
        assertEquals("Singapore", CapturePlace("Singapore", "Singapore", "", "Singapore").label)
        assertEquals("", CapturePlace().encode())
    }

    @Test fun separatesCaptureLocationFromBusinessAddress() {
        val place = CapturePlace("France", "Île-de-France", "Paris", "Paris")
        val card = CardEntity(address = "London", capturePlace = place.encode())
        assertEquals("France › Île-de-France › Paris", CapturePlace.decode(card.capturePlace).group)
        assertEquals("London", card.address)
    }

    @Test fun sortsWorldPlacesThenNewestAndUntitledLast() {
        fun card(id: Long, town: String) = CardEntity(id = id, dateAdded = id,
            capturePlace = CapturePlace(city = town).encode())
        val rows = listOf(card(1, "Toronto"), card(2, ""), card(3, "Berlin"), card(4, "Toronto"))
        assertEquals(listOf(3L, 4L, 1L, 2L), byLocation(rows).map { it.id })
    }
}
