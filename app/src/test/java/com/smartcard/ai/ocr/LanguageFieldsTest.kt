package com.smartcard.ai.ocr

import org.junit.Assert.*
import org.junit.Test

class LanguageFieldsTest {
    private val extractor = InformationExtractor()

    @Test fun localizedLabelsAndNumerals() {
        for ((label, name) in listOf("الاسم" to "محمد علي", "नाम" to "रवि कुमार", "Nombre" to "José García",
            "Nom" to "Émile Martin", "Имя" to "Иван Петров", "Name" to "Alice Brown")) {
            val details = extractor.extract("$label: $name\n+٩٧١٥٠١٢٣٤٥٦٧\n+९१९८७६५४३२१०")
            assertEquals(name,details.name)
            assertEquals("+971501234567",details.phone)
            assertEquals("+919876543210",details.whatsapp)
        }
    }

    @Test fun organizationsAndTitlesAcrossScripts() {
        for ((company, name, role) in listOf(
            listOf("شركة النور","محمد علي","مدير المبيعات"),
            listOf("भारत कंपनी","रवि कुमार","प्रबंधक"),
            listOf("ООО Восток","Иван Петров","Директор"),
            listOf("Société Lumière","Émile Martin","Directeur"),
            listOf("Grupo Estrella","José García","Gerente"),
            listOf("Green River Ltd","Alice Brown","Manager")
        )) {
            val details = extractor.extract("$name\n$role\n$company")
            assertEquals(company, details.company)
            assertEquals(name, details.name)
            assertEquals(role, details.designation)
        }
    }
}
