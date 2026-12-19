package com.skytower.tycoon.simulation

import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/**
 * Operational state of a room.
 * UNDER_CONSTRUCTION = first build in progress (no income, no consumption).
 * Upgrades are tracked separately via [Room.isUpgrading] so the room keeps working meanwhile.
 */
@Serializable
enum class RoomStatus { UNDER_CONSTRUCTION, ACTIVE, NO_POWER, NO_WATER }

@Serializable
class Room(
    val id: Long,
    val typeId: String,
    val floorIndex: Int,
    val slotIndex: Int,
    /** Number of horizontal grid cells this room occupies (e.g., Studio = 2, Apartment = 3, Penthouse = 5). */
    var widthSlots: Int = 1,
    /** Monotonic build order. Higher = newer; newest rooms lose power/water first. */
    val buildOrder: Long,
    var level: Int = 1,
    var status: RoomStatus = RoomStatus.UNDER_CONSTRUCTION,
    var isUpgrading: Boolean = false,
    /** Wall-clock millis; absolute timestamps make construction progress while the app is closed. */
    var constructionStartedAt: Long = 0L,
    var constructionEndsAt: Long = 0L,
    var lifetimeEarned: Double = 0.0,
) {
    /** Income accumulated since the last floating "+N" popup (visual only). */
    @Transient var pendingPopupIncome: Double = 0.0
    @Transient var popupTimer: Double = (id % 5).toDouble()

    val isConstructing: Boolean get() = status == RoomStatus.UNDER_CONSTRUCTION
    val isBusy: Boolean get() = isConstructing || isUpgrading
    val isOperational: Boolean get() = !isConstructing
    val endSlotExclusive: Int get() = slotIndex + widthSlots.coerceAtLeast(1)

    fun coversCell(cellIndex: Int): Boolean = cellIndex >= slotIndex && cellIndex < endSlotExclusive
}

@Serializable
class Floor(
    /** Negative = basement (-1 is B1), 0 = F1 (ground), 1 = F2 ... */
    val index: Int,
    /** Anchor slots array of length [slotsPerFloor] (13). Multi-cell rooms are stored ONLY at [Room.slotIndex]. */
    val slots: MutableList<Room?>,
    /** True while a newly expanded floor or excavated basement is under active construction. */
    var isConstructing: Boolean = false,
    var constructionStartedAt: Long = 0L,
    var constructionEndsAt: Long = 0L,
    /** True when the left Lift / Elevator core has been extended to stop on this floor. */
    var hasLift: Boolean = true,
) {
    val label: String get() = if (index < 0) "B${-index}" else "${index + 1}"
    val fullLabel: String get() = if (index < 0) "B${-index}" else "F${index + 1}"
    val isBasement: Boolean get() = index < 0
    val isReady: Boolean get() = !isConstructing

    fun roomCovering(cellIndex: Int): Room? {
        if (cellIndex !in slots.indices) return null
        for (r in slots) {
            if (r != null && r.coversCell(cellIndex)) return r
        }
        return null
    }

    fun isCellFree(cellIndex: Int): Boolean =
        cellIndex in slots.indices && roomCovering(cellIndex) == null

    fun isRangeFree(startSlot: Int, widthSlots: Int): Boolean {
        val w = widthSlots.coerceAtLeast(1)
        if (startSlot < 0 || startSlot + w > slots.size) return false
        for (c in startSlot until (startSlot + w)) {
            if (roomCovering(c) != null) return false
        }
        return true
    }
}

/**
 * The entire mutable game state. All reads/writes from the simulation tick, UI actions and the
 * render thread must be wrapped in `synchronized(world.lock)`.
 * Derived stats (population, power, water, builders) are recomputed by [EconomyEngine.recomputeResources].
 */
@Serializable
class WorldState(
    var coins: Double,
    var gems: Int,
    var xp: Long = 0,
    var level: Int = 1,
    var population: Int = 0,
    var totalPower: Int = 0,
    var usedPower: Int = 0,
    var totalWater: Int = 0,
    var usedWater: Int = 0,
    var maxBuilders: Int = 2,
    var busyBuilders: Int = 0,
    /** Sorted bottom-up by [Floor.index]. */
    val floors: MutableList<Floor> = mutableListOf(),
    var nextRoomId: Long = 1,
    var questIndex: Int = 0,
    /** Set of quest IDs already claimed (supports 3 concurrent house missions per stage). */
    val claimedQuestIds: MutableSet<String> = mutableSetOf(),
    /** Daily goals claimed IDs & counters. */
    val claimedDailyGoalIds: MutableSet<String> = mutableSetOf(),
    var speedUpsUsed: Int = 0,
    var floorsBuiltCount: Int = 0,
    /** Wall-clock millis until 2x income boost expires (0 when inactive). */
    var incomeBoostEndsAt: Long = 0L,
    var lastSavedAt: Long = 0L,
    var totalCoinsEarned: Double = 0.0,
) {
    @Transient val lock = Any()

    val floorsAbove: Int get() = floors.count { it.index >= 0 }
    val basements: Int get() = floors.count { it.index < 0 }
    val topFloorIndex: Int get() = floors.maxOf { it.index }
    val bottomFloorIndex: Int get() = floors.minOf { it.index }
    val slotsPerFloor: Int get() = floors.firstOrNull()?.slots?.size ?: 13

    fun floor(index: Int): Floor? = floors.firstOrNull { it.index == index }

    /** Returns the room covering [slotIndex] on [floorIndex] (supports multi-cell rooms). */
    fun roomAt(floorIndex: Int, slotIndex: Int): Room? =
        floor(floorIndex)?.roomCovering(slotIndex)

    fun allRooms(): List<Room> = floors.flatMap { f -> f.slots.filterNotNull() }

    fun findRoom(id: Long): Room? = allRooms().firstOrNull { it.id == id }

    fun isIncomeBoostActive(now: Long): Boolean = incomeBoostEndsAt > now

    fun incomeMultiplier(now: Long): Double = if (isIncomeBoostActive(now)) 2.0 else 1.0

    fun addFloor(
        index: Int,
        slotsPerFloor: Int,
        isConstructing: Boolean = false,
        startedAt: Long = 0L,
        endsAt: Long = 0L,
        hasLift: Boolean = true,
    ): Floor {
        floor(index)?.let { return it }
        val f = Floor(
            index = index,
            slots = MutableList(slotsPerFloor) { null },
            isConstructing = isConstructing,
            constructionStartedAt = startedAt,
            constructionEndsAt = endsAt,
            hasLift = hasLift,
        )
        floors.add(f)
        floors.sortBy { it.index }
        return f
    }

    /** Seeds the permanent 2-cell Lobby on Floor 1 (cells 0..1) if not yet present and unobstructed. */
    fun seedLobbyIfNeeded(now: Long) {
        if (allRooms().any { it.typeId == GameConfig.LOBBY_ID }) return
        val ground = floor(0) ?: return
        if (!ground.isRangeFree(0, 2)) return
        val lobby = Room(
            id = nextRoomId++,
            typeId = GameConfig.LOBBY_ID,
            floorIndex = 0,
            slotIndex = 0,
            widthSlots = 2,
            buildOrder = 0L,
            level = 1,
            status = RoomStatus.ACTIVE,
            constructionStartedAt = now,
            constructionEndsAt = now,
        )
        ground.slots[0] = lobby
    }

    /** Ensures loaded saves from older 4-slot versions seamlessly expand to the current grid width. */
    fun migrateGridIfNeeded(config: GameConfig) {
        val targetSlots = config.economy.slotsPerFloor
        for (f in floors) {
            while (f.slots.size < targetSlots) {
                f.slots.add(null)
            }
            for (r in f.slots) {
                if (r != null) {
                    val expected = config.roomTypeOrNull(r.typeId)?.widthSlots ?: 1
                    if (r.widthSlots <= 0) r.widthSlots = expected
                }
            }
        }
    }

    companion object {
        fun newGame(config: GameConfig, now: Long): WorldState {
            val e = config.economy
            val w = WorldState(
                coins = e.startingCoins,
                gems = e.startingGems,
                maxBuilders = e.startingBuilders,
                totalPower = e.startingBasePower,
                totalWater = e.startingBaseWater,
                lastSavedAt = now,
            )
            for (b in 1..e.startingBasements) w.addFloor(-b, e.slotsPerFloor)
            for (f in 0 until e.startingFloorsAbove) w.addFloor(f, e.slotsPerFloor)
            return w
        }
    }
}
