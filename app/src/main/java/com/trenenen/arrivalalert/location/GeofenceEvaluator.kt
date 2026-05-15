package com.trenenen.arrivalalert.location

data class GeofenceState(
    val firstInZoneTimestamp: Long? = null,
    val alertTriggeredAt: Long? = null
)

data class GeofenceDecision(
    val shouldTriggerAlert: Boolean,
    val nextState: GeofenceState
)

class GeofenceEvaluator(
    private val dwellMs: Long,
    private val cooldownMs: Long,
    private val minTrainSpeedKph: Float
) {
    fun evaluate(
        nowMs: Long,
        distanceMeters: Float,
        radiusMeters: Float,
        speedKph: Float,
        hasSpeedFix: Boolean,
        state: GeofenceState
    ): GeofenceDecision {
        val isInsideZone = distanceMeters <= radiusMeters
        // When GPS has no speed fix, allow the alert but require 2× dwell to guard against false positives.
        val isMovingOrUnknown = !hasSpeedFix || speedKph >= minTrainSpeedKph
        val effectiveDwellMs = if (hasSpeedFix) dwellMs else dwellMs * 2

        if (isInsideZone && isMovingOrUnknown) {
            val firstInZone = state.firstInZoneTimestamp ?: nowMs
            val dwellTime = nowMs - firstInZone
            val cooldownOk = state.alertTriggeredAt == null || nowMs - state.alertTriggeredAt > cooldownMs
            if (dwellTime >= effectiveDwellMs && cooldownOk) {
                return GeofenceDecision(
                    shouldTriggerAlert = true,
                    nextState = state.copy(firstInZoneTimestamp = firstInZone, alertTriggeredAt = nowMs)
                )
            }
            return GeofenceDecision(
                shouldTriggerAlert = false,
                nextState = state.copy(firstInZoneTimestamp = firstInZone)
            )
        }
        return GeofenceDecision(
            shouldTriggerAlert = false,
            nextState = state.copy(firstInZoneTimestamp = null)
        )
    }
}
