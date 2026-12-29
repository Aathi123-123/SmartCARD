package com.smartcard.ai.ocr

import com.smartcard.ai.data.model.CardType
import org.junit.Assert.*
import org.junit.Test

class CardOcrTest {
    private val extractor = InformationExtractor()
    private fun read(text: String) = CardReading(text, extractor.extract(text))
    private fun type(text: String) = CardClassifier().classify(text, read(text).fields).cardType

    @Test fun keepsLongOrganizationAndSharedAddressWords() {
        val card = read("""Vincent Martin
Sales Manager
New India Institute of Science & Technology Pvt. Ltd.
12 Institute Road, Kochi
9876543210
9123456789""").fields
        assertEquals("New India Institute of Science & Technology Pvt. Ltd.", card.company)
        assertEquals("Vincent Martin", card.name)
        assertEquals("Sales Manager", card.designation)
        assertEquals("12 Institute Road, Kochi", card.address)
        assertEquals("9876543210", card.phone)
        assertEquals("9123456789", card.whatsapp)
    }

    @Test fun preservesAcronymsAndInitials() {
        val card = read("Organisation: A & B IT\nName: R. K. Singh\nDesignation: Director").fields
        assertEquals("A & B IT", card.company)
        assertEquals("R. K. Singh", card.name)
        assertEquals("Director", card.designation)
    }

    @Test fun usesDomainAndRepairsSpacing() {
        val card = read("Blue River\nMaya Chen\nSenior Engineer\nEmail: maya @ blueRiver . com\nwww . blueriver . com").fields
        assertEquals("Blue River", card.company)
        assertEquals("Maya Chen", card.name)
        assertEquals("maya@blueRiver.com", card.email)
        assertEquals("https://www.blueriver.com", card.website)
    }

    @Test fun handlesWrappedLegalSuffix() {
        val card = read("Arun Kumar\nGreen Leaf Solutions\nPvt. Ltd.\nDirector").fields
        assertEquals("Green Leaf Solutions Pvt. Ltd.", card.company)
        assertEquals("Arun Kumar", card.name)
    }

    @Test fun keepsBrandWithoutPerson() {
        val card = read("SECUREXPERT\nPROTECT • DETECT • RESPOND\ninfo@securexpert.com").fields
        assertEquals("SECUREXPERT", card.company)
        assertEquals("", card.name)
    }

    @Test fun separatesCapsNameAndBrand() {
        val card = read("SECUREXPERT\nAHAMMED ALI KHAN\nCYBERSECURITY ENGINEER").fields
        assertEquals("SECUREXPERT", card.company)
        assertEquals("AHAMMED ALI KHAN", card.name)
        assertEquals("CYBERSECURITY ENGINEER", card.designation)
    }

    @Test fun avoidsPartialKeywordMatches() {
        assertEquals(CardType.BUSINESS, type("Current Exports\nSales Manager\nVincent Martin"))
        assertEquals(CardType.BUSINESS, type("Acme Systems\nSoftware Developer\nAlex Chen"))
        assertEquals(CardType.REAL_ESTATE, type("Sunrise Realty"))
        assertEquals(CardType.HEALTHCARE, type("Dr. Mira Roy\nCity Hospital"))
        assertEquals(CardType.EDUCATION, type("National Institute of Science"))
    }

    @Test fun rejectsNoiseAndKeepsBestWholeReading() {
        assertFalse(read("   ").usable)
        assertFalse(read(".. 1 | ?").usable)
        val partial = read("John Doe")
        val full = read("John Doe\nAcme Ltd\njohn@acme.com")
        assertTrue(partial.needsRetry)
        assertFalse(full.needsRetry)
        assertSame(full, partial.betterOf(full))
        assertSame(full, full.betterOf(partial))
    }
    @Test fun distinguishesJobPhrasesFromOrganizations() {
        for (role in listOf("Tech Lead", "Director of Engineering", "Co-Founder")) {
            val card = read("Mira Rao\n$role\nAcme Systems").fields
            assertEquals("Acme Systems", card.company)
            assertEquals(role, card.designation)
            assertEquals("Mira Rao", card.name)
        }
    }

    @Test fun keepsShortBrandAndIgnoresContactLabels() {
        assertFalse(read("Email:\nTel.\nwww").usable)
        val card = read("HP\nTel. 9876543210").fields
        assertEquals("HP", card.company)
        assertEquals("", card.name)
    }

    @Test fun handlesPublicInstitutionsAndExplicitWhatsApp() {
        val card = read("Ministry of Education, India\nWhatsApp: +91 98765 43210\nTel: 08012345678").fields
        assertEquals("Ministry of Education, India", card.company)
        assertEquals("+919876543210", card.whatsapp)
    }

    @Test fun companyInAnySectionAndShuffledOcrOrder() {
        val positions = listOf(300 to 5, 300 to 390, 300 to 210, 10 to 110, 580 to 110)
        for ((x, y) in positions) {
            val lines = listOf(
                CardLine("Silver Birch", x, y, 230, 45),
                CardLine("Meera Rao", 300, 100, 150, 25),
                CardLine("Designer", 300, 132, 120, 18),
                CardLine("9876543210", 300, 285, 160, 20),
                CardLine("meera@gmail.com", 300, 315, 190, 20),
                CardLine("Made for you", 300, 350, 130, 16)
            )
            for (seed in 1..10) {
                val shuffled = lines.shuffled(kotlin.random.Random(seed))
                val info = extractor.extract(shuffled.joinToString("\n") { it.text }, shuffled)
                assertEquals("Silver Birch", info.company)
                assertEquals("Meera Rao", info.name)
                assertEquals("Designer", info.designation)
            }
        }
    }

    @Test fun explicitCompanyBeatsLargerPersonalName() {
        val lines = listOf(CardLine("Company: Wild Rose", 0, 150, 200, 17),
            CardLine("MARIA SMITH", 0, 0, 250, 52), CardLine("Director", 0, 60, 120, 19))
        val result = extractor.extract(lines.joinToString("\n") { it.text }, lines)
        assertEquals("Wild Rose", result.company)
        assertEquals("MARIA SMITH", result.name)
    }

    @Test fun triesQuarterTurnsAndStopsAtStrongReading() = kotlinx.coroutines.runBlocking {
        for (portrait in listOf(true, false)) for (angle in listOf(0, 90, 180, 270)) {
            val attempts = mutableListOf<Int>()
            val result = readOrientations(portrait) { rotation ->
                attempts.add(rotation)
                if (rotation == angle) read("Cedar Labs\nhello@cedar.com").copy(rotation = rotation)
                else read("noise").copy(rotation = rotation)
            }
            assertEquals(angle, result.rotation)
            assertEquals(angle, attempts.last())
            assertEquals(0, attempts.first())
            assertEquals(attempts.size, attempts.distinct().size)
            assertEquals("Cedar Labs", result.fields.company)
        }
    }

    @Test fun keepsStrongestIncompleteReadingWhenNoRotationIsComplete() = kotlinx.coroutines.runBlocking {
        val result = readOrientations(false) { rotation ->
            read(if (rotation == 180) "Violet Labs\nArun Das" else "").copy(rotation = rotation)
        }
        assertEquals(180, result.rotation)
        assertEquals("Violet Labs", result.fields.company)
    }
}
