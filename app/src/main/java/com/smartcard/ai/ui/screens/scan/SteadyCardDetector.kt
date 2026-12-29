package com.smartcard.ai.ui.screens.scan

import kotlin.math.abs
import kotlin.math.roundToInt

/** Tracks the four borders independently in a small luminance image around the guide. */
internal class SteadyCardDetector {
    companion object {
        const val W = 144
        const val H = 96
        const val MARGIN = 10
        const val HOLD_MS = 550L
    }

    enum class Hint { ALIGN, HOLD, CAPTURE }
    private data class Edge(val depth: Int, val slope: Float, val sign: Int, val score: Int)
    private var anchor: Crop? = null
    private var steadyMs = 0L
    private var lastGood = 0L
    private var goodFrames = 0
    private var fired = false
    var bounds: Crop? = null
        private set
    var outline: CardOutline? = null
        private set
    var progress = 0f
        private set

    private var displaced = false
    private var consecutive = 0

    // Measure motion against a fixed reference so slow drift cannot follow the filter.
    private fun Crop.matches(other: Crop): Boolean =
        abs(left - other.left) * W <= 6 && abs(right - other.right) * W <= 6 &&
        abs(top - other.top) * H <= 5 && abs(bottom - other.bottom) * H <= 5

    private fun Crop.smooth(next: Crop): Crop {
        fun mix(a: Float, b: Float, size: Int) =
            if (abs(a - b) * size < 1.5f) a else a + (b - a) * .32f
        return Crop(mix(left, next.left, W), mix(top, next.top, H),
            mix(right, next.right, W), mix(bottom, next.bottom, H))
    }

    fun update(frame: IntArray, time: Long): Hint {
        if (fired) return Hint.HOLD
        val previousOutline = outline
        val candidate = detect(frame)
        if (time - lastGood > 400) {
            anchor = null
            bounds = null
            if (candidate == null) outline = null
            progress = 0f
            consecutive = 0
            displaced = false
        }
        if (candidate == null) {
            consecutive = 0
            return if (anchor == null) Hint.ALIGN else Hint.HOLD
        }
        if (anchor?.matches(candidate) != true) {
            // One bad fit should neither move the guide nor take a photo.
            if (anchor != null && !displaced) {
                displaced = true
                consecutive = 0
                outline = previousOutline
                return Hint.HOLD
            }
            anchor = candidate
            steadyMs = 0L
            goodFrames = 0
            consecutive = 0
            bounds = candidate
        } else {
            // Credit short sampling gaps, but never let a long focus loss fill
            // the timer. A second confirmed frame is required before shooting.
            steadyMs += (time - lastGood).coerceIn(0L, 180L)
            bounds = bounds?.smooth(candidate) ?: candidate
        }
        displaced = false
        consecutive++
        lastGood = time
        goodFrames++
        progress = (steadyMs.toFloat() / HOLD_MS).coerceIn(0f, 1f)
        if (progress >= 1f && goodFrames >= 5 && consecutive >= 2) {
            fired = true
            return Hint.CAPTURE
        }
        return Hint.HOLD
    }

    // Fit a sloping line to each edge. Cap contrast votes so a few very dark letters
    // cannot overwhelm a long, faint card border on a light table.
    private fun edge(p: IntArray, start: Int, inward: Int, across: Int, length: Int, limit: Int): Edge? {
        var best: Edge? = null
        for (step in -7..7) {
            val slope = step * .04f
            for (depth in 2..limit / 3) {
                var positive = 0
                var negative = 0
                var strength = 0
                for (i in 0 until 24) {
                    val offset = (i - 12) * length / 44
                    val d = depth + (offset * slope).roundToInt()
                    if (d < 2 || d >= limit - 2) continue
                    val index = start + d * inward + (length / 2 + offset) * across
                    val jump = p[index + inward * 2] - p[index - inward * 2]
                    if (abs(jump) < 10) continue
                    if (jump > 0) positive++ else negative++
                    strength += minOf(32, abs(jump)) + minOf(16, abs(p[index + inward] - p[index - inward]))
                }
                val support = maxOf(positive, negative)
                if (support < 13 || minOf(positive, negative) > 4) continue
                // Verify the winning direction on separate pixels farther from the
                // line. Grain and fabric can mimic short edges at a single scale.
                val sign = positive.compareTo(negative)
                var confirmed = 0
                var checked = 0
                for (i in 0 until 24) {
                    val offset = (i - 12) * length / 44
                    val d = depth + (offset * slope).roundToInt()
                    if (d < 3 || d >= limit - 3) continue
                    val index = start + d * inward + (length / 2 + offset) * across
                    if ((p[index + inward * 3] - p[index - inward * 3]) * sign >= 7) confirmed++
                    checked++
                }
                if (checked >= 12 && confirmed * 5 < checked * 3) continue
                val score = support * 50 + strength - abs(step) * 3 - depth
                if (score > (best?.score ?: 0)) best = Edge(depth, slope, sign, score)
            }
        }
        return best
    }

    private fun detect(p: IntArray): Crop? {
        val left = edge(p, 0, 1, W, H, W) ?: return null
        val right = edge(p, W - 1, -1, W, H, W) ?: return null
        val top = edge(p, 0, W, 1, W, H) ?: return null
        val bottom = edge(p, (H - 1) * W, -W, 1, W, H) ?: return null
        val width = W - left.depth - right.depth
        val height = H - top.depth - bottom.depth
        if (width < 62 || height < 36 || width.toFloat() / height !in 1.12f..2.35f) return null
        if (abs(left.slope + right.slope) > .25f || abs(top.slope + bottom.slope) > .25f) return null
        if (left.sign != right.sign && top.sign != bottom.sign) return null

        // Require printed detail inside the detected card, away from its border.
        var detail = 0
        val xPad = 4 + (height * maxOf(abs(left.slope), abs(right.slope)) / 2).roundToInt()
        val yPad = 4 + (width * maxOf(abs(top.slope), abs(bottom.slope)) / 2).roundToInt()
        for (y in top.depth + yPad until H - bottom.depth - yPad) {
            for (x in left.depth + xPad until W - right.depth - xPad) {
                val i = y * W + x
                if (abs(p[i] - p[i + 1]) > 18 || abs(p[i] - p[i + W]) > 18) detail++
            }
        }
        if (detail < maxOf(15, width * height / 420)) return null

        // Intersect x = a + b*y and y = c + d*x just inside the four fitted borders.
        fun corner(side: Edge, end: Edge, rightSide: Boolean, lower: Boolean): Corner {
            val b = if (rightSide) -side.slope else side.slope
            val d = if (lower) -end.slope else end.slope
            val a = (if (rightSide) W - side.depth - 1.5f else side.depth + 1.5f) - b * (H/2 + .5f)
            val c = (if (lower) H - end.depth - 1.5f else end.depth + 1.5f) - d * (W/2 + .5f)
            val x = (a + b*c) / (1f - b*d)
            return Corner(x, c + d*x)
        }
        outline = CardOutline(listOf(corner(left,top,false,false), corner(right,top,true,false),
            corner(right,bottom,true,true), corner(left,bottom,false,true)))
        fun inset(edge: Edge, span: Int, size: Int): Float =
            ((edge.depth - abs(edge.slope) * span * .6f - 3f) / size).coerceAtLeast(0f)
        return Crop(inset(left, height, W), inset(top, width, H),
            1f - inset(right, height, W), 1f - inset(bottom, width, H))
    }
}
