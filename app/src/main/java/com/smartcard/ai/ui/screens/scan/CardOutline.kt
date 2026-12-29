package com.smartcard.ai.ui.screens.scan

import android.graphics.*
import kotlin.math.hypot
import kotlin.math.roundToInt

internal data class Corner(val x: Float, val y: Float)
internal data class CardOutline(val points: List<Corner>) {
    fun toPreview(guide: Crop, transpose: Boolean): CardOutline? {
        val margin = SteadyCardDetector.MARGIN
        val mapped = points.map {
            val u = (it.x - margin) / (SteadyCardDetector.W - margin * 2)
            val v = (it.y - margin) / (SteadyCardDetector.H - margin * 2)
            Corner(guide.left + (if (transpose) v else u) * (guide.right - guide.left),
                guide.top + (if (transpose) u else v) * (guide.bottom - guide.top))
        }
        if (mapped.any { it.x !in 0f..1f || it.y !in 0f..1f }) return null
        return CardOutline(if (transpose) listOf(mapped[0], mapped[3], mapped[2], mapped[1]) else mapped)
    }

    fun straighten(source: Bitmap): Bitmap? {
        val pixels = points.map { Corner(it.x * source.width, it.y * source.height) }
        fun distance(a: Int, b: Int) = hypot(pixels[a].x - pixels[b].x, pixels[a].y - pixels[b].y)
        val w = ((distance(0,1) + distance(2,3)) / 2).roundToInt()
        val h = ((distance(1,2) + distance(3,0)) / 2).roundToInt()
        if (minOf(w,h) < 32) return null
        val transform = Matrix()
        val from = pixels.flatMap { listOf(it.x,it.y) }.toFloatArray()
        val to = floatArrayOf(0f,0f,w.toFloat(),0f,w.toFloat(),h.toFloat(),0f,h.toFloat())
        if (!transform.setPolyToPoly(from,0,to,0,4)) return null
        val result = Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888)
        Canvas(result).drawBitmap(source, transform, Paint(Paint.FILTER_BITMAP_FLAG))
        return result
    }
}
