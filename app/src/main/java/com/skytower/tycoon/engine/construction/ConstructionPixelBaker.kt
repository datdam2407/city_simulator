package com.skytower.tycoon.engine.construction

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

/**
 * Pre-baked crisp pixel-art sprites for the Floor Construction & Tower Crane system.
 *
 * Baked once into [ImageBitmap]s and rendered strictly with `FilterQuality.None` so every
 * pixel stays sharp with zero per-frame allocations.
 */
class ConstructionSpritePack(
    val workerWalkFrames: Array<ImageBitmap>, // 4 frames (10x14 px)
    val woodPallet: ImageBitmap,              // 16x10 px
    val brickPile: ImageBitmap,               // 16x10 px
    val redToolbox: ImageBitmap,              // 12x8 px
    val trafficCone: ImageBitmap,             // 8x10 px
    val suspendedBeam: ImageBitmap,           // 28x10 px (red I-beam + rigging slings)
    val suspendedPallet: ImageBitmap,         // 18x14 px (brick pallet + harness straps)
    val craneHook: ImageBitmap,               // 8x8 px
    val craneCab: ImageBitmap,                // 16x14 px
    val sparkleStar: ImageBitmap,             // 7x7 px
)

object ConstructionPixelBaker {

    fun bake(): ConstructionSpritePack {
        return ConstructionSpritePack(
            workerWalkFrames = Array(4) { frame -> bakeWorkerFrame(frame) },
            woodPallet = bakeWoodPallet(),
            brickPile = bakeBrickPile(),
            redToolbox = bakeRedToolbox(),
            trafficCone = bakeTrafficCone(),
            suspendedBeam = bakeSuspendedBeam(),
            suspendedPallet = bakeSuspendedPallet(),
            craneHook = bakeCraneHook(),
            craneCab = bakeCraneCab(),
            sparkleStar = bakeSparkleStar(),
        )
    }

    private inline fun pixelBitmap(width: Int, height: Int, draw: PixelCanvas.() -> Unit): ImageBitmap {
        val pixels = IntArray(width * height)
        PixelCanvas(width, height, pixels).draw()
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bmp.setPixels(pixels, 0, width, 0, 0, width, height)
        return bmp.asImageBitmap()
    }

    private class PixelCanvas(val w: Int, val h: Int, val buf: IntArray) {
        fun px(x: Int, y: Int, color: Long) {
            if (x in 0 until w && y in 0 until h) {
                buf[y * w + x] = color.toInt()
            }
        }

        fun rect(x: Int, y: Int, rw: Int, rh: Int, color: Long) {
            val c = color.toInt()
            val x0 = x.coerceAtLeast(0)
            val y0 = y.coerceAtLeast(0)
            val x1 = (x + rw).coerceAtMost(w)
            val y1 = (y + rh).coerceAtMost(h)
            for (py in y0 until y1) {
                val row = py * w
                for (px in x0 until x1) {
                    buf[row + px] = c
                }
            }
        }
    }

    /** 10x14 pixel construction worker wearing a bright yellow hard hat & safety vest (facing right). */
    private fun bakeWorkerFrame(frame: Int): ImageBitmap = pixelBitmap(10, 14) {
        val bob = if (frame == 1 || frame == 3) -1 else 0
        val outline = 0xFF1E293B
        val hatHi = 0xFFFEF08A
        val hatMain = 0xFFFACC15
        val hatShade = 0xFFCA8A04
        val skin = 0xFFF2C29B
        val skinShade = 0xFFD99B6C
        val vest = 0xFFF97316
        val vestStripe = 0xFFFDE047
        val shirt = 0xFF334155
        val jeans = 0xFF2563EB
        val jeansDark = 0xFF1D4ED8
        val boot = 0xFF1E293B

        // Yellow hard hat (y = 1..3 + bob)
        rect(3, 1 + bob, 4, 1, hatHi)
        rect(2, 2 + bob, 6, 1, hatMain)
        rect(2, 3 + bob, 7, 1, hatShade) // Brim jutting slightly forward
        px(7, 3 + bob, hatMain)

        // Head & eyes (y = 4..6 + bob)
        rect(3, 4 + bob, 4, 3, skin)
        px(3, 4 + bob, skinShade)
        px(6, 5 + bob, outline) // Crisp eye dot facing right
        px(3, 6 + bob, skinShade)

        // Torso with high-vis orange vest + neon yellow reflective bands (y = 7..10 + bob)
        rect(2, 7 + bob, 6, 4, vest)
        rect(3, 7 + bob, 4, 1, shirt)
        rect(2, 9 + bob, 6, 1, vestStripe)
        px(2, 7 + bob, outline)
        px(7, 7 + bob, outline)

        // Swinging arm holding a tiny steel wrench/hammer
        val armShift = when (frame) {
            0 -> 1
            1 -> 0
            2 -> -1
            else -> 0
        }
        rect(7 + armShift.coerceAtMost(1), 8 + bob, 2, 2, skin)
        px(8 + armShift.coerceAtMost(1), 7 + bob, 0xFF94A3B8) // Wrench head
        px(9.coerceAtMost(8 + armShift.coerceAtLeast(0)), 7 + bob, 0xFFE2E8F0)

        // Walking legs & sturdy work boots (y = 11..13)
        when (frame) {
            0 -> { // Stride A
                rect(2, 11, 2, 2, jeansDark)
                rect(6, 11, 2, 2, jeans)
                rect(2, 13, 2, 1, boot)
                rect(6, 13, 3, 1, boot)
            }
            2 -> { // Stride B
                rect(3, 11, 2, 2, jeans)
                rect(5, 11, 2, 2, jeansDark)
                rect(2, 13, 2, 1, boot)
                rect(5, 13, 3, 1, boot)
            }
            else -> { // Passing center
                rect(3, 11, 2, 2, jeans)
                rect(5, 11, 2, 2, jeansDark)
                rect(3, 13, 2, 1, boot)
                rect(5, 13, 2, 1, boot)
            }
        }
    }

    /** 16x10 stacked wooden pallet with timber planks. */
    private fun bakeWoodPallet(): ImageBitmap = pixelBitmap(16, 10) {
        val woodHi = 0xFFE6BE8A
        val woodMid = 0xFFC68B59
        val woodDark = 0xFF8C5A32
        val shadow = 0xFF4A2E19

        // Upper stacked lumber planks
        rect(2, 1, 12, 2, woodHi)
        rect(2, 3, 12, 1, woodDark)
        px(5, 2, woodMid); px(10, 2, woodMid)

        // Second timber layer
        rect(1, 4, 14, 2, woodMid)
        rect(1, 4, 14, 1, woodHi)
        px(4, 5, woodDark); px(11, 5, woodDark)

        // Pallet deck + 3 forklift spacer blocks
        rect(0, 6, 16, 2, woodHi)
        rect(0, 7, 16, 1, woodDark)
        rect(1, 8, 3, 2, woodMid)
        rect(6, 8, 4, 2, woodMid)
        rect(12, 8, 3, 2, woodMid)
        rect(1, 9, 3, 1, shadow)
        rect(6, 9, 4, 1, shadow)
        rect(12, 9, 3, 1, shadow)
    }

    /** 16x10 terracotta brick pile with mortar lines. */
    private fun bakeBrickPile(): ImageBitmap = pixelBitmap(16, 10) {
        val brickHi = 0xFFE06D4F
        val brickMid = 0xFFC85032
        val brickDark = 0xFF8F321C
        val mortar = 0xFF475569

        // Pyramid stack of bricks
        rect(4, 2, 8, 2, brickHi)
        rect(4, 3, 8, 1, brickMid)
        px(8, 2, mortar); px(8, 3, mortar)

        rect(2, 4, 12, 3, brickMid)
        rect(2, 4, 12, 1, brickHi)
        rect(2, 6, 12, 1, brickDark)
        px(6, 4, mortar); px(6, 5, mortar)
        px(10, 4, mortar); px(10, 5, mortar)

        rect(0, 7, 16, 3, brickMid)
        rect(0, 7, 16, 1, brickHi)
        rect(0, 9, 16, 1, brickDark)
        px(4, 7, mortar); px(4, 8, mortar)
        px(8, 7, mortar); px(8, 8, mortar)
        px(12, 7, mortar); px(12, 8, mortar)
    }

    /** 12x8 industrial red steel toolbox with metallic handle & clasp. */
    private fun bakeRedToolbox(): ImageBitmap = pixelBitmap(12, 8) {
        val redHi = 0xFFEF4444
        val redMain = 0xFFDC2626
        val redDark = 0xFF991B1B
        val metal = 0xFFCBD5E1
        val dark = 0xFF1E293B

        // Top handle
        rect(4, 0, 4, 1, dark)
        px(3, 1, dark); px(8, 1, dark)
        rect(4, 1, 4, 1, metal)

        // Box lid & body
        rect(1, 2, 10, 2, redHi)
        rect(1, 4, 10, 3, redMain)
        rect(1, 7, 10, 1, redDark)
        // Seam & silver latch
        rect(1, 4, 10, 1, redDark)
        rect(5, 3, 2, 2, metal)
        px(1, 2, redDark); px(10, 2, redDark)
    }

    /** 8x10 safety orange traffic cone with bright white reflective collar. */
    private fun bakeTrafficCone(): ImageBitmap = pixelBitmap(8, 10) {
        val orangeHi = 0xFFFB923C
        val orange = 0xFFF97316
        val orangeDark = 0xFFC2410C
        val white = 0xFFF8FAFC

        rect(3, 1, 2, 2, orangeHi)
        rect(2, 3, 4, 2, white)
        px(5, 3, 0xFFCBD5E1); px(5, 4, 0xFFCBD5E1)
        rect(2, 5, 4, 3, orange)
        px(2, 5, orangeHi); px(5, 5, orangeDark)
        px(5, 6, orangeDark); px(5, 7, orangeDark)
        rect(0, 8, 8, 2, orangeDark)
        rect(1, 8, 6, 1, orange)
    }

    /** 28x10 suspended terracotta-red steel I-beam with twin diagonal wire slings. */
    private fun bakeSuspendedBeam(): ImageBitmap = pixelBitmap(28, 10) {
        val cable = 0xFF475569
        val cableHi = 0xFF94A3B8
        val beamHi = 0xFFE06D4F
        val beamMain = 0xFFC85032
        val beamDark = 0xFF8F321C

        // Diagonal rigging slings converging at top center (x=13..14, y=0)
        for (i in 0..4) {
            px(13 - i * 2, i, cable)
            px(14 - i * 2, i, cableHi)
            px(14 + i * 2, i, cable)
            px(15 + i * 2, i, cableHi)
        }

        // Steel I-beam flange & recessed web (y=5..9)
        rect(1, 5, 26, 1, beamHi)   // Top flange highlight
        rect(1, 6, 26, 1, beamMain)
        rect(2, 7, 24, 1, beamDark) // Recessed I-beam web shadow
        rect(1, 8, 26, 1, beamMain) // Bottom flange
        rect(1, 9, 26, 1, beamDark)
        // Rivet highlights along web
        for (rx in 4..24 step 4) {
            px(rx, 7, beamHi)
        }
    }

    /** 18x14 suspended brick pallet load with harness straps. */
    private fun bakeSuspendedPallet(): ImageBitmap = pixelBitmap(18, 14) {
        val cable = 0xFF475569
        val cableHi = 0xFF94A3B8
        val brickHi = 0xFFE06D4F
        val brickMain = 0xFFC85032
        val brickDark = 0xFF8F321C
        val woodHi = 0xFFE6BE8A
        val woodDark = 0xFF8C5A32
        val strap = 0xFFFACC15

        // Rigging triangle slings from top center (x=8..9, y=0) to pallet edges
        for (i in 0..4) {
            px(8 - i, i, cable)
            px(9 - i, i, cableHi)
            px(9 + i, i, cable)
            px(10 + i, i, cableHi)
        }

        // Brick cargo block (y=5..10)
        rect(3, 5, 12, 6, brickMain)
        rect(3, 5, 12, 1, brickHi)
        rect(3, 7, 12, 1, brickDark)
        rect(3, 9, 12, 1, brickDark)
        // Yellow vertical safety straps
        rect(5, 5, 1, 7, strap)
        rect(12, 5, 1, 7, strap)

        // Wooden pallet base (y=11..13)
        rect(2, 11, 14, 1, woodHi)
        rect(2, 12, 14, 1, woodDark)
        rect(3, 13, 3, 1, woodDark)
        rect(8, 13, 2, 1, woodDark)
        rect(12, 13, 3, 1, woodDark)
    }

    /** 8x8 yellow/black striped pulley block and steel hook. */
    private fun bakeCraneHook(): ImageBitmap = pixelBitmap(8, 8) {
        val yellow = 0xFFFACC15
        val dark = 0xFF1E293B
        val steel = 0xFF94A3B8
        val steelHi = 0xFFE2E8F0

        // Pulley block with hazard stripes (y=0..3)
        rect(2, 0, 4, 4, yellow)
        px(2, 1, dark); px(3, 2, dark); px(4, 3, dark); px(5, 0, dark)
        px(3, 0, 0xFFFEF08A)

        // Curved steel hook (y=4..7)
        rect(3, 4, 2, 2, steel)
        px(3, 4, steelHi)
        rect(2, 6, 4, 1, steel)
        px(2, 5, steelHi)
        rect(3, 7, 2, 1, dark)
    }

    /** 16x14 yellow tower crane operator cab with sky-blue glass window. */
    private fun bakeCraneCab(): ImageBitmap = pixelBitmap(16, 14) {
        val yHi = 0xFFFEF08A
        val yMain = 0xFFFACC15
        val yShade = 0xFFCA8A04
        val dark = 0xFF1E293B
        val glass = 0xFF38BDF8
        val glassHi = 0xFFBAE6FD

        // Roof & cab shell
        rect(1, 0, 14, 1, yHi)
        rect(0, 1, 16, 11, yMain)
        rect(0, 11, 16, 2, yShade)
        rect(1, 13, 14, 1, dark)
        // Side bevels
        rect(0, 1, 1, 11, yHi)
        rect(15, 1, 1, 11, yShade)

        // Front panoramic cab window (left-facing toward tower)
        rect(1, 3, 8, 6, dark)
        rect(2, 4, 6, 4, glass)
        rect(2, 4, 2, 2, glassHi)
        // Operator silhouette inside cab
        px(6, 5, dark)
        rect(5, 6, 3, 2, dark)

        // Rear vent louvers
        rect(11, 4, 3, 1, yShade)
        rect(11, 6, 3, 1, yShade)
        rect(11, 8, 3, 1, yShade)
    }

    /** 7x7 golden-white pixel star sparkle for completion bursts. */
    private fun bakeSparkleStar(): ImageBitmap = pixelBitmap(7, 7) {
        val core = 0xFFFFFFFF
        val gold = 0xFFFDE047
        val amber = 0xFFF59E0B

        px(3, 0, amber)
        px(3, 1, gold)
        px(3, 2, core)
        rect(0, 3, 7, 1, gold)
        px(0, 3, amber); px(6, 3, amber)
        rect(2, 3, 3, 1, core)
        px(3, 4, core)
        px(3, 5, gold)
        px(3, 6, amber)
        px(2, 2, gold); px(4, 2, gold)
        px(2, 4, gold); px(4, 4, gold)
    }
}
