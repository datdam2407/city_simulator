package com.skytower.tycoon.ui.catalog

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.util.concurrent.ConcurrentHashMap

/**
 * One-time procedural pixel-art sprite baker for the Build & Room Collection Modal.
 *
 * Every room icon (`16x16`) and top-nav category icon (`12x12`) is baked once into a crisp
 * ARGB_8888 [ImageBitmap] and cached so Jetpack Compose renders it via `Image(filterQuality = FilterQuality.None)`
 * with zero per-frame allocations and razor-sharp pixel edges.
 */
object PixelRoomIconBaker {

    private val roomCache = ConcurrentHashMap<String, ImageBitmap>()
    private val tabCache = ConcurrentHashMap<CatalogCategory, ImageBitmap>()

    fun tabIcon(category: CatalogCategory): ImageBitmap =
        tabCache.getOrPut(category) { bakeTabIcon(category).asImageBitmap() }

    fun roomIcon(roomId: String, accentHex: String = "#38BDF8"): ImageBitmap =
        roomCache.getOrPut(roomId) { bakeRoomIcon(roomId, parseColorOrDefault(accentHex)).asImageBitmap() }

    private fun parseColorOrDefault(hex: String): Int = try {
        android.graphics.Color.parseColor(hex)
    } catch (_: Throwable) {
        0xFF38BDF8.toInt()
    }

    private fun newPixelBitmap(w: Int, h: Int): Pair<Bitmap, Canvas> {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        return bmp to Canvas(bmp)
    }

    private fun pixelPaint(): Paint = Paint().apply {
        isAntiAlias = false
        style = Paint.Style.FILL
    }

    private fun Canvas.r(p: Paint, x: Int, y: Int, w: Int, h: Int, color: Long) {
        p.color = color.toInt()
        drawRect(x.toFloat(), y.toFloat(), (x + w).toFloat(), (y + h).toFloat(), p)
    }

    private fun Canvas.rInt(p: Paint, x: Int, y: Int, w: Int, h: Int, color: Int) {
        p.color = color
        drawRect(x.toFloat(), y.toFloat(), (x + w).toFloat(), (y + h).toFloat(), p)
    }

    // -------------------------------------------------------------------------
    // 12x12 Crisp Pixel Tab Icons (ALL, SUPPLY, HOME, OFFICE, FOOD, DECOR)
    // -------------------------------------------------------------------------
    private fun bakeTabIcon(category: CatalogCategory): Bitmap {
        val (bmp, c) = newPixelBitmap(12, 12)
        val p = pixelPaint()
        when (category) {
            CatalogCategory.ALL -> {
                c.r(p, 1, 1, 4, 4, 0xFF38BDF8)
                c.r(p, 2, 2, 2, 1, 0xFFBAE6FD)
                c.r(p, 7, 1, 4, 4, 0xFFFACC15)
                c.r(p, 8, 2, 2, 1, 0xFFFEF08A)
                c.r(p, 1, 7, 4, 4, 0xFFF87171)
                c.r(p, 2, 8, 2, 1, 0xFFFECACA)
                c.r(p, 7, 7, 4, 4, 0xFF4ADE80)
                c.r(p, 8, 8, 2, 1, 0xFFBBF7D0)
            }
            CatalogCategory.SUPPLY -> {
                // Bold pixel lightning bolt
                c.r(p, 6, 1, 3, 2, 0xFFFACC15)
                c.r(p, 4, 3, 4, 2, 0xFFFACC15)
                c.r(p, 2, 5, 7, 2, 0xFFFDE047)
                c.r(p, 5, 7, 4, 2, 0xFFF59E0B)
                c.r(p, 3, 9, 3, 2, 0xFFF59E0B)
                c.r(p, 5, 5, 2, 1, 0xFFFFFFFF)
            }
            CatalogCategory.HOME -> {
                // Cozy pixel house
                c.r(p, 5, 1, 2, 1, 0xFFEF4444)
                c.r(p, 3, 2, 6, 1, 0xFFEF4444)
                c.r(p, 2, 3, 8, 1, 0xFFDC2626)
                c.r(p, 1, 4, 10, 1, 0xFFB91C1C)
                c.r(p, 2, 5, 8, 6, 0xFFFDE68A)
                c.r(p, 5, 7, 2, 4, 0xFF92400E)
                c.r(p, 3, 6, 1, 2, 0xFF38BDF8)
                c.r(p, 8, 6, 1, 2, 0xFF38BDF8)
            }
            CatalogCategory.OFFICE -> {
                // Pixel briefcase
                c.r(p, 4, 1, 4, 2, 0xFFB45309)
                c.r(p, 5, 2, 2, 1, 0xFF1E293B)
                c.r(p, 1, 3, 10, 8, 0xFFD97706)
                c.r(p, 1, 3, 10, 2, 0xFFF59E0B)
                c.r(p, 1, 6, 10, 1, 0xFF92400E)
                c.r(p, 5, 5, 2, 3, 0xFFFDE047)
            }
            CatalogCategory.FOOD -> {
                // Steaming pixel coffee cup
                c.r(p, 4, 1, 1, 2, 0xFFE2E8F0)
                c.r(p, 7, 1, 1, 2, 0xFFE2E8F0)
                c.r(p, 2, 4, 7, 6, 0xFFFB923C)
                c.r(p, 2, 4, 7, 1, 0xFFFED7AA)
                c.r(p, 9, 5, 2, 3, 0xFFEA580C)
                c.r(p, 9, 6, 1, 1, 0xFF1E293B)
                c.r(p, 1, 10, 9, 1, 0xFFCBD5E1)
            }
            CatalogCategory.DECOR -> {
                // Pixel potted sprout
                c.r(p, 5, 1, 2, 2, 0xFF4ADE80)
                c.r(p, 3, 2, 6, 3, 0xFF22C55E)
                c.r(p, 4, 5, 4, 2, 0xFF16A34A)
                c.r(p, 3, 7, 6, 1, 0xFFD97706)
                c.r(p, 4, 8, 4, 3, 0xFFB45309)
            }
        }
        return bmp
    }

    // -------------------------------------------------------------------------
    // 16x16 Crisp Pixel Room Icons (all 35 catalog items + extra config rooms)
    // -------------------------------------------------------------------------
    private fun bakeRoomIcon(id: String, accent: Int): Bitmap {
        val (bmp, c) = newPixelBitmap(16, 16)
        val p = pixelPaint()
        when (id) {
            // ======================== HOME ========================
            "studio" -> {
                c.r(p, 1, 5, 2, 9, 0xFF92400E)
                c.r(p, 3, 8, 3, 3, 0xFFF8FAFC)
                c.r(p, 6, 7, 8, 4, 0xFF3B82F6)
                c.r(p, 6, 7, 8, 1, 0xFF60A5FA)
                c.r(p, 1, 11, 14, 2, 0xFFD97706)
                c.r(p, 13, 10, 2, 4, 0xFF92400E)
            }
            "apartment" -> {
                c.r(p, 2, 5, 12, 5, 0xFF8B5CF6)
                c.r(p, 1, 7, 2, 6, 0xFF7C3AED)
                c.r(p, 13, 7, 2, 6, 0xFF7C3AED)
                c.r(p, 3, 9, 10, 4, 0xFFA78BFA)
                c.r(p, 3, 6, 4, 2, 0xFFC4B5FD)
                c.r(p, 9, 6, 4, 2, 0xFFC4B5FD)
                c.r(p, 2, 13, 2, 2, 0xFF5C3A21)
                c.r(p, 12, 13, 2, 2, 0xFF5C3A21)
            }
            "family_flat" -> {
                c.r(p, 2, 6, 12, 8, 0xFFE2E8F0)
                c.r(p, 1, 5, 14, 2, 0xFFEC4899)
                c.r(p, 3, 3, 10, 2, 0xFFF472B6)
                c.r(p, 6, 9, 4, 5, 0xFFEF4444)
                c.r(p, 3, 8, 2, 2, 0xFF38BDF8)
                c.r(p, 11, 8, 2, 2, 0xFF38BDF8)
            }
            "loft" -> {
                c.r(p, 2, 2, 12, 12, 0xFFB45309)
                c.r(p, 3, 3, 10, 10, 0xFF7DD3FC)
                c.r(p, 3, 3, 4, 4, 0xFFBAE6FD)
                c.r(p, 7, 3, 2, 10, 0xFF475569)
                c.r(p, 3, 7, 10, 2, 0xFF475569)
            }
            "penthouse" -> {
                c.r(p, 3, 6, 10, 8, 0xFF7C3AED)
                c.r(p, 4, 8, 2, 2, 0xFFFACC15)
                c.r(p, 10, 8, 2, 2, 0xFFFACC15)
                c.r(p, 4, 11, 2, 2, 0xFFFACC15)
                c.r(p, 10, 11, 2, 2, 0xFFFACC15)
                c.r(p, 3, 3, 10, 3, 0xFFF59E0B)
                c.r(p, 3, 1, 2, 2, 0xFFFACC15)
                c.r(p, 7, 1, 2, 2, 0xFFFEF08A)
                c.r(p, 11, 1, 2, 2, 0xFFFACC15)
            }
            "hotel_room" -> {
                c.r(p, 5, 2, 6, 5, 0xFFFACC15)
                c.r(p, 7, 3, 2, 2, 0xFF1E293B)
                c.r(p, 7, 7, 2, 7, 0xFFF59E0B)
                c.r(p, 9, 10, 3, 1, 0xFFFACC15)
                c.r(p, 9, 12, 2, 1, 0xFFFACC15)
                c.r(p, 2, 7, 4, 5, 0xFFEF4444)
                c.r(p, 3, 8, 2, 2, 0xFFFCA5A5)
            }

            // ======================== OFFICE ========================
            "small_office" -> {
                c.r(p, 3, 3, 10, 7, 0xFF1E293B)
                c.r(p, 4, 4, 8, 5, 0xFF38BDF8)
                c.r(p, 5, 5, 4, 1, 0xFFE0F2FE)
                c.r(p, 7, 10, 2, 2, 0xFF94A3B8)
                c.r(p, 4, 12, 8, 2, 0xFFCBD5E1)
            }
            "office" -> {
                c.r(p, 1, 8, 14, 6, 0xFFCBD5E1)
                c.r(p, 1, 8, 14, 1, 0xFFF8FAFC)
                c.r(p, 2, 3, 6, 5, 0xFF1E293B)
                c.r(p, 3, 4, 4, 3, 0xFF60A5FA)
                c.r(p, 9, 4, 5, 4, 0xFF334155)
                c.r(p, 10, 5, 3, 2, 0xFF34D399)
                c.r(p, 2, 10, 4, 3, 0xFF94A3B8)
                c.r(p, 10, 10, 4, 3, 0xFF94A3B8)
            }
            "open_space" -> {
                c.r(p, 1, 3, 6, 4, 0xFF0EA5E9)
                c.r(p, 9, 3, 6, 4, 0xFF38BDF8)
                c.r(p, 1, 7, 14, 2, 0xFFE2E8F0)
                c.r(p, 2, 9, 4, 5, 0xFF475569)
                c.r(p, 10, 9, 4, 5, 0xFF475569)
                c.r(p, 7, 2, 2, 12, 0xFF64748B)
            }
            "coworking" -> {
                c.r(p, 2, 2, 12, 6, 0xFF818CF8)
                c.r(p, 3, 3, 10, 4, 0xFFF8FAFC)
                c.r(p, 4, 4, 3, 2, 0xFF22C55E)
                c.r(p, 8, 4, 4, 1, 0xFFF59E0B)
                c.r(p, 2, 10, 12, 2, 0xFFD97706)
                c.r(p, 3, 12, 2, 3, 0xFF92400E)
                c.r(p, 11, 12, 2, 3, 0xFF92400E)
            }
            "corporate_hq" -> {
                c.r(p, 4, 1, 8, 14, 0xFF312E81)
                c.r(p, 5, 2, 6, 12, 0xFF4F46E5)
                for (wy in intArrayOf(3, 6, 9)) {
                    c.r(p, 6, wy, 1, 2, 0xFFBAE6FD)
                    c.r(p, 9, wy, 1, 2, 0xFFBAE6FD)
                }
                c.r(p, 7, 12, 2, 3, 0xFFFACC15)
                c.r(p, 2, 7, 2, 8, 0xFF4338CA)
                c.r(p, 12, 7, 2, 8, 0xFF4338CA)
            }
            "conference_hall" -> {
                c.r(p, 2, 2, 12, 6, 0xFF1E293B)
                c.r(p, 3, 3, 10, 4, 0xFF0284C7)
                c.r(p, 4, 5, 2, 1, 0xFFFACC15)
                c.r(p, 7, 4, 2, 2, 0xFF4ADE80)
                c.r(p, 10, 3, 2, 3, 0xFF38BDF8)
                c.r(p, 2, 10, 12, 3, 0xFF94A3B8)
                c.r(p, 4, 13, 8, 2, 0xFF475569)
            }

            // ======================== FOOD ========================
            "cafe", "bistro" -> {
                c.r(p, 5, 2, 1, 2, 0xFFE2E8F0)
                c.r(p, 8, 1, 1, 3, 0xFFE2E8F0)
                c.r(p, 3, 5, 8, 8, 0xFFDC2626)
                c.r(p, 3, 5, 8, 2, 0xFFF87171)
                c.r(p, 11, 6, 3, 5, 0xFFDC2626)
                c.r(p, 11, 7, 2, 3, 0xFF1E293B)
                c.r(p, 2, 13, 10, 2, 0xFFCBD5E1)
            }
            "fast_food" -> {
                // Classic pixel burger
                c.r(p, 3, 3, 10, 3, 0xFFF59E0B)
                c.r(p, 4, 2, 8, 1, 0xFFFBBF24)
                c.r(p, 5, 4, 1, 1, 0xFFFEF3C7)
                c.r(p, 9, 4, 1, 1, 0xFFFEF3C7)
                c.r(p, 2, 6, 12, 2, 0xFF22C55E)
                c.r(p, 2, 8, 12, 2, 0xFF78350F)
                c.r(p, 3, 10, 10, 1, 0xFFFACC15)
                c.r(p, 3, 11, 10, 3, 0xFFD97706)
            }
            "restaurant" -> {
                // Silver cloche dome on platter
                c.r(p, 7, 3, 2, 2, 0xFFFACC15)
                c.r(p, 4, 5, 8, 2, 0xFFE2E8F0)
                c.r(p, 2, 7, 12, 4, 0xFFCBD5E1)
                c.r(p, 4, 6, 3, 2, 0xFFFFFFFF)
                c.r(p, 1, 11, 14, 2, 0xFF94A3B8)
                c.r(p, 4, 13, 8, 1, 0xFF64748B)
            }
            "bar" -> {
                // Neon cocktail glass
                c.r(p, 2, 3, 12, 2, 0xFFC084FC)
                c.r(p, 4, 5, 8, 2, 0xFFA855F7)
                c.r(p, 6, 7, 4, 2, 0xFF9333EA)
                c.r(p, 7, 9, 2, 4, 0xFFE2E8F0)
                c.r(p, 4, 13, 8, 2, 0xFFCBD5E1)
                c.r(p, 9, 2, 2, 2, 0xFF4ADE80)
            }
            "panoramic_restaurant" -> {
                c.r(p, 1, 2, 14, 7, 0xFF0F172A)
                c.r(p, 2, 3, 12, 5, 0xFF38BDF8)
                c.r(p, 10, 3, 3, 2, 0xFFFACC15)
                c.r(p, 3, 6, 3, 2, 0xFF1E3A8A)
                c.r(p, 7, 5, 3, 3, 0xFF1E3A8A)
                c.r(p, 2, 10, 12, 2, 0xFFF8FAFC)
                c.r(p, 7, 12, 2, 3, 0xFFF59E0B)
                c.r(p, 5, 14, 6, 1, 0xFFF59E0B)
            }

            // ======================== DECOR ========================
            "green_corner", "sky_lounge" -> {
                c.r(p, 5, 10, 6, 5, 0xFFB45309)
                c.r(p, 4, 9, 8, 2, 0xFFD97706)
                c.r(p, 4, 4, 8, 5, 0xFF22C55E)
                c.r(p, 6, 2, 4, 3, 0xFF4ADE80)
                c.r(p, 3, 6, 3, 2, 0xFF16A34A)
            }
            "lounge", "rooftop_garden" -> {
                c.r(p, 3, 4, 10, 6, 0xFF14B8A6)
                c.r(p, 2, 7, 2, 5, 0xFF0D9488)
                c.r(p, 12, 7, 2, 5, 0xFF0D9488)
                c.r(p, 4, 8, 8, 4, 0xFF2DD4BF)
                c.r(p, 3, 12, 2, 2, 0xFF78350F)
                c.r(p, 11, 12, 2, 2, 0xFF78350F)
            }
            "quiet_room" -> {
                // Open book + warm reading lamp
                c.r(p, 2, 6, 5, 7, 0xFFF8FAFC)
                c.r(p, 9, 6, 5, 7, 0xFFE2E8F0)
                c.r(p, 7, 6, 2, 7, 0xFF3B82F6)
                c.r(p, 3, 8, 3, 1, 0xFF94A3B8)
                c.r(p, 10, 8, 3, 1, 0xFF94A3B8)
                c.r(p, 6, 2, 4, 3, 0xFFFDE047)
            }
            "fitness_center" -> {
                // Barbell weights
                c.r(p, 2, 4, 2, 8, 0xFF334155)
                c.r(p, 4, 5, 1, 6, 0xFFFB923C)
                c.r(p, 5, 7, 6, 2, 0xFFCBD5E1)
                c.r(p, 11, 5, 1, 6, 0xFFFB923C)
                c.r(p, 12, 4, 2, 8, 0xFF334155)
            }
            "atrium_garden" -> {
                c.r(p, 3, 2, 10, 2, 0xFF7DD3FC)
                c.r(p, 2, 4, 12, 7, 0xFFBAE6FD)
                c.r(p, 4, 6, 8, 5, 0xFF22C55E)
                c.r(p, 6, 4, 4, 3, 0xFF4ADE80)
                c.r(p, 2, 11, 12, 3, 0xFF78350F)
            }
            "fountain_plaza" -> {
                c.r(p, 7, 2, 2, 6, 0xFF38BDF8)
                c.r(p, 5, 3, 2, 2, 0xFFBAE6FD)
                c.r(p, 9, 3, 2, 2, 0xFFBAE6FD)
                c.r(p, 4, 7, 8, 2, 0xFFCBD5E1)
                c.r(p, 2, 10, 12, 4, 0xFF94A3B8)
                c.r(p, 3, 10, 10, 2, 0xFF0EA5E9)
            }
            "art_gallery" -> {
                c.r(p, 2, 2, 12, 10, 0xFFD97706)
                c.r(p, 3, 3, 10, 8, 0xFFF8FAFC)
                c.r(p, 4, 4, 8, 6, 0xFF38BDF8)
                c.r(p, 4, 7, 8, 3, 0xFF4ADE80)
                c.r(p, 9, 5, 2, 2, 0xFFFACC15)
                c.r(p, 5, 13, 6, 1, 0xFF94A3B8)
            }
            "night_club" -> {
                // Disco ball + neon rays
                c.r(p, 7, 1, 2, 2, 0xFF94A3B8)
                c.r(p, 5, 3, 6, 6, 0xFFE2E8F0)
                c.r(p, 6, 4, 2, 2, 0xFFC084FC)
                c.r(p, 8, 6, 2, 2, 0xFF38BDF8)
                c.r(p, 2, 10, 3, 4, 0xFFEC4899)
                c.r(p, 6, 11, 4, 3, 0xFFA855F7)
                c.r(p, 11, 10, 3, 4, 0xFF38BDF8)
            }
            "sky_garden" -> {
                c.r(p, 2, 10, 12, 4, 0xFF065F46)
                c.r(p, 4, 5, 8, 5, 0xFF10B981)
                c.r(p, 6, 3, 4, 3, 0xFF34D399)
                c.r(p, 3, 7, 2, 2, 0xFFF472B6)
                c.r(p, 11, 6, 2, 2, 0xFFFACC15)
                c.r(p, 7, 8, 2, 3, 0xFF92400E)
            }
            "spa" -> {
                // Steaming zen hot tub
                c.r(p, 5, 2, 1, 3, 0xFFE0F2FE)
                c.r(p, 10, 2, 1, 3, 0xFFE0F2FE)
                c.r(p, 2, 7, 12, 6, 0xFF92400E)
                c.r(p, 3, 6, 10, 3, 0xFF22D3EE)
                c.r(p, 4, 7, 4, 1, 0xFFA5F3FC)
            }
            "cinema" -> {
                // Classic film clapperboard + marquee stars
                c.r(p, 2, 6, 12, 8, 0xFF1E293B)
                c.r(p, 2, 3, 12, 3, 0xFFEF4444)
                c.r(p, 4, 3, 2, 3, 0xFFF8FAFC)
                c.r(p, 8, 3, 2, 3, 0xFFF8FAFC)
                c.r(p, 12, 3, 2, 3, 0xFFF8FAFC)
                c.r(p, 6, 8, 4, 4, 0xFFFACC15)
            }
            "city_museum" -> {
                // Classical columns pediment
                c.r(p, 2, 4, 12, 2, 0xFFEAB308)
                c.r(p, 4, 2, 8, 2, 0xFFFACC15)
                c.r(p, 3, 6, 2, 6, 0xFFE2E8F0)
                c.r(p, 7, 6, 2, 6, 0xFFE2E8F0)
                c.r(p, 11, 6, 2, 6, 0xFFE2E8F0)
                c.r(p, 1, 12, 14, 2, 0xFFCBD5E1)
            }

            // ======================== SUPPLY ========================
            "diesel_generator" -> {
                c.r(p, 2, 5, 12, 8, 0xFFF59E0B)
                c.r(p, 2, 5, 12, 2, 0xFFFCD34D)
                c.r(p, 4, 7, 5, 4, 0xFF1E293B)
                c.r(p, 10, 7, 2, 2, 0xFF22C55E)
                c.r(p, 3, 13, 10, 1, 0xFF475569)
            }
            "water_pump" -> {
                c.r(p, 3, 3, 9, 10, 0xFF0EA5E9)
                c.r(p, 5, 5, 2, 6, 0xFFBAE6FD)
                c.r(p, 12, 6, 3, 3, 0xFF94A3B8)
                c.r(p, 2, 13, 11, 2, 0xFF334155)
            }
            "recycling_point" -> {
                c.r(p, 3, 4, 10, 10, 0xFF22C55E)
                c.r(p, 2, 3, 12, 2, 0xFF15803D)
                c.r(p, 6, 1, 4, 2, 0xFF15803D)
                c.r(p, 6, 7, 4, 4, 0xFFF8FAFC)
                c.r(p, 7, 8, 2, 2, 0xFF22C55E)
            }
            "server_room" -> {
                c.r(p, 4, 1, 8, 14, 0xFF334155)
                c.r(p, 5, 2, 6, 3, 0xFF0F172A)
                c.r(p, 5, 6, 6, 3, 0xFF0F172A)
                c.r(p, 5, 10, 6, 3, 0xFF0F172A)
                c.r(p, 6, 3, 1, 1, 0xFF22C55E)
                c.r(p, 8, 3, 1, 1, 0xFF38BDF8)
                c.r(p, 6, 7, 1, 1, 0xFFFACC15)
                c.r(p, 8, 7, 1, 1, 0xFFEF4444)
                c.r(p, 6, 11, 1, 1, 0xFF22C55E)
            }
            "security_room" -> {
                c.r(p, 3, 2, 10, 8, 0xFF2563EB)
                c.r(p, 4, 10, 8, 2, 0xFF1D4ED8)
                c.r(p, 6, 12, 4, 2, 0xFF1D4ED8)
                c.r(p, 6, 5, 4, 4, 0xFFFACC15)
                c.r(p, 7, 6, 2, 2, 0xFFFEF08A)
            }
            "parking" -> {
                c.r(p, 3, 1, 10, 10, 0xFF3B82F6)
                c.r(p, 5, 3, 2, 6, 0xFFF8FAFC)
                c.r(p, 7, 3, 3, 2, 0xFFF8FAFC)
                c.r(p, 7, 6, 3, 2, 0xFFF8FAFC)
                c.r(p, 9, 4, 2, 3, 0xFFF8FAFC)
                c.r(p, 7, 11, 2, 4, 0xFF94A3B8)
            }
            "crew_room" -> {
                c.r(p, 3, 6, 10, 5, 0xFFFACC15)
                c.r(p, 2, 10, 12, 2, 0xFFF59E0B)
                c.r(p, 7, 4, 2, 2, 0xFFF8FAFC)
            }
            "elevator_shaft" -> {
                c.r(p, 3, 2, 10, 12, 0xFF475569)
                c.r(p, 4, 4, 3, 9, 0xFFCBD5E1)
                c.r(p, 9, 4, 3, 9, 0xFFCBD5E1)
                c.r(p, 6, 2, 4, 1, 0xFF22C55E)
            }
            else -> {
                c.r(p, 2, 3, 12, 10, 0xFF334155)
                c.rInt(p, 4, 5, 8, 6, accent)
                c.r(p, 5, 6, 3, 2, 0xFFFFFFFF)
            }
        }
        return bmp
    }
}
