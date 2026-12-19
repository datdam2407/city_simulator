package com.skytower.tycoon.engine.resident

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Modular visual appearance recipe for a tower resident.
 * Used as a cache key by [CharacterSpriteBaker] so residents sharing an appearance
 * reuse the same pre-baked 64x48px sprite sheet without duplicating GPU/RAM textures.
 */
data class CharacterAppearance(
    val skinColor: Int,
    val hairColor: Int,
    val hairStyle: HairStyle,
    val shirtColor: Int,
    val pantsColor: Int,
    val accessory: Accessory = Accessory.NONE,
) {
    enum class HairStyle { SHORT, BOB, SPIKY, BALD }
    enum class Accessory { NONE, HARD_HAT, NECKTIE, SUNGLASSES, CAP }
}

/** Single row entry from `character_config.json`. */
@Serializable
data class SpriteAnimationSpec(
    val row: Int,
    val frameCount: Int,
    val fps: Float,
)

/**
 * Data-driven sprite sheet metadata loaded from `assets/character_config.json`.
 * Defaults match the 64x48px (4x3 grid of 16x16px frames) layout:
 * - Row 0: idle (1 frame, 1 fps)
 * - Row 1: walk (4 frames, 8 fps)
 * - Row 2: swim (2 frames, 4 fps)
 */
@Serializable
data class CharacterSpriteConfig(
    val frameWidth: Int = 16,
    val frameHeight: Int = 16,
    val sheetWidth: Int = 64,
    val sheetHeight: Int = 48,
    val animations: Map<String, SpriteAnimationSpec> = defaultAnimations(),
) {
    val idle: SpriteAnimationSpec get() = animations["idle"] ?: DEFAULT_IDLE
    val walk: SpriteAnimationSpec get() = animations["walk"] ?: DEFAULT_WALK
    val swim: SpriteAnimationSpec get() = animations["swim"] ?: DEFAULT_SWIM

    companion object {
        val DEFAULT_IDLE = SpriteAnimationSpec(row = 0, frameCount = 1, fps = 1f)
        val DEFAULT_WALK = SpriteAnimationSpec(row = 1, frameCount = 4, fps = 8f)
        val DEFAULT_SWIM = SpriteAnimationSpec(row = 2, frameCount = 2, fps = 4f)

        val DEFAULT = CharacterSpriteConfig()

        private val json = Json { ignoreUnknownKeys = true }

        fun parse(rawJson: String): CharacterSpriteConfig = json.decodeFromString(rawJson)

        fun defaultAnimations(): Map<String, SpriteAnimationSpec> = mapOf(
            "idle" to DEFAULT_IDLE,
            "walk" to DEFAULT_WALK,
            "swim" to DEFAULT_SWIM,
        )
    }
}
