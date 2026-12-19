package com.skytower.tycoon.simulation

import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToLong

sealed class BuildResult {
    data class Success(val room: Room?) : BuildResult()
    data object NotEnoughCoins : BuildResult()
    data object NotEnoughGems : BuildResult()
    data object NoFreeBuilder : BuildResult()
    data object SlotOccupied : BuildResult()
    data object InvalidSlot : BuildResult()
    data object Locked : BuildResult()
    data object MaxLevel : BuildResult()
    data object Busy : BuildResult()
    data object MaxFloors : BuildResult()
    data object MaxCountReached : BuildResult()

    val ok: Boolean get() = this is Success
}

/**
 * Handles multi-cell construction, upgrades, gem speed-ups, demolition and tower expansion.
 * Each floor has 13 horizontal grid cells; rooms occupy [RoomType.widthSlots] contiguous cells.
 * Callers must hold `world.lock`.
 */
class BuilderManager(
    private val config: GameConfig,
    private val world: WorldState,
    private val economy: EconomyEngine,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val e get() = config.economy

    val freeBuilders: Int get() = world.maxBuilders - world.busyBuilders

    /**
     * Finds the best valid start cell index containing [tappedCell] for placing [typeId] on [floorIndex].
     * Returns null if no contiguous span of [RoomType.widthSlots] free cells contains [tappedCell].
     */
    fun bestStartSlotFor(typeId: String, floorIndex: Int, tappedCell: Int): Int? {
        val type = config.roomTypeOrNull(typeId) ?: return null
        val floor = world.floor(floorIndex) ?: return null
        if (floor.isConstructing) return null
        if (!type.allowedOn(floorIndex)) return null
        val w = type.widthSlots.coerceAtLeast(1)
        if (tappedCell !in floor.slots.indices) return null

        // Prefer starting right at tappedCell if it fits; otherwise shift left by minimal offset.
        val maxStart = (floor.slots.size - w).coerceAtLeast(0)
        val idealStart = tappedCell.coerceIn(0, maxStart)
        if (floor.isRangeFree(idealStart, w) && tappedCell in idealStart until (idealStart + w)) {
            return idealStart
        }
        val minCandidate = (tappedCell - w + 1).coerceAtLeast(0)
        val maxCandidate = tappedCell.coerceAtMost(maxStart)
        for (offset in 0..w) {
            val left = idealStart - offset
            if (left in minCandidate..maxCandidate && floor.isRangeFree(left, w)) return left
            val right = idealStart + offset
            if (right in minCandidate..maxCandidate && floor.isRangeFree(right, w)) return right
        }
        return null
    }

    /** True if [cellIndex] can be part of at least one valid placement for [typeId] on [floorIndex]. */
    fun canCellHostPlacement(typeId: String, floorIndex: Int, cellIndex: Int): Boolean =
        bestStartSlotFor(typeId, floorIndex, cellIndex) != null

    fun canPlace(typeId: String, floorIndex: Int, startSlot: Int): Boolean {
        val type = config.roomTypeOrNull(typeId) ?: return false
        val floor = world.floor(floorIndex) ?: return false
        if (!type.allowedOn(floorIndex)) return false
        return floor.isRangeFree(startSlot, type.widthSlots)
    }

    fun startBuild(typeId: String, floorIndex: Int, startSlot: Int): BuildResult {
        val type = config.roomTypeOrNull(typeId) ?: return BuildResult.InvalidSlot
        val floor = world.floor(floorIndex) ?: return BuildResult.InvalidSlot
        if (floor.isConstructing) return BuildResult.Busy
        val w = type.widthSlots.coerceAtLeast(1)
        if (startSlot < 0 || startSlot + w > floor.slots.size) return BuildResult.InvalidSlot
        if (!floor.isRangeFree(startSlot, w)) return BuildResult.SlotOccupied
        if (!type.allowedOn(floorIndex)) return BuildResult.InvalidSlot
        if (world.level < type.unlockLevel) return BuildResult.Locked
        if (type.maxCount > 0 && world.allRooms().count { it.typeId == typeId } >= type.maxCount) {
            return BuildResult.MaxCountReached
        }
        if (world.coins < type.buildCost) return BuildResult.NotEnoughCoins
        if (world.busyBuilders >= world.maxBuilders) return BuildResult.NoFreeBuilder

        val now = clock()
        val room = Room(
            id = world.nextRoomId++,
            typeId = typeId,
            floorIndex = floorIndex,
            slotIndex = startSlot,
            widthSlots = w,
            buildOrder = world.nextRoomId,
            status = RoomStatus.UNDER_CONSTRUCTION,
            constructionStartedAt = now,
            constructionEndsAt = now + (type.buildTimeSec * 1000).roundToLong(),
        )
        world.coins -= type.buildCost
        floor.slots[startSlot] = room
        economy.recomputeResources()
        return BuildResult.Success(room)
    }

    fun startUpgrade(roomId: Long): BuildResult {
        val room = world.findRoom(roomId) ?: return BuildResult.InvalidSlot
        val type = config.roomType(room.typeId)
        if (room.isBusy) return BuildResult.Busy
        if (room.level >= type.maxLevel) return BuildResult.MaxLevel
        val cost = economy.upgradeCost(type, room.level)
        if (world.coins < cost) return BuildResult.NotEnoughCoins
        if (world.busyBuilders >= world.maxBuilders) return BuildResult.NoFreeBuilder

        val now = clock()
        world.coins -= cost
        room.isUpgrading = true
        room.constructionStartedAt = now
        room.constructionEndsAt = now + (economy.upgradeTimeSec(type, room.level) * 1000).roundToLong()
        economy.recomputeResources()
        return BuildResult.Success(room)
    }

    fun remainingSec(room: Room, now: Long = clock()): Double =
        if (!room.isBusy) 0.0 else max(0.0, (room.constructionEndsAt - now) / 1000.0)

    fun totalSec(room: Room): Double =
        max(0.001, (room.constructionEndsAt - room.constructionStartedAt) / 1000.0)

    /** Gem cost to finish instantly: 1 gem per `gem_speedup_seconds_per_gem` (rounded up, min 1). */
    fun speedUpCost(roomId: Long): Int {
        val room = world.findRoom(roomId) ?: return 0
        if (!room.isBusy) return 0
        return max(1, ceil(remainingSec(room) / e.gemSpeedupSecondsPerGem).toInt())
    }

    fun speedUpWithGems(roomId: Long): BuildResult {
        val room = world.findRoom(roomId) ?: return BuildResult.InvalidSlot
        if (!room.isBusy) return BuildResult.Busy
        val cost = speedUpCost(roomId)
        if (world.gems < cost) return BuildResult.NotEnoughGems
        world.gems -= cost
        world.speedUpsUsed += 1
        room.constructionEndsAt = clock()
        return BuildResult.Success(room)
    }

    /** Removes a room. Permanent Lobby cannot be demolished. Cancelling a first build refunds 100%, demolishing refunds `demolish_refund_rate`. */
    fun demolish(roomId: Long): Double {
        val room = world.findRoom(roomId) ?: return 0.0
        if (room.typeId == GameConfig.LOBBY_ID) return 0.0
        val type = config.roomType(room.typeId)
        val refund = if (room.isConstructing) type.buildCost else type.buildCost * e.demolishRefundRate
        world.floor(room.floorIndex)?.slots?.set(room.slotIndex, null)
        world.coins += refund
        economy.recomputeResources()
        return refund
    }

    fun floorRemainingSec(floor: Floor, now: Long = clock()): Double =
        if (!floor.isConstructing) 0.0 else max(0.0, (floor.constructionEndsAt - now) / 1000.0)

    fun floorSpeedUpCost(floorIndex: Int): Int {
        val f = world.floor(floorIndex) ?: return 0
        if (!f.isConstructing) return 0
        return max(1, ceil(floorRemainingSec(f) / e.gemSpeedupSecondsPerGem).toInt())
    }

    fun speedUpFloorWithGems(floorIndex: Int): BuildResult {
        val f = world.floor(floorIndex) ?: return BuildResult.InvalidSlot
        if (!f.isConstructing) return BuildResult.Busy
        val cost = floorSpeedUpCost(floorIndex)
        if (world.gems < cost) return BuildResult.NotEnoughGems
        world.gems -= cost
        world.speedUpsUsed += 1
        f.constructionEndsAt = clock()
        return BuildResult.Success(null)
    }

    fun liftExtensionCost(floorIndex: Int): Double {
        val dist = kotlin.math.abs(floorIndex)
        return Math.round(600.0 * Math.pow(1.35, dist.toDouble())).toDouble()
    }

    fun extendLiftToFloor(floorIndex: Int): BuildResult {
        val f = world.floor(floorIndex) ?: return BuildResult.InvalidSlot
        if (f.isConstructing || f.hasLift) return BuildResult.Busy
        val cost = liftExtensionCost(floorIndex)
        if (world.coins < cost) return BuildResult.NotEnoughCoins
        world.coins -= cost
        f.hasLift = true
        return BuildResult.Success(null)
    }

    fun buildFloor(): BuildResult {
        if (world.floorsAbove >= e.maxFloorsAbove) return BuildResult.MaxFloors
        val cost = economy.nextFloorCost()
        if (world.coins < cost) return BuildResult.NotEnoughCoins
        val now = clock()
        val durationSec = 24.0 + max(0, world.floorsAbove - e.startingFloorsAbove) * 10.0
        world.coins -= cost
        world.floorsBuiltCount += 1
        world.addFloor(
            index = world.topFloorIndex + 1,
            slotsPerFloor = e.slotsPerFloor,
            isConstructing = true,
            startedAt = now,
            endsAt = now + (durationSec * 1000.0).roundToLong(),
            hasLift = false,
        )
        return BuildResult.Success(null)
    }

    fun digBasement(): BuildResult {
        if (world.basements >= e.maxBasements) return BuildResult.MaxFloors
        val cost = economy.nextBasementCost()
        if (world.coins < cost) return BuildResult.NotEnoughCoins
        val now = clock()
        val durationSec = 28.0 + max(0, world.basements - e.startingBasements) * 14.0
        world.coins -= cost
        world.floorsBuiltCount += 1
        world.addFloor(
            index = world.bottomFloorIndex - 1,
            slotsPerFloor = e.slotsPerFloor,
            isConstructing = true,
            startedAt = now,
            endsAt = now + (durationSec * 1000.0).roundToLong(),
            hasLift = false,
        )
        return BuildResult.Success(null)
    }

    /** Finishes every room and floor construction whose timer elapsed. Returns completion events. */
    fun update(now: Long = clock()): List<GameEvent> {
        val done = mutableListOf<GameEvent>()
        var roomChanged = false
        for (floor in world.floors) {
            if (floor.isConstructing && now >= floor.constructionEndsAt) {
                floor.isConstructing = false
                done += GameEvent.FloorCompleted(floor.index, floor.isBasement)
            }
        }
        for (room in world.allRooms()) {
            if (!room.isBusy || now < room.constructionEndsAt) continue
            val upgraded = room.isUpgrading
            if (upgraded) {
                room.isUpgrading = false
                room.level += 1
            } else {
                room.status = RoomStatus.ACTIVE
            }
            roomChanged = true
            done += GameEvent.RoomCompleted(room.id, room.floorIndex, room.slotIndex, upgraded)
        }
        if (roomChanged) economy.recomputeResources()
        return done
    }
}
