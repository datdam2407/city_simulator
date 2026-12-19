package com.skytower.tycoon.engine.resident

/**
 * Delta-time driven, allocation-free animation controller for 64x48px resident sprite sheets.
 *
 * Maps [ResidentState] + [ResidentRoomType] to the configured sprite sheet row:
 * - `WALKING` (or walking to the elevator shaft) -> Row 1 (`walk`, 4 frames @ 8 fps)
 * - `INTERACTING` in [ResidentRoomType.SKY_POOL] -> Row 2 (`swim`, 2 frames @ 4 fps) + 5px bottom clip
 * - All other states (`IDLE`, waiting in queue, riding elevator, sitting/relaxing) -> Row 0 (`idle`, 1 frame @ 1 fps)
 */
class SpriteAnimationController(
    config: CharacterSpriteConfig = CharacterSpriteConfig.DEFAULT,
) {
    private val idleRow = config.idle.row
    private val idleFrames = config.idle.frameCount.coerceAtLeast(1)
    private val idleFrameDuration = if (config.idle.fps > 0f) 1f / config.idle.fps else 1f

    private val walkRow = config.walk.row
    private val walkFrames = config.walk.frameCount.coerceAtLeast(1)
    private val walkFrameDuration = if (config.walk.fps > 0f) 1f / config.walk.fps else 0.125f

    private val swimRow = config.swim.row
    private val swimFrames = config.swim.frameCount.coerceAtLeast(1)
    private val swimFrameDuration = if (config.swim.fps > 0f) 1f / config.swim.fps else 0.25f

    /**
     * Updates [resident]'s `animRow`, `animFrame`, `animAccumulator`, and `bottomClipPx` in place.
     * Completely refresh-rate independent via [dt] (seconds elapsed since previous frame).
     */
    fun update(resident: ResidentEntity, dt: Float) {
        if (dt <= 0f) return

        val desiredRow: Int
        val frameCount: Int
        val frameDuration: Float
        val clipBottom: Int

        when (resident.state) {
            ResidentState.WALKING -> {
                desiredRow = walkRow
                frameCount = walkFrames
                frameDuration = walkFrameDuration
                clipBottom = 0
            }
            ResidentState.WAITING_ELEVATOR -> {
                // Play walk animation while approaching shaft, then switch to idle while queuing.
                if (!resident.reachedElevatorShaft) {
                    desiredRow = walkRow
                    frameCount = walkFrames
                    frameDuration = walkFrameDuration
                } else {
                    desiredRow = idleRow
                    frameCount = idleFrames
                    frameDuration = idleFrameDuration
                }
                clipBottom = 0
            }
            ResidentState.RIDING_ELEVATOR -> {
                // Climbing stairs uses walk animation; standing inside elevator cabin uses idle.
                if (!resident.useElevatorForTrip) {
                    desiredRow = walkRow
                    frameCount = walkFrames
                    frameDuration = walkFrameDuration
                } else {
                    desiredRow = idleRow
                    frameCount = idleFrames
                    frameDuration = idleFrameDuration
                }
                clipBottom = 0
            }
            ResidentState.INTERACTING -> {
                if (resident.activeRoomType == ResidentRoomType.SKY_POOL) {
                    desiredRow = swimRow
                    frameCount = swimFrames
                    frameDuration = swimFrameDuration
                    clipBottom = SKY_POOL_BOTTOM_CLIP_PX
                } else {
                    desiredRow = idleRow
                    frameCount = idleFrames
                    frameDuration = idleFrameDuration
                    clipBottom = 0
                }
            }
            ResidentState.IDLE -> {
                desiredRow = idleRow
                frameCount = idleFrames
                frameDuration = idleFrameDuration
                clipBottom = 0
            }
        }

        resident.bottomClipPx = clipBottom

        // Reset frame cursor cleanly whenever switching animation clips.
        if (resident.animRow != desiredRow) {
            resident.animRow = desiredRow
            resident.animFrame = 0
            resident.animAccumulator = 0f
            return
        }

        if (frameCount <= 1) {
            resident.animFrame = 0
            resident.animAccumulator = 0f
            return
        }

        resident.animAccumulator += dt
        while (resident.animAccumulator >= frameDuration) {
            resident.animAccumulator -= frameDuration
            val next = resident.animFrame + 1
            resident.animFrame = if (next >= frameCount) 0 else next
        }
    }

    companion object {
        /** Number of lower pixels clipped when a resident swims in the Sky Pool. */
        const val SKY_POOL_BOTTOM_CLIP_PX = 5
    }
}
