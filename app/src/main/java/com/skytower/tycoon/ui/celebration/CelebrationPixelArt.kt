package com.skytower.tycoon.ui.celebration

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlin.math.abs

/**
 * Cached crisp pixel-art emblems & icons (`FilterQuality.None`) shared across
 * [LevelUpDialog] and [PopulationMilestoneDialog].
 */
object CelebrationPixelArt {

    val goldStarEmblem: ImageBitmap by lazy { bakeGoldStarEmblem().asImageBitmap() }
    val purplePeopleEmblem: ImageBitmap by lazy { bakePurplePeopleCluster().asImageBitmap() }
    val greenGemIcon: ImageBitmap by lazy { bakeGreenGemIcon().asImageBitmap() }
    val floorCapIcon: ImageBitmap by lazy { bakeFloorCapIcon().asImageBitmap() }

    private fun bakeGoldStarEmblem(): Bitmap {
        val size = 28
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val cx = 13.5f
        val cy = 14.0f
        val outline = 0xFF78350F.toInt()
        val goldDark = 0xFFD97706.toInt()
        val goldMid = 0xFFFACC15.toInt()
        val goldBright = 0xFFFEF08A.toInt()
        val gleam = 0xFFFFFFFF.toInt()

        // 5-point pixel star via angular radius test
        fun insideStar(x: Int, y: Int, outerR: Float, innerR: Float): Boolean {
            val dx = x - cx
            val dy = y - cy
            val r = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat()
            val angle = kotlin.math.atan2(dy.toDouble(), dx.toDouble()) + Math.PI / 2.0
            val sector = (Math.PI * 2.0) / 5.0
            val mod = ((angle % sector) + sector) % sector
            val distFromPeak = abs(mod - sector * 0.5) / (sector * 0.5)
            // distFromPeak = 1 at peak, 0 at valley -> invert so 0 is peak
            val t = 1.0 - distFromPeak
            val limit = outerR * (1.0 - t) + innerR * t
            return r <= limit
        }

        for (y in 0 until size) {
            for (x in 0 until size) {
                if (insideStar(x, y, 13.2f, 5.9f)) {
                    val c = when {
                        !insideStar(x, y, 11.6f, 4.9f) -> outline
                        y < 11 && x < 14 -> goldBright
                        y > 18 || x > 18 -> goldDark
                        else -> goldMid
                    }
                    bmp.setPixel(x, y, c)
                }
            }
        }
        // Gleaming pixel sparkles
        bmp.setPixel(10, 8, gleam); bmp.setPixel(11, 8, gleam); bmp.setPixel(10, 9, gleam)
        bmp.setPixel(4, 5, gleam); bmp.setPixel(23, 6, gleam)
        return bmp
    }

    private fun bakePurplePeopleCluster(): Bitmap {
        val w = 30
        val h = 24
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        fun rect(x: Int, y: Int, rw: Int, rh: Int, c: Int) {
            for (yy in y until y + rh) for (xx in x until x + rw) {
                if (xx in 0 until w && yy in 0 until h) bmp.setPixel(xx, yy, c)
            }
        }
        val outline = 0xFF3B0764.toInt()
        val purpleDark = 0xFF7E22CE.toInt()
        val purpleMid = 0xFFA855F7.toInt()
        val purpleBright = 0xFFD8B4FE.toInt()
        val white = 0xFFFFFFFF.toInt()

        fun drawPerson(cx: Int, topY: Int, scale: Int, primary: Int, hi: Int) {
            // Head outline + fill
            val hs = 4 + scale
            rect(cx - hs / 2 - 1, topY, hs + 2, hs + 1, outline)
            rect(cx - hs / 2, topY + 1, hs, hs - 1, primary)
            rect(cx - hs / 2, topY + 1, hs - 1, 1, hi)
            // Shoulders / torso
            val bw = 8 + scale * 2
            val bh = 7 + scale
            val by = topY + hs + 1
            rect(cx - bw / 2 - 1, by, bw + 2, bh + 1, outline)
            rect(cx - bw / 2, by + 1, bw, bh - 1, primary)
            rect(cx - bw / 2, by + 1, bw, 2, hi)
        }

        // Left & right background people
        drawPerson(cx = 6, topY = 6, scale = 0, primary = purpleDark, hi = purpleMid)
        drawPerson(cx = 23, topY = 6, scale = 0, primary = purpleDark, hi = purpleMid)
        // Center foreground hero person
        drawPerson(cx = 15, topY = 2, scale = 2, primary = purpleMid, hi = purpleBright)
        // Sparkle shine pixels
        rect(13, 4, 2, 1, white)
        rect(4, 2, 1, 1, white)
        rect(25, 2, 1, 1, white)
        return bmp
    }

    private fun bakeGreenGemIcon(): Bitmap {
        val s = 16
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        fun rect(x: Int, y: Int, w: Int, h: Int, c: Int) {
            for (yy in y until y + h) for (xx in x until x + w) {
                if (xx in 0 until s && yy in 0 until s) bmp.setPixel(xx, yy, c)
            }
        }
        val outline = 0xFF052E16.toInt()
        val dark = 0xFF15803D.toInt()
        val mid = 0xFF22C55E.toInt()
        val light = 0xFF86EFAC.toInt()
        val shine = 0xFFFFFFFF.toInt()

        rect(4, 2, 8, 12, outline)
        rect(2, 5, 12, 6, outline)
        rect(5, 3, 6, 10, mid)
        rect(3, 6, 10, 4, mid)
        rect(5, 3, 4, 4, light)
        rect(7, 8, 4, 5, dark)
        rect(5, 4, 2, 2, shine)
        return bmp
    }

    private fun bakeFloorCapIcon(): Bitmap {
        val s = 20
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        fun rect(x: Int, y: Int, w: Int, h: Int, c: Int) {
            for (yy in y until y + h) for (xx in x until x + w) {
                if (xx in 0 until s && yy in 0 until s) bmp.setPixel(xx, yy, c)
            }
        }
        val steel = 0xFF475569.toInt()
        val beam = 0xFF94A3B8.toInt()
        val win = 0xFF38BDF8.toInt()
        val gold = 0xFFFACC15.toInt()

        // Mini pixel skyscraper + upward gold arrow
        rect(3, 7, 10, 12, steel)
        rect(4, 8, 8, 10, beam)
        rect(5, 9, 2, 2, win); rect(9, 9, 2, 2, win)
        rect(5, 13, 2, 2, win); rect(9, 13, 2, 2, win)
        // Upward arrow on right
        rect(15, 5, 2, 11, gold)
        rect(13, 7, 6, 2, gold)
        rect(14, 5, 4, 2, gold)
        rect(15, 3, 2, 2, 0xFFFEF08A.toInt())
        return bmp
    }
}
