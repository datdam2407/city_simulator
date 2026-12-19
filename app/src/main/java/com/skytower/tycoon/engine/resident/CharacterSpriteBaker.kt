package com.skytower.tycoon.engine.resident

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

/**
 * Holds both the native Android [Bitmap] (for SurfaceView Canvas) and Compose [ImageBitmap]
 * (for Jetpack Compose Canvas) of a pre-baked 64x48px resident sprite sheet.
 */
class BakedSpriteSheet(
    val bitmap: Bitmap,
    val imageBitmap: ImageBitmap,
)

/**
 * Pre-bakes modular 16x16px pixel-art layers into a single 64x48px sprite sheet per [CharacterAppearance]:
 * - Row 0 (y = 0..15):  `idle` (1 frame)
 * - Row 1 (y = 16..31): `walk` (4 frames: stride-L, neutral, stride-R, neutral-bob)
 * - Row 2 (y = 32..47): `swim` (2 frames: stroke-A, stroke-B)
 *
 * All sprite sheets are baked once at spawn/init time and cached by [CharacterAppearance],
 * ensuring zero bitmap allocations during the 60 FPS update/render loop.
 */
class CharacterSpriteBaker(
    private val config: CharacterSpriteConfig = CharacterSpriteConfig.DEFAULT,
) {
    private val cache = HashMap<CharacterAppearance, BakedSpriteSheet>(64)
    private val paint = Paint().apply {
        isAntiAlias = false
        isFilterBitmap = false
        style = Paint.Style.FILL
    }

    fun getOrBake(appearance: CharacterAppearance): BakedSpriteSheet {
        cache[appearance]?.let { return it }
        val bmp = bakeBitmap(appearance)
        val sheet = BakedSpriteSheet(bmp, bmp.asImageBitmap())
        cache[appearance] = sheet
        return sheet
    }

    fun bakeBitmap(appearance: CharacterAppearance): Bitmap {
        val bmp = Bitmap.createBitmap(config.sheetWidth, config.sheetHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val fw = config.frameWidth
        val fh = config.frameHeight

        // Row 0: idle (1 frame)
        drawStandingFrame(canvas, 0, config.idle.row * fh, appearance, legOffset = 0, bodyBob = 0, armSwing = 0)

        // Row 1: walk (4 frames)
        val walkY = config.walk.row * fh
        drawStandingFrame(canvas, 0 * fw, walkY, appearance, legOffset = -1, bodyBob = 0, armSwing = 1)
        drawStandingFrame(canvas, 1 * fw, walkY, appearance, legOffset = 0, bodyBob = -1, armSwing = 0)
        drawStandingFrame(canvas, 2 * fw, walkY, appearance, legOffset = 1, bodyBob = 0, armSwing = -1)
        drawStandingFrame(canvas, 3 * fw, walkY, appearance, legOffset = 0, bodyBob = -1, armSwing = 0)

        // Row 2: swim (2 frames)
        val swimY = config.swim.row * fh
        drawSwimFrame(canvas, 0 * fw, swimY, appearance, strokePhase = 0)
        drawSwimFrame(canvas, 1 * fw, swimY, appearance, strokePhase = 1)

        return bmp
    }

    private fun drawStandingFrame(
        canvas: Canvas,
        ox: Int,
        oy: Int,
        a: CharacterAppearance,
        legOffset: Int,
        bodyBob: Int,
        armSwing: Int,
    ) {
        val by = oy + bodyBob

        // Shoes & legs (rows 12..15)
        paint.color = a.pantsColor
        px(canvas, ox + 5 + legOffset, oy + 12, 2, 3)
        px(canvas, ox + 9 - legOffset, oy + 12, 2, 3)
        paint.color = 0xFF1E2433.toInt()
        px(canvas, ox + 5 + legOffset, oy + 15, 2, 1)
        px(canvas, ox + 9 - legOffset, oy + 15, 2, 1)

        // Torso / shirt (rows 7..11)
        paint.color = a.shirtColor
        px(canvas, ox + 5, by + 7, 6, 5)

        // Arms (rows 8..11)
        paint.color = a.skinColor
        px(canvas, ox + 4, by + 8 + armSwing, 1, 3)
        px(canvas, ox + 11, by + 8 - armSwing, 1, 3)

        // Necktie accessory on torso
        if (a.accessory == CharacterAppearance.Accessory.NECKTIE) {
            paint.color = 0xFFE63946.toInt()
            px(canvas, ox + 8, by + 8, 1, 3)
        }

        // Head / face (rows 2..6)
        paint.color = a.skinColor
        px(canvas, ox + 5, by + 2, 6, 5)

        // Eyes (facing right by default; mirrored horizontally when facingLeft = true)
        if (a.accessory == CharacterAppearance.Accessory.SUNGLASSES) {
            paint.color = 0xFF0F172A.toInt()
            px(canvas, ox + 6, by + 4, 5, 1)
        } else {
            paint.color = 0xFF1A1A2E.toInt()
            px(canvas, ox + 7, by + 4, 1, 1)
            px(canvas, ox + 10, by + 4, 1, 1)
        }

        // Hair layer
        drawHair(canvas, ox, by, a)

        // Headgear accessory
        when (a.accessory) {
            CharacterAppearance.Accessory.HARD_HAT -> {
                paint.color = 0xFFFFD60A.toInt()
                px(canvas, ox + 4, by + 0, 8, 2)
                paint.color = 0xFFE5A100.toInt()
                px(canvas, ox + 3, by + 2, 10, 1)
            }
            CharacterAppearance.Accessory.CAP -> {
                paint.color = 0xFF2563EB.toInt()
                px(canvas, ox + 5, by + 1, 6, 2)
                px(canvas, ox + 7, by + 2, 6, 1)
            }
            else -> Unit
        }
    }

    private fun drawSwimFrame(
        canvas: Canvas,
        ox: Int,
        oy: Int,
        a: CharacterAppearance,
        strokePhase: Int,
    ) {
        val bob = if (strokePhase == 0) 0 else 1
        val by = oy + bob

        // Lower body (usually clipped by 5px water line during rendering)
        paint.color = a.pantsColor
        px(canvas, ox + 5, by + 11, 6, 4)

        // Swim torso
        paint.color = a.shirtColor
        px(canvas, ox + 5, by + 7, 6, 4)

        // Animated swimming arms + tiny white water foam splashes
        paint.color = a.skinColor
        if (strokePhase == 0) {
            px(canvas, ox + 2, by + 8, 3, 2)
            px(canvas, ox + 11, by + 6, 3, 2)
            paint.color = 0xCCFFFFFF.toInt()
            px(canvas, ox + 1, by + 10, 2, 1)
            px(canvas, ox + 13, by + 10, 2, 1)
        } else {
            px(canvas, ox + 2, by + 6, 3, 2)
            px(canvas, ox + 11, by + 8, 3, 2)
            paint.color = 0xCCFFFFFF.toInt()
            px(canvas, ox + 3, by + 10, 2, 1)
            px(canvas, ox + 11, by + 10, 2, 1)
        }

        // Head
        paint.color = a.skinColor
        px(canvas, ox + 5, by + 2, 6, 5)
        paint.color = 0xFF1A1A2E.toInt()
        px(canvas, ox + 7, by + 4, 1, 1)
        px(canvas, ox + 10, by + 4, 1, 1)

        drawHair(canvas, ox, by, a)
    }

    private fun drawHair(canvas: Canvas, ox: Int, by: Int, a: CharacterAppearance) {
        if (a.hairStyle == CharacterAppearance.HairStyle.BALD) return
        paint.color = a.hairColor
        when (a.hairStyle) {
            CharacterAppearance.HairStyle.SHORT -> {
                px(canvas, ox + 5, by + 1, 6, 2)
                px(canvas, ox + 4, by + 2, 1, 2)
            }
            CharacterAppearance.HairStyle.BOB -> {
                px(canvas, ox + 4, by + 1, 8, 2)
                px(canvas, ox + 4, by + 2, 2, 4)
                px(canvas, ox + 10, by + 2, 1, 3)
            }
            CharacterAppearance.HairStyle.SPIKY -> {
                px(canvas, ox + 5, by + 1, 6, 2)
                px(canvas, ox + 5, by + 0, 2, 1)
                px(canvas, ox + 8, by + 0, 2, 1)
            }
            CharacterAppearance.HairStyle.BALD -> Unit
        }
    }

    private fun px(canvas: Canvas, x: Int, y: Int, w: Int, h: Int) {
        canvas.drawRect(x.toFloat(), y.toFloat(), (x + w).toFloat(), (y + h).toFloat(), paint)
    }

    fun clearCache() {
        cache.clear()
    }
}
