package com.skytower.tycoon.engine.resident

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap

/** Core behavioral states for the Resident AI Finite State Machine. */
enum class ResidentState {
    IDLE,
    WALKING,
    WAITING_ELEVATOR,
    RIDING_ELEVATOR,
    INTERACTING,
}

/** Optional pixel-art emote bubble triggered occasionally while idling or interacting. */
enum class EmoteType {
    NONE,
    MUSIC_NOTE,
    HEART,
    EXCLAMATION,
}

/** High-level room activity category used to drive animation row & interaction behavior. */
enum class ResidentRoomType {
    GENERIC,
    HOME,
    OFFICE,
    SPA,
    SKY_POOL,
    CAFE,
    CONSTRUCTION,
}

/**
 * Mutable, allocation-free resident runtime entity designed for 100+ active agents at 60 FPS.
 * All hot-path AI, elevator, and animation fields are primitive values mutated in place—
 * zero object allocations occur during `update(dt)` or `onDraw()`.
 */
class ResidentEntity(
    val id: Int,
    val appearance: CharacterAppearance,
    var currentFloor: Int,
    var x: Float,
    var y: Float,
    var speed: Float = 38f,
    var spriteSheet: Bitmap? = null,
    var composeSprite: ImageBitmap? = null,
) {
    // --- State Machine ---
    var state: ResidentState = ResidentState.IDLE
    var stateTimer: Float = 1.5f
    var facingLeft: Boolean = false

    // --- Pathfinding & Elevator Transit ---
    var targetFloor: Int = currentFloor
    var targetX: Float = x
    var destinationRoomType: ResidentRoomType = ResidentRoomType.GENERIC
    var activeRoomType: ResidentRoomType = ResidentRoomType.GENERIC
    var reachedElevatorShaft: Boolean = false
    var elevatorRequested: Boolean = false
    var useElevatorForTrip: Boolean = true
    var transferX: Float = 0f

    // --- Room Interaction Patrol (e.g., swimming back and forth inside Sky Pool) ---
    var interactMinX: Float = x
    var interactMaxX: Float = x
    var interactPatrolDir: Float = 1f

    // --- Emote Bubble ---
    var emote: EmoteType = EmoteType.NONE
    var emoteTimer: Float = 0f

    // --- Sprite Sheet Animation State ---
    var animRow: Int = 0
    var animFrame: Int = 0
    var animAccumulator: Float = 0f

    /** Number of bottom source pixels to clip (e.g., 5px submerged when swimming in SKY_POOL). */
    var bottomClipPx: Int = 0

    // --- Optional game-specific role tag (0 = Resident, 1 = Worker, 2 = Builder) ---
    var roleTag: Int = 0
    var assignedJobId: Long = -1L
}
