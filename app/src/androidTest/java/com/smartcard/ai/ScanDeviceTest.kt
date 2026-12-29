package com.smartcard.ai

import androidx.test.platform.app.InstrumentationRegistry
import com.smartcard.ai.ui.screens.scan.CaptureLocation
import com.smartcard.ai.ui.screens.scan.SteadyCardDetector
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class ScanDeviceTest {
    @Test fun jitterThenCaptureOnce() {
        val detector = SteadyCardDetector()
        val shots = mutableListOf<Int>()
        for (i in 0..12) {
            val frame = IntArray(144 * 96) {
                val x = it % 144 + if (i % 2 == 0) 2 else -2
                val y = it / 144
                when {
                    i == 3 || x !in 10..133 || y !in 10..85 -> 30
                    x in 28..108 && y in 30..54 && y % 8 < 2 -> 60
                    else -> 220
                }
            }
            if (detector.update(frame, i * 120L) == SteadyCardDetector.Hint.CAPTURE) shots.add(i)
        }
        assertEquals(listOf(5), shots)
    }

    // Requires an opted-in phone with location enabled. Never log or store the place.
    @Test fun automaticPlace() {
        org.junit.Assume.assumeTrue(InstrumentationRegistry.getArguments().getString("liveLocation") == "true")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        org.junit.Assume.assumeTrue(CaptureLocation.enabled(context) && CaptureLocation.permitted(context))
        val runner = InstrumentationRegistry.getInstrumentation()
        val intent = android.content.Intent(context, MainActivity::class.java)
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        val activity = runner.startActivitySync(intent)
        try {
            runner.waitForIdleSync()
            assertTrue("SmartCard needs the foreground", activity.hasWindowFocus())
            val place = runBlocking { CaptureLocation.lookup(context, null) }
            assertTrue("No place returned", place.isNotBlank())
        } finally {
            runner.runOnMainSync { activity.finish() }
        }
    }
}
