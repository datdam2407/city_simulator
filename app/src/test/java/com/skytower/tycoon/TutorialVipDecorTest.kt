package com.skytower.tycoon

import com.skytower.tycoon.engine.decor.BuffCalculator
import com.skytower.tycoon.engine.decor.CandidateSlot
import com.skytower.tycoon.engine.decor.DecorCatalog
import com.skytower.tycoon.engine.decor.PlacedRoom
import com.skytower.tycoon.engine.vip.VipAppearanceGenerator
import com.skytower.tycoon.engine.vip.VipState
import com.skytower.tycoon.engine.vip.VipSystemController
import com.skytower.tycoon.ui.catalog.CatalogCategory
import com.skytower.tycoon.ui.tutorial.TutorialManager
import com.skytower.tycoon.ui.tutorial.TutorialStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests verifying:
 * 1. Interactive Guided Build Tutorial state machine ([TutorialManager])
 * 2. VIP Guest & Limousine 120s cooldown / 120s stay lifecycle & non-repeating generator
 * 3. Decor [BuffCalculator] multi-slot adjacency, wide-radius City Museum (+20%), and deduplication
 */
class TutorialVipDecorTest {

    @Test
    fun tutorialManager_fullGuidedBuildLifecycle_andDismissSafety() {
        val tm = TutorialManager()
        assertEquals(TutorialStep.IDLE, tm.state.value.step)

        tm.startGuidedBuild(
            roomId = "apartment",
            roomName = "Apartment",
            category = CatalogCategory.HOME,
            instructionText = "Here's the card: tap it and pick a spot",
        )
        assertEquals(TutorialStep.HIGHLIGHT_TAB_AND_CARD, tm.state.value.step)
        assertEquals("apartment", tm.state.value.targetRoomId)
        assertEquals(CatalogCategory.HOME, tm.state.value.targetCategory)
        assertTrue(tm.state.value.isSpotlightActive)

        // Selecting target room transitions to PICK_SPOT_ON_TOWER
        tm.onRoomSelected("apartment")
        assertEquals(TutorialStep.PICK_SPOT_ON_TOWER, tm.state.value.step)
        assertTrue(tm.state.value.isPickSpotActive)

        // Placing room completes tutorial
        tm.onRoomPlaced()
        assertEquals(TutorialStep.DONE, tm.state.value.step)
        assertFalse(tm.state.value.isActive)

        // Restart and verify user can dismiss cleanly without locking UI
        tm.startGuidedBuild("office", "Office", CatalogCategory.OFFICE, "Build an Office")
        assertTrue(tm.state.value.isSpotlightActive)
        tm.dismiss()
        assertEquals(TutorialStep.IDLE, tm.state.value.step)
        assertFalse(tm.state.value.isActive)
    }

    @Test
    fun vipAppearanceGenerator_neverRepeatsConsecutiveProfiles() {
        val gen = VipAppearanceGenerator(initialSeed = 42L)
        var prev = gen.nextProfile(towerLevel = 2)
        for (i in 0 until 25) {
            val next = gen.nextProfile(towerLevel = 2)
            assertNotEquals("Display name should differ on step $i", prev.displayName, next.displayName)
            val identicalVisuals = prev.hairStyle == next.hairStyle &&
                prev.hairColorArgb == next.hairColorArgb &&
                prev.skinToneArgb == next.skinToneArgb &&
                prev.suitStyle == next.suitStyle &&
                prev.accessory == next.accessory
            assertFalse("VIP visual traits must not repeat identically on step $i", identicalVisuals)
            prev = next
        }
    }

    @Test
    fun vipSystemController_complete120sCooldownAnd120sStayLoop() {
        val vip = VipSystemController(
            cooldownDurationSec = 120f,
            stayDurationSec = 120f,
            startInCooldown = true,
        )
        assertEquals(VipState.WAITING_COOLDOWN, vip.state)
        assertEquals(120f, vip.stateTimerSec, 0.01f)
        assertFalse(vip.isCarVisible)

        // Advance 119 seconds — still waiting
        repeat(1190) { vip.update(0.1f) }
        assertEquals(VipState.WAITING_COOLDOWN, vip.state)

        // Advance 1.5 more seconds — limousine begins arriving!
        repeat(15) { vip.update(0.1f) }
        assertEquals(VipState.CAR_ARRIVING, vip.state)
        assertTrue(vip.isCarVisible)
        assertNotNull(vip.activeProfile)

        // Simulate limousine braking + VIP exiting into lobby
        repeat(80) { vip.update(0.1f) }
        assertEquals(VipState.VIP_STAYING, vip.state)
        assertTrue(vip.stateTimerSec in 110f..120f)

        // Interactive tap grants scaled cash tip OR +2 gems + x1.5 tip burst and immediately returns VIP to car
        vip.towerIncomePerMin = 500.0
        val reward = vip.tapActiveVipOrLimo()
        assertNotNull(reward)
        assertTrue(reward!!.bonusCash > 0.0 || reward.bonusGems == 2)
        assertTrue(vip.activeBoostRemainingSec > 0f)
        assertTrue(vip.rewardClaimed)
        assertEquals(VipState.VIP_RETURNING_TO_CAR, vip.state)
        // Double-tap guard: claiming a second time returns null
        assertEquals(null, vip.tapActiveVipOrLimo())

        // VIP walks back to limo -> limo departs -> enters 120s cooldown
        repeat(140) { vip.update(0.1f) }
        assertEquals(VipState.WAITING_COOLDOWN, vip.state)
        assertEquals(1, vip.visitsCompleted)
        assertTrue(vip.stateTimerSec in 110f..120f)

        // Debug summonVipNow() immediately dispatches fresh VIP limousine, and untouched 120s stay also departs cleanly
        vip.summonVipNow()
        assertEquals(VipState.CAR_ARRIVING, vip.state)
        assertNotNull(vip.activeProfile)
        repeat(80) { vip.update(0.1f) }
        assertEquals(VipState.VIP_STAYING, vip.state)
        vip.fastForwardTimer(125f)
        assertEquals(VipState.VIP_RETURNING_TO_CAR, vip.state)
    }

    @Test
    fun buffCalculator_computesMultiSlotNeighborsWithoutDoubleCounting() {
        val towerRooms = listOf(
            // Same floor left & right neighbors (multi-slot width=2)
            PlacedRoom(1L, "apartment", "Apartment", floorIndex = 1, startSlot = 0, slotWidth = 2),
            PlacedRoom(2L, "coffee_shop", "Coffee Shop", floorIndex = 1, startSlot = 3, slotWidth = 2),
            // Directly below & directly above wide room (width=3 overlapping slot 2)
            PlacedRoom(3L, "office", "Office", floorIndex = 0, startSlot = 1, slotWidth = 3),
            PlacedRoom(4L, "studio", "Studio", floorIndex = 2, startSlot = 1, slotWidth = 3),
            // Far room on same floor (should NOT be affected by Green Corner)
            PlacedRoom(5L, "burger_bar", "Burger Bar", floorIndex = 1, startSlot = 6, slotWidth = 2),
            // Non-income Decor room directly adjacent (should NOT be buffed)
            PlacedRoom(6L, "lounge", "Lounge", floorIndex = 2, startSlot = 4, slotWidth = 2, isIncomeBearing = false, isDecor = true),
        )

        // Place 1-slot Green Corner (+10%) at Floor 1, Slot 2
        val candidate = CandidateSlot(floorIndex = 1, startSlot = 2, slotWidth = 1)
        val affected = BuffCalculator.calculateAffectedRooms(candidate, DecorCatalog.GREEN_CORNER, towerRooms)
        val affectedIds = affected.map { it.id }

        assertEquals(listOf(1L, 2L, 3L, 4L), affectedIds)
        assertEquals("Multi-slot neighbors must never be double-counted", affectedIds.size, affectedIds.distinct().size)

        // City Museum (+20%, width 5, verticalReach=2, includeDiagonals=true) reaches wider area
        val museumCandidate = CandidateSlot(floorIndex = 1, startSlot = 2, slotWidth = 5)
        val museumRooms = listOf(
            PlacedRoom(10L, "apt", "Apartment", floorIndex = 0, startSlot = 0, slotWidth = 2),
            PlacedRoom(11L, "lab", "Tech Lab", floorIndex = 3, startSlot = 3, slotWidth = 3),
        )
        val museumAffected = BuffCalculator.calculateAffectedRooms(museumCandidate, DecorCatalog.CITY_MUSEUM, museumRooms)
        assertEquals(2, museumAffected.size)
        assertEquals("+20% income", DecorCatalog.CITY_MUSEUM.badgeLabel)
    }
}
