package com.smartcard.ai.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import com.googlecode.tesseract.android.TessBaseAPI
import java.io.File
import kotlinx.coroutines.*


internal enum class CardLanguage(val label: String, val code: String) {
    AUTO("Automatic", "eng+ara+rus+hin+fra+spa"),
    ARABIC("Arabic · العربية", "ara"),
    ENGLISH("English", "eng"),
    FRENCH("French · Français", "fra"),
    HINDI("Hindi · हिन्दी", "hin"),
    RUSSIAN("Russian · Русский", "rus"),
    SPANISH("Spanish · Español", "spa");

    fun save(context: Context) {
        context.getSharedPreferences("ocr", Context.MODE_PRIVATE).edit().putString("language", name).apply()
    }
    companion object {
        fun selected(context: Context): CardLanguage {
            val stored = context.getSharedPreferences("ocr", Context.MODE_PRIVATE).getString("language", null)
            return entries.firstOrNull { it.name == stored } ?: AUTO
        }
    }
}

internal class LanguageReader(private val context: Context) {
    private val extractor = InformationExtractor()

    private fun prepare(language: CardLanguage): File {
        val root = File(context.noBackupFilesDir, "ocr-4.1.0-v2")
        val dir = File(root, "tessdata")
        dir.mkdirs()
        for (code in language.code.split('+')) {
            val file = File(dir, "$code.traineddata")
            if (file.length() > 0) continue
            val temp = File.createTempFile(code, ".tmp", dir)
            try {
                context.assets.open("tessdata/" + file.name).use { input ->
                    temp.outputStream().use { output -> input.copyTo(output) }
                }
                check(temp.renameTo(file) || file.exists())
            } finally { temp.delete() }
        }
        return root
    }

    // Only split a pair of columns when there is a clear gutter and both
    // language models recover most of the letters found in the full image.
    private suspend fun readColumns(input: Bitmap, text: String, rotation: Int, arabicLeft: Boolean?): CardReading? {
        val w = input.width
        val h = input.height
        if (w < 400 || h < 150) return null
        val hits = IntArray(w)
        val row = IntArray(w)
        for (y in h/20 until h-h/20 step 2) {
            input.getPixels(row,0,w,0,y,w,1)
            val bg = row[w/40] and 255
            for (x in w/4..3*w/4) {
                if (kotlin.math.abs((row[x] and 255) - bg) > 55) hits[x]++
            }
        }
        var gap = 0
        var best = 0
        var split = 0
        for (x in w/4..3*w/4) {
            gap = if (hits[x] <= h/100) gap+1 else 0
            if (gap > best) { best = gap; split = x-gap/2 }
        }
        // Reflections and borders may fill the gutter. Only try a central
        // split without a clear gap when several rows contain both scripts.
        if (best < w/20) {
            val bilingualRows = text.lines().count { line ->
                line.count { it in '\u0600'..'\u06ff' && it.isLetter() } >= 3 &&
                    line.count { it in 'a'..'z' || it in 'A'..'Z' } >= 3
            }
            if (bilingualRows < 2) return null
            split = w/2
        }
        val left = Bitmap.createBitmap(input,0,0,split,h)
        val right = Bitmap.createBitmap(input,split,0,w-split,h)
        val original = extractor.extract(text)
        // Logical reading order can differ from physical column order on RTL cards.
        val first = arabicLeft ?: (text.firstOrNull(Char::isLetter)?.let { it in '\u0600'..'\u06ff' } == true)
        for (arLeft in listOf(first, !first)) {
            val ar = read(if (arLeft) left else right, CardLanguage.ARABIC,0)
            if (ar.confidence < .6f || ar.text.count { it in '\u0600'..'\u06ff' && it.isLetter() } <
                text.count { it in '\u0600'..'\u06ff' && it.isLetter() } * .9f) continue
            val en = read(if (arLeft) right else left, CardLanguage.ENGLISH,0)
            if (en.confidence < .6f || en.text.count(Char::isLetter) <
                text.count { it in 'A'..'Z' || it in 'a'..'z' } * .9f) continue
            val fields = combineSides(en.fields, ar.fields)
            if (original.email.isNotBlank() && fields.email.isBlank() ||
                original.phone.isNotBlank() && fields.phone.isBlank()) continue
            return CardReading(en.text + "\n" + ar.text, fields, rotation, (en.confidence+ar.confidence)/2)
        }
        return null
    }

    private val directionMarks = Regex("[\u200E\u200F\u202A-\u202E\u2066-\u2069]")

    // Copy geometry while the native result iterator still owns the recognition data.
    private fun layout(api: TessBaseAPI, level: Int): List<CardLine> {
        val it = api.resultIterator ?: return emptyList()
        try {
            val boxes = mutableListOf<CardLine>()
            it.begin()
            do {
                val text = it.getUTF8Text(level).orEmpty().replace(directionMarks,"").trim()
                if (text.isBlank()) continue
                val rect = it.getBoundingRect(level)
                if (!rect.isEmpty) boxes.add(CardLine(text,rect.left,rect.top,rect.width(),rect.height()))
            } while (it.next(level))
            return boxes
        } finally { it.delete() }
    }

    suspend fun read(bitmap: Bitmap, language: CardLanguage, rotation: Int): CardReading {
        val root = withContext(Dispatchers.IO) { prepare(language) }
        val scale = minOf(1f, 1600f / maxOf(bitmap.width, bitmap.height))
        val matrix = Matrix().apply { setScale(scale,scale); postRotate(rotation.toFloat()) }
        val input = Bitmap.createBitmap(bitmap,0,0,bitmap.width,bitmap.height,matrix,true)
        val api = TessBaseAPI()
        val text: String
        val score: Float
        val lines: List<CardLine>
        var arabicLeft: Boolean? = null
        try {
            check(api.init(root.absolutePath, language.code))
            api.pageSegMode = TessBaseAPI.PageSegMode.PSM_SINGLE_BLOCK
            api.setImage(if (input.config == Bitmap.Config.ARGB_8888) input else input.copy(Bitmap.Config.ARGB_8888,false))
            text = api.getUTF8Text().orEmpty().trim().replace(directionMarks,"")
            score = api.meanConfidence() / 100f
            lines = if (text.isEmpty()) emptyList() else layout(api,TessBaseAPI.PageIteratorLevel.RIL_TEXTLINE)
            if (language == CardLanguage.AUTO && text.any { it in '\u0600'..'\u06ff' && it.isLetter() }) {
                arabicLeft = arabicOnLeft(layout(api,TessBaseAPI.PageIteratorLevel.RIL_WORD),input.width)
            }
        } finally { api.recycle() }
        val arabicCount = text.count { it in '\u0600'..'\u06ff' && it.isLetter() }
        val mixed = arabicCount >= 5 && text.count { it in 'a'..'z' || it in 'A'..'Z' } >= 5
        if (language == CardLanguage.AUTO && mixed) {
            readColumns(if (rotation == 0) bitmap else input, text, rotation, arabicLeft)?.let { return it }
        }
        if (!mixed && (language == CardLanguage.ARABIC || arabicCount >= 3)) {
            val rows = readArabicLines(input, root.absolutePath, extractor, rotation)
            if (rows != null && (rows.confidence >= score - .07f ||
                (rows.confidence >= .65f && rows.text.lines().size > text.lines().size && arabicCount > 0 && text.none { it in 'a'..'z' })) &&
                rows.text.count(Char::isLetter) >= text.count(Char::isLetter) * .9f) return rows
        }
        return CardReading(text, extractor.extract(text,lines), rotation, score)
    }
}

internal fun multilingualResult(latin: CardReading, other: CardReading, language: CardLanguage): CardReading {
    val scriptLetters = other.text.count { it.isLetter() &&
        (it in '\u0400'..'\u052f' || it in '\u0600'..'\u06ff' || it in '\u0900'..'\u097f') }
    val useOther = when {
        other.text.count(Char::isLetter) < 2 -> false
        latin.text.isBlank() -> true
        language != CardLanguage.AUTO -> other.confidence >= .30f || !latin.usable
        scriptLetters >= 3 && other.confidence >= .32f -> true
        !latin.usable && other.confidence >= .5f -> true
        else -> false
    }
    if (!useOther) {
        val selected = reconcileCompany(latin, other)
        if (language == CardLanguage.AUTO && latin.fields.email.isBlank() &&
            other.fields.email.isNotBlank() && other.confidence >= .65f) {
            return selected.copy(fields = selected.fields.copy(email = other.fields.email),
                text = latin.text + "\n" + other.fields.email)
        }
        return selected
    }
    // Use structured contacts when a non-Latin language model misreads an email.
    val selected = reconcileCompany(other, latin)
    val fields = selected.fields
    val extra = latin.fields
    return selected.copy(fields = fields.copy(
        phone = fields.phone.ifBlank { extra.phone },
        whatsapp = fields.whatsapp.ifBlank { extra.whatsapp },
        website = fields.website.ifBlank { extra.website },
        email = fields.email.ifBlank { extra.email }
    ))
}
