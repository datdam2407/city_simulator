package com.skytower.tycoon.hq

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicInteger

data class HqUiState(
    val hqUnlocked: Boolean = false,
    val hasHqNotificationBadge: Boolean = false,
    val showStage1RewardDialog: Boolean = false,
    val stage1StarterDefinitions: List<ManagerDefinition> = emptyList(),
    val ownedManagers: List<OwnedManager> = emptyList(),
    val selectedFilter: Department? = null, // null = ALL
    val selectedManagerInstanceId: String? = null,
    val isFirstFreeBriefcaseAvailable: Boolean = true,
    val activeBriefcaseReveal: BriefcaseRollResult? = null,
    val tutorialStep: HqTutorialStep = HqTutorialStep.NONE,
    val totalBonuses: HqTotalBonuses = HqTotalBonuses(),
    val hasBetterReserveManager: Boolean = false,
    val upgradeableDepartments: Set<Department> = emptySet(),
    val statusToast: String? = null,
) {
    fun assignedIn(department: Department): OwnedManager? =
        ownedManagers.firstOrNull { it.isAssigned && ManagerRoster.get(it.definitionId).department == department }

    val reserveManagers: List<OwnedManager>
        get() = ownedManagers.filter { !it.isAssigned }

    val filteredReserveManagers: List<OwnedManager>
        get() = reserveManagers
            .filter { mgr -> selectedFilter == null || ManagerRoster.get(mgr.definitionId).department == selectedFilter }
            .sortedWith(
                compareByDescending<OwnedManager> { ManagerRoster.get(it.definitionId).rarity.ordinal }
                    .thenByDescending { it.level }
                    .thenBy { ManagerRoster.get(it.definitionId).name },
            )

    fun spareXpForDepartment(department: Department): Int =
        reserveManagers
            .filter { ManagerRoster.get(it.definitionId).department == department }
            .sumOf { ManagerRoster.get(it.definitionId).rarity.spareXpValue }

    fun selectedManager(): OwnedManager? =
        selectedManagerInstanceId?.let { id -> ownedManagers.firstOrNull { it.instanceId == id } }
}

/**
 * Core **Headquarters (HQ) & Manager Assistant** controller / ViewModel:
 * - Stage 1 unlock flow (`StageRewardDialog` -> starter managers + HQ bottom nav badge)
 * - Assign / Swap / Remove managers across `Building`, `Sales`, `Service`, and `IT`
 * - One-tap **`ASSIGN THE BEST`** algorithm
 * - Same-department spare-to-XP upgrade mechanic (`↑` badge when enough spare XP exists)
 * - Integrated **Briefcase Manager Pack-Opening** (`BriefcaseGachaEngine`)
 * - Live `StateFlow<HqTotalBonuses>` tower economy buff aggregator
 */
class HqViewModel(
    private val gachaEngine: BriefcaseGachaEngine = BriefcaseGachaEngine(),
) {
    private val idCounter = AtomicInteger(100)

    private val _uiState = MutableStateFlow(HqUiState())
    val uiState: StateFlow<HqUiState> = _uiState.asStateFlow()

    private val _totalBonuses = MutableStateFlow(HqTotalBonuses())
    val totalBonuses: StateFlow<HqTotalBonuses> = _totalBonuses.asStateFlow()

    private fun nextInstanceId(prefix: String): String = "${prefix}_${idCounter.incrementAndGet()}"

    /**
     * Triggered when Stage 1 finishes: reveals 2 starter managers (`Site Engineer` + `Accountant`)
     * in [StageRewardDialog] and unlocks the `HQ` tab with a notification badge.
     */
    fun onStage1Completed() {
        val cur = _uiState.value
        if (cur.hqUnlocked) return
        val starters = listOf(
            ManagerRoster.get("site_engineer"),
            ManagerRoster.get("accountant"),
        )
        _uiState.update {
            it.copy(
                hqUnlocked = true,
                hasHqNotificationBadge = true,
                showStage1RewardDialog = true,
                stage1StarterDefinitions = starters,
            )
        }
    }

    /**
     * Collects the Stage 1 starter managers (plus a spare Service manager so the player can
     * immediately learn the Spare-to-XP upgrade loop) and starts Foreman Max's HQ tutorial.
     */
    fun collectStage1Reward() {
        val cur = _uiState.value
        if (!cur.showStage1RewardDialog) return

        val granted = listOf(
            OwnedManager(nextInstanceId("mgr"), "site_engineer", level = 1, currentXp = 0, isAssigned = false),
            OwnedManager(nextInstanceId("mgr"), "accountant", level = 1, currentXp = 0, isAssigned = false),
            OwnedManager(nextInstanceId("mgr"), "concierge", level = 1, currentXp = 0, isAssigned = false),
            OwnedManager(nextInstanceId("mgr"), "helpdesk_tech", level = 1, currentXp = 0, isAssigned = false),
        )
        val updatedRoster = cur.ownedManagers + granted
        applyRosterUpdate(
            newManagers = updatedRoster,
            transform = {
                it.copy(
                    showStage1RewardDialog = false,
                    tutorialStep = HqTutorialStep.TAP_RESERVE_MANAGER,
                    statusToast = "HQ Unlocked! Assign your new managers.",
                )
            },
        )
    }

    fun onHqTabOpened() {
        _uiState.update { it.copy(hasHqNotificationBadge = false) }
    }

    fun selectFilter(department: Department?) {
        _uiState.update { it.copy(selectedFilter = department) }
    }

    fun openManagerDetail(instanceId: String) {
        _uiState.update { cur ->
            val nextTut = if (cur.tutorialStep == HqTutorialStep.TAP_RESERVE_MANAGER) {
                HqTutorialStep.EXPLAIN_SPARE_XP
            } else {
                cur.tutorialStep
            }
            cur.copy(selectedManagerInstanceId = instanceId, tutorialStep = nextTut)
        }
    }

    fun closeManagerDetail() {
        _uiState.update { it.copy(selectedManagerInstanceId = null) }
    }

    fun advanceTutorial() {
        _uiState.update { cur ->
            val next = when (cur.tutorialStep) {
                HqTutorialStep.TAP_RESERVE_MANAGER -> HqTutorialStep.EXPLAIN_SPARE_XP
                HqTutorialStep.EXPLAIN_SPARE_XP -> HqTutorialStep.PERFORM_FIRST_UPGRADE
                HqTutorialStep.PERFORM_FIRST_UPGRADE -> HqTutorialStep.DONE
                else -> HqTutorialStep.DONE
            }
            cur.copy(tutorialStep = next)
        }
    }

    fun dismissTutorial() {
        _uiState.update { it.copy(tutorialStep = HqTutorialStep.DONE) }
    }

    /**
     * Assigns a reserve manager to their department's active slot (swapping out any current occupant).
     */
    fun assignManager(instanceId: String) {
        val cur = _uiState.value
        val target = cur.ownedManagers.firstOrNull { it.instanceId == instanceId } ?: return
        val dept = ManagerRoster.get(target.definitionId).department

        val updated = cur.ownedManagers.map { mgr ->
            val mgrDept = ManagerRoster.get(mgr.definitionId).department
            when {
                mgr.instanceId == instanceId -> mgr.copy(isAssigned = true)
                mgrDept == dept && mgr.isAssigned -> mgr.copy(isAssigned = false)
                else -> mgr
            }
        }
        val nextTut = if (cur.tutorialStep == HqTutorialStep.TAP_RESERVE_MANAGER) {
            HqTutorialStep.EXPLAIN_SPARE_XP
        } else {
            cur.tutorialStep
        }
        applyRosterUpdate(updated) {
            it.copy(
                tutorialStep = nextTut,
                statusToast = "${ManagerRoster.get(target.definitionId).name} assigned to ${dept.label}!",
            )
        }
    }

    /** Unassigns the active manager in [department] back to the reserve pool. */
    fun removeAssignedManager(department: Department) {
        val cur = _uiState.value
        val updated = cur.ownedManagers.map { mgr ->
            if (mgr.isAssigned && ManagerRoster.get(mgr.definitionId).department == department) {
                mgr.copy(isAssigned = false)
            } else {
                mgr
            }
        }
        applyRosterUpdate(updated) {
            it.copy(
                selectedManagerInstanceId = null,
                statusToast = "Removed manager from ${department.label}.",
            )
        }
    }

    /**
     * One-tap **`ASSIGN THE BEST`** algorithm: picks the highest effective stat manager
     * for each of the 4 department slots (`Building`, `Sales`, `Service`, `IT`).
     */
    fun assignTheBest() {
        val cur = _uiState.value
        val bestIdsByDept = HashMap<Department, String>()
        for (dept in Department.entries) {
            val best = cur.ownedManagers
                .filter { ManagerRoster.get(it.definitionId).department == dept }
                .maxWithOrNull(
                    compareBy<OwnedManager> { effectiveScore(it) }
                        .thenBy { ManagerRoster.get(it.definitionId).rarity.ordinal }
                        .thenBy { it.level },
                )
            if (best != null) bestIdsByDept[dept] = best.instanceId
        }

        val bestIds = bestIdsByDept.values.toSet()
        val updated = cur.ownedManagers.map { mgr ->
            mgr.copy(isAssigned = mgr.instanceId in bestIds)
        }
        val nextTut = if (cur.tutorialStep == HqTutorialStep.TAP_RESERVE_MANAGER) {
            HqTutorialStep.EXPLAIN_SPARE_XP
        } else {
            cur.tutorialStep
        }
        applyRosterUpdate(updated) {
            it.copy(
                tutorialStep = nextTut,
                statusToast = "Best managers assigned across all departments!",
            )
        }
    }

    /**
     * Consumes unassigned spare managers in the **same department** as XP to level up [instanceId].
     * Uses lowest-rarity spares first so players never accidentally sacrifice higher-rarity spares first.
     */
    fun upgradeManagerUsingSpares(instanceId: String): Boolean {
        val cur = _uiState.value
        val target = cur.ownedManagers.firstOrNull { it.instanceId == instanceId } ?: return false
        val targetDef = ManagerRoster.get(target.definitionId)
        val neededXp = (target.xpNeededForNextLevel - target.currentXp).coerceAtLeast(0)

        val spares = cur.ownedManagers
            .filter {
                !it.isAssigned &&
                    it.instanceId != target.instanceId &&
                    ManagerRoster.get(it.definitionId).department == targetDef.department
            }
            .sortedBy { ManagerRoster.get(it.definitionId).rarity.ordinal }

        val totalSpareXp = spares.sumOf { ManagerRoster.get(it.definitionId).rarity.spareXpValue }
        if (totalSpareXp < neededXp && neededXp > 0) return false

        var gainedXp = 0
        val consumedIds = HashSet<String>()
        for (spare in spares) {
            if (gainedXp >= neededXp) break
            consumedIds.add(spare.instanceId)
            gainedXp += ManagerRoster.get(spare.definitionId).rarity.spareXpValue
        }

        var newLevel = target.level
        var remainingXp = target.currentXp + gainedXp
        while (remainingXp >= newLevel * 50) {
            remainingXp -= newLevel * 50
            newLevel++
        }

        val updated = cur.ownedManagers
            .filter { it.instanceId !in consumedIds }
            .map { mgr ->
                if (mgr.instanceId == target.instanceId) {
                    mgr.copy(level = newLevel, currentXp = remainingXp)
                } else {
                    mgr
                }
            }

        val nextTut = if (cur.tutorialStep == HqTutorialStep.EXPLAIN_SPARE_XP || cur.tutorialStep == HqTutorialStep.PERFORM_FIRST_UPGRADE) {
            HqTutorialStep.DONE
        } else {
            cur.tutorialStep
        }

        applyRosterUpdate(updated) {
            it.copy(
                tutorialStep = nextTut,
                statusToast = "${targetDef.name} upgraded to Lv $newLevel!",
            )
        }
        return true
    }

    /**
     * Rolls a [BriefcaseTier] pack via [BriefcaseGachaEngine], checks/spends gems, adds all pulled
     * managers into the reserve pool (new or duplicate spares for XP), and opens [BriefcaseRevealOverlay].
     */
    fun openBriefcase(
        tier: BriefcaseTier,
        availableGems: Int,
        onSpendGems: (Int) -> Boolean,
    ): BriefcaseRollResult? {
        val cur = _uiState.value
        val isFree = tier == BriefcaseTier.BASIC && cur.isFirstFreeBriefcaseAvailable
        val cost = if (isFree) 0 else tier.gemCost
        if (cost > 0) {
            if (availableGems < cost || !onSpendGems(cost)) {
                _uiState.update { it.copy(statusToast = "Need $cost Gems for ${tier.title}!") }
                return null
            }
        }

        val ownedDefIds = cur.ownedManagers.map { it.definitionId }.toSet()
        val roll = gachaEngine.roll(
            tier = tier,
            alreadyOwnedDefinitionIds = ownedDefIds,
            isFirstBasicFree = cur.isFirstFreeBriefcaseAvailable,
        )

        val addedManagers = roll.cards.map { card ->
            OwnedManager(
                instanceId = nextInstanceId("pack"),
                definitionId = card.definition.id,
                level = 1,
                currentXp = 0,
                isAssigned = false,
            )
        }

        applyRosterUpdate(cur.ownedManagers + addedManagers) {
            it.copy(
                isFirstFreeBriefcaseAvailable = if (isFree) false else it.isFirstFreeBriefcaseAvailable,
                activeBriefcaseReveal = roll,
                statusToast = null,
            )
        }
        return roll
    }

    fun dismissBriefcaseReveal() {
        _uiState.update { it.copy(activeBriefcaseReveal = null) }
    }

    fun clearToast() {
        _uiState.update { it.copy(statusToast = null) }
    }

    private fun applyRosterUpdate(
        newManagers: List<OwnedManager>,
        transform: (HqUiState) -> HqUiState = { it },
    ) {
        val bonuses = computeTotalBonuses(newManagers)
        val betterReserve = computeHasBetterReserve(newManagers)
        val upgradeable = computeUpgradeableDepartments(newManagers)
        _totalBonuses.value = bonuses
        _uiState.update { prev ->
            transform(
                prev.copy(
                    ownedManagers = newManagers,
                    totalBonuses = bonuses,
                    hasBetterReserveManager = betterReserve,
                    upgradeableDepartments = upgradeable,
                ),
            )
        }
    }

    private fun effectiveScore(mgr: OwnedManager): Float {
        val def = ManagerRoster.get(mgr.definitionId)
        return def.statPercentAtLevel(mgr.level) * def.rarity.multiplier
    }

    private fun computeHasBetterReserve(managers: List<OwnedManager>): Boolean {
        for (dept in Department.entries) {
            val deptManagers = managers.filter { ManagerRoster.get(it.definitionId).department == dept }
            if (deptManagers.isEmpty()) continue
            val assigned = deptManagers.firstOrNull { it.isAssigned }
            val best = deptManagers.maxByOrNull { effectiveScore(it) } ?: continue
            if (assigned == null || effectiveScore(best) > effectiveScore(assigned) + 0.01f) {
                return true
            }
        }
        return false
    }

    private fun computeUpgradeableDepartments(managers: List<OwnedManager>): Set<Department> {
        val result = HashSet<Department>()
        for (dept in Department.entries) {
            val assigned = managers.firstOrNull {
                it.isAssigned && ManagerRoster.get(it.definitionId).department == dept
            } ?: continue
            val spareXp = managers
                .filter { !it.isAssigned && ManagerRoster.get(it.definitionId).department == dept }
                .sumOf { ManagerRoster.get(it.definitionId).rarity.spareXpValue }
            if (assigned.currentXp + spareXp >= assigned.xpNeededForNextLevel) {
                result.add(dept)
            }
        }
        return result
    }

    private fun computeTotalBonuses(managers: List<OwnedManager>): HqTotalBonuses {
        var buildTime = 0f
        var buildCost = 0f
        var officeFood = 0f
        var allProfit = 0f
        var utilitySavings = 0f
        var itEfficiency = 0f
        var globalAuto = 0f

        for (mgr in managers) {
            if (!mgr.isAssigned) continue
            val def = ManagerRoster.get(mgr.definitionId)
            val stat = def.statPercentAtLevel(mgr.level)
            when (def.statType) {
                ManagerStatType.BUILD_TIME -> buildTime += stat
                ManagerStatType.BUILD_COST_TIME -> {
                    buildTime += stat
                    buildCost += stat
                }
                ManagerStatType.OFFICE_FOOD_INCOME -> officeFood += stat
                ManagerStatType.ALL_PROFIT -> allProfit += stat
                ManagerStatType.UTILITY_AND_TECH -> {
                    utilitySavings += stat
                    itEfficiency += stat * 0.6f
                }
                ManagerStatType.OFFICE_SERVER_EFFICIENCY -> itEfficiency += stat
                ManagerStatType.GLOBAL_AUTOMATION_PROFIT -> globalAuto += stat
            }
        }

        return HqTotalBonuses(
            buildTimeReductionPct = buildTime,
            buildCostReductionPct = buildCost,
            officeFoodIncomeBonusPct = officeFood,
            allProfitBonusPct = allProfit,
            utilitySavingsPct = utilitySavings,
            itEfficiencyBonusPct = itEfficiency,
            globalAutomationBonusPct = globalAuto,
        )
    }
}
