package com.lynk03.dash

import com.lynk03.dash.data.DashThemeMode
import com.lynk03.dash.ui.components.CriticallyDampedAngleSmoother
import com.lynk03.dash.ui.components.CriticallyDampedSpeedSmoother
import com.lynk03.dash.ui.components.shortestAngleDeltaDeg
import com.lynk03.dash.ui.theme.paletteFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SmoothGaugePhysicsTest {
    @Test
    fun themesAreExactlyThreeWhiteSeriesPalettes() {
        val modes = DashThemeMode.entries
        assertEquals(3, modes.size)
        modes.forEach { mode ->
            val palette = paletteFor(mode)
            assertTrue("Expected light white theme for $mode", palette.isLight)
            // Confirm bright background luminance (white series)
            assertTrue("Background should be bright for $mode", palette.background.red > 0.85f)
            assertTrue("Background should be bright for $mode", palette.background.green > 0.85f)
            assertTrue("Background should be bright for $mode", palette.background.blue > 0.85f)
            assertTrue("Dial face should be bright for $mode", palette.dialFace.red > 0.95f)
        }
    }

    @Test
    fun criticallyDampedSmootherGlidesMonotonicallyWithoutOvershoot() {
        val smoother = CriticallyDampedSpeedSmoother(initialValue = 0f, omega = 5.2f)
        smoother.setTarget(60f)

        var prev = 0f
        var halfSec = 0f
        var oneSec = 0f
        val frameDt = 1f / 60f
        for (frame in 1..120) {
            val v = smoother.step(frameDt)
            assertTrue("Must not move backwards at frame $frame: $v < $prev", v >= prev)
            assertTrue("Must not overshoot target at frame $frame: $v > 60", v <= 60.001f)
            prev = v
            if (frame == 30) halfSec = v
            if (frame == 60) oneSec = v
        }

        // At 0.5 s it should still be actively gliding (not frozen after 120 ms)
        assertTrue("Expected active glide at 0.5s, got $halfSec", halfSec in 35f..52f)
        // At 1.0 s it should reach >94% of the 1 Hz GNSS target
        assertTrue("Expected >=56 km/h at 1.0s, got $oneSec", oneSec >= 56f)
    }

    @Test
    fun smootherDeceleratesAndSnapsCleanlyToZero() {
        val smoother = CriticallyDampedSpeedSmoother(initialValue = 50f, omega = 5.2f)
        smoother.setTarget(0f)
        var prev = 50f
        repeat(180) {
            val v = smoother.step(1f / 60f)
            assertTrue("Must decelerate monotonically: $v > $prev", v <= prev)
            assertTrue("Must never go negative: $v", v >= 0f)
            prev = v
        }
        assertEquals(0f, smoother.current, 0f)
        assertEquals(0f, smoother.velocity, 0f)
        assertTrue(smoother.isSettled)
    }

    @Test
    fun smootherClampsLargeFrameDtSafely() {
        val smoother = CriticallyDampedSpeedSmoother(initialValue = 0f, omega = 5.2f)
        smoother.setTarget(100f)
        val afterSpike = smoother.step(5.0f) // huge stall dt clamped to 0.05s
        assertTrue("Expected bounded advance after dt spike, got $afterSpike", afterSpike in 0f..15f)
        assertFalse(smoother.isSettled)
    }

    @Test
    fun compassUsesShortestWrapAroundPath() {
        assertEquals(2f, shortestAngleDeltaDeg(359f, 1f), 0.001f)
        assertEquals(-2f, shortestAngleDeltaDeg(1f, 359f), 0.001f)
        assertEquals(180f, shortestAngleDeltaDeg(0f, 180f), 0.001f)

        val angleSmoother = CriticallyDampedAngleSmoother(initialDeg = 359f)
        angleSmoother.setTargetDeg(1f)
        repeat(90) { angleSmoother.step(1f / 60f) }
        // Should land near 361° (≡ 1° mod 360), having turned +2°, never backwards through 180°
        assertEquals(361f, angleSmoother.currentDeg, 0.25f)
    }
}
