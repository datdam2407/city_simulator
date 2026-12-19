package com.skytower.tycoon.ui.hq

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.skytower.tycoon.hq.BriefcaseTier
import com.skytower.tycoon.hq.Department
import com.skytower.tycoon.hq.ManagerDefinition
import com.skytower.tycoon.hq.ManagerRarity

/**
 * Cached crisp pixel-art portraits (`24x24`) for all 4-department HQ managers
 * and pixel briefcase icons (`32x26`) for `Basic`, `Business`, and `Golden` packs.
 */
object HqPixelArt {

    private val portraitCache = HashMap<String, ImageBitmap>()
    private val briefcaseCache = HashMap<BriefcaseTier, ImageBitmap>()

    fun portraitFor(def: ManagerDefinition): ImageBitmap =
        portraitCache.getOrPut(def.id) { bakeManagerPortrait(def).asImageBitmap() }

    fun briefcaseFor(tier: BriefcaseTier): ImageBitmap =
        briefcaseCache.getOrPut(tier) { bakeBriefcaseBitmap(tier).asImageBitmap() }

    private fun bakeManagerPortrait(def: ManagerDefinition): Bitmap {
        val s = 24
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        fun px(x: Int, y: Int, c: Int) {
            if (x in 0 until s && y in 0 until s) bmp.setPixel(x, y, c)
        }
        fun rect(x: Int, y: Int, w: Int, h: Int, c: Int) {
            for (yy in y until y + h) for (xx in x until x + w) px(xx, yy, c)
        }

        // Background tint by rarity
        val bg = when (def.rarity) {
            ManagerRarity.COMMON -> 0xFF1E293B.toInt()
            ManagerRarity.RARE -> 0xFF0C4A6E.toInt()
            ManagerRarity.EPIC -> 0xFF3B0764.toInt()
            ManagerRarity.LEGENDARY -> 0xFF713F12.toInt()
        }
        rect(0, 0, s, s, bg)

        val hash = def.id.hashCode()
        val skinTones = intArrayOf(0xFFFFDFC4.toInt(), 0xFFF0C2A0.toInt(), 0xFFD99B6C.toInt(), 0xFFA96E47.toInt())
        val hairColors = intArrayOf(0xFF18181B.toInt(), 0xFF5C3A21.toInt(), 0xFFD97706.toInt(), 0xFFE2E8F0.toInt(), 0xFF991B1B.toInt())
        val skin = skinTones[kotlin.math.abs(hash) % skinTones.size]
        val hair = hairColors[kotlin.math.abs(hash / 7) % hairColors.size]
        val outline = 0xFF0B1020.toInt()

        val suitMain = when (def.department) {
            Department.BUILDING -> 0xFFEA580C.toInt()
            Department.SALES -> 0xFF1E3A8A.toInt()
            Department.SERVICE -> 0xFF065F46.toInt()
            Department.IT -> 0xFF0284C7.toInt()
        }
        val suitAccent = when (def.rarity) {
            ManagerRarity.COMMON -> 0xFFCBD5E1.toInt()
            ManagerRarity.RARE -> 0xFF38BDF8.toInt()
            ManagerRarity.EPIC -> 0xFFD8B4FE.toInt()
            ManagerRarity.LEGENDARY -> 0xFFFACC15.toInt()
        }

        // Shoulders & blazer/vest
        rect(4, 15, 16, 9, outline)
        rect(5, 16, 14, 8, suitMain)
        // Collar + tie/badge
        rect(10, 16, 4, 5, 0xFFF8FAFC.toInt())
        rect(11, 17, 2, 5, suitAccent)

        // Neck & head
        rect(10, 13, 4, 3, skin)
        rect(6, 5, 12, 10, outline)
        rect(7, 6, 10, 8, skin)
        // Eyes
        rect(9, 10, 2, 2, outline)
        rect(13, 10, 2, 2, outline)
        // Friendly smile
        rect(10, 13, 4, 1, 0xFF7C2D12.toInt())

        // Department headgear / hair styling
        when (def.department) {
            Department.BUILDING -> {
                // Hard hat (yellow for common/rare, gold for epic)
                val hatColor = if (def.rarity == ManagerRarity.EPIC) 0xFFFACC15.toInt() else 0xFFF59E0B.toInt()
                rect(5, 3, 14, 4, hatColor)
                rect(4, 6, 16, 2, 0xFFFEF08A.toInt())
                rect(10, 2, 4, 2, hatColor)
            }
            Department.SALES -> {
                // Styled hair + executive shades for Rare/Legendary
                rect(6, 4, 12, 3, hair)
                px(7, 7, hair); px(16, 7, hair)
                if (def.rarity.ordinal >= ManagerRarity.RARE.ordinal) {
                    rect(8, 10, 8, 2, 0xFF0F172A.toInt())
                    px(9, 10, 0xFFFACC15.toInt()); px(14, 10, 0xFFFACC15.toInt())
                }
            }
            Department.SERVICE -> {
                // Neat hair + bow tie / gold concierge pin
                rect(6, 4, 12, 3, hair)
                rect(6, 6, 2, 4, hair); rect(16, 6, 2, 4, hair)
                rect(9, 16, 6, 2, 0xFFE11D48.toInt())
            }
            Department.IT -> {
                // Crisp hair + glowing cyan headset / AR visor for Epic & Legendary
                rect(6, 4, 12, 3, hair)
                if (def.rarity.ordinal >= ManagerRarity.EPIC.ordinal) {
                    rect(7, 9, 10, 3, 0xFF0EA5E9.toInt())
                    rect(8, 10, 8, 1, 0xFF7DD3FC.toInt())
                } else {
                    // Support headset band + mic
                    rect(5, 7, 2, 5, 0xFF38BDF8.toInt())
                    rect(6, 12, 4, 1, 0xFF38BDF8.toInt())
                }
            }
        }

        // Legendary crown glint pixels in upper corners
        if (def.rarity == ManagerRarity.LEGENDARY) {
            rect(2, 2, 2, 2, 0xFFFACC15.toInt())
            rect(20, 2, 2, 2, 0xFFFACC15.toInt())
        }

        return bmp
    }

    private fun bakeBriefcaseBitmap(tier: BriefcaseTier): Bitmap {
        val w = 32
        val h = 26
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        fun px(x: Int, y: Int, c: Int) {
            if (x in 0 until w && y in 0 until h) bmp.setPixel(x, y, c)
        }
        fun rect(x: Int, y: Int, rw: Int, rh: Int, c: Int) {
            for (yy in y until y + rh) for (xx in x until x + rw) px(xx, yy, c)
        }

        val outline = 0xFF090D16.toInt()
        val bodyDark: Int
        val bodyMid: Int
        val bodyLight: Int
        val clasp: Int
        val handleColor: Int

        when (tier) {
            BriefcaseTier.BASIC -> {
                // Classic brown leather briefcase
                bodyDark = 0xFF5C3317.toInt()
                bodyMid = 0xFF8B4F24.toInt()
                bodyLight = 0xFFB56E37.toInt()
                clasp = 0xFFFACC15.toInt()
                handleColor = 0xFF451A03.toInt()
            }
            BriefcaseTier.BUSINESS -> {
                // Sleek navy metallic executive briefcase
                bodyDark = 0xFF1E293B.toInt()
                bodyMid = 0xFF1D4ED8.toInt()
                bodyLight = 0xFF38BDF8.toInt()
                clasp = 0xFFE2E8F0.toInt()
                handleColor = 0xFF0F172A.toInt()
            }
            BriefcaseTier.GOLDEN -> {
                // Glowing overflowing Golden Briefcase
                bodyDark = 0xFFB45309.toInt()
                bodyMid = 0xFFF59E0B.toInt()
                bodyLight = 0xFFFEF08A.toInt()
                clasp = 0xFFFFFFFF.toInt()
                handleColor = 0xFF92400E.toInt()
            }
        }

        // Top handle
        rect(11, 2, 10, 5, outline)
        rect(12, 3, 8, 4, handleColor)
        rect(13, 4, 6, 3, 0x00000000)

        // Outer briefcase shell
        rect(2, 6, 28, 18, outline)
        rect(3, 7, 26, 16, bodyDark)
        rect(4, 8, 24, 13, bodyMid)
        // Top bevel highlight
        rect(4, 8, 24, 2, bodyLight)

        // Flap seam line
        rect(3, 13, 26, 2, outline)
        // Twin clasps + center lock plate
        rect(8, 12, 3, 4, clasp)
        rect(21, 12, 3, 4, clasp)
        rect(14, 12, 4, 4, clasp)

        // Corner reinforcements
        rect(3, 7, 3, 3, bodyLight)
        rect(26, 7, 3, 3, bodyLight)
        rect(3, 20, 3, 3, bodyDark)
        rect(26, 20, 3, 3, bodyDark)

        // Golden overflowing sparkle coins & light glints on Golden Briefcase
        if (tier == BriefcaseTier.GOLDEN) {
            rect(5, 4, 3, 2, 0xFFFEF08A.toInt())
            rect(24, 4, 3, 2, 0xFFFEF08A.toInt())
            px(3, 3, 0xFFFFFFFF.toInt())
            px(28, 3, 0xFFFFFFFF.toInt())
            px(15, 1, 0xFFFEF08A.toInt())
        }

        return bmp
    }
}
