package com.smartcard.ai.ocr

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class MixedLayoutTest {
    private val extractor = InformationExtractor()

    @Test fun mixedRowsInEitherDirectionKeepFieldsSeparate() {
        val pairs = listOf("Al Noor Trading LLC" to "شركة النور", "Mohammed Ali" to "محمد علي",
            "Sales Manager" to "مدير المبيعات")
        for (separator in listOf(" ", " | ", "\n")) for (reverse in listOf(false,true)) {
            val rows = pairs.joinToString("\n") { (en,ar) ->
                if (reverse) ar + separator + en else en + separator + ar
            }
            val f = extractor.extract("$rows\nali@example.com\n+٩٧١٥٠١٢٣٤٥٦٧")
            assertEquals("Al Noor Trading LLC", f.company)
            assertEquals("Mohammed Ali", f.name)
            assertEquals("Sales Manager", f.designation)
            assertEquals("+971501234567", f.phone)
            assertEquals("ali@example.com", f.email)
        }
    }

    @Test fun reversedInternationalPhoneGroupsOnArabicCards() {
        assertEquals("+12025550142", extractor.extract("محمد علي\n0142 555 202 1+").phone)
        assertEquals("+971501234567", extractor.extract("محمد علي\n٤٥٦٧ ١٢٣ ٥٠ ٩٧١+").phone)
        assertEquals("+971501234567", extractor.extract("محمد علي\n+971 50 123 4567").phone)
        assertEquals("01425552021", extractor.extract("محمد علي\n0142 555 202 1").phone)
    }

    @Test fun choosesColumnFromCoordinatesInsteadOfTextOrder() {
        fun box(txt:String,x:Int) = CardLine(txt,x,20,100,25)
        val boxes = listOf(box("Maria",700),box("شركة",30),box("Manager",710),box("مدير",50))
        assertEquals(true, arabicOnLeft(boxes,1000))
        assertEquals(false, arabicOnLeft(boxes.map { it.copy(left=900-it.left) },1000))
        assertNull(arabicOnLeft(boxes.map { it.copy(left=240) },1000))
    }

    @Test fun largeNameUnderRoleWithSideLogo() {
        val boxes = listOf(CardLine("SALES DIRECTOR",40,130,230,18),
            CardLine("ANA MARTIN",40,155,260,44),CardLine("Copper Pine",500,125,250,34),
            CardLine("ana@example.org",40,250,185,20),CardLine("1234567890",40,290,180,20))
        for (seed in 1..12) {
            val lines = boxes.shuffled(kotlin.random.Random(seed))
            val result = extractor.extract(lines.joinToString("\n") { it.text },lines)
            assertEquals("Copper Pine",result.company)
            assertEquals("ANA MARTIN",result.name)
        }
    }

    @Test fun companyInFooterWithSubdomainEmail() {
        val info = extractor.extract("ANA MARTIN\nDirector\nCopper Pine\nana@mail.copperpine.co.uk")
        assertEquals("Copper Pine", info.company)
        assertEquals("ANA MARTIN", info.name)
    }

    @Test fun fillMissingCompanyOnlyWithMatchingContactAndName() {
        val f = ExtractedInformation(name="Sam Lee",email="sam@example.org")
        val first = CardReading("Sam Lee", f)
        val second = CardReading("Copper Pine",f.copy(company="Copper Pine"),confidence=.9f)
        assertEquals("Copper Pine",reconcileCompany(first,second).fields.company)
        assertSame(first,reconcileCompany(first,second.copy(confidence=.2f)))
        assertSame(first,reconcileCompany(first,second.copy(rotation=90)))
        assertSame(first,reconcileCompany(first,second.copy(fields=second.fields.copy(email="other@example.org"))))
        val known = first.copy(fields=f.copy(company="Silver Pine"))
        val review = reconcileCompany(known,second)
        assertEquals("Silver Pine",review.fields.company)
        assertEquals("Copper Pine",review.alternateCompany)
    }

    @Test fun confidentUprightCardDoesNotRequireThreeOtherRotations() = runBlocking {
        var calls = 0
        readOrientations(false) { calls++
            CardReading("Sam Lee\nDirector\nsam@example.org",
                ExtractedInformation(name="Sam Lee",designation="Director",email="sam@example.org"),confidence=.94f)
        }
        assertEquals(1,calls)
    }
}
