package com.skytower.tycoon.ui.tutorial

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

/**
 * Cached nearest-neighbor pixel-art sprites for the Interactive Guided Build Tutorial:
 * - White pixel pointer hand with blue cuff pointing at the target Build button
 * - Zoomed pixel portrait of Foreman Max (white hard hat, high-vis green vest, blue overalls, pointing right)
 */
object TutorialPixelArt {

    val pointerHand: ImageBitmap by lazy { bakePointerHand() }
    val foremanMaxPortrait: ImageBitmap by lazy { bakeForemanMaxPortrait() }

    private inline fun bakeBitmap(w: Int, h: Int, block: PxGrid.() -> Unit): ImageBitmap {
        val pixels = IntArray(w * h)
        PxGrid(w, h, pixels).block()
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        bmp.setPixels(pixels, 0, w, 0, 0, w, h)
        return bmp.asImageBitmap()
    }

    private class PxGrid(val w: Int, val h: Int, val buf: IntArray) {
        fun px(x: Int, y: Int, hex: Long) {
            if (x in 0 until w && y in 0 until h) buf[y * w + x] = hex.toInt()
        }

        fun rect(x: Int, y: Int, rw: Int, rh: Int, hex: Long) {
            val c = hex.toInt()
            val x0 = x.coerceAtLeast(0)
            val y0 = y.coerceAtLeast(0)
            val x1 = (x + rw).coerceAtMost(w)
            val y1 = (y + rh).coerceAtMost(h)
            for (py in y0 until y1) {
                val row = py * w
                for (px in x0 until x1) buf[row + px] = c
            }
        }
    }

    /**
     * 16x18 crisp pixel-art white pointing hand cursor with bright blue cuff (`#2563EB` / `#60A5FA`),
     * index finger tip anchored at top-left `(4, 0)` so it points directly onto the target button.
     */
    private fun bakePointerHand(): ImageBitmap = bakeBitmap(16, 18) {
        val ink = 0xFF0F172A
        val white = 0xFFFFFFFF
        val shade = 0xFFCBD5E1
        val cuffMain = 0xFF2563EB
        val cuffHi = 0xFF60A5FA
        val cuffDark = 0xFF1D4ED8

        // Index finger pointing upward (x=3..6, y=0..7)
        rect(4, 0, 2, 1, ink)
        rect(3, 1, 4, 7, ink)
        rect(4, 1, 2, 7, white)
        px(5, 2, shade)

        // Curled knuckles & palm (x=2..12, y=5..12)
        rect(6, 5, 6, 8, ink)
        rect(2, 7, 11, 6, ink)
        rect(1, 8, 3, 4, ink) // Thumb outline
        rect(2, 9, 2, 2, white) // Thumb fill

        // White glove palm fill
        rect(4, 6, 7, 6, white)
        rect(3, 8, 9, 4, white)
        // Finger knuckle crease lines
        px(7, 6, ink); px(9, 6, ink); px(11, 7, ink)
        rect(4, 11, 8, 1, shade)
        px(11, 9, shade); px(11, 10, shade)

        // Blue pixel cuff at wrist (x=4..12, y=13..17)
        rect(4, 13, 9, 5, ink)
        rect(5, 14, 7, 3, cuffMain)
        rect(5, 14, 7, 1, cuffHi)
        rect(5, 16, 7, 1, cuffDark)
        px(10, 15, 0xFFFACC15) // Tiny gold cuff button
    }

    /**
     * 24x28 crisp pixel portrait of **Foreman Max**:
     * White hard hat (`#F8FAFC`/`#CBD5E1`), friendly smile, high-vis green safety vest (`#22C55E`)
     * over blue denim overalls (`#2563EB`), pointing right toward his instruction text.
     */
    private fun bakeForemanMaxPortrait(): ImageBitmap = bakeBitmap(24, 28) {
        val ink = 0xFF0F172A
        val bgTop = 0xFFE0F2FE
        val bgBot = 0xFFBAE6FD
        val hatWhite = 0xFFFFFFFF
        val hatLight = 0xFFF1F5F9
        val hatShade = 0xFFCBD5E1
        val hatStripe = 0xFF38BDF8
        val skin = 0xFFF3C6A5
        val skinShade = 0xFFD99E76
        val hair = 0xFF78350F
        val vest = 0xFF22C55E
        val vestHi = 0xFF86EFAC
        val vestReflect = 0xFFFEF08A
        val overall = 0xFF2563EB
        val overallDark = 0xFF1D4ED8
        val shirt = 0xFF1E293B

        // Soft sky portrait backdrop
        rect(0, 0, 24, 16, bgTop)
        rect(0, 16, 24, 12, bgBot)

        // White Hard Hat (y=2..9)
        rect(6, 2, 10, 1, ink)
        rect(5, 3, 12, 5, ink)
        rect(6, 3, 10, 5, hatWhite)
        rect(7, 3, 8, 2, hatLight)
        rect(9, 2, 4, 5, hatWhite) // Center ridge
        rect(10, 4, 2, 2, hatStripe) // Small blue builder crest
        // Hard hat brim extending right
        rect(4, 8, 15, 2, ink)
        rect(5, 8, 13, 1, hatWhite)
        rect(5, 9, 12, 1, hatShade)

        // Head, eyebrows, bright eyes & warm mustache/smile (y=10..17)
        rect(6, 10, 10, 8, ink)
        rect(7, 10, 8, 7, skin)
        rect(7, 10, 2, 3, hair) // Sideburn
        rect(7, 15, 8, 2, skinShade)
        // Eyes looking slightly right
        px(10, 12, ink); px(13, 12, ink)
        px(10, 11, hair); px(13, 11, hair) // Eyebrows
        // Mustache & friendly grin
        rect(9, 14, 5, 1, hair)
        rect(10, 15, 3, 1, 0xFFFFFFFF)

        // Torso: dark tee + high-vis green safety vest + blue denim overalls (y=18..27)
        rect(3, 18, 16, 10, ink)
        rect(4, 19, 14, 9, vest)
        rect(4, 19, 2, 9, vestHi)
        // Center blue overalls bib & straps
        rect(8, 19, 6, 9, overall)
        rect(9, 19, 4, 2, shirt) // Collar under overalls
        rect(8, 23, 6, 5, overallDark)
        px(9, 21, 0xFFFACC15); px(12, 21, 0xFFFACC15) // Brass overall buttons
        // Reflective yellow vest stripes on sides
        rect(5, 21, 3, 1, vestReflect)
        rect(5, 24, 3, 1, vestReflect)
        rect(14, 21, 3, 1, vestReflect)
        rect(14, 24, 3, 1, vestReflect)

        // Right arm & gloved hand pointing cleanly toward the right (x=17..23, y=20..24)
        rect(17, 20, 6, 4, ink)
        rect(17, 21, 3, 2, vest)
        rect(20, 21, 3, 2, skin)
        px(23, 21, ink)
        px(22, 21, 0xFFFDE68A) // Highlighted pointing fingertip
    }
}
