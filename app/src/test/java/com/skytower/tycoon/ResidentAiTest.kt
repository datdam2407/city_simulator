package com.skytower.tycoon

import com.skytower.tycoon.engine.resident.CharacterAppearance
import com.skytower.tycoon.engine.resident.CharacterSpriteConfig
import com.skytower.tycoon.engine.resident.ElevatorSystem
import com.skytower.tycoon.engine.resident.ResidentAiController
import com.skytower.tycoon.engine.resident.ResidentDestinationPicker
import com.skytower.tycoon.engine.resident.ResidentEntity
import com.skytower.tycoon.engine.resident.ResidentRoomType
import com.skytower.tycoon.engine.resident.ResidentState
import com.skytower.tycoon.engine.resident.SpriteAnimationController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs

class ResidentAiTest {

    private fun testAppearance(): CharacterAppearance = CharacterAppearance(
        skinColor = 0xFFF1C27D.toInt(),
        hairColor = 0xFF2B1B17.toInt(),
        hairStyle = CharacterAppearance.HairStyle.SHORT,
        shirtColor = 0xFF4CC9F0.toInt(),
        pantsColor = 0xFF2C3545.toInt(),
    )

    private fun floorToY(floor: Int): Float = -(floor * 54f)

    @Test
    fun characterConfigJsonParsesCorrectAnimationSpecs() {
        val file = File("src/main/assets/character_config.json")
        assertTrue("character_config.json must exist", file.exists())
        val cfg = CharacterSpriteConfig.parse(file.readText())
        assertEquals(16, cfg.frameWidth)
        assertEquals(16, cfg.frameHeight)
        assertEquals(64, cfg.sheetWidth)
        assertEquals(48, cfg.sheetHeight)

        assertEquals(0, cfg.idle.row)
        assertEquals(1, cfg.idle.frameCount)
        assertEquals(1f, cfg.idle.fps, 0.001f)

        assertEquals(1, cfg.walk.row)
        assertEquals(4, cfg.walk.frameCount)
        assertEquals(8f, cfg.walk.fps, 0.001f)

        assertEquals(2, cfg.swim.row)
        assertEquals(2, cfg.swim.frameCount)
        assertEquals(4f, cfg.swim.fps, 0.001f)
    }

    @Test
    fun sameFloorPathfindingWalksDirectlyAndFlipsFacing() {
        val elevator = ElevatorSystem(shaftX = 60f, floorToY = ::floorToY)
        val ai = ResidentAiController(elevator = elevator, floorToY = ::floorToY)
        val resident = ResidentEntity(
            id = 1,
            appearance = testAppearance(),
            currentFloor = 1,
            x = 220f,
            y = floorToY(1),
            speed = 50f,
        )

        ai.assignDestination(resident, targetFloor = 1, targetX = 120f, roomType = ResidentRoomType.OFFICE)
        assertEquals(ResidentState.WALKING, resident.state)

        // Walk left for 1s -> moves 50px left, facingLeft = true, walk row active
        repeat(60) { ai.update(1f / 60f, listOf(resident)) }
        assertTrue(resident.facingLeft)
        assertEquals(1, resident.animRow)
        assertTrue("Expected x near 170, got ${resident.x}", abs(resident.x - 170f) < 2f)

        // Walk another 1.2s -> arrives at 120f and transitions to INTERACTING in OFFICE
        repeat(72) { ai.update(1f / 60f, listOf(resident)) }
        assertEquals(120f, resident.x, 0.01f)
        assertEquals(ResidentState.INTERACTING, resident.state)
        assertEquals(ResidentRoomType.OFFICE, resident.activeRoomType)
    }

    @Test
    fun multiFloorPathfindingUsesElevatorQueueAndRidesToSkyPool() {
        val elevator = ElevatorSystem(
            shaftX = 60f,
            floorToY = ::floorToY,
            initialFloor = 0,
            speedPxPerSec = 108f,
            doorDwellSec = 0.25f,
        )
        val ai = ResidentAiController(elevator = elevator, floorToY = ::floorToY)
        val resident = ResidentEntity(
            id = 2,
            appearance = testAppearance(),
            currentFloor = 1,
            x = 140f,
            y = floorToY(1),
            speed = 80f,
        )

        // Assign destination on Floor 3 (Sky Pool)
        ai.assignDestination(
            resident = resident,
            targetFloor = 3,
            targetX = 200f,
            roomType = ResidentRoomType.SKY_POOL,
            interactMinX = 180f,
            interactMaxX = 230f,
        )
        assertEquals(ResidentState.WAITING_ELEVATOR, resident.state)

        var sawRiding = false
        var sawSwimming = false
        val list = listOf(resident)
        for (step in 0 until 600) {
            ai.update(1f / 60f, list)
            if (resident.state == ResidentState.RIDING_ELEVATOR) {
                sawRiding = true
                // Resident Y stays locked to elevator cabin Y while riding!
                assertEquals(elevator.cabinY, resident.y, 0.01f)
            }
            if (resident.state == ResidentState.INTERACTING && resident.activeRoomType == ResidentRoomType.SKY_POOL) {
                sawSwimming = true
                assertEquals(3, resident.currentFloor)
                assertEquals(2, resident.animRow) // Row 2 = swim
                assertEquals(SpriteAnimationController.SKY_POOL_BOTTOM_CLIP_PX, resident.bottomClipPx)
                break
            }
        }

        assertTrue("Resident must ride the elevator between floor 1 and floor 3", sawRiding)
        assertTrue("Resident must reach Sky Pool and enter swim state with 5px bottom clip", sawSwimming)
    }

    @Test
    fun spriteAnimationControllerIsDeltaTimeIndependent() {
        val anim60 = SpriteAnimationController(CharacterSpriteConfig.DEFAULT)
        val anim120 = SpriteAnimationController(CharacterSpriteConfig.DEFAULT)

        val r60 = ResidentEntity(1, testAppearance(), 0, 0f, 0f).apply {
            state = ResidentState.WALKING
            animRow = 1
        }
        val r120 = ResidentEntity(2, testAppearance(), 0, 0f, 0f).apply {
            state = ResidentState.WALKING
            animRow = 1
        }

        // Advance both for exactly 0.375s (3 frames at 8 fps -> frame index 3)
        repeat(24) { anim60.update(r60, 0.375f / 24f) }
        repeat(48) { anim120.update(r120, 0.375f / 48f) }

        assertEquals(r60.animFrame, r120.animFrame)
        assertEquals(3, r60.animFrame)

        // Switching to SKY_POOL INTERACTING selects swim row (2) and 5px bottom clip
        r60.state = ResidentState.INTERACTING
        r60.activeRoomType = ResidentRoomType.SKY_POOL
        anim60.update(r60, 0.016f)
        assertEquals(2, r60.animRow)
        assertEquals(0, r60.animFrame)
        assertEquals(5, r60.bottomClipPx)
        // After 0.26s at 4fps, swim toggles to frame 1
        anim60.update(r60, 0.26f)
        assertEquals(1, r60.animFrame)
    }

    @Test
    fun hundredFiftyResidentsRun600FramesSmoothlyWithNearestFloorElevator() {
        val elevator = ElevatorSystem(shaftX = 60f, floorToY = ::floorToY, speedPxPerSec = 140f)
        val ai = ResidentAiController(elevator = elevator, floorToY = ::floorToY)
        val residents = List(150) { idx ->
            val fl = idx % 6
            ResidentEntity(
                id = idx + 1,
                appearance = testAppearance(),
                currentFloor = fl,
                x = 100f + (idx % 10) * 30f,
                y = floorToY(fl),
                speed = 36f + (idx % 5) * 4f,
            ).apply {
                stateTimer = (idx % 5) * 0.2f
            }
        }

        var pickCounter = 0
        val picker = ResidentDestinationPicker { _, out ->
            val n = pickCounter++
            out.floor = n % 6
            out.targetX = 100f + ((n * 37) % 320)
            out.roomType = when (n % 4) {
                0 -> ResidentRoomType.SKY_POOL
                1 -> ResidentRoomType.OFFICE
                2 -> ResidentRoomType.SPA
                else -> ResidentRoomType.HOME
            }
            out.interactMinX = out.targetX - 15f
            out.interactMaxX = out.targetX + 15f
            out.canUseElevator = true
            true
        }

        repeat(600) {
            ai.update(1f / 60f, residents, residents.size, picker)
        }

        assertTrue(pickCounter > 100)
        assertFalse(residents.any { it.x.isNaN() || it.y.isNaN() })
    }
}
