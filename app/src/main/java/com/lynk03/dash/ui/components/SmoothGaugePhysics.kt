package com.lynk03.dash.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import kotlin.math.abs
import kotlin.math.exp

/**
 * Pure Kotlin critically damped spring-damper ($\zeta = 1.0$) using the exact analytical step
 * solution. Unconditionally stable at any frame interval, produces strictly zero overshoot on
 * step inputs, and bridges 1 Hz CS11_A4 GNSS fixes into continuous 60/120 Hz needle motion.
 *
 * At default [omega] = `5.2f` rad/s:
 * - t = 0.50 s -> ~74% of step covered
 * - t = 0.80 s -> ~92% of step covered
 * - t = 1.00 s -> ~96.5% of step covered
 */
class CriticallyDampedSpeedSmoother(
    initialValue: Float = 0f,
    private val omega: Float = DEFAULT_SPEED_OMEGA,
    private val maxDtSeconds: Float = MAX_FRAME_DT_SECONDS,
    private val settleEpsilon: Float = 0.03f,
    private val snapZeroEpsilon: Float = 0.12f,
) {
    var current: Float = initialValue
        private set

    var velocity: Float = 0f
        private set

    var target: Float = initialValue
        private set

    fun setTarget(nextTarget: Float) {
        target = if (nextTarget.isFinite()) nextTarget else target
    }

    fun snapTo(value: Float) {
        val clean = if (value.isFinite()) value else 0f
        current = clean
        target = clean
        velocity = 0f
    }

    val isSettled: Boolean
        get() = abs(current - target) <= settleEpsilon && abs(velocity) <= settleEpsilon * 4f

    fun step(dtSeconds: Float): Float {
        if (!dtSeconds.isFinite() || dtSeconds <= 0f) return current
        val dt = dtSeconds.coerceAtMost(maxDtSeconds)
        val x0 = current - target
        val c2 = velocity + omega * x0
        val expTerm = exp(-omega * dt)
        val newX = (x0 + c2 * dt) * expTerm
        val newV = (c2 - omega * (x0 + c2 * dt)) * expTerm
        current = target + newX
        velocity = newV

        if (target == 0f && abs(current) <= snapZeroEpsilon && abs(velocity) <= 0.6f) {
            current = 0f
            velocity = 0f
        } else if (abs(current - target) <= settleEpsilon && abs(velocity) <= settleEpsilon * 4f) {
            current = target
            velocity = 0f
        }
        return current
    }

    companion object {
        const val DEFAULT_SPEED_OMEGA = 5.2f
        const val DEFAULT_ANGLE_OMEGA = 6.0f
        const val MAX_FRAME_DT_SECONDS = 0.05f
    }
}

/** Shortest signed angular difference from [fromDeg] to [toDeg] in `(-180f, 180f]`. */
fun shortestAngleDeltaDeg(fromDeg: Float, toDeg: Float): Float {
    var diff = (toDeg - fromDeg) % 360f
    if (diff > 180f) diff -= 360f
    if (diff <= -180f) diff += 360f
    return diff
}

/** Continuous shortest-path angle smoother so compass transitions like `359° -> 1°` turn `+2°`. */
class CriticallyDampedAngleSmoother(
    initialDeg: Float = 0f,
    omega: Float = CriticallyDampedSpeedSmoother.DEFAULT_ANGLE_OMEGA,
) {
    private val inner = CriticallyDampedSpeedSmoother(
        initialValue = initialDeg,
        omega = omega,
        settleEpsilon = 0.05f,
        snapZeroEpsilon = 0f,
    )

    val currentDeg: Float
        get() = inner.current

    val isSettled: Boolean
        get() = inner.isSettled

    fun setTargetDeg(nextDeg: Float) {
        if (!nextDeg.isFinite()) return
        val delta = shortestAngleDeltaDeg(inner.current, nextDeg)
        inner.setTarget(inner.current + delta)
    }

    fun step(dtSeconds: Float): Float = inner.step(dtSeconds)
}

/**
 * Display-vsync (`withFrameNanos`) smoothed scalar state. Callers should read `.value` inside
 * `graphicsLayer {}` or `Canvas` draw lambdas (or via `derivedStateOf` for integer readouts)
 * so Composition & Layout are skipped on animation frames.
 */
@Composable
fun rememberSmoothedValue(
    target: Float,
    omega: Float = CriticallyDampedSpeedSmoother.DEFAULT_SPEED_OMEGA,
    maxValue: Float? = null,
    snapZeroEpsilon: Float = 0.12f,
): State<Float> {
    val clamped = when {
        !target.isFinite() -> 0f
        maxValue != null -> target.coerceIn(0f, maxValue)
        else -> target.coerceAtLeast(0f)
    }
    val smoother = remember(omega, snapZeroEpsilon) {
        CriticallyDampedSpeedSmoother(
            initialValue = clamped,
            omega = omega,
            snapZeroEpsilon = snapZeroEpsilon,
        )
    }
    val output = remember { mutableFloatStateOf(clamped) }

    LaunchedEffect(clamped, smoother) {
        smoother.setTarget(clamped)
        var lastNanos = 0L
        while (!smoother.isSettled) {
            withFrameNanos { frameNanos ->
                val dt = if (lastNanos == 0L) {
                    1f / 60f
                } else {
                    (frameNanos - lastNanos) / 1_000_000_000f
                }
                lastNanos = frameNanos
                output.floatValue = smoother.step(dt)
            }
        }
        output.floatValue = smoother.target
    }

    return output
}

/** Display-vsync smoothed angle state with shortest-path wrap-around across 0°/360°. */
@Composable
fun rememberSmoothedAngle(
    targetDeg: Float,
    omega: Float = CriticallyDampedSpeedSmoother.DEFAULT_ANGLE_OMEGA,
): State<Float> {
    val smoother = remember(omega) { CriticallyDampedAngleSmoother(initialDeg = targetDeg, omega = omega) }
    val output = remember { mutableFloatStateOf(targetDeg) }

    LaunchedEffect(targetDeg, smoother) {
        smoother.setTargetDeg(targetDeg)
        var lastNanos = 0L
        while (!smoother.isSettled) {
            withFrameNanos { frameNanos ->
                val dt = if (lastNanos == 0L) {
                    1f / 60f
                } else {
                    (frameNanos - lastNanos) / 1_000_000_000f
                }
                lastNanos = frameNanos
                output.floatValue = smoother.step(dt)
            }
        }
        output.floatValue = smoother.currentDeg
    }

    return output
}
