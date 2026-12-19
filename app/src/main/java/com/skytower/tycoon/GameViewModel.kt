package com.skytower.tycoon

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.skytower.tycoon.engine.PlacementPreview
import com.skytower.tycoon.engine.TowerLightingMode
import com.skytower.tycoon.engine.WorldBridge
import com.skytower.tycoon.simulation.BuildResult
import com.skytower.tycoon.simulation.BuilderManager
import com.skytower.tycoon.simulation.EconomyEngine
import com.skytower.tycoon.simulation.GameConfig
import com.skytower.tycoon.simulation.GameEvent
import com.skytower.tycoon.simulation.Progression
import com.skytower.tycoon.simulation.QuestDef
import com.skytower.tycoon.simulation.QuestManager
import com.skytower.tycoon.simulation.Room
import com.skytower.tycoon.simulation.RoomCategory
import com.skytower.tycoon.simulation.RoomStatus
import com.skytower.tycoon.simulation.RoomType
import com.skytower.tycoon.simulation.SaveRepository
import com.skytower.tycoon.simulation.WorldState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.math.roundToLong

data class RoomUiItem(
    val id: Long,
    val type: RoomType,
    val floorIndex: Int,
    val floorLabel: String,
    val slotIndex: Int,
    val widthSlots: Int,
    val level: Int,
    val status: RoomStatus,
    val isUpgrading: Boolean,
    val incomePerMin: Double,
    val nextIncomePerMin: Double,
    val upgradeCost: Double,
    val remainingSec: Double,
    val totalSec: Double,
    val speedUpGems: Int,
    val demolishRefund: Double,
) {
    val hasAlert: Boolean get() = status == RoomStatus.NO_POWER || status == RoomStatus.NO_WATER
    val isBusy: Boolean get() = status == RoomStatus.UNDER_CONSTRUCTION || isUpgrading
    val canUpgrade: Boolean get() = !isBusy && level < type.maxLevel
    val cellRangeLabel: String
        get() = if (widthSlots <= 1) "Cell ${slotIndex + 1}" else "Cells ${slotIndex + 1}–${slotIndex + widthSlots}"
}

data class QuestUiState(
    val quest: QuestDef,
    val index: Int,
    val total: Int,
    val progress: Int,
    val completed: Boolean,
    val buildingRemainingSec: Double? = null,
)

data class DailyGoalUiItem(
    val id: String,
    val title: String,
    val progress: Int,
    val target: Int,
    val rewardGems: Int,
    val claimed: Boolean,
    val iconKey: String,
) {
    val isReady: Boolean get() = !claimed && progress >= target
}

data class FloorSummary(
    val floorIndex: Int,
    val label: String,
    val usedCells: Int,
    val totalCells: Int,
    val isBasement: Boolean,
    val isConstructing: Boolean = false,
    val hasLift: Boolean = true,
)

data class FloorBuildUiState(
    val floorIndex: Int,
    val label: String,
    val isBasement: Boolean,
    val remainingSec: Double,
    val totalSec: Double,
    val speedUpGems: Int,
)

data class OfflineEarningsDialogState(
    val earnedCoins: Double,
    val elapsedSeconds: Long,
    val maxHours: Double = 3.0,
    val offlineSharePercent: Int = 25,
)

data class GameUiState(
    val coins: Double = 0.0,
    val gems: Int = 0,
    val level: Int = 1,
    val xp: Long = 0,
    val xpForNext: Long = 180,
    val population: Int = 0,
    val totalPower: Int = 20,
    val usedPower: Int = 0,
    val totalWater: Int = 24,
    val usedWater: Int = 0,
    val maxBuilders: Int = 2,
    val busyBuilders: Int = 0,
    val incomePerMin: Double = 0.0,
    val incomeMultiplier: Int = 1,
    val incomeBoostRemainingSec: Long = 0L,
    val rooms: List<RoomUiItem> = emptyList(),
    val ownedCountsByType: Map<String, Int> = emptyMap(),
    val floors: List<FloorSummary> = emptyList(),
    val alertCount: Int = 0,
    val quest: QuestUiState? = null,
    val activeMissions: List<QuestUiState> = emptyList(),
    val completedMissionsCount: Int = 0,
    val totalMissionsCount: Int = 12,
    val dailyGoals: List<DailyGoalUiItem> = emptyList(),
    val claimableDailyGoalsCount: Int = 0,
    val nextFloorCost: Double = 4200.0,
    val nextBasementCost: Double = 4800.0,
    val canBuildMoreFloors: Boolean = true,
    val canDigMoreBasements: Boolean = true,
    val placementTypeId: String? = null,
    val placementPreview: PlacementPreview? = null,
    val pendingSlot: Pair<Int, Int>? = null,
    val showBuildSheet: Boolean = false,
    val inspectedRoomId: Long? = null,
    val inspectedConstructingFloor: FloorBuildUiState? = null,
    val showMyRooms: Boolean = false,
    val showQuestDialog: Boolean = false,
    val showDailyGoals: Boolean = false,
    val showFloorJump: Boolean = false,
    val showMenuDialog: Boolean = false,
    val showIncomeInfoDialog: Boolean = false,
    val foremanTip: String? = null,
    val offlineDialog: OfflineEarningsDialogState? = null,
    val lightingMode: TowerLightingMode = TowerLightingMode.AUTO,
    val toastMessage: String? = null,
    val focusFloorRequest: Triple<Int, Int, Long>? = null,
) {
    val inspectedRoom: RoomUiItem? get() = inspectedRoomId?.let { id -> rooms.firstOrNull { it.id == id } }
    val freeBuilders: Int get() = (maxBuilders - busyBuilders).coerceAtLeast(0)
    val stageNumber: Int get() = (completedMissionsCount / 2 + 1).coerceIn(1, 6)
}

/**
 * Central state coordinator connecting the Kotlin/Java simulation, JSON SaveRepository,
 * 60 FPS SurfaceView (via [WorldBridge]), and Jetpack Compose HUD (via [uiState]).
 */
class GameViewModel(application: Application) : AndroidViewModel(application), WorldBridge {

    override val config: GameConfig = run {
        val raw = application.assets.open("game_config.json").bufferedReader().use { it.readText() }
        GameConfig.parse(raw)
    }

    private val saveRepo = SaveRepository(application.filesDir)
    override val world: WorldState

    private val economy: EconomyEngine
    private val builder: BuilderManager
    private val quests: QuestManager

    private val renderEvents = ConcurrentLinkedQueue<GameEvent>()

    private val _uiState = MutableStateFlow(GameUiState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    @Volatile
    override var placementTypeId: String? = null
        private set

    @Volatile
    override var placementPreview: PlacementPreview? = null
        private set

    @Volatile
    override var inspectedRoomId: Long? = null
        private set

    @Volatile
    override var lightingMode: TowerLightingMode = TowerLightingMode.AUTO
        private set

    private var pendingSlot: Pair<Int, Int>? = null
    private var inspectedConstructingFloorIndex: Int? = null
    private var showBuildSheet = false
    private var showMyRooms = false
    private var showQuestDialog = false
    private var showDailyGoals = false
    private var showFloorJump = false
    private var showMenuDialog = false
    private var showIncomeInfoDialog = false
    private var foremanTip: String? = null
    private var offlineDialog: OfflineEarningsDialogState? = null
    private var toastMessage: String? = null
    private var toastClearedAt: Long = 0L
    private var focusFloorRequest: Triple<Int, Int, Long>? = null
    private var pausedAtMs: Long = 0L

    /** Interactive Guided Build Tutorial state machine triggered by quest cards. */
    val tutorialManager = com.skytower.tycoon.ui.tutorial.TutorialManager()

    /** Sequential celebration popup queue (Level-Up + Population Milestones never overlap). */
    val celebrationQueue = com.skytower.tycoon.ui.celebration.CelebrationQueueManager()

    /** Headquarters (HQ) & 4-Department Manager Assistant + Briefcase Gacha controller. */
    val hqViewModel = com.skytower.tycoon.hq.HqViewModel()

    private var lastCelebratedLevel: Int = 1
    private val crossedPopulationMilestones = HashSet<Int>()

    init {
        val now = System.currentTimeMillis()
        val loaded = saveRepo.load(config)
        world = loaded ?: WorldState.newGame(config, now)
        economy = EconomyEngine(config, world)
        builder = BuilderManager(config, world, economy)
        quests = QuestManager(config, world)

        synchronized(world.lock) {
            world.seedLobbyIfNeeded(now)
            economy.recomputeResources()
            builder.update(now)
            if (loaded == null) {
                foremanTip = "Chào sếp! Sảnh Lobby đã sẵn sàng ở Tầng 1. Hãy bấm BUILD để chọn Studio (2 ô) và chạm VIP có bong bóng xu để nhận thưởng!"
            } else if (world.lastSavedAt > 0L) {
                checkOfflineEarningsLocked(world.lastSavedAt, now, minSeconds = 10L)
            }
            lastCelebratedLevel = world.level
            for (cfg in com.skytower.tycoon.ui.celebration.CelebrationRegistry.populationMilestones) {
                if (world.population >= cfg.milestone) {
                    crossedPopulationMilestones.add(cfg.milestone)
                }
            }
        }
        publishUi(now)
        startSimulationLoop()
        startAutoSaveLoop()
    }

    private fun checkOfflineEarningsLocked(awaySinceMs: Long, now: Long, minSeconds: Long) {
        if (offlineDialog != null) return
        val elapsedSec = ((now - awaySinceMs) / 1000L).coerceAtLeast(0L)
        if (elapsedSec < minSeconds) return
        val offlineCoins = economy.calculateOfflineEarnings(awaySinceMs, now)
        if (offlineCoins >= 1.0) {
            offlineDialog = OfflineEarningsDialogState(
                earnedCoins = offlineCoins,
                elapsedSeconds = elapsedSec,
                maxHours = config.economy.offlineMaxHours,
                offlineSharePercent = (config.economy.offlineEarningsRate * 100.0).toInt().coerceIn(1, 100),
            )
        }
    }

    fun onAppPaused() {
        val now = System.currentTimeMillis()
        pausedAtMs = now
        synchronized(world.lock) {
            world.lastSavedAt = now
        }
        saveNow()
    }

    fun onAppResumed() {
        val since = pausedAtMs
        if (since <= 0L) return
        pausedAtMs = 0L
        val now = System.currentTimeMillis()
        synchronized(world.lock) {
            builder.update(now)
            economy.recomputeResources()
            checkOfflineEarningsLocked(since, now, minSeconds = 10L)
        }
        publishUi(now)
    }

    /** Lets players preview/test the Offline Income + Watch Ad x2 reward flow anytime from Menu. */
    fun triggerOfflinePreview() {
        val now = System.currentTimeMillis()
        val sampleElapsedSec = 27L * 60L // 27m matching reference ticket
        synchronized(world.lock) {
            val baseRateCoins = economy.calculateOfflineEarnings(now - sampleElapsedSec * 1000L, now)
            val earned = if (baseRateCoins >= 1.0) baseRateCoins else 2400.0
            offlineDialog = OfflineEarningsDialogState(
                earnedCoins = earned,
                elapsedSeconds = sampleElapsedSec,
                maxHours = config.economy.offlineMaxHours,
                offlineSharePercent = (config.economy.offlineEarningsRate * 100.0).toInt().coerceIn(1, 100),
            )
        }
        showMenuDialog = false
        publishUi(now)
    }

    fun collectOfflineEarnings(doubled: Boolean) {
        val dlg = offlineDialog ?: return
        val payout = if (doubled) dlg.earnedCoins * 2.0 else dlg.earnedCoins
        synchronized(world.lock) {
            world.coins += payout
            world.totalCoinsEarned += payout
            renderEvents.add(GameEvent.QuestRewarded(payout.toInt(), 0, 0))
        }
        offlineDialog = null
        showToast(
            if (doubled) "Xem quảng cáo thành công! Nhận ×2 (+${payout.toLong()} xu)!"
            else "Đã nhận thu nhập ngoại tuyến (+${payout.toLong()} xu)!",
        )
        saveNow()
        publishUi()
    }

    fun cycleLightingMode() {
        lightingMode = when (lightingMode) {
            TowerLightingMode.AUTO -> TowerLightingMode.NIGHT
            TowerLightingMode.NIGHT -> TowerLightingMode.DAY
            TowerLightingMode.DAY -> TowerLightingMode.AUTO
        }
        val label = when (lightingMode) {
            TowerLightingMode.AUTO -> "Chế độ ánh sáng: Tự động Ngày/Đêm"
            TowerLightingMode.NIGHT -> "Chế độ Ban Đêm: Cư dân tắt đèn đi ngủ 🌙"
            TowerLightingMode.DAY -> "Chế độ Ban Ngày: Bật sáng toàn bộ tòa nhà ☀️"
        }
        showToast(label)
        publishUi()
    }

    override fun pollRenderEvent(): GameEvent? = renderEvents.poll()

    private fun startSimulationLoop() {
        viewModelScope.launch(Dispatchers.Default) {
            while (true) {
                delay(1_000L)
                val now = System.currentTimeMillis()
                synchronized(world.lock) {
                    val completed = builder.update(now)
                    for (ev in completed) {
                        renderEvents.add(ev)
                    }
                    economy.tick(1.0, now) { room, amount ->
                        renderEvents.add(GameEvent.IncomePopup(room.floorIndex, room.slotIndex, room.widthSlots, amount))
                    }
                }
                if (toastMessage != null && now >= toastClearedAt) {
                    toastMessage = null
                }
                publishUi(now)
            }
        }
    }

    private fun startAutoSaveLoop() {
        val intervalMs = (config.economy.autosaveIntervalSec * 1000.0).roundToLong().coerceAtLeast(5_000L)
        viewModelScope.launch(Dispatchers.IO) {
            while (true) {
                delay(intervalMs)
                saveNowSync()
            }
        }
    }

    fun saveNow() {
        viewModelScope.launch(Dispatchers.IO) { saveNowSync() }
    }

    private fun saveNowSync() {
        try {
            saveRepo.save(world)
        } catch (_: Throwable) {
            // Keep running even if storage is temporarily unavailable.
        }
    }

    // ------------------------------------------------------------------ WorldBridge callbacks

    override fun onEmptySlotTapped(floorIndex: Int, slotIndex: Int) {
        val typeToPlace = placementTypeId
        if (typeToPlace != null) {
            snapPreviewAt(typeToPlace, floorIndex, slotIndex)
            return
        }
        // Open build sheet pre-bound to this cell so the player can pick a room immediately.
        pendingSlot = floorIndex to slotIndex
        showBuildSheet = true
        inspectedRoomId = null
        foremanTip = null
        publishUi()
    }

    override fun onRoomTapped(roomId: Long) {
        placementTypeId = null
        placementPreview = null
        pendingSlot = null
        showBuildSheet = false
        foremanTip = null
        inspectedRoomId = roomId
        publishUi()
    }

    override fun onRoomQuickUpgradeTapped(roomId: Long) {
        val canQuickUpgrade = synchronized(world.lock) {
            val room = world.findRoom(roomId) ?: return@synchronized false
            val type = config.roomType(room.typeId)
            val cost = economy.upgradeCost(type, room.level)
            !room.isBusy && room.level < type.maxLevel && world.coins >= cost && world.busyBuilders < world.maxBuilders
        }
        if (canQuickUpgrade) {
            upgradeRoom(roomId)
        } else {
            // Open inspector so player sees exact cost / builder status
            onRoomTapped(roomId)
        }
    }

    override fun onLiftExtendTapped(floorIndex: Int) {
        val (res, label, cost) = synchronized(world.lock) {
            val f = world.floor(floorIndex)
            val lbl = f?.fullLabel ?: "F${floorIndex + 1}"
            val c = builder.liftExtensionCost(floorIndex)
            val r = builder.extendLiftToFloor(floorIndex)
            if (r.ok) {
                renderEvents.add(GameEvent.Spent(floorIndex, 0, c))
            }
            Triple(r, lbl, c)
        }
        when (res) {
            is BuildResult.Success -> {
                showToast("Đã mở rộng thang máy đến $label!")
                saveNow()
            }
            BuildResult.NotEnoughCoins -> showToast("Cần ${cost.toInt()} xu để nối thang máy đến $label")
            else -> Unit
        }
        publishUi()
    }

    override fun onConstructingFloorTapped(floorIndex: Int) {
        placementTypeId = null
        placementPreview = null
        inspectedRoomId = null
        showBuildSheet = false
        foremanTip = null
        inspectedConstructingFloorIndex = floorIndex
        publishUi()
    }

    fun dismissConstructingFloorInspector() {
        inspectedConstructingFloorIndex = null
        publishUi()
    }

    fun speedUpConstructingFloor(floorIndex: Int) {
        val now = System.currentTimeMillis()
        val res = synchronized(world.lock) {
            val r = builder.speedUpFloorWithGems(floorIndex)
            if (r.ok) {
                builder.update(now).forEach { renderEvents.add(it) }
            }
            r
        }
        when (res) {
            is BuildResult.Success -> {
                inspectedConstructingFloorIndex = null
                showToast("Hoàn tất xây tầng ngay lập tức!")
                saveNow()
            }
            BuildResult.NotEnoughGems -> showToast("Chưa đủ kim cương để tăng tốc")
            else -> Unit
        }
        publishUi(now)
    }

    override fun onVipGuestTapped(floorIndex: Int, worldX: Float) {
        val now = System.currentTimeMillis()
        val reward = synchronized(world.lock) {
            val incomePerMin = economy.totalIncomePerSecond(now) * 60.0
            val bonus = maxOf(500.0, Math.round(incomePerMin * 1.5).toDouble())
            world.coins += bonus
            world.totalCoinsEarned += bonus
            renderEvents.add(GameEvent.VipCollected(floorIndex, worldX, bonus))
            bonus
        }
        showToast("Khách VIP thưởng +${reward.toLong()} xu!")
        saveNow()
        publishUi(now)
    }

    override fun onCraneTapped() {
        buildNextFloor()
    }

    override fun onDigTapped() {
        digNextBasement()
    }

    // ------------------------------------------------------------------ Floor Expansion & Navigation

    fun buildNextFloor() {
        val res = synchronized(world.lock) {
            val cost = economy.nextFloorCost()
            val r = builder.buildFloor()
            if (r.ok) {
                val xpGain = (cost * config.economy.xpPerCoinSpent).roundToLong().coerceAtLeast(15L)
                Progression.addXp(config, world, xpGain).forEach { renderEvents.add(it) }
            }
            r
        }
        when (res) {
            is BuildResult.Success -> {
                val topIdx = synchronized(world.lock) { world.topFloorIndex }
                showToast("Đang thi công Tầng F${topIdx + 1}... Chạm vào tầng để tăng tốc!")
                focusFloorRequest = Triple(topIdx, 2, System.currentTimeMillis())
                saveNow()
            }
            BuildResult.NotEnoughCoins -> showToast("Chưa đủ xu để mở tầng mới")
            BuildResult.MaxFloors -> showToast("Đã đạt chiều cao tối đa của tòa tháp")
            else -> Unit
        }
        publishUi()
    }

    fun digNextBasement() {
        val res = synchronized(world.lock) {
            val cost = economy.nextBasementCost()
            val r = builder.digBasement()
            if (r.ok) {
                val xpGain = (cost * config.economy.xpPerCoinSpent).roundToLong().coerceAtLeast(15L)
                Progression.addXp(config, world, xpGain).forEach { renderEvents.add(it) }
            }
            r
        }
        when (res) {
            is BuildResult.Success -> {
                val botIdx = synchronized(world.lock) { world.bottomFloorIndex }
                showToast("Đang đào Tầng hầm B${-botIdx}... Chạm vào tầng để tăng tốc!")
                focusFloorRequest = Triple(botIdx, 2, System.currentTimeMillis())
                saveNow()
            }
            BuildResult.NotEnoughCoins -> showToast("Chưa đủ xu để đào thêm tầng hầm")
            BuildResult.MaxFloors -> showToast("Đã đạt độ sâu tầng hầm tối đa")
            else -> Unit
        }
        publishUi()
    }

    fun jumpToFloor(floorIndex: Int, slotIndex: Int = 2) {
        showFloorJump = false
        focusFloorRequest = Triple(floorIndex, slotIndex, System.currentTimeMillis())
        publishUi()
    }

    // ------------------------------------------------------------------ UI Actions

    fun openBuildMenu() {
        pendingSlot = null
        placementTypeId = null
        placementPreview = null
        inspectedRoomId = null
        showMyRooms = false
        showDailyGoals = false
        showFloorJump = false
        foremanTip = null
        showBuildSheet = true
        publishUi()
    }

    fun closeBuildMenu() {
        showBuildSheet = false
        pendingSlot = null
        if (tutorialManager.currentState.isSpotlightActive) {
            tutorialManager.dismiss()
        }
        publishUi()
    }

    fun cancelPlacement() {
        placementTypeId = null
        placementPreview = null
        pendingSlot = null
        if (tutorialManager.currentState.isPickSpotActive) {
            tutorialManager.dismiss()
        }
        publishUi()
    }

    /**
     * Called when user taps a room card in Build Catalog.
     * Enters placement mode with a live snapped multi-block preview on the 13-cell tower grid!
     */
    fun selectRoomTypeToBuild(typeId: String) {
        val type = config.roomTypeOrNull(typeId) ?: return
        val catalogEntry = com.skytower.tycoon.ui.catalog.RoomCatalog.findById(typeId)
        var level = 1
        var people = 0
        var ownedCount = 0
        var builtMaxLevels: Map<String, Int> = emptyMap()
        synchronized(world.lock) {
            level = world.level
            people = world.population
            val all = world.allRooms()
            ownedCount = all.count { it.typeId == typeId }
            builtMaxLevels = buildMap {
                for (r in all) {
                    val prev = this[r.typeId] ?: 0
                    if (r.level > prev) put(r.typeId, r.level)
                }
            }
        }
        val catalogLock = catalogEntry?.lockReason(level, people, builtMaxLevels)
        if (catalogLock != null) {
            showToast("Locked: $catalogLock")
            publishUi()
            return
        }
        if (level < type.unlockLevel) {
            showToast("Locked: Level ${type.unlockLevel}")
            publishUi()
            return
        }
        if (type.maxCount > 0 && ownedCount >= type.maxCount) {
            showToast("${type.name} max limit reached ($ownedCount/${type.maxCount})")
            publishUi()
            return
        }

        val slot = pendingSlot
        placementTypeId = typeId
        showBuildSheet = false
        pendingSlot = null
        foremanTip = null
        tutorialManager.onTargetCardTapped(typeId)

        if (slot != null && snapPreviewAt(typeId, slot.first, slot.second, silent = true)) {
            return
        }

        // Auto-find first valid contiguous span on an allowed floor so user sees an instant preview
        val autoSpot = synchronized(world.lock) {
            val preferredFloors = world.floors
                .filter { type.allowedOn(it.index) }
                .sortedBy { if (type.isBasementOnly) -it.index else it.index }
            var found: Pair<Int, Int>? = null
            for (f in preferredFloors) {
                for (c in 0 until f.slots.size) {
                    val start = builder.bestStartSlotFor(typeId, f.index, c)
                    if (start != null) {
                        found = f.index to start
                        break
                    }
                }
                if (found != null) break
            }
            found
        }

        if (autoSpot != null) {
            placementPreview = PlacementPreview(typeId, autoSpot.first, autoSpot.second, type.widthSlots)
            focusFloorRequest = Triple(autoSpot.first, autoSpot.second, System.currentTimeMillis())
            showToast("Chạm ô xanh khác để di chuyển hoặc bấm BUILD (${type.widthSlots} ô)")
        } else {
            placementPreview = null
            val hint = if (type.isBasementOnly) {
                "Tầng hầm không đủ ${type.widthSlots} ô liền nhau — hãy đào thêm hầm!"
            } else {
                "Không đủ ${type.widthSlots} ô liền nhau — hãy mở thêm tầng mới!"
            }
            showToast(hint)
        }
        publishUi()
    }

    private fun snapPreviewAt(typeId: String, floorIndex: Int, tappedCell: Int, silent: Boolean = false): Boolean {
        val type = config.roomTypeOrNull(typeId) ?: return false
        val startSlot = synchronized(world.lock) {
            builder.bestStartSlotFor(typeId, floorIndex, tappedCell)
        }
        if (startSlot != null) {
            placementPreview = PlacementPreview(typeId, floorIndex, startSlot, type.widthSlots)
            focusFloorRequest = Triple(floorIndex, startSlot, System.currentTimeMillis())
            publishUi()
            return true
        }
        if (!silent) {
            val msg = when {
                !type.allowedOn(floorIndex) && type.isBasementOnly ->
                    "${type.name} chỉ xây được ở tầng hầm (B1+)"
                !type.allowedOn(floorIndex) ->
                    "${type.name} phải xây ở tầng nổi (F1+)"
                else ->
                    "Cần ${type.widthSlots} ô trống liền nhau để đặt ${type.name}"
            }
            showToast(msg)
            publishUi()
        }
        return false
    }

    /** Confirms the snapped multi-block placement preview and starts construction! */
    fun confirmPreviewBuild() {
        val preview = placementPreview ?: return
        tryBuild(preview.typeId, preview.floorIndex, preview.startSlot)
    }

    private fun tryBuild(typeId: String, floorIndex: Int, startSlot: Int) {
        val type = config.roomTypeOrNull(typeId) ?: return
        val res = synchronized(world.lock) {
            val r = builder.startBuild(typeId, floorIndex, startSlot)
            if (r is BuildResult.Success) {
                renderEvents.add(GameEvent.Spent(floorIndex, startSlot, type.buildCost))
                val xpGain = (type.buildCost * config.economy.xpPerCoinSpent).roundToLong().coerceAtLeast(10L)
                Progression.addXp(config, world, xpGain).forEach { renderEvents.add(it) }
            }
            r
        }
        when (res) {
            is BuildResult.Success -> {
                showBuildSheet = false
                pendingSlot = null
                placementTypeId = null
                placementPreview = null
                tutorialManager.onRoomPlaced()
                showToast("Đang xây ${type.name} (${type.widthSlots} ô)...")
                saveNow()
            }
            BuildResult.NotEnoughCoins -> showToast("Chưa đủ xu (cần ${type.buildCost.toInt()})")
            BuildResult.NoFreeBuilder -> showToast("Hết thợ xây! Xây Crew Room hoặc Speed Up.")
            BuildResult.Locked -> showToast("Mở khóa ở Cấp ${type.unlockLevel}")
            BuildResult.InvalidSlot -> showToast(
                if (type.isBasementOnly) "${type.name} chỉ đặt được ở tầng hầm"
                else "${type.name} chỉ đặt được ở tầng nổi",
            )
            BuildResult.SlotOccupied -> showToast("Không đủ ${type.widthSlots} ô trống liền nhau")
            BuildResult.MaxCountReached -> showToast("${type.name} đã đạt số lượng tối đa")
            else -> Unit
        }
        publishUi()
    }

    fun closeRoomInspector() {
        inspectedRoomId = null
        publishUi()
    }

    fun upgradeRoom(roomId: Long) {
        val res = synchronized(world.lock) {
            val room = world.findRoom(roomId)
            val cost = room?.let { economy.upgradeCost(config.roomType(it.typeId), it.level) } ?: 0.0
            val r = builder.startUpgrade(roomId)
            if (r is BuildResult.Success && room != null) {
                renderEvents.add(GameEvent.Spent(room.floorIndex, room.slotIndex, cost))
                val xpGain = (cost * config.economy.xpPerCoinSpent).roundToLong().coerceAtLeast(10L)
                Progression.addXp(config, world, xpGain).forEach { renderEvents.add(it) }
            }
            r
        }
        when (res) {
            is BuildResult.Success -> {
                showToast("Đang nâng cấp phòng...")
                saveNow()
            }
            BuildResult.NotEnoughCoins -> showToast("Chưa đủ xu để nâng cấp")
            BuildResult.NoFreeBuilder -> showToast("Không có thợ xây rảnh")
            BuildResult.MaxLevel -> showToast("Phòng đã đạt cấp tối đa")
            BuildResult.Busy -> showToast("Phòng đang thi công")
            else -> Unit
        }
        publishUi()
    }

    /** Upgrades all affordable non-busy rooms below max level in one tap (My Rooms 'UPGRADE ALL'). */
    fun upgradeAllRooms() {
        var upgradedCount = 0
        synchronized(world.lock) {
            val candidates = world.allRooms()
                .filter { !it.isBusy && it.typeId != GameConfig.LOBBY_ID }
                .mapNotNull { r ->
                    val t = config.roomTypeOrNull(r.typeId) ?: return@mapNotNull null
                    if (r.level >= t.maxLevel) null else r to economy.upgradeCost(t, r.level)
                }
                .sortedBy { it.second }

            for ((room, cost) in candidates) {
                if (world.coins < cost) break
                world.coins -= cost
                room.level += 1
                upgradedCount += 1
                renderEvents.add(GameEvent.RoomCompleted(room.id, room.floorIndex, room.slotIndex, true))
                val xpGain = (cost * config.economy.xpPerCoinSpent).roundToLong().coerceAtLeast(10L)
                Progression.addXp(config, world, xpGain).forEach { renderEvents.add(it) }
            }
            if (upgradedCount > 0) economy.recomputeResources()
        }
        if (upgradedCount > 0) {
            showToast("Đã nâng cấp nhanh $upgradedCount phòng!")
            saveNow()
            publishUi()
        } else {
            showToast("Chưa đủ xu để nâng cấp thêm phòng")
            publishUi()
        }
    }

    fun speedUpRoom(roomId: Long) {
        val now = System.currentTimeMillis()
        val res = synchronized(world.lock) {
            val r = builder.speedUpWithGems(roomId)
            if (r.ok) {
                builder.update(now).forEach { renderEvents.add(it) }
            }
            r
        }
        when (res) {
            is BuildResult.Success -> {
                showToast("Hoàn tất xây dựng ngay lập tức!")
                saveNow()
            }
            BuildResult.NotEnoughGems -> showToast("Chưa đủ kim cương")
            else -> Unit
        }
        publishUi()
    }

    fun demolishRoom(roomId: Long) {
        val refund = synchronized(world.lock) { builder.demolish(roomId) }
        inspectedRoomId = null
        showToast("Đã tháo dỡ phòng (+$${refund.toInt()} xu)")
        saveNow()
        publishUi()
    }

    fun activateIncomeBoost() {
        val now = System.currentTimeMillis()
        synchronized(world.lock) {
            val base = maxOf(now, world.incomeBoostEndsAt)
            world.incomeBoostEndsAt = base + 5 * 60_000L
        }
        showToast("Đã kích hoạt Thu Nhập ×2 trong +5 phút!")
        saveNow()
        publishUi(now)
    }

    fun openMyRooms() {
        showMyRooms = true
        showBuildSheet = false
        showDailyGoals = false
        showFloorJump = false
        inspectedRoomId = null
        publishUi()
    }

    fun closeMyRooms() {
        showMyRooms = false
        publishUi()
    }

    fun fixRoomIssue(room: RoomUiItem) {
        showMyRooms = false
        when (room.status) {
            RoomStatus.NO_POWER -> selectRoomTypeToBuild("diesel_generator")
            RoomStatus.NO_WATER -> selectRoomTypeToBuild("water_pump")
            else -> {
                focusFloorRequest = Triple(room.floorIndex, room.slotIndex, System.currentTimeMillis())
                inspectedRoomId = room.id
                publishUi()
            }
        }
    }

    fun openQuestDialog() {
        showQuestDialog = true
        publishUi()
    }

    fun closeQuestDialog() {
        showQuestDialog = false
        publishUi()
    }

    fun claimMission(questId: String? = null) {
        val events = synchronized(world.lock) { quests.claim(questId) }
        if (events.isNotEmpty()) {
            events.forEach { renderEvents.add(it) }
            showQuestDialog = false
            showToast("Hoàn thành nhiệm vụ! Đã nhận thưởng!")
            saveNow()
            publishUi()
        }
    }

    fun onMissionCardClicked(questUi: QuestUiState) {
        if (questUi.completed) {
            claimMission(questUi.quest.id)
            return
        }
        val targetId = questUi.quest.targetId
        if (questUi.quest.targetType.name == "BUILD_ROOM" && targetId != null) {
            val catalogItem = com.skytower.tycoon.ui.catalog.RoomCatalog.findById(targetId)
            val simType = config.roomTypeOrNull(targetId)
            val category = catalogItem?.category ?: when (simType?.category) {
                RoomCategory.HOME -> com.skytower.tycoon.ui.catalog.CatalogCategory.HOME
                RoomCategory.OFFICE -> com.skytower.tycoon.ui.catalog.CatalogCategory.OFFICE
                RoomCategory.FOOD -> com.skytower.tycoon.ui.catalog.CatalogCategory.FOOD
                RoomCategory.DECOR -> com.skytower.tycoon.ui.catalog.CatalogCategory.DECOR
                RoomCategory.SUPPLY -> com.skytower.tycoon.ui.catalog.CatalogCategory.SUPPLY
                else -> com.skytower.tycoon.ui.catalog.CatalogCategory.ALL
            }
            val roomName = catalogItem?.name ?: simType?.name ?: targetId
            openBuildMenu()
            tutorialManager.startGuidedBuild(
                roomId = targetId,
                roomName = roomName,
                category = category,
                instructionText = "Here's the $roomName card: tap it and pick a spot",
            )
        } else {
            foremanTip = questUi.quest.foremanDialogue
            publishUi()
        }
    }

    fun openDailyGoals() {
        showDailyGoals = true
        showBuildSheet = false
        showMyRooms = false
        showFloorJump = false
        inspectedRoomId = null
        publishUi()
    }

    fun closeDailyGoals() {
        showDailyGoals = false
        publishUi()
    }

    fun claimDailyGoal(goalId: String) {
        val now = System.currentTimeMillis()
        var rewarded = 0
        synchronized(world.lock) {
            val goal = buildDailyGoals(now).firstOrNull { it.id == goalId }
            if (goal != null && goal.isReady) {
                world.claimedDailyGoalIds.add(goal.id)
                world.gems += goal.rewardGems
                rewarded = goal.rewardGems
                renderEvents.add(GameEvent.QuestRewarded(0, goal.rewardGems, 0))
            }
        }
        if (rewarded > 0) {
            showToast("Nhận +$rewarded kim cương từ Mục tiêu ngày!")
            saveNow()
            publishUi(now)
        }
    }

    fun openFloorJump() {
        showFloorJump = true
        showBuildSheet = false
        showMyRooms = false
        showDailyGoals = false
        inspectedRoomId = null
        publishUi()
    }

    fun closeFloorJump() {
        showFloorJump = false
        publishUi()
    }

    fun openMenuDialog() {
        showMenuDialog = true
        publishUi()
    }

    fun closeMenuDialog() {
        showMenuDialog = false
        publishUi()
    }

    fun openIncomeInfoDialog() {
        showIncomeInfoDialog = true
        publishUi()
    }

    fun closeIncomeInfoDialog() {
        showIncomeInfoDialog = false
        publishUi()
    }

    fun dismissForemanTip() {
        foremanTip = null
        publishUi()
    }

    fun dismissOfflineDialog() {
        collectOfflineEarnings(doubled = false)
    }

    fun grantFreeGemBonus() {
        synchronized(world.lock) {
            world.gems += 5
        }
        showToast("Nhận +5 Kim Cương thưởng!")
        saveNow()
        publishUi()
    }

    /** Grants gems awarded from LevelUpDialog (`COLLECT` 1x or `GET x2`) and dismisses current modal. */
    fun claimLevelUpGems(gemsAwarded: Int) {
        synchronized(world.lock) {
            world.gems += gemsAwarded.coerceAtLeast(0)
            renderEvents.add(GameEvent.QuestRewarded(0, gemsAwarded, 0))
        }
        celebrationQueue.dismissCurrent()
        showToast("Level Up Reward: +$gemsAwarded Gems!")
        saveNow()
        publishUi()
    }

    /** Spends gems for a Briefcase roll in HQ Shop. Returns true if player had enough gems. */
    fun spendGemsForBriefcase(cost: Int): Boolean {
        val ok = synchronized(world.lock) {
            if (world.gems < cost) false
            else {
                world.gems -= cost
                true
            }
        }
        if (ok) {
            saveNow()
            publishUi()
        }
        return ok
    }

    /** Grants real Cash/Gems + temporary boost when tapping a VIP guest from the limousine system. */
    fun grantVipLimousineReward(event: com.skytower.tycoon.engine.vip.VipRewardEvent) {
        synchronized(world.lock) {
            if (event.bonusCash > 0.0) {
                world.coins += event.bonusCash
                world.totalCoinsEarned += event.bonusCash
            }
            if (event.bonusGems > 0) {
                world.gems += event.bonusGems
            }
            val now = System.currentTimeMillis()
            val extraMs = (event.boostDurationSec * 1000L).toLong()
            world.incomeBoostEndsAt = maxOf(world.incomeBoostEndsAt, now) + extraMs
        }
        showToast("${event.profile.title}: ${event.formattedBurstLabel} & ×${event.tipMultiplier} Tip Burst!")
        saveNow()
        publishUi()
    }

    /** Demo helper: simultaneously enqueues Level 4 + 20 People milestone to preview CelebrationQueueManager. */
    fun triggerCelebrationDemo() {
        val currentPop = synchronized(world.lock) { world.population.coerceAtLeast(21) }
        celebrationQueue.enqueueLevelUp(level = 4)
        celebrationQueue.enqueuePopulationMilestone(milestone = 20, currentPeople = currentPop)
    }

    /** Demo/Progression trigger: completes Stage 1 to unlock HQ with starter managers + StageRewardDialog. */
    fun triggerStage1HqUnlock() {
        hqViewModel.onStage1Completed()
    }

    private fun checkCelebrationAndStageTriggers(level: Int, population: Int, completedMissions: Int) {
        if (level > lastCelebratedLevel) {
            for (lv in (lastCelebratedLevel + 1)..level) {
                celebrationQueue.enqueueLevelUp(lv)
            }
            lastCelebratedLevel = level
        }
        for (cfg in com.skytower.tycoon.ui.celebration.CelebrationRegistry.populationMilestones) {
            if (population >= cfg.milestone && crossedPopulationMilestones.add(cfg.milestone)) {
                celebrationQueue.enqueuePopulationMilestone(cfg.milestone, population)
            }
        }
        if (completedMissions >= 2 && !hqViewModel.uiState.value.hqUnlocked) {
            hqViewModel.onStage1Completed()
        }
    }

    private fun showToast(msg: String) {
        toastMessage = msg
        toastClearedAt = System.currentTimeMillis() + 2_800L
    }

    private fun buildDailyGoals(now: Long): List<DailyGoalUiItem> {
        val allRooms = world.allRooms()
        val homeCount = allRooms.count { config.roomTypeOrNull(it.typeId)?.category == RoomCategory.HOME }
        val totalBuilt = allRooms.size
        val earned = world.totalCoinsEarned.toInt()
        val claimed = world.claimedDailyGoalIds

        val subGoals = listOf(
            DailyGoalUiItem("dg_rooms", "Build rooms from Homes tab: 3", homeCount.coerceAtMost(3), 3, 3, "dg_rooms" in claimed, "hammer"),
            DailyGoalUiItem("dg_any", "Build any tower rooms: 5", totalBuilt.coerceAtMost(5), 5, 4, "dg_any" in claimed, "building"),
            DailyGoalUiItem("dg_floors", "Finish building floors/basements: 2", world.floorsBuiltCount.coerceAtMost(2), 2, 3, "dg_floors" in claimed, "floor"),
            DailyGoalUiItem("dg_coins", "Earn coins: 10.0K", earned.coerceAtMost(10_000), 10_000, 3, "dg_coins" in claimed, "coin"),
            DailyGoalUiItem("dg_speed", "Speed up construction: 2", world.speedUpsUsed.coerceAtMost(2), 2, 5, "dg_speed" in claimed, "clock"),
        )
        val completedSub = subGoals.count { it.claimed }
        val master = DailyGoalUiItem(
            id = "dg_master",
            title = "Complete all daily goals: ${subGoals.size}",
            progress = completedSub,
            target = subGoals.size,
            rewardGems = 25,
            claimed = "dg_master" in claimed,
            iconKey = "trophy",
        )
        return listOf(master) + subGoals
    }

    private fun publishUi(now: Long = System.currentTimeMillis()) {
        val snapshot = synchronized(world.lock) {
            val allRooms = world.allRooms().map { r -> mapRoom(r, now) }
            val countsByType = allRooms.groupingBy { it.type.id }.eachCount()
            val activeMissions = quests.activeMissions(3).mapIndexed { idx, q ->
                val prog = quests.progress(q)
                QuestUiState(
                    quest = q,
                    index = quests.completedCount() + idx,
                    total = quests.total,
                    progress = prog,
                    completed = prog >= q.targetValue,
                    buildingRemainingSec = quests.buildingRemainingSec(q, now),
                )
            }
            val dailyGoals = buildDailyGoals(now)
            val floorSummaries = world.floors.sortedByDescending { it.index }.map { f ->
                val used = f.slots.filterNotNull().sumOf { it.widthSlots.coerceAtLeast(1) }
                FloorSummary(
                    floorIndex = f.index,
                    label = f.fullLabel,
                    usedCells = used,
                    totalCells = f.slots.size,
                    isBasement = f.isBasement,
                    isConstructing = f.isConstructing,
                    hasLift = f.hasLift,
                )
            }
            val inspectedFloorState = inspectedConstructingFloorIndex?.let { fIdx ->
                val f = world.floor(fIdx)
                if (f != null && f.isConstructing) {
                    FloorBuildUiState(
                        floorIndex = f.index,
                        label = if (f.isBasement) "Basement B${-f.index}" else "Floor F${f.index + 1}",
                        isBasement = f.isBasement,
                        remainingSec = builder.floorRemainingSec(f, now),
                        totalSec = maxOf(1.0, (f.constructionEndsAt - f.constructionStartedAt) / 1000.0),
                        speedUpGems = builder.floorSpeedUpCost(f.index),
                    )
                } else {
                    inspectedConstructingFloorIndex = null
                    null
                }
            }
            val boostRem = ((world.incomeBoostEndsAt - now) / 1000L).coerceAtLeast(0L)

            GameUiState(
                coins = world.coins,
                gems = world.gems,
                level = world.level,
                xp = world.xp,
                xpForNext = Progression.xpForNextLevel(config, world.level),
                population = world.population,
                totalPower = world.totalPower,
                usedPower = world.usedPower,
                totalWater = world.totalWater,
                usedWater = world.usedWater,
                maxBuilders = world.maxBuilders,
                busyBuilders = world.busyBuilders,
                incomePerMin = economy.totalIncomePerSecond(now) * 60.0 * hqViewModel.totalBonuses.value.overallIncomeMultiplier,
                incomeMultiplier = if (boostRem > 0L) 2 else 1,
                incomeBoostRemainingSec = boostRem,
                rooms = allRooms,
                ownedCountsByType = countsByType,
                floors = floorSummaries,
                alertCount = allRooms.count { it.hasAlert },
                quest = activeMissions.firstOrNull(),
                activeMissions = activeMissions,
                completedMissionsCount = quests.completedCount(),
                totalMissionsCount = quests.total,
                dailyGoals = dailyGoals,
                claimableDailyGoalsCount = dailyGoals.count { it.isReady },
                nextFloorCost = economy.nextFloorCost(),
                nextBasementCost = economy.nextBasementCost(),
                canBuildMoreFloors = world.floorsAbove < config.economy.maxFloorsAbove,
                canDigMoreBasements = world.basements < config.economy.maxBasements,
                placementTypeId = placementTypeId,
                placementPreview = placementPreview,
                pendingSlot = pendingSlot,
                showBuildSheet = showBuildSheet,
                inspectedRoomId = inspectedRoomId,
                inspectedConstructingFloor = inspectedFloorState,
                showMyRooms = showMyRooms,
                showQuestDialog = showQuestDialog,
                showDailyGoals = showDailyGoals,
                showFloorJump = showFloorJump,
                showMenuDialog = showMenuDialog,
                showIncomeInfoDialog = showIncomeInfoDialog,
                foremanTip = foremanTip,
                offlineDialog = offlineDialog,
                lightingMode = lightingMode,
                toastMessage = toastMessage,
                focusFloorRequest = focusFloorRequest,
            )
        }
        _uiState.value = snapshot
        checkCelebrationAndStageTriggers(
            level = snapshot.level,
            population = snapshot.population,
            completedMissions = snapshot.completedMissionsCount,
        )
    }

    private fun mapRoom(r: Room, now: Long): RoomUiItem {
        val type = config.roomType(r.typeId)
        val floorLabel = if (r.floorIndex < 0) "Basement B${-r.floorIndex}" else "Floor ${r.floorIndex + 1}"
        val inc = economy.incomePerMinute(r)
        val nextInc = if (r.level < type.maxLevel) economy.incomePerMinute(type, r.level + 1) else inc
        val upCost = if (r.level < type.maxLevel) economy.upgradeCost(type, r.level) else 0.0
        val refund = if (r.isConstructing) type.buildCost else type.buildCost * config.economy.demolishRefundRate
        return RoomUiItem(
            id = r.id,
            type = type,
            floorIndex = r.floorIndex,
            floorLabel = floorLabel,
            slotIndex = r.slotIndex,
            widthSlots = r.widthSlots,
            level = r.level,
            status = r.status,
            isUpgrading = r.isUpgrading,
            incomePerMin = inc,
            nextIncomePerMin = nextInc,
            upgradeCost = upCost,
            remainingSec = builder.remainingSec(r, now),
            totalSec = builder.totalSec(r),
            speedUpGems = builder.speedUpCost(r.id),
            demolishRefund = refund,
        )
    }
}
