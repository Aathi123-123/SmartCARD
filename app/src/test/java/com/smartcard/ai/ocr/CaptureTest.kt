package com.smartcard.ai.ocr

import com.smartcard.ai.ui.screens.scan.SteadyCardDetector
import com.smartcard.ai.ui.screens.scan.SteadyCardDetector.Hint
import com.smartcard.ai.ui.screens.scan.Crop
import com.smartcard.ai.ui.screens.scan.CropDrag
import com.smartcard.ai.ui.screens.scan.toPreview
import org.junit.Assert.*
import org.junit.Test

class CaptureTest {
    @Test fun texturedSurfaceAloneDoesNotTriggerCapture() {
        val random = kotlin.random.Random(42)
        repeat(12) {
            val surface = IntArray(144 * 96) { random.nextInt(70, 145) }
            val detector = SteadyCardDetector()
            for (t in 0L..800L step 100)
                assertNotEquals(Hint.CAPTURE, detector.update(surface, t))
        }
    }

    private fun frame(offset: Int = 0, ink: Boolean = true): IntArray = IntArray(144 * 96) {
        val x = it % 144 - offset
        val y = it / 144
        when {
            x !in 10..133 || y !in 10..85 -> 30
            ink && x in 28..108 && y in 30..54 && y % 8 < 2 -> 60
            else -> 220
        }
    }

    @Test fun firesOnceOnlyAfterSteadyFraming() {
        val detector = SteadyCardDetector()
        for (t in 0L..500L step 100) assertEquals(Hint.HOLD, detector.update(frame(), t))
        assertEquals(Hint.CAPTURE, detector.update(frame(), 600))
        assertNotEquals(Hint.CAPTURE, detector.update(frame(), 1700))
    }

    @Test fun ignoresBlankMovingAndPartialCards() {
        val detector = SteadyCardDetector()
        for (t in 0L..2000L step 100) {
            assertEquals(Hint.ALIGN, detector.update(frame(ink = false), t))
            assertEquals(Hint.ALIGN, detector.update(frame(20), t))
        }
        for (t in 2100L..4100L step 100) {
            assertNotEquals(Hint.CAPTURE, detector.update(frame(if (t % 200L == 0L) 5 else -5), t))
        }
    }

    @Test fun interruptionRestartsHold() {
        val detector = SteadyCardDetector()
        detector.update(frame(), 0)
        assertEquals(Hint.HOLD, detector.update(frame(), 1600))
        assertEquals(Hint.ALIGN, detector.update(IntArray(144 * 96), 2050))
        assertEquals(Hint.HOLD, detector.update(frame(), 2450))
    }

    @Test fun rotatesCropWithPhoto() {
        val bounds = Crop(.125f, .25f, .75f, .875f)
        assertEquals(Crop(.125f, .125f, .75f, .75f), bounds.rotated())
        assertEquals(bounds, bounds.rotated().rotated().rotated().rotated())
    }

    @Test fun reverseSideFillsInMissingDetails() {
        val first = ExtractedInformation(name = "Kim Lee", company = "Silver Oak", phone = "1111111111")
        val second = ExtractedInformation(company = "Branch", email = "kim@example.org", phone = "2222222222")
        val joined = combineSides(first, second)
        assertEquals(first.company, joined.company)
        assertEquals(first.name, joined.name)
        assertEquals(first.phone, joined.phone)
        assertEquals(second.email, joined.email)
        assertEquals(first, combineSides(first, ExtractedInformation()))
    }

    @Test fun detectsSmallerTiltedLowContrastAndDarkCards() {
        for (angle in listOf(-.14, 0.0, .12)) for (paper in listOf(110, 240, 30)) {
            val detector = SteadyCardDetector()
            val input = IntArray(144 * 96) { index ->
                val x = index % 144 - 68
                val y = index / 144 - 50
                val u = x + angle * y
                val v = y - angle * x
                when {
                    kotlin.math.abs(u) > 45 || kotlin.math.abs(v) > 26 -> 95
                    kotlin.math.abs(u) < 32 && kotlin.math.abs(v) < 15 && v.toInt() % 6 == 0 -> 255 - paper
                    else -> paper
                }
            }
            for (i in 0..5) detector.update(input, i * 100L)
            assertEquals("angle=$angle paper=$paper", Hint.CAPTURE, detector.update(input, 600))
            val bounds = requireNotNull(detector.bounds)
            val outline = requireNotNull(detector.outline)
            for (point in outline.points) {
                val x = point.x - 68.5
                val y = point.y - 50.5
                assertTrue("horizontal $point $angle", kotlin.math.abs(x + angle*y) in 41.0..45.5)
                assertTrue("vertical $point $angle", kotlin.math.abs(y - angle*x) in 22.0..26.5)
            }
            assertTrue(bounds.left > 0f && bounds.left < .18f && bounds.right > .78f)
        }
    }

    @Test fun oneDroppedFrameDoesNotRestartHold() {
        val detector = SteadyCardDetector()
        for (t in 0L..500L step 100) detector.update(if (t == 300L) IntArray(144*96) else frame(), t)
        assertEquals(Hint.CAPTURE, detector.update(frame(), 600))
    }

    @Test fun mapsDetectedBoundsToWideAndTallGuides() {
        val area = Crop(10f/144, 10f/96, 134f/144, 86f/96)
        for (portrait in listOf(false, true)) {
            val guide = Crop(.125f, .25f, .875f, .75f)
            assertEquals(guide, area.toPreview(guide, portrait))
        }
    }

    @Test fun resizesEdgesAndMovesCropInsideImage() {
        val crop = Crop(.25f, .25f, .75f, .75f)
        fun drag(x: Float, y: Float) = requireNotNull(CropDrag.hit(crop, x, y, .06f, .06f))
        assertEquals(Crop(.5f,0f,1f,.5f), drag(.5f,.5f).move(2f,-1f))
        assertEquals(Crop(.25f,0f,.75f,.75f), drag(.5f,.25f).move(.7f,-.5f))
        assertEquals(Crop(.25f,.25f,1f,1f), drag(.75f,.75f).move(.5f,.5f))
        assertTrue(drag(.25f,.25f).move(1f,1f).left < .7f)
        assertNull(CropDrag.hit(crop,0f,0f,.06f,.06f))
    }

    @Test fun smallEdgeJitterAndOneBadFitStillCapture() {
        val detector = SteadyCardDetector()
        val offsets = listOf(-2, 2, -2, 6, 2, -2, 2)
        offsets.forEachIndexed { i, offset ->
            assertEquals(if (i == 6) Hint.CAPTURE else Hint.HOLD, detector.update(frame(offset), i * 100L))
        }
    }

    @Test fun focusLossCannotFinishTheTimer() {
        val detector = SteadyCardDetector()
        for (t in 0L..240L step 80) detector.update(frame(), t)
        val before = detector.progress
        for (t in 320L..560L step 80) {
            assertEquals(Hint.HOLD, detector.update(IntArray(144 * 96), t))
            assertEquals(before, detector.progress)
        }
        assertEquals(Hint.HOLD, detector.update(frame(), 620))
        assertEquals(Hint.HOLD, detector.update(frame(), 700))
        assertEquals(Hint.CAPTURE, detector.update(frame(), 780))
    }

    @Test fun steadyCardCapturesOnceAtFasterSamplingRate() {
        val detector = SteadyCardDetector()
        val shots = (0L..1600L step 80).filter { detector.update(frame(), it) == Hint.CAPTURE }
        assertEquals(listOf(560L), shots)
    }

    @Test fun suddenMotionAtShutterTimeBlocksCapture() {
        val detector = SteadyCardDetector()
        for (t in 0L..500L step 100) detector.update(frame(-4), t)
        assertEquals(Hint.HOLD, detector.update(frame(5), 600))
        assertEquals(Hint.HOLD, detector.update(frame(5), 700))
        assertEquals(0f, detector.progress)
    }
}
