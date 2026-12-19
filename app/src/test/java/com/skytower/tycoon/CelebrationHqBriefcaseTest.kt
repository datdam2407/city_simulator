package com.skytower.tycoon

import androidx.compose.ui.geometry.Offset
import com.skytower.tycoon.engine.vip.VipState
import com.skytower.tycoon.engine.vip.VipSystemController
import com.skytower.tycoon.hq.BriefcaseGachaEngine
import com.skytower.tycoon.hq.BriefcaseTier
import com.skytower.tycoon.hq.Department
import com.skytower.tycoon.hq.HqViewModel
import com.skytower.tycoon.hq.ManagerRarity
import com.skytower.tycoon.hq.ManagerRoster
import com.skytower.tycoon.ui.celebration.CelebrationEvent
import com.skytower.tycoon.ui.celebration.CelebrationQueueManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests verifying:
 * 1. VIP Tap-to-Claim reward flow (`onCanvasTap` expanded touch target, `rewardClaimed` single-claim lock,
 *    scaled 5x cash / +2 gems + x1.5 tip burst, immediate transition to `VIP_RETURNING_TO_CAR`, and 120s timeout).
 * 2. [CelebrationQueueManager] sequential non-overlapping Level-Up + Population Milestone queueing.
 * 3. [HqViewModel] Stage 1 unlock, 4-department (`Building`, `Sales`, `Service`, `IT`) assignment,
 *    `ASSIGN THE BEST`, Spare-to-XP upgrades, and live [HqTotalBonuses] aggregation.
 * 4. [BriefcaseGachaEngine] drop rates, guaranteed rarity floors (`Rare+` for Business, `Epic+` for Golden),
 *    `IT` department inclusion, and `new` vs duplicate `+XP` tagging.
 */
class CelebrationHqBriefcaseTest {

    @Test
    fun vipTapToClaim_grantsScaledReward_preventsDoubleClaim_andTriggersDeparture() {
        val vip = VipSystemController(startInCooldown = false).apply {
            towerIncomePerMin = 2000.0
        }
        // Advance until VIP enters VIP_STAYING
        repeat(90) { vip.update(0.1f) }
        assertEquals(VipState.VIP_STAYING, vip.state)
        assertTrue(vip.isVipTappable)
        assertFalse(vip.rewardClaimed)

        // Tap within the expanded 48dp touch bounding box on Compose Canvas
        val canvasW = 1000f
        val streetY = 720f
        val floorH = 100f
        val px = 3.5f
        val vipCenterX = vip.vipXNorm * canvasW
        val vipCenterY = (streetY - vip.vipFloorIndex * floorH) - 16f * px * 0.65f

        val reward = vip.onCanvasTap(
            tapOffset = Offset(vipCenterX + 18f, vipCenterY - 12f),
            canvasWidth = canvasW,
            streetY = streetY,
            floorHeight = floorH,
            pixelScale = px,
            minTouchTargetPx = 144f,
        )
        assertNotNull("Tap inside expanded touch box must claim VIP reward", reward)
        assertTrue(vip.rewardClaimed)
        assertEquals(1.5f, reward!!.tipMultiplier, 0.001f)
        assertTrue(reward.bonusCash >= 10_000.0 || reward.bonusGems == 2)
        assertTrue(vip.burstTextActive)
        // Immediately begins returning to limousine
        assertEquals(VipState.VIP_RETURNING_TO_CAR, vip.state)

        // Second tap must be ignored (no double-claiming)
        val duplicate = vip.tapActiveVipOrLimo()
        assertNull("Double-claiming must be blocked", duplicate)
    }

    @Test
    fun vipTimeout120s_hidesBadgeAndCyclesToCooldown() {
        val vip = VipSystemController(startInCooldown = false)
        repeat(90) { vip.update(0.1f) }
        assertEquals(VipState.VIP_STAYING, vip.state)

        // Fast-forward 60s twice -> 120s timeout without tapping
        vip.fastForwardTimer(60f)
        assertEquals(VipState.VIP_STAYING, vip.state)
        vip.fastForwardTimer(60f)
        assertEquals(VipState.VIP_RETURNING_TO_CAR, vip.state)
        assertFalse(vip.isVipTappable)

        // Complete walk-out & car departure -> enters 120s WAITING_COOLDOWN
        repeat(150) { vip.update(0.1f) }
        assertEquals(VipState.WAITING_COOLDOWN, vip.state)
        assertEquals(1, vip.visitsCompleted)
        assertTrue(vip.stateTimerSec in 105f..120f)
    }

    @Test
    fun celebrationQueue_queuesSimultaneousLevelUpAndPopulationMilestoneSequentially() {
        val q = CelebrationQueueManager()
        assertNull(q.current.value)

        // Trigger Level 4 AND 20 People simultaneously
        q.enqueueLevelUp(level = 4)
        q.enqueuePopulationMilestone(milestone = 20, currentPeople = 21)

        assertEquals(2, q.pendingCount)
        assertTrue(q.current.value is CelebrationEvent.LevelUp)
        assertEquals(4, (q.current.value as CelebrationEvent.LevelUp).config.level)

        // Dismiss first -> second pops automatically without overlap
        q.dismissCurrent()
        assertEquals(1, q.pendingCount)
        assertTrue(q.current.value is CelebrationEvent.PopulationMilestone)
        assertEquals(20, (q.current.value as CelebrationEvent.PopulationMilestone).config.milestone)

        q.dismissCurrent()
        assertNull(q.current.value)
        assertEquals(0, q.pendingCount)
    }

    @Test
    fun hqViewModel_stage1Unlock_assignBest_spareToXpUpgrade_andLiveBonuses() {
        val hq = HqViewModel(BriefcaseGachaEngine(initialSeed = 12345L))
        assertFalse(hq.uiState.value.hqUnlocked)

        // Complete Stage 1 -> reveals starter managers & sets notification badge
        hq.onStage1Completed()
        assertTrue(hq.uiState.value.hqUnlocked)
        assertTrue(hq.uiState.value.showStage1RewardDialog)
        assertTrue(hq.uiState.value.hasHqNotificationBadge)

        hq.collectStage1Reward()
        assertFalse(hq.uiState.value.showStage1RewardDialog)
        assertTrue(hq.uiState.value.ownedManagers.size >= 4)

        // One-tap ASSIGN THE BEST fills available departments (Building, Service, IT)
        hq.assignTheBest()
        assertNotNull(hq.uiState.value.assignedIn(Department.BUILDING))
        assertNotNull(hq.uiState.value.assignedIn(Department.SERVICE))
        assertNotNull(hq.uiState.value.assignedIn(Department.IT))
        assertTrue(hq.totalBonuses.value.buildTimeReductionPct > 0f)
        assertTrue(hq.totalBonuses.value.allProfitBonusPct > 0f)
        assertTrue(hq.totalBonuses.value.utilitySavingsPct > 0f)
        assertTrue(hq.totalBonuses.value.overallIncomeMultiplier > 1.0)

        // Service has 2 starters (Accountant assigned + Concierge spare = 50 XP >= 50 XP needed for Lv 2!)
        assertTrue(Department.SERVICE in hq.uiState.value.upgradeableDepartments)
        val assignedService = hq.uiState.value.assignedIn(Department.SERVICE)!!
        assertEquals(1, assignedService.level)

        val upgraded = hq.upgradeManagerUsingSpares(assignedService.instanceId)
        assertTrue("Spare same-department manager should fuel Lv 2 upgrade", upgraded)
        assertEquals(2, hq.uiState.value.assignedIn(Department.SERVICE)!!.level)
    }

    @Test
    fun briefcaseGachaEngine_enforcesGuarantees_includesItDepartment_andTagsDuplicates() {
        val engine = BriefcaseGachaEngine(initialSeed = 99999L)

        // Business Briefcase: 3 pulls, guarantees at least 1 Rare+
        for (i in 0 until 20) {
            val res = engine.roll(BriefcaseTier.BUSINESS, emptySet(), isFirstBasicFree = false)
            assertEquals(3, res.cards.size)
            assertTrue(
                "Business Briefcase must guarantee at least 1 Rare+ on roll $i",
                res.cards.any { it.definition.rarity.ordinal >= ManagerRarity.RARE.ordinal },
            )
        }

        // Golden Briefcase: 4 pulls, guarantees at least 1 Epic+
        val departmentsSeen = HashSet<Department>()
        for (i in 0 until 25) {
            val res = engine.roll(BriefcaseTier.GOLDEN, emptySet(), isFirstBasicFree = false)
            assertEquals(4, res.cards.size)
            assertTrue(
                "Golden Briefcase must guarantee at least 1 Epic+ on roll $i",
                res.cards.any { it.definition.rarity.ordinal >= ManagerRarity.EPIC.ordinal },
            )
            res.cards.forEach { departmentsSeen.add(it.definition.department) }
        }
        assertTrue("IT department must appear in Briefcase pools", Department.IT in departmentsSeen)

        // Owned definition IDs should be tagged as duplicate (+XP) instead of new
        val allIds = ManagerRoster.all.map { it.id }.toSet()
        val dupRoll = engine.roll(BriefcaseTier.BASIC, allIds, isFirstBasicFree = true)
        assertEquals(0, dupRoll.gemsSpent)
        assertTrue(dupRoll.wasFree)
        assertTrue(dupRoll.cards.all { !it.isNew && it.duplicateXpValue > 0 })
    }
}
