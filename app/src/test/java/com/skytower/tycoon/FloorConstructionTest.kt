package com.skytower.tycoon

import com.skytower.tycoon.engine.construction.FloorConstructionController
import com.skytower.tycoon.engine.construction.FloorConstructionPhase
import com.skytower.tycoon.engine.construction.TowerCraneController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class FloorConstructionTest {

    @Test
    fun `state machine transitions cleanly from IDLE to BUILDING to COMPLETING to DONE to IDLE`() {
        val controller = FloorConstructionController(initialFloors = 3, defaultBuildDurationSec = 10f)
        assertEquals(FloorConstructionPhase.IDLE, controller.phase)
        assertEquals(3, controller.completedFloors)

        assertTrue(controller.startUpgradeNextFloor(durationSec = 10f))
        assertEquals(FloorConstructionPhase.BUILDING, controller.phase)
        assertEquals(4, controller.activeFloorNumber)
        assertEquals("00:10", controller.formattedCountdown)

        // Cannot re-trigger while actively building
        assertFalse(controller.startUpgradeNextFloor())

        // Advance 5 seconds -> ~50% progress
        repeat(250) { controller.update(0.02f) }
        assertEquals(FloorConstructionPhase.BUILDING, controller.phase)
        assertEquals(0.5f, controller.progress, 0.02f)
        assertEquals("00:05", controller.formattedCountdown)

        // Speed up by 3 seconds -> 2 seconds left
        assertTrue(controller.speedUp(3f))
        assertEquals(FloorConstructionPhase.BUILDING, controller.phase)
        assertEquals("00:02", controller.formattedCountdown)

        // Instant Finish -> transitions into COMPLETING celebration burst
        assertTrue(controller.instantFinish())
        assertEquals(FloorConstructionPhase.COMPLETING, controller.phase)
        assertEquals(4, controller.completedFloors)
        assertEquals(FloorConstructionController.MAX_PARTICLES, controller.activeParticleCount)

        // Mid-celebration: slab reveal progresses smoothly & screen shake stays strictly within +/- 2px
        var maxObservedShake = 0f
        repeat(15) {
            controller.update(0.02f)
            maxObservedShake = maxOf(maxObservedShake, abs(controller.shakeOffsetX), abs(controller.shakeOffsetY))
        }
        assertTrue("Expected subtle celebration shake > 0", maxObservedShake > 0.2f)
        assertTrue(
            "Screen shake must never exceed 2px, got $maxObservedShake",
            maxObservedShake <= FloorConstructionController.MAX_SHAKE_PX + 0.001f,
        )
        assertTrue("Slab reveal should animate smoothly", controller.slabRevealProgress in 0.1f..0.99f)

        // Finish completing transition -> DONE
        repeat(80) { controller.update(0.02f) }
        assertEquals(FloorConstructionPhase.DONE, controller.phase)
        assertEquals(1f, controller.slabRevealProgress, 0.001f)
        assertEquals(0f, controller.shakeOffsetX, 0.001f)
        assertEquals(0f, controller.shakeOffsetY, 0.001f)

        // After brief DONE hold, returns automatically to IDLE
        repeat(110) { controller.update(0.02f) }
        assertEquals(FloorConstructionPhase.IDLE, controller.phase)
    }

    @Test
    fun `hard-hat workers patrol continuously within floor bounds while building`() {
        val controller = FloorConstructionController(initialFloors = 2, defaultBuildDurationSec = 45f)
        controller.startUpgradeNextFloor(45f)
        val initialX0 = controller.workerNormX[0]

        repeat(180) {
            controller.update(0.02f)
            for (i in 0 until FloorConstructionController.WORKER_COUNT) {
                assertTrue(
                    "Worker $i must stay on girder [0.08..0.92], was ${controller.workerNormX[i]}",
                    controller.workerNormX[i] in 0.08f..0.92f,
                )
            }
        }
        assertTrue("Worker 0 should move along the steel girder", abs(controller.workerNormX[0] - initialX0) > 0.05f)
    }

    @Test
    fun `tower crane swings suspended beam during BUILDING and rises one floor after completion`() {
        val crane = TowerCraneController(initialCompletedFloors = 3)
        val initialMast = crane.mastTopFloor
        var maxSway = 0f
        var minTrolley = 1f
        var maxTrolley = 0f

        // Simulate active building hoist passes
        repeat(240) {
            crane.update(
                dt = 0.025f,
                phase = FloorConstructionPhase.BUILDING,
                completedFloors = 3,
                activeFloorNumber = 4,
            )
            maxSway = maxOf(maxSway, crane.pendulumMagnitudeRad())
            minTrolley = minOf(minTrolley, crane.trolleyNormX)
            maxTrolley = maxOf(maxTrolley, crane.trolleyNormX)
        }
        assertTrue("Crane should carry load while BUILDING", crane.carryingLoad)
        assertTrue("Crane pendulum should swing gently via sin(time)", maxSway > 0.03f && maxSway <= TowerCraneController.MAX_PENDULUM_RAD + 0.001f)
        assertTrue("Crane trolley should sweep across floor", (maxTrolley - minTrolley) > 0.25f)

        // Simulate completion & rising 1 floor
        repeat(120) {
            crane.update(
                dt = 0.025f,
                phase = FloorConstructionPhase.COMPLETING,
                completedFloors = 4,
                activeFloorNumber = 4,
            )
        }
        assertTrue(
            "Crane mast should rise ~1 floor after floor 4 completes (initial=$initialMast, now=${crane.mastTopFloor})",
            crane.mastTopFloor > initialMast + 0.85f,
        )
        assertTrue("Crane cable should retract upward after completion", crane.cableDropNorm < 0.26f)
    }
}
