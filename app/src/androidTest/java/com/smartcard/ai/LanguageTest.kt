package com.smartcard.ai

import android.graphics.*
import androidx.test.platform.app.InstrumentationRegistry
import com.smartcard.ai.ocr.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class LanguageTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val samples = mapOf(
        CardLanguage.ARABIC to listOf("شركة النور", "محمد علي", "مدير المبيعات"),
        CardLanguage.ENGLISH to listOf("Green River Ltd", "Alice Brown", "Manager"),
        CardLanguage.FRENCH to listOf("Société Lumière", "Émile Martin", "Directeur"),
        CardLanguage.RUSSIAN to listOf("ООО Восток", "Иван Петров", "Директор"),
        CardLanguage.SPANISH to listOf("Grupo Estrella", "José García", "Gerente"),
        CardLanguage.HINDI to listOf("भारत कंपनी", "रवि कुमार", "प्रबंधक")
    )

    private fun image(rows: List<String>): Bitmap {
        val result = Bitmap.createBitmap(1050, 470, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        canvas.drawColor(Color.WHITE)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 72f
            textAlign = Paint.Align.CENTER
        }
        rows.forEachIndexed { i, row -> canvas.drawText(row,525f,115f + i * 116f, paint) }
        return result
    }

    @Test fun sixLanguageModels() = runBlocking {
        val reader = LanguageReader(context)
        val failures = mutableListOf<String>()
        for ((language,rows) in samples) {
            val reading = reader.read(image(rows),language,0)
            if (!reading.text.contains(rows[1],true)) failures.add("$language -> ${reading.text}")
        }
        assertTrue(failures.toString(),failures.isEmpty())
    }

    @Test fun automaticRecognition() = runBlocking {
        val engine = OcrEngine(context)
        val failures = mutableListOf<String>()
        for ((language,rows) in samples) {
            val text = engine.processCard(image(rows),null,CardLanguage.AUTO).rawText
            if (!text.contains(rows[1],true)) failures.add("$language -> $text")
        }
        assertTrue(failures.toString(),failures.isEmpty())
    }
}
