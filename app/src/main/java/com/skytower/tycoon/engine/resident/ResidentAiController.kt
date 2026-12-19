package com.skytower.tycoon.engine.resident

import kotlin.math.abs
import kotlin.math.sign

/**
 * Reusable destination payload passed into [ResidentDestinationPicker] so choosing a new
 * random room/floor allocates zero objects inside the 60 FPS loop.
 */
class ResidentDestinationBuffer {
    var floor: Int = 0
    var targetX: Float = 0f
    var roomType: ResidentRoomType = ResidentRoomType.GENERIC
    var interactMinX: Float = 0f
    var interactMaxX: Float = 0f
    var canUseElevator: Boolean = true
    var fallbackStairX: Float = 0f
}

/**
 * Decoupled hook supplying destinations for idle residents.
 * Implementations write directly into [out] without allocating objects.
 */
fun interface ResidentDestinationPicker {
    fun pickNextDestination(resident: ResidentEntity, out: ResidentDestinationBuffer): Boolean
}

/**
 * Clean, decoupled, allocation-free Resident AI Finite State Machine & Multi-Floor Pathfinding controller.
 *
 * Handles:
 * - `IDLE`: stands 2–6s, occasionally triggers an emote bubble (`MUSIC_NOTE`, `HEART`, `EXCLAMATION`).
 * - `WALKING`: moves horizontally along `currentFloor` toward `targetX`, flipping `facingLeft`.
 * - `WAITING_ELEVATOR`: walks to `elevator.shaftX`, requests cabin, waits in queue until arrival.
 * - `RIDING_ELEVATOR`: locks resident `y` to `elevator.cabinY` (or climbs fallback stairs when unextended)
 *   until reaching `targetFloor`, then exits and walks to `targetX`.
 * - `INTERACTING`: performs room-specific activities (working at an office desk, relaxing at a spa,
 *   swimming back and forth inside a `SKY_POOL`).
 */
class ResidentAiController(
    val elevator: ElevatorSystem,
    private val floorToY: (Int) -> Float,
    private val animationController: SpriteAnimationController = SpriteAnimationController(),
    private val stairSpeedPxPerSec: Float = 56f,
    seed: Int = 1337,
) {
    // Fast allocation-free XorShift32 PRNG for timers, emotes, and subtle queue jitter.
    private var rngState: Int = if (seed == 0) 0x5A17C3 else seed
    private val destBuffer = ResidentDestinationBuffer()

    /**
     * Multi-floor pathfinding entry point:
     * - If `resident.currentFloor == targetFloor` -> transitions straight to [ResidentState.WALKING].
     * - If `resident.currentFloor != targetFloor` -> transitions to [ResidentState.WAITING_ELEVATOR],
     *   walks to `elevator.shaftX` (or `fallbackStairX` if elevator doesn't serve that floor),
     *   rides to `targetFloor`, and then walks to `targetX`.
     */
    fun assignDestination(
        resident: ResidentEntity,
        targetFloor: Int,
        targetX: Float,
        roomType: ResidentRoomType = ResidentRoomType.GENERIC,
        interactMinX: Float = targetX - 10f,
        interactMaxX: Float = targetX + 10f,
        canUseElevator: Boolean = true,
        fallbackStairX: Float = elevator.shaftX,
    ) {
        resident.targetFloor = targetFloor
        resident.targetX = targetX
        resident.destinationRoomType = roomType
        resident.interactMinX = interactMinX
        resident.interactMaxX = interactMaxX
        resident.emote = EmoteType.NONE
        resident.emoteTimer = 0f

        if (resident.currentFloor == targetFloor) {
            resident.useElevatorForTrip = false
            resident.state = ResidentState.WALKING
        } else {
            resident.useElevatorForTrip = canUseElevator
            resident.transferX = if (canUseElevator) elevator.shaftX else fallbackStairX
            resident.reachedElevatorShaft = false
            resident.elevatorRequested = false
            resident.state = ResidentState.WAITING_ELEVATOR
        }
    }

    /**
     * Advances the [ElevatorSystem] and every active resident in [residents] (indices `0 until count`).
     * Strictly allocation-free: safe for 100+ active residents at 60 FPS.
     */
    fun update(
        dt: Float,
        residents: List<ResidentEntity>,
        count: Int = residents.size,
        destinationPicker: ResidentDestinationPicker? = null,
    ) {
        if (dt <= 0f) return
        val clampedDt = if (dt > MAX_DT_SEC) MAX_DT_SEC else dt

        elevator.update(clampedDt)

        for (i in 0 until count) {
            val r = residents[i]
            updateResident(r, clampedDt, destinationPicker)
            animationController.update(r, clampedDt)
        }
    }

    /** Advances a single resident without ticking the elevator (useful for custom loops/tests). */
    fun updateSingleResident(
        resident: ResidentEntity,
        dt: Float,
        destinationPicker: ResidentDestinationPicker? = null,
    ) {
        if (dt <= 0f) return
        val clampedDt = if (dt > MAX_DT_SEC) MAX_DT_SEC else dt
        updateResident(resident, clampedDt, destinationPicker)
        animationController.update(resident, clampedDt)
    }

    private fun updateResident(
        r: ResidentEntity,
        dt: Float,
        destinationPicker: ResidentDestinationPicker?,
    ) {
        // Tick active emote timer.
        if (r.emoteTimer > 0f) {
            r.emoteTimer -= dt
            if (r.emoteTimer <= 0f) {
                r.emoteTimer = 0f
                r.emote = EmoteType.NONE
            }
        }

        when (r.state) {
            ResidentState.IDLE -> updateIdle(r, dt, destinationPicker)
            ResidentState.WALKING -> updateWalking(r, dt)
            ResidentState.WAITING_ELEVATOR -> updateWaitingElevator(r, dt)
            ResidentState.RIDING_ELEVATOR -> updateRidingElevator(r, dt)
            ResidentState.INTERACTING -> updateInteracting(r, dt)
        }
    }

    private fun updateIdle(
        r: ResidentEntity,
        dt: Float,
        destinationPicker: ResidentDestinationPicker?,
    ) {
        r.y = floorToY(r.currentFloor)
        r.stateTimer -= dt

        // Occasionally trigger a fun pixel emote bubble while standing idle.
        if (r.emote == EmoteType.NONE && r.stateTimer > 0.8f && nextFloat() < EMOTE_CHANCE_PER_SEC * dt) {
            triggerRandomEmote(r)
        }

        if (r.stateTimer <= 0f) {
            if (destinationPicker != null && destinationPicker.pickNextDestination(r, destBuffer)) {
                assignDestination(
                    resident = r,
                    targetFloor = destBuffer.floor,
                    targetX = destBuffer.targetX,
                    roomType = destBuffer.roomType,
                    interactMinX = destBuffer.interactMinX,
                    interactMaxX = destBuffer.interactMaxX,
                    canUseElevator = destBuffer.canUseElevator,
                    fallbackStairX = destBuffer.fallbackStairX,
                )
            } else {
                r.stateTimer = randomRange(IDLE_MIN_SEC, IDLE_MAX_SEC)
            }
        }
    }

    private fun updateWalking(r: ResidentEntity, dt: Float) {
        r.y = floorToY(r.currentFloor)
        if (moveHorizontal(r, r.targetX, r.speed, dt)) {
            r.activeRoomType = r.destinationRoomType
            if (shouldInteractIn(r.activeRoomType)) {
                enterInteracting(r)
            } else {
                enterIdle(r)
            }
        }
    }

    private fun updateWaitingElevator(r: ResidentEntity, dt: Float) {
        r.y = floorToY(r.currentFloor)

        if (!r.reachedElevatorShaft) {
            // Slight queue spread around the shaft so waiting residents don't stack identically.
            val queueOffset = ((r.id % 5) - 2) * 2.5f
            val stopX = r.transferX + if (r.useElevatorForTrip) queueOffset else 0f
            if (moveHorizontal(r, stopX, r.speed, dt)) {
                r.reachedElevatorShaft = true
                if (r.useElevatorForTrip) {
                    elevator.requestFloor(r.currentFloor)
                    r.elevatorRequested = true
                } else {
                    // Using fallback stairs: begin vertical climb immediately.
                    r.state = ResidentState.RIDING_ELEVATOR
                }
            }
            return
        }

        // Standing in queue at the elevator shaft.
        if (!r.elevatorRequested) {
            elevator.requestFloor(r.currentFloor)
            r.elevatorRequested = true
        }

        if (elevator.isAtFloorWithDoorsOpen(r.currentFloor)) {
            // Step into the cabin center and press the destination floor button.
            r.x = elevator.shaftX + ((r.id % 3) - 1) * 3f
            r.y = elevator.cabinY
            r.state = ResidentState.RIDING_ELEVATOR
            elevator.requestFloor(r.targetFloor)
        } else if (!elevator.isMoving && elevator.pendingRequestCount == 0) {
            // Defensive re-request if elevator went idle on another floor.
            elevator.requestFloor(r.currentFloor)
        }
    }

    private fun updateRidingElevator(r: ResidentEntity, dt: Float) {
        if (!r.useElevatorForTrip) {
            // Fallback stair travel when a floor hasn't extended the Lift Core yet.
            val destY = floorToY(r.targetFloor)
            val dy = destY - r.y
            val step = stairSpeedPxPerSec * dt
            if (abs(dy) <= step) {
                r.y = destY
                r.currentFloor = r.targetFloor
                r.state = ResidentState.WALKING
            } else {
                r.y += sign(dy) * step
            }
            return
        }

        // Attach resident's vertical coordinate directly to the moving elevator cabin.
        r.y = elevator.cabinY
        r.currentFloor = elevator.currentFloor

        if (elevator.isAtFloorWithDoorsOpen(r.targetFloor)) {
            r.currentFloor = r.targetFloor
            r.y = floorToY(r.targetFloor)
            r.state = ResidentState.WALKING
        } else if (!elevator.isMoving && elevator.currentFloor != r.targetFloor) {
            elevator.requestFloor(r.targetFloor)
        }
    }

    private fun updateInteracting(r: ResidentEntity, dt: Float) {
        r.y = floorToY(r.currentFloor)
        r.stateTimer -= dt

        // Room-specific interactive motion & emotes.
        when (r.activeRoomType) {
            ResidentRoomType.SKY_POOL -> {
                // Glide smoothly back and forth across the pool water while playing the swim clip.
                val swimSpeed = r.speed * 0.48f
                r.x += r.interactPatrolDir * swimSpeed * dt
                if (r.x >= r.interactMaxX) {
                    r.x = r.interactMaxX
                    r.interactPatrolDir = -1f
                } else if (r.x <= r.interactMinX) {
                    r.x = r.interactMinX
                    r.interactPatrolDir = 1f
                }
                r.facingLeft = r.interactPatrolDir < 0f
                if (r.emote == EmoteType.NONE && nextFloat() < 0.25f * dt) {
                    r.emote = EmoteType.MUSIC_NOTE
                    r.emoteTimer = EMOTE_DURATION_SEC
                }
            }
            ResidentRoomType.SPA, ResidentRoomType.CAFE -> {
                if (r.emote == EmoteType.NONE && nextFloat() < 0.28f * dt) {
                    r.emote = EmoteType.HEART
                    r.emoteTimer = EMOTE_DURATION_SEC
                }
            }
            ResidentRoomType.OFFICE -> {
                if (r.emote == EmoteType.NONE && nextFloat() < 0.16f * dt) {
                    r.emote = EmoteType.EXCLAMATION
                    r.emoteTimer = EMOTE_DURATION_SEC
                }
            }
            ResidentRoomType.CONSTRUCTION -> {
                // Builders remain working until their assignedJobId is cleared externally.
                if (r.assignedJobId >= 0L) {
                    r.stateTimer = 0.5f
                }
            }
            else -> Unit
        }

        if (r.stateTimer <= 0f) {
            r.activeRoomType = ResidentRoomType.GENERIC
            enterIdle(r)
        }
    }

    private fun enterIdle(r: ResidentEntity) {
        r.state = ResidentState.IDLE
        r.stateTimer = randomRange(IDLE_MIN_SEC, IDLE_MAX_SEC)
        if (nextFloat() < 0.35f) {
            triggerRandomEmote(r)
        }
    }

    private fun enterInteracting(r: ResidentEntity) {
        r.state = ResidentState.INTERACTING
        r.stateTimer = when (r.activeRoomType) {
            ResidentRoomType.SKY_POOL -> randomRange(4.5f, 8.0f)
            ResidentRoomType.SPA -> randomRange(4.0f, 7.0f)
            ResidentRoomType.OFFICE -> randomRange(3.5f, 6.5f)
            ResidentRoomType.CAFE -> randomRange(3.0f, 5.5f)
            ResidentRoomType.CONSTRUCTION -> 1.0f
            else -> randomRange(2.5f, 5.0f)
        }
        r.interactPatrolDir = if (nextFloat() < 0.5f) 1f else -1f
    }

    private fun shouldInteractIn(roomType: ResidentRoomType): Boolean = when (roomType) {
        ResidentRoomType.OFFICE,
        ResidentRoomType.SPA,
        ResidentRoomType.SKY_POOL,
        ResidentRoomType.CAFE,
        ResidentRoomType.CONSTRUCTION,
        -> true
        else -> false
    }

    private fun moveHorizontal(r: ResidentEntity, destX: Float, moveSpeed: Float, dt: Float): Boolean {
        val dx = destX - r.x
        val step = moveSpeed * dt
        if (abs(dx) <= step) {
            r.x = destX
            return true
        }
        r.facingLeft = dx < 0f
        r.x += sign(dx) * step
        return false
    }

    private fun triggerRandomEmote(r: ResidentEntity) {
        val pick = nextInt(3)
        r.emote = when (pick) {
            0 -> EmoteType.MUSIC_NOTE
            1 -> EmoteType.HEART
            else -> EmoteType.EXCLAMATION
        }
        r.emoteTimer = EMOTE_DURATION_SEC
    }

    private fun nextInt(bound: Int): Int {
        var x = rngState
        x = x xor (x shl 13)
        x = x xor (x ushr 17)
        x = x xor (x shl 5)
        rngState = x
        return (x and 0x7FFFFFFF) % bound
    }

    private fun nextFloat(): Float {
        var x = rngState
        x = x xor (x shl 13)
        x = x xor (x ushr 17)
        x = x xor (x shl 5)
        rngState = x
        return (x and 0x00FFFFFF) / 16777216f
    }

    private fun randomRange(min: Float, max: Float): Float = min + (max - min) * nextFloat()

    companion object {
        const val IDLE_MIN_SEC = 2.0f
        const val IDLE_MAX_SEC = 6.0f
        private const val EMOTE_DURATION_SEC = 1.6f
        private const val EMOTE_CHANCE_PER_SEC = 0.22f
        private const val MAX_DT_SEC = 0.1f
    }
}
