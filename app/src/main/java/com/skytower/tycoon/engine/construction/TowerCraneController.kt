package com.skytower.tycoon.engine.construction

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Zero-allocation procedural animation controller for the tall yellow pixel-art Tower Crane
 * mounted alongside the skyscraper.
 *
 * Lifecycle behavior:
 * - **Mast Growth**: [mastTopFloor] smoothly rises dynamically as new floors are added so the
 *   yellow lattice mast always towers ~1.45 floors above the active roof/construction deck.
 * - **BUILDING**: Trolley glides horizontally across the active construction floor hoisting
 *   a suspended red steel beam or brick pallet; cable dips to deliver each load and raises back
 *   up before alternating load type; gentle pendulum sway driven by `sin(time)`.
 * - **COMPLETING / DONE / IDLE**: Crane swiftly hoists the hook up clear of the newly finished
 *   roof slab, parks the trolley near the mast, and smoothly extends upward by 1 floor!
 */
class TowerCraneController(
    initialCompletedFloors: Int = 3,
) {
    companion object {
        const val LOAD_RED_STEEL_BEAM = 0
        const val LOAD_BRICK_PALLET = 1
        const val MAX_PENDULUM_RAD = 0.15f
    }

    /** Smoothly animated mast height expressed in floor units above ground. */
    var mastTopFloor: Float = initialCompletedFloors + 1.45f
        private set

    private var targetMastTopFloor: Float = mastTopFloor

    /** Normalized horizontal trolley position along the jib arm (`0.08f` = near mast, `0.90f` = jib tip). */
    var trolleyNormX: Float = 0.24f
        private set

    /** Normalized hoist cable extension (`0.18f` = retracted near jib, `0.86f` = lowered over floor). */
    var cableDropNorm: Float = 0.22f
        private set

    /** Gentle pendulum swing angle in radians driven by `sin(time)` + trolley velocity lag. */
    var pendulumAngleRad: Float = 0f
        private set

    /** Whether a steel beam or brick pallet is currently suspended from the crane hook. */
    var carryingLoad: Boolean = false
        private set

    /** Active load visual (`LOAD_RED_STEEL_BEAM` or `LOAD_BRICK_PALLET`). */
    var currentLoadType: Int = LOAD_RED_STEEL_BEAM
        private set

    /** Subtle hook/load alpha when lifting away or standby (`[0f, 1f]`). */
    var loadAlpha: Float = 0f
        private set

    /** Internal cycle time (seconds) driving hoist passes and sinusoidal sway. */
    var craneTimeSec: Float = 0f
        private set

    private var hoistCyclePhase: Float = 0f
    private var prevTrolleyNormX: Float = trolleyNormX
    private var lastCycleIndex: Int = 0

    /**
     * Updates crane mast height, trolley travel, hoist cable depth, and sinusoidal pendulum sway.
     * Guaranteed zero allocations per call.
     */
    fun update(
        dt: Float,
        phase: FloorConstructionPhase,
        completedFloors: Int,
        activeFloorNumber: Int,
    ) {
        val safeDt = dt.coerceIn(0f, 0.05f)
        craneTimeSec += safeDt

        // 1. Dynamically compute target mast elevation (rises 1 floor cleanly as tower grows)
        targetMastTopFloor = when (phase) {
            FloorConstructionPhase.BUILDING -> activeFloorNumber + 1.38f
            FloorConstructionPhase.COMPLETING,
            FloorConstructionPhase.DONE,
            FloorConstructionPhase.IDLE,
            -> completedFloors + 1.55f
        }

        // Smooth exponential approach for mast climbing 1 floor on completion
        val climbRate = if (phase == FloorConstructionPhase.COMPLETING) 3.4f else 2.2f
        val climbAlpha = (climbRate * safeDt).coerceIn(0f, 1f)
        mastTopFloor += (targetMastTopFloor - mastTopFloor) * climbAlpha

        // 2. Trolley & hoist cable choreography per lifecycle state
        val targetTrolley: Float
        val targetCable: Float
        when (phase) {
            FloorConstructionPhase.BUILDING -> {
                carryingLoad = true
                loadAlpha = (loadAlpha + safeDt * 3.5f).coerceAtMost(1f)
                hoistCyclePhase += safeDt * 0.58f // ~10.8s full back-and-forth hoist pass

                // Alternate suspended load between red steel beam & brick pallet at each far pass
                val cycleIdx = (hoistCyclePhase / (2f * PI.toFloat())).toInt()
                if (cycleIdx != lastCycleIndex) {
                    lastCycleIndex = cycleIdx
                    currentLoadType = cycleIdx and 1
                }

                // Sweep smoothly across the new floor width [0.16f .. 0.86f]
                val sweep = (sin(hoistCyclePhase - PI.toFloat() * 0.5f) + 1f) * 0.5f
                targetTrolley = 0.16f + sweep * 0.70f

                // Dip cable lower near the middle of the floor span, lift slightly near the ends
                val dipCurve = sin(sweep * PI.toFloat())
                targetCable = 0.36f + dipCurve * 0.44f
            }

            FloorConstructionPhase.COMPLETING -> {
                // Hoist beam/hook sharply up and clear of the newly revealed floor slab
                carryingLoad = loadAlpha > 0.05f
                loadAlpha = (loadAlpha - safeDt * 2.2f).coerceAtLeast(0f)
                targetTrolley = 0.24f
                targetCable = 0.16f
            }

            FloorConstructionPhase.DONE,
            FloorConstructionPhase.IDLE,
            -> {
                carryingLoad = false
                loadAlpha = 0f
                // Gentle idle standby drift near the tower side with hook stowed high
                targetTrolley = 0.22f + sin(craneTimeSec * 0.35f) * 0.05f
                targetCable = 0.18f
            }
        }

        val moveFactor = (safeDt * 4.5f).coerceIn(0f, 1f)
        prevTrolleyNormX = trolleyNormX
        trolleyNormX += (targetTrolley - trolleyNormX) * moveFactor
        cableDropNorm += (targetCable - cableDropNorm) * (safeDt * 3.8f).coerceIn(0f, 1f)

        // 3. Gentle pendulum sway via sin(time) + slight horizontal trolley momentum lag
        val trolleyVel = if (safeDt > 0.0001f) (trolleyNormX - prevTrolleyNormX) / safeDt else 0f
        val baseSwayAmp = if (phase == FloorConstructionPhase.BUILDING) 0.075f else 0.032f
        val sinusoidalSway = sin(craneTimeSec * 2.35f) * baseSwayAmp +
            cos(craneTimeSec * 1.15f) * (baseSwayAmp * 0.22f)
        val inertiaKick = (-trolleyVel * 0.18f).coerceIn(-0.06f, 0.06f)
        pendulumAngleRad = (sinusoidalSway + inertiaKick).coerceIn(-MAX_PENDULUM_RAD, MAX_PENDULUM_RAD)
    }

    /** Convenience helper returning absolute pendulum magnitude for tests/telemetry. */
    fun pendulumMagnitudeRad(): Float = abs(pendulumAngleRad)
}
