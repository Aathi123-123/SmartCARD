package com.smartcard.ai.export

import org.junit.Assert.*
import org.junit.Test

class ExportTextTest {
    @Test fun csvKeepsUserInputInOneTextField() {
        for (prefix in listOf("=", "+", "-", "@", "\t=", "  +", "\uFEFF=")) {
            assertTrue(escapeCsv(prefix + "123").startsWith("\"'"))
        }
        assertEquals("\"Ali, \"\"A\"\"\r\nعلي\"",escapeCsv("Ali, \"A\"\r\nعلي"))
    }
    @Test fun vcardKeepsNotesOnOneLine() {
        assertEquals("Team\\; A\\, B\\nTitle",vCardText("Team; A, B\r\nTitle"))
        assertFalse(vCardText("Ali\nTitle").contains('\n'))
    }
}
