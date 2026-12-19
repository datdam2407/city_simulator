package com.skytower.tycoon.engine.resident

import kotlin.math.abs
import kotlin.math.sign

/**
 * Lightweight, allocation-free elevator cabin controller.
 *
 * Uses a pre-allocated primitive [IntArray] queue (no boxed `Integer`s, no `ArrayDeque`
 * or `List` allocations during gameplay) supporting either FIFO or nearest-floor scheduling.
 *
 * Coordinate convention:
 * - [floorToY] converts a logical `floorIndex` (e.g. -2..30) to world/screen Y (feet line).
 * - [cabinY] interpolates smoothly at [speedPxPerSec] toward the active target floor's Y.
 */
class ElevatorSystem(
    val shaftX: Float,
    private val floorToY: (Int) -> Float,
    initialFloor: Int = 0,
    val speedPxPerSec: Float = 130f,
    val doorDwellSec: Float = 0.65f,
    val useNearestFloorScheduling: Boolean = true,
    maxQueueCapacity: Int = 64,
) {
    private val queue = IntArray(maxQueueCapacity)
    private var queueSize = 0

    var currentFloor: Int = initialFloor
        private set

    var targetFloor: Int = initialFloor
        private set

    var cabinY: Float = floorToY(initialFloor)
        private set

    var isMoving: Boolean = false
        private set

    var doorsOpen: Boolean = true
        private set

    private var doorTimer: Float = 0f

    /** Number of pending floor stops currently queued. */
    val pendingRequestCount: Int get() = queueSize

    /**
     * Enqueues a stop at [floor] if not already queued.
     * If the cabin is already parked at [floor] with doors open, extends the dwell timer
     * slightly so nearby residents can step in cleanly.
     */
    fun requestFloor(floor: Int) {
        if (!isMoving && currentFloor == floor && doorsOpen) {
            if (doorTimer < 0.25f) doorTimer = 0.25f
            return
        }
        if (isMoving && targetFloor == floor) return

        // Deduplicate using a simple linear scan over the small primitive array.
        for (i in 0 until queueSize) {
            if (queue[i] == floor) return
        }
        if (queueSize < queue.size) {
            queue[queueSize++] = floor
        }
    }

    /** Returns true when the cabin is stopped at [floor] and residents may board or exit. */
    fun isAtFloorWithDoorsOpen(floor: Int): Boolean =
        !isMoving && doorsOpen && currentFloor == floor

    /** Advances cabin vertical movement and door dwell timer with zero heap allocations. */
    fun update(dt: Float) {
        if (dt <= 0f) return

        if (isMoving) {
            val destY = floorToY(targetFloor)
            val dy = destY - cabinY
            val step = speedPxPerSec * dt
            if (abs(dy) <= step) {
                cabinY = destY
                currentFloor = targetFloor
                isMoving = false
                doorsOpen = true
                doorTimer = doorDwellSec
            } else {
                cabinY += sign(dy) * step
            }
            return
        }

        // Cabin is stopped at currentFloor with doors open.
        if (doorTimer > 0f) {
            doorTimer -= dt
            if (doorTimer > 0f) return
        }

        if (queueSize == 0) {
            doorsOpen = true
            return
        }

        val nextIdx = selectNextStopIndex()
        val nextFloor = removeQueueAt(nextIdx)
        if (nextFloor == currentFloor) {
            doorsOpen = true
            doorTimer = doorDwellSec
        } else {
            targetFloor = nextFloor
            doorsOpen = false
            isMoving = true
        }
    }

    /** Resets elevator state (useful when reloading a tower or resetting tests). */
    fun reset(floor: Int = 0) {
        queueSize = 0
        currentFloor = floor
        targetFloor = floor
        cabinY = floorToY(floor)
        isMoving = false
        doorsOpen = true
        doorTimer = 0f
    }

    private fun selectNextStopIndex(): Int {
        if (!useNearestFloorScheduling || queueSize <= 1) return 0
        var bestIdx = 0
        var bestDist = abs(queue[0] - currentFloor)
        for (i in 1 until queueSize) {
            val dist = abs(queue[i] - currentFloor)
            if (dist < bestDist) {
                bestDist = dist
                bestIdx = i
            }
        }
        return bestIdx
    }

    private fun removeQueueAt(index: Int): Int {
        val value = queue[index]
        val last = queueSize - 1
        for (i in index until last) {
            queue[i] = queue[i + 1]
        }
        queueSize = last
        return value
    }
}
