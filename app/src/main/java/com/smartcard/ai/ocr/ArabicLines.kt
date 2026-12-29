package com.smartcard.ai.ocr

import android.graphics.Bitmap
import com.googlecode.tesseract.android.TessBaseAPI
import kotlin.math.abs

/** Separate well-spaced lines on plain cards. Keep detached dots with their letters. */
internal fun readArabicLines(input: Bitmap, root: String, extractor: InformationExtractor, rotation: Int): CardReading? {
    val w = input.width
    val h = input.height
    if (w < 100 || h < 80) return null
    val pixels = IntArray(w)
    val active = BooleanArray(h)
    for (y in 0 until h) {
        input.getPixels(pixels,0,w,0,y,w,1)
        val left = pixels[w/32] and 255
        val right = pixels[w - 1 - w/32] and 255
        val background = (left + right) / 2
        var count = 0
        for (x in w/32 until w-w/32) {
            if (abs((pixels[x] and 255) - background) > 55) count++
        }
        active[y] = count > w/150
    }
    val bands = mutableListOf<IntRange>()
    var start = -1
    var last = -1
    val gap = (h/40).coerceIn(6,18)
    for (y in 0 until h) {
        if (!active[y]) continue
        if (start < 0 || y - last > gap) {
            if (start >= 0 && last - start >= 10) bands.add(start..last)
            start = y
        }
        last = y
    }
    if (last - start >= 10) bands.add(start..last)
    if (bands.size !in 2..12 || bands.any { it.last-it.first > h*.45f }) return null
    val api = TessBaseAPI()
    try {
        if (!api.init(root,"ara")) return null
        api.pageSegMode = TessBaseAPI.PageSegMode.PSM_SINGLE_LINE
        val lines = mutableListOf<CardLine>()
        var total = 0
        for ((index,band) in bands.withIndex()) {
            val top = maxOf(0, band.first - 28, ((bands.getOrNull(index-1)?.last ?: -band.first) + band.first)/2)
            val bottom = minOf(h, band.last + 29, ((bands.getOrNull(index+1)?.first ?: 2*h-band.last) + band.last)/2)
            val strip = Bitmap.createBitmap(input,0,top,w,bottom-top)
            // A line with detached dots can be classified as noise at one scale.
            // Retry only rejected lines and keep the same confidence threshold.
            for (scale in listOf(1f, .715f, .75f, .65f, 1.2f)) {
                val resized = if (scale == 1f) strip else Bitmap.createScaledBitmap(strip,
                    (w * scale).toInt(), (strip.height * scale).toInt(), true)
                api.setImage(resized)
                val line = api.getUTF8Text().orEmpty().trim().replace(Regex("[\u200E\u200F\u202A-\u202E\u2066-\u2069]"), "")
                if (line.isBlank() || api.meanConfidence() < 45) continue
                total += api.meanConfidence()
                lines.add(CardLine(line,0,band.first,w,band.last-band.first+1))
                break
            }
        }
        if (lines.size < 2) return null
        val text = lines.joinToString("\n") { it.text }
        return CardReading(text,extractor.extract(text,lines),rotation,total/(lines.size*100f))
    } finally { api.recycle() }
}
