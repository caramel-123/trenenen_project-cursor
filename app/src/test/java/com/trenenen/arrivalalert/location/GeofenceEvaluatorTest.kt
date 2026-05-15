package com.trenenen.arrivalalert.location

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GeofenceEvaluatorTest {
    private val evaluator = GeofenceEvaluator(
        dwellMs = 25_000L,
        cooldownMs = 5 * 60 * 1000L,
        minTrainSpeedKph = 8f
    )

    @Test
    fun doesNotTriggerBeforeDwellTime() {
        val initial = evaluator.evaluate(
            nowMs = 1_000L, distanceMeters = 50f, radiusMeters = 190f,
            speedKph = 25f, hasSpeedFix = true, state = GeofenceState()
        )
        val second = evaluator.evaluate(
            nowMs = 20_000L, distanceMeters = 60f, radiusMeters = 190f,
            speedKph = 26f, hasSpeedFix = true, state = initial.nextState
        )
        assertFalse(second.shouldTriggerAlert)
    }

    @Test
    fun triggersAfterDwellWhenInsideAndMovingTrainSpeed() {
        val initial = evaluator.evaluate(
            nowMs = 1_000L, distanceMeters = 70f, radiusMeters = 190f,
            speedKph = 20f, hasSpeedFix = true, state = GeofenceState()
        )
        val decision = evaluator.evaluate(
            nowMs = 27_000L, distanceMeters = 60f, radiusMeters = 190f,
            speedKph = 22f, hasSpeedFix = true, state = initial.nextState
        )
        assertTrue(decision.shouldTriggerAlert)
    }

    @Test
    fun cooldownPreventsImmediateRetrigger() {
        val triggered = GeofenceState(firstInZoneTimestamp = 1_000L, alertTriggeredAt = 27_000L)
        val decision = evaluator.evaluate(
            nowMs = 29_000L, distanceMeters = 40f, radiusMeters = 190f,
            speedKph = 24f, hasSpeedFix = true, state = triggered
        )
        assertFalse(decision.shouldTriggerAlert)
    }

    @Test
    fun doesNotTriggerBeforeExtendedDwellWhenNoSpeedFix() {
        // Without a speed fix, dwell requirement doubles to 50s. 40s should not trigger.
        val initial = evaluator.evaluate(
            nowMs = 1_000L, distanceMeters = 50f, radiusMeters = 190f,
            speedKph = 0f, hasSpeedFix = false, state = GeofenceState()
        )
        val decision = evaluator.evaluate(
            nowMs = 41_000L, distanceMeters = 50f, radiusMeters = 190f,
            speedKph = 0f, hasSpeedFix = false, state = initial.nextState
        )
        assertFalse(decision.shouldTriggerAlert)
    }

    @Test
    fun triggersAfterExtendedDwellWhenNoSpeedFix() {
        // Without a speed fix, should trigger after 2× dwell (50s+).
        val initial = evaluator.evaluate(
            nowMs = 1_000L, distanceMeters = 50f, radiusMeters = 190f,
            speedKph = 0f, hasSpeedFix = false, state = GeofenceState()
        )
        val decision = evaluator.evaluate(
            nowMs = 52_000L, distanceMeters = 50f, radiusMeters = 190f,
            speedKph = 0f, hasSpeedFix = false, state = initial.nextState
        )
        assertTrue(decision.shouldTriggerAlert)
    }
}
