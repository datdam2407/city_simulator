package com.skytower.tycoon.engine

import android.graphics.Canvas
import android.graphics.Paint
import com.skytower.tycoon.simulation.TowerQueries
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sin

/**
 * Procedural pixel-art interior designer for every room type in Sky Tower Tycoon.
 * Renders distinctive furniture, appliances, glowing lamps/screens when lit,
 * and sleeping residents with animated floating "Zzz" bubbles when residents turn off lights to sleep.
 */
internal object RoomInteriorRenderer {

    fun drawFurniture(
        canvas: Canvas,
        paint: Paint,
        labelPaint: Paint,
        sx: Float,
        top: Float,
        bottom: Float,
        w: Float,
        typeId: String,
        lit: Boolean,
        sleeping: Boolean,
        animTime: Float,
        clockText: String = "07:55 AM",
    ) {
        when (typeId) {
            "lobby" -> drawLobby(canvas, paint, labelPaint, sx, top, bottom, w, clockText)
            "studio" -> drawStudio(canvas, paint, sx, top, bottom, w, lit, sleeping, animTime)
            "apartment" -> drawApartment(canvas, paint, sx, top, bottom, w, lit, sleeping, animTime)
            "family_flat" -> drawFamilyFlat(canvas, paint, sx, top, bottom, w, lit, sleeping, animTime)
            "loft" -> drawLoft(canvas, paint, sx, top, bottom, w, lit, sleeping, animTime)
            "penthouse" -> drawPenthouse(canvas, paint, sx, top, bottom, w, lit, sleeping, animTime)
            "hotel_room" -> drawHotelRoom(canvas, paint, sx, top, bottom, w, lit, sleeping, animTime)
            "small_office" -> drawSmallOffice(canvas, paint, sx, top, bottom, w, lit)
            "tech_startup" -> drawTechStartup(canvas, paint, sx, top, bottom, w, lit, animTime)
            "cafe" -> drawCafe(canvas, paint, sx, top, bottom, w, lit, animTime)
            "bistro" -> drawBistro(canvas, paint, sx, top, bottom, w, lit, animTime)
            "crew_room" -> drawCrewRoom(canvas, paint, sx, top, bottom, w)
            "diesel_generator" -> drawDieselGenerator(canvas, paint, sx, top, bottom, w, lit, animTime)
            "water_pump" -> drawWaterPump(canvas, paint, sx, top, bottom, w, lit, animTime)
            "recycling_point" -> drawRecyclingPoint(canvas, paint, sx, top, bottom, w)
            "security_room" -> drawSecurityRoom(canvas, paint, sx, top, bottom, w, lit, animTime)
            "server_room", "data_center" -> drawServerRoom(canvas, paint, sx, top, bottom, w, lit, animTime, typeId == "data_center")
            "utility_nook" -> drawUtilityNook(canvas, paint, sx, top, bottom, w, lit, animTime)
            "substation" -> drawSubstation(canvas, paint, sx, top, bottom, w, lit, animTime)
            "metro_station" -> drawMetroStation(canvas, paint, sx, top, bottom, w, lit)
            "parking" -> drawParking(canvas, paint, sx, top, bottom, w, lit)
            "water_plant" -> drawWaterPlant(canvas, paint, sx, top, bottom, w, lit)
            "medical_center" -> drawMedicalCenter(canvas, paint, sx, top, bottom, w, lit, animTime)
            "greenhouse" -> drawGreenhouse(canvas, paint, sx, top, bottom, w, lit)
            "concierge" -> drawConcierge(canvas, paint, sx, top, bottom, w, lit)
            "excavation" -> drawExcavation(canvas, paint, sx, top, bottom, w, lit, animTime)
            "geothermal_plant" -> drawGeothermalPlant(canvas, paint, sx, top, bottom, w, lit, animTime)
            TowerQueries.ELEVATOR_ID -> drawElevator(canvas, paint, sx, top, bottom, w, lit)
            "sky_lounge", "rooftop_garden" -> drawDecorGarden(canvas, paint, sx, top, bottom, w, lit)
            else -> drawDecorGarden(canvas, paint, sx, top, bottom, w, lit)
        }

        // Animated floating "Z z" bubbles above sleeping residents in HOME rooms
        if (sleeping) {
            drawSleepingZzz(canvas, labelPaint, sx + 22f, bottom - 20f, animTime)
        }
    }

    // ------------------------------------------------------------------ LOBBY (Permanent Floor 1 Main Entrance)

    private fun drawLobby(
        canvas: Canvas,
        paint: Paint,
        labelPaint: Paint,
        sx: Float,
        top: Float,
        bottom: Float,
        w: Float,
        clockText: String,
    ) {
        // Warm framed wall art on left wall
        paint.color = 0xFFC5A880.toInt()
        canvas.drawRect(sx + 10f, top + 15f, sx + 26f, top + 28f, paint)
        paint.color = 0xFFE8D8BE.toInt()
        canvas.drawRect(sx + 12f, top + 17f, sx + 24f, top + 26f, paint)

        // Reception counter desk in center (cream marble + subtle wood top)
        val deskLeft = sx + 30f
        val deskRight = sx + w - 22f
        paint.color = 0xFFE6D2AE.toInt()
        canvas.drawRect(deskLeft, bottom - 16f, deskRight, bottom, paint)
        paint.color = 0xFFD2B48C.toInt()
        canvas.drawRect(deskLeft - 2f, bottom - 18f, deskRight + 2f, bottom - 15f, paint)
        // Front vertical panels
        paint.color = 0xFFC9AC84.toInt()
        canvas.drawRect(deskLeft + 10f, bottom - 14f, deskLeft + 11.5f, bottom - 1f, paint)
        canvas.drawRect(deskRight - 11.5f, bottom - 14f, deskRight - 10f, bottom - 1f, paint)

        // Small dark receptionist monitor on desk
        val monX = deskLeft + 10f
        paint.color = 0xFF334155.toInt()
        canvas.drawRect(monX, bottom - 25f, monX + 10f, bottom - 19f, paint)
        paint.color = 0xFF64748B.toInt()
        canvas.drawRect(monX + 4f, bottom - 19f, monX + 6f, bottom - 17f, paint)

        // Large lush potted tree on left + smaller potted plant on right (matching Lobby_adn_Ui_nav.jpg!)
        val leftPlantX = sx + 14f
        paint.color = 0xFFC06C47.toInt()
        canvas.drawRect(leftPlantX - 5.5f, bottom - 10f, leftPlantX + 5.5f, bottom, paint)
        paint.color = 0xFF8C4A2F.toInt()
        canvas.drawRect(leftPlantX - 6.5f, bottom - 11.5f, leftPlantX + 6.5f, bottom - 9.5f, paint)
        paint.color = 0xFF7B4F32.toInt()
        canvas.drawRect(leftPlantX - 1.5f, bottom - 16f, leftPlantX + 1.5f, bottom - 11f, paint)
        paint.color = 0xFF4CAF50.toInt()
        canvas.drawRect(leftPlantX - 9f, bottom - 26f, leftPlantX + 9f, bottom - 15f, paint)
        paint.color = 0xFF81C784.toInt()
        canvas.drawRect(leftPlantX - 6f, bottom - 30f, leftPlantX + 6f, bottom - 22f, paint)

        // Smaller potted plant on right side
        val rightPlantX = sx + w - 10f
        paint.color = 0xFFC06C47.toInt()
        canvas.drawRect(rightPlantX - 4f, bottom - 7f, rightPlantX + 4f, bottom, paint)
        paint.color = 0xFF4CAF50.toInt()
        canvas.drawRect(rightPlantX - 6.5f, bottom - 15f, rightPlantX + 6.5f, bottom - 7f, paint)
        paint.color = 0xFF81C784.toInt()
        canvas.drawRect(rightPlantX - 4f, bottom - 18f, rightPlantX + 4f, bottom - 13f, paint)

        // Iconic Live Digital LED Clock Board mounted on center upper wall (`03:36 AM` / `07:55 AM`!)
        val cx = sx + w * 0.52f
        val clockW = 46f
        val clockTop = top + 6f
        val clockBot = top + 18.5f
        paint.color = 0xFF334155.toInt()
        canvas.drawRect(cx - clockW / 2f - 1.5f, clockTop - 1f, cx + clockW / 2f + 1.5f, clockBot + 1f, paint)
        paint.color = 0xFF151C26.toInt()
        canvas.drawRect(cx - clockW / 2f, clockTop, cx + clockW / 2f, clockBot, paint)
        labelPaint.color = 0xFF86EFAC.toInt()
        labelPaint.textSize = 7.4f
        canvas.drawText(clockText, cx, clockBot - 3.2f, labelPaint)
    }

    // ------------------------------------------------------------------ HOMES

    private fun drawStudio(
        canvas: Canvas, paint: Paint,
        sx: Float, top: Float, bottom: Float, w: Float,
        lit: Boolean, sleeping: Boolean, animTime: Float,
    ) {
        // Warm cozy rug
        paint.color = if (lit) 0xFFD97757.toInt() else 0xFF47364A.toInt()
        canvas.drawRect(sx + 10f, bottom - 3f, sx + w - 10f, bottom, paint)

        // Framed mountain landscape painting
        paint.color = 0xFF8D6E63.toInt()
        canvas.drawRect(sx + 10f, top + 16f, sx + 28f, top + 27f, paint)
        paint.color = if (lit) 0xFF90E0EF.toInt() else 0xFF283D5E.toInt()
        canvas.drawRect(sx + 12f, top + 18f, sx + 26f, top + 25f, paint)
        paint.color = if (lit) 0xFF4CAF50.toInt() else 0xFF1F4037.toInt()
        canvas.drawRect(sx + 12f, top + 22f, sx + 26f, top + 25f, paint)

        // Cozy bed with headboard & duvet
        drawBed(canvas, paint, sx + 6f, bottom, 34f, 0xFF3B82F6.toInt(), sleeping, lit)

        // Standing floor lamp with glowing warm halo when lit
        val lampX = sx + 47f
        paint.color = 0xFF9C7A54.toInt()
        canvas.drawRect(lampX, bottom - 23f, lampX + 2.2f, bottom, paint)
        canvas.drawRect(lampX - 3f, bottom - 2f, lampX + 5f, bottom, paint)
        if (lit) {
            paint.color = 0x38FFF59D
            canvas.drawCircle(lampX + 1f, bottom - 24f, 12f, paint)
        }
        paint.color = if (lit) 0xFFFFF59D.toInt() else 0xFF475569.toInt()
        canvas.drawRect(lampX - 4f, bottom - 29f, lampX + 6f, bottom - 22f, paint)

        // TV stand & glowing screen on right
        if (w >= 88f) {
            paint.color = 0xFF5D4037.toInt()
            canvas.drawRect(sx + w - 32f, bottom - 10f, sx + w - 6f, bottom, paint)
            paint.color = 0xFF1E293B.toInt()
            canvas.drawRect(sx + w - 29f, bottom - 22f, sx + w - 9f, bottom - 10f, paint)
            val tvGlow = if (lit) (if (sin(animTime * 4f) > 0f) 0xFF38BDF8.toInt() else 0xFF60A5FA.toInt()) else 0xFF0F172A.toInt()
            paint.color = tvGlow
            canvas.drawRect(sx + w - 27f, bottom - 20f, sx + w - 11f, bottom - 12f, paint)
        }
    }

    private fun drawApartment(
        canvas: Canvas, paint: Paint,
        sx: Float, top: Float, bottom: Float, w: Float,
        lit: Boolean, sleeping: Boolean, animTime: Float,
    ) {
        // Rug
        paint.color = if (lit) 0xFFA78BFA.toInt() else 0xFF373056.toInt()
        canvas.drawRect(sx + 48f, bottom - 3f, sx + 104f, bottom, paint)

        // Left bedroom zone
        drawBed(canvas, paint, sx + 6f, bottom, 36f, 0xFF8B5CF6.toInt(), sleeping, lit)

        // Bookshelf with colorful spines
        paint.color = 0xFF7C4D34.toInt()
        canvas.drawRect(sx + 48f, bottom - 28f, sx + 64f, bottom, paint)
        val bookColors = intArrayOf(0xFFEF4444.toInt(), 0xFF3B82F6.toInt(), 0xFF22C55E.toInt(), 0xFFFACC15.toInt())
        for (row in 0..2) {
            for (b in 0..3) {
                paint.color = if (lit) bookColors[(row + b) % 4] else darken(bookColors[(row + b) % 4], 0.55f)
                canvas.drawRect(sx + 50f + b * 3f, bottom - 25f + row * 8f, sx + 52.5f + b * 3f, bottom - 20f + row * 8f, paint)
            }
        }

        // Purple couch & coffee table in center
        paint.color = if (lit) 0xFF7C3AED.toInt() else 0xFF3B2469.toInt()
        canvas.drawRect(sx + 70f, bottom - 14f, sx + 102f, bottom, paint)
        paint.color = if (lit) 0xFFA78BFA.toInt() else 0xFF4C3380.toInt()
        canvas.drawRect(sx + 72f, bottom - 12f, sx + 100f, bottom - 6f, paint)

        // Mini kitchen counter + fridge on right
        if (w >= 134f) {
            paint.color = if (lit) 0xFFE2E8F0.toInt() else 0xFF475569.toInt()
            canvas.drawRect(sx + w - 20f, bottom - 26f, sx + w - 6f, bottom, paint)
            paint.color = 0xFF94A3B8.toInt()
            canvas.drawRect(sx + w - 18f, bottom - 15f, sx + w - 8f, bottom - 14f, paint)
            // Potted plant
            drawPottedPlant(canvas, paint, sx + w - 30f, bottom, lit)
        }
        // Subtle warm glow from ceiling pendant
        if (lit) {
            paint.color = 0x26FFE082
            canvas.drawCircle(sx + w * 0.55f, top + 16f, 16f, paint)
        }
    }

    private fun drawFamilyFlat(
        canvas: Canvas, paint: Paint,
        sx: Float, top: Float, bottom: Float, w: Float,
        lit: Boolean, sleeping: Boolean, animTime: Float,
    ) {
        drawBed(canvas, paint, sx + 6f, bottom, 38f, 0xFFEC4899.toInt(), sleeping, lit)
        // Wardrobe
        paint.color = 0xFF8D5B4C.toInt()
        canvas.drawRect(sx + 48f, bottom - 28f, sx + 66f, bottom, paint)
        paint.color = 0xFFD4A373.toInt()
        canvas.drawRect(sx + 56f, bottom - 17f, sx + 58f, bottom - 13f, paint)

        // Dining table + chairs in middle
        paint.color = 0xFFB45309.toInt()
        canvas.drawRect(sx + 78f, bottom - 12f, sx + 114f, bottom - 9f, paint)
        canvas.drawRect(sx + 82f, bottom - 9f, sx + 85f, bottom, paint)
        canvas.drawRect(sx + 107f, bottom - 9f, sx + 110f, bottom, paint)
        // Chairs
        paint.color = 0xFFD97706.toInt()
        canvas.drawRect(sx + 72f, bottom - 15f, sx + 77f, bottom, paint)
        canvas.drawRect(sx + 115f, bottom - 15f, sx + 120f, bottom, paint)

        // Family sofa + large wall TV on right
        if (w >= 176f) {
            paint.color = if (lit) 0xFF0EA5E9.toInt() else 0xFF1E3A5F.toInt()
            canvas.drawRect(sx + 130f, bottom - 14f, sx + 166f, bottom, paint)
            paint.color = 0xFF1E293B.toInt()
            canvas.drawRect(sx + 136f, top + 14f, sx + 162f, top + 27f, paint)
            paint.color = if (lit) 0xFF38BDF8.toInt() else 0xFF0F172A.toInt()
            canvas.drawRect(sx + 138f, top + 16f, sx + 160f, top + 25f, paint)
            drawPottedPlant(canvas, paint, sx + w - 16f, bottom, lit)
        }
    }

    private fun drawLoft(
        canvas: Canvas, paint: Paint,
        sx: Float, top: Float, bottom: Float, w: Float,
        lit: Boolean, sleeping: Boolean, animTime: Float,
    ) {
        // Exposed brick accent pattern
        paint.color = if (lit) 0x44A0522D else 0x333B2219
        for (row in 0..3) {
            val bx = sx + 8f + (row % 2) * 8f
            canvas.drawRect(bx, top + 15f + row * 6f, bx + 12f, top + 18f + row * 6f, paint)
            canvas.drawRect(bx + 22f, top + 15f + row * 6f, bx + 34f, top + 18f + row * 6f, paint)
        }
        drawBed(canvas, paint, sx + 6f, bottom, 34f, 0xFF0EA5E9.toInt(), sleeping, lit)
        // Industrial steel ladder/mezzanine railing
        paint.color = 0xFF475569.toInt()
        canvas.drawRect(sx + 48f, top + 14f, sx + 50f, bottom, paint)
        canvas.drawRect(sx + 58f, top + 14f, sx + 60f, bottom, paint)
        for (r in 0..4) {
            canvas.drawRect(sx + 48f, bottom - 6f - r * 7f, sx + 60f, bottom - 4.5f - r * 7f, paint)
        }
        // Artist easel & beanbag
        paint.color = 0xFFD97706.toInt()
        canvas.drawRect(sx + 74f, bottom - 22f, sx + 88f, bottom - 10f, paint)
        paint.color = if (lit) 0xFFFDE047.toInt() else 0xFF4B5563.toInt()
        canvas.drawRect(sx + 76f, bottom - 20f, sx + 86f, bottom - 12f, paint)
        paint.color = 0xFF64748B.toInt()
        canvas.drawRect(sx + 79f, bottom - 10f, sx + 83f, bottom, paint)
        drawPottedPlant(canvas, paint, sx + w - 20f, bottom, lit)
    }

    private fun drawPenthouse(
        canvas: Canvas, paint: Paint,
        sx: Float, top: Float, bottom: Float, w: Float,
        lit: Boolean, sleeping: Boolean, animTime: Float,
    ) {
        // Panoramic city window across back wall
        paint.color = if (lit) 0xFF1E3A8A.toInt() else 0xFF0B132B.toInt()
        canvas.drawRect(sx + 56f, top + 12f, sx + w - 54f, bottom - 16f, paint)
        paint.color = 0xFF94A3B8.toInt()
        canvas.drawRect(sx + 56f, top + 12f, sx + w - 54f, top + 14f, paint)
        canvas.drawRect(sx + w / 2f - 1f, top + 12f, sx + w / 2f + 1f, bottom - 16f, paint)

        // Golden crystal chandelier
        paint.color = 0xFFFACC15.toInt()
        canvas.drawRect(sx + w / 2f - 1f, top + 4f, sx + w / 2f + 1f, top + 11f, paint)
        canvas.drawRect(sx + w / 2f - 10f, top + 10f, sx + w / 2f + 10f, top + 13f, paint)
        if (lit) {
            paint.color = 0x35FFF59D
            canvas.drawCircle(sx + w / 2f, top + 14f, 18f, paint)
        }

        // King bed on left
        drawBed(canvas, paint, sx + 6f, bottom, 42f, 0xFFF59E0B.toInt(), sleeping, lit)

        // Luxury leather lounge sofa + gold table
        paint.color = if (lit) 0xFF7C2D12.toInt() else 0xFF3E1C12.toInt()
        canvas.drawRect(sx + 74f, bottom - 15f, sx + 128f, bottom, paint)
        paint.color = 0xFFFACC15.toInt()
        canvas.drawRect(sx + 138f, bottom - 11f, sx + 162f, bottom - 8f, paint)
        canvas.drawRect(sx + 148f, bottom - 8f, sx + 152f, bottom, paint)

        // Grand piano / bar on far right
        if (w >= 210f) {
            paint.color = 0xFF0F172A.toInt()
            canvas.drawRect(sx + w - 46f, bottom - 20f, sx + w - 12f, bottom - 8f, paint)
            canvas.drawRect(sx + w - 44f, bottom - 8f, sx + w - 40f, bottom, paint)
            canvas.drawRect(sx + w - 18f, bottom - 8f, sx + w - 14f, bottom, paint)
            paint.color = 0xFFFFFFFF.toInt()
            canvas.drawRect(sx + w - 44f, bottom - 14f, sx + w - 22f, bottom - 11f, paint)
        }
    }

    private fun drawHotelRoom(
        canvas: Canvas, paint: Paint,
        sx: Float, top: Float, bottom: Float, w: Float,
        lit: Boolean, sleeping: Boolean, animTime: Float,
    ) {
        // Luxury curtains
        paint.color = if (lit) 0xFF991B1B.toInt() else 0xFF451218.toInt()
        canvas.drawRect(sx + 4f, top + 12f, sx + 12f, bottom - 4f, paint)
        canvas.drawRect(sx + w - 12f, top + 12f, sx + w - 4f, bottom - 4f, paint)

        // King hotel bed in center
        drawBed(canvas, paint, sx + 22f, bottom, 44f, 0xFFDC2626.toInt(), sleeping, lit)

        // Warm bedside lamps
        paint.color = if (lit) 0xFFFFF59D.toInt() else 0xFF475569.toInt()
        canvas.drawRect(sx + 72f, bottom - 16f, sx + 79f, bottom - 10f, paint)
        paint.color = 0xFF78350F.toInt()
        canvas.drawRect(sx + 70f, bottom - 10f, sx + 81f, bottom, paint)

        // Luggage rack & minibar
        if (w >= 120f) {
            paint.color = 0xFF92400E.toInt()
            canvas.drawRect(sx + w - 38f, bottom - 14f, sx + w - 18f, bottom, paint)
            paint.color = 0xFFFACC15.toInt()
            canvas.drawRect(sx + w - 34f, bottom - 20f, sx + w - 22f, bottom - 14f, paint)
        }
    }

    private fun drawBed(
        canvas: Canvas, paint: Paint,
        bx: Float, bottom: Float, bedW: Float,
        blanketColor: Int, sleeping: Boolean, lit: Boolean,
    ) {
        // Wooden frame & headboard
        paint.color = 0xFF784936.toInt()
        canvas.drawRect(bx, bottom - 15f, bx + 4f, bottom, paint)
        canvas.drawRect(bx, bottom - 9f, bx + bedW, bottom, paint)
        // White pillow
        paint.color = if (lit) 0xFFF8FAFC.toInt() else 0xFF94A3B8.toInt()
        canvas.drawRect(bx + 4f, bottom - 13f, bx + 13f, bottom - 9f, paint)
        // Sleeping resident's head peeking above the duvet when lights are off!
        if (sleeping) {
            paint.color = 0xFFF1C27D.toInt()
            canvas.drawRect(bx + 7f, bottom - 15f, bx + 13f, bottom - 10f, paint)
            paint.color = 0xFF3E2723.toInt()
            canvas.drawRect(bx + 6f, bottom - 15.5f, bx + 11f, bottom - 13f, paint)
        }
        // Duvet blanket
        paint.color = if (lit) blanketColor else darken(blanketColor, 0.45f)
        canvas.drawRect(bx + 12f, bottom - 13f, bx + bedW - 2f, bottom - 5f, paint)
    }

    // ------------------------------------------------------------------ OFFICES & FOOD

    private fun drawSmallOffice(
        canvas: Canvas, paint: Paint,
        sx: Float, top: Float, bottom: Float, w: Float, lit: Boolean,
    ) {
        val deskCount = max(1, (w / 44f).toInt())
        for (d in 0 until deskCount) {
            val dx = sx + 7f + d * 43f
            paint.color = 0xFF64748B.toInt()
            canvas.drawRect(dx, bottom - 11f, dx + 32f, bottom, paint)
            // Monitor
            paint.color = 0xFF1E293B.toInt()
            canvas.drawRect(dx + 6f, bottom - 21f, dx + 24f, bottom - 11f, paint)
            paint.color = if (lit) 0xFF38BDF8.toInt() else 0xFF0F172A.toInt()
            canvas.drawRect(dx + 8f, bottom - 19f, dx + 22f, bottom - 13f, paint)
            // Warm desk lamp
            paint.color = if (lit) 0xFFFDE047.toInt() else 0xFF475569.toInt()
            canvas.drawRect(dx + 25f, bottom - 18f, dx + 30f, bottom - 15f, paint)
            paint.color = 0xFF475569.toInt()
            canvas.drawRect(dx + 27f, bottom - 15f, dx + 28.5f, bottom - 11f, paint)
        }
    }

    private fun drawTechStartup(
        canvas: Canvas, paint: Paint,
        sx: Float, top: Float, bottom: Float, w: Float, lit: Boolean, animTime: Float,
    ) {
        // Whiteboard with colored sprint chart
        paint.color = 0xFFF8FAFC.toInt()
        canvas.drawRect(sx + 10f, top + 14f, sx + 48f, top + 28f, paint)
        paint.color = 0xFF3B82F6.toInt()
        canvas.drawRect(sx + 14f, top + 18f, sx + 28f, top + 20f, paint)
        paint.color = 0xFF22C55E.toInt()
        canvas.drawRect(sx + 14f, top + 22f, sx + 40f, top + 24f, paint)

        // Dual developer monitors
        drawSmallOffice(canvas, paint, sx + 46f, top, bottom, (w - 50f).coerceAtLeast(44f), lit)

        // Bright beanbag chair on left
        paint.color = if (lit) 0xFFEC4899.toInt() else 0xFF6B2142.toInt()
        canvas.drawRect(sx + 10f, bottom - 11f, sx + 28f, bottom, paint)
        canvas.drawRect(sx + 13f, bottom - 14f, sx + 25f, bottom - 10f, paint)
    }

    private fun drawCafe(
        canvas: Canvas, paint: Paint,
        sx: Float, top: Float, bottom: Float, w: Float, lit: Boolean, animTime: Float,
    ) {
        // Hanging chalkboard menu
        paint.color = 0xFF1F2937.toInt()
        canvas.drawRect(sx + 10f, top + 14f, sx + 42f, top + 24f, paint)
        paint.color = 0xFFFDE047.toInt()
        canvas.drawRect(sx + 14f, top + 17f, sx + 36f, top + 18.5f, paint)
        paint.color = 0xFFE2E8F0.toInt()
        canvas.drawRect(sx + 14f, top + 20.5f, sx + 30f, top + 22f, paint)

        // Wood counter + red espresso machine + pastry case
        paint.color = 0xFF7C4D34.toInt()
        canvas.drawRect(sx + 6f, bottom - 14f, sx + 50f, bottom, paint)
        paint.color = 0xFFDC2626.toInt()
        canvas.drawRect(sx + 10f, bottom - 23f, sx + 24f, bottom - 14f, paint)
        // Animated coffee steam when lit
        if (lit) {
            val puff = ((animTime * 6f) % 4f)
            paint.color = 0xAAFFFFFF.toInt()
            canvas.drawRect(sx + 15f, bottom - 26f - puff, sx + 18f, bottom - 24f - puff, paint)
        }
        // Glass pastry dome
        paint.color = 0xFFBAE6FD.toInt()
        canvas.drawRect(sx + 28f, bottom - 21f, sx + 44f, bottom - 14f, paint)
        paint.color = 0xFFF59E0B.toInt()
        canvas.drawRect(sx + 31f, bottom - 18f, sx + 41f, bottom - 15f, paint)

        // Cafe table & warm stools
        if (w >= 88f) {
            paint.color = 0xFFB45309.toInt()
            canvas.drawRect(sx + 58f, bottom - 11f, sx + 82f, bottom - 8f, paint)
            canvas.drawRect(sx + 68f, bottom - 8f, sx + 72f, bottom, paint)
            paint.color = 0xFF92400E.toInt()
            canvas.drawRect(sx + 54f, bottom - 8f, sx + 58f, bottom, paint)
            canvas.drawRect(sx + 82f, bottom - 8f, sx + 86f, bottom, paint)
        }
    }

    private fun drawBistro(
        canvas: Canvas, paint: Paint,
        sx: Float, top: Float, bottom: Float, w: Float, lit: Boolean, animTime: Float,
    ) {
        drawCafe(canvas, paint, sx, top, bottom, 92f, lit, animTime)
        if (w >= 134f) {
            // Red tablecloth dining table + flickering candle
            paint.color = 0xFFDC2626.toInt()
            canvas.drawRect(sx + 96f, bottom - 12f, sx + 128f, bottom - 6f, paint)
            paint.color = 0xFF78350F.toInt()
            canvas.drawRect(sx + 110f, bottom - 6f, sx + 114f, bottom, paint)
            if (lit) {
                paint.color = 0xFFFFF59D.toInt()
                canvas.drawRect(sx + 111f, bottom - 17f, sx + 113.5f, bottom - 12f, paint)
            }
        }
    }

    // ------------------------------------------------------------------ ALL 18 SUPPLY ROOMS

    private fun drawCrewRoom(canvas: Canvas, paint: Paint, sx: Float, top: Float, bottom: Float, w: Float) {
        paint.color = 0xFFB07D50.toInt()
        canvas.drawRect(sx + 8f, bottom - 28f, sx + 26f, bottom, paint)
        paint.color = 0xFFD93838.toInt()
        canvas.drawRect(sx + w * 0.42f, bottom - 11f, sx + w * 0.42f + 24f, bottom, paint)
        // Yellow hard hat on bench
        paint.color = 0xFFFACC15.toInt()
        canvas.drawRect(sx + w * 0.42f + 6f, bottom - 15f, sx + w * 0.42f + 16f, bottom - 11f, paint)
        // Yellow ladder
        paint.color = 0xFFFACC15.toInt()
        canvas.drawRect(sx + w - 32f, bottom - 26f, sx + w - 29f, bottom, paint)
        canvas.drawRect(sx + w - 20f, bottom - 26f, sx + w - 17f, bottom, paint)
        canvas.drawRect(sx + w - 31f, bottom - 18f, sx + w - 18f, bottom - 16f, paint)
        canvas.drawRect(sx + w - 31f, bottom - 10f, sx + w - 18f, bottom - 8f, paint)
    }

    private fun drawDieselGenerator(
        canvas: Canvas, paint: Paint, sx: Float, top: Float, bottom: Float, w: Float, lit: Boolean, animTime: Float,
    ) {
        val vib = if (lit) sin(animTime * 28f) * 0.6f else 0f
        paint.color = 0xFFE5B93C.toInt()
        canvas.drawRect(sx + 10f, bottom - 23f + vib, sx + w - 26f, bottom - 3f, paint)
        paint.color = 0xFF334155.toInt()
        canvas.drawRect(sx + 16f, bottom - 18f + vib, sx + 44f, bottom - 8f, paint)
        paint.color = if (lit) 0xFF4ADE80.toInt() else 0xFFEF4444.toInt()
        canvas.drawRect(sx + 48f, bottom - 19f, sx + 53f, bottom - 15f, paint)
        paint.color = 0xFF94A3B8.toInt()
        canvas.drawRect(sx + w - 22f, top + 14f, sx + w - 8f, bottom - 3f, paint)
        paint.color = 0xFFFFC107.toInt()
        canvas.drawRect(sx + 2f, bottom - 3f, sx + w - 2f, bottom, paint)
    }

    private fun drawWaterPump(
        canvas: Canvas, paint: Paint, sx: Float, top: Float, bottom: Float, w: Float, lit: Boolean, animTime: Float,
    ) {
        paint.color = 0xFF38BDF8.toInt()
        canvas.drawRect(sx + 12f, bottom - 26f, sx + 52f, bottom - 3f, paint)
        paint.color = 0xFFBAE6FD.toInt()
        canvas.drawRect(sx + 17f, bottom - 22f, sx + 25f, bottom - 7f, paint)
        paint.color = 0xFF64748B.toInt()
        canvas.drawRect(sx + 52f, bottom - 16f, sx + w - 10f, bottom - 11f, paint)
        if (lit) {
            val bubble = (animTime * 10f) % 10f
            paint.color = 0xFFFFFFFF.toInt()
            canvas.drawRect(sx + 34f, bottom - 10f - bubble, sx + 37f, bottom - 7f - bubble, paint)
        }
        paint.color = 0xFFFFC107.toInt()
        canvas.drawRect(sx + 2f, bottom - 3f, sx + w - 2f, bottom, paint)
    }

    private fun drawRecyclingPoint(canvas: Canvas, paint: Paint, sx: Float, top: Float, bottom: Float, w: Float) {
        val bins = intArrayOf(0xFF22C55E.toInt(), 0xFF3B82F6.toInt(), 0xFFFACC15.toInt())
        for (i in bins.indices) {
            val bx = sx + 12f + i * 32f
            paint.color = bins[i]
            canvas.drawRect(bx, bottom - 22f, bx + 22f, bottom - 2f, paint)
            paint.color = darken(bins[i], 0.25f)
            canvas.drawRect(bx - 2f, bottom - 25f, bx + 24f, bottom - 21f, paint)
            paint.color = 0xFFFFFFFF.toInt()
            canvas.drawRect(bx + 7f, bottom - 15f, bx + 15f, bottom - 9f, paint)
        }
    }

    private fun drawSecurityRoom(
        canvas: Canvas, paint: Paint, sx: Float, top: Float, bottom: Float, w: Float, lit: Boolean, animTime: Float,
    ) {
        // Wall of 4 glowing CCTV monitors
        for (m in 0..3) {
            val mx = sx + 10f + m * 31f
            paint.color = 0xFF1E293B.toInt()
            canvas.drawRect(mx, top + 14f, mx + 25f, top + 27f, paint)
            val pulse = if (lit) (if ((m + (animTime * 2f).toInt()) % 2 == 0) 0xFF34D399.toInt() else 0xFF10B981.toInt()) else 0xFF0F172A.toInt()
            paint.color = pulse
            canvas.drawRect(mx + 2f, top + 16f, mx + 23f, top + 25f, paint)
        }
        // Control console desk
        paint.color = 0xFF475569.toInt()
        canvas.drawRect(sx + 10f, bottom - 12f, sx + w - 10f, bottom, paint)
    }

    private fun drawServerRoom(
        canvas: Canvas, paint: Paint, sx: Float, top: Float, bottom: Float, w: Float,
        lit: Boolean, animTime: Float, isDataCenter: Boolean,
    ) {
        val racks = max(2, (w / 32f).toInt())
        for (r in 0 until racks) {
            val rx = sx + 8f + r * 32f
            paint.color = if (isDataCenter) 0xFF0C4A6E.toInt() else 0xFF1E293B.toInt()
            canvas.drawRect(rx, top + 12f, rx + 24f, bottom, paint)
            paint.color = 0xFF334155.toInt()
            for (row in 0..3) {
                val ry = top + 15f + row * 8f
                canvas.drawRect(rx + 2f, ry, rx + 22f, ry + 5f, paint)
                if (lit) {
                    val on = ((animTime * 5f).toInt() + r + row) % 3 != 0
                    paint.color = if (on) (if (isDataCenter) 0xFF38BDF8.toInt() else 0xFF4ADE80.toInt()) else 0xFFFACC15.toInt()
                    canvas.drawRect(rx + 4f, ry + 1.5f, rx + 7f, ry + 3.5f, paint)
                    paint.color = 0xFF334155.toInt()
                }
            }
        }
    }

    private fun drawUtilityNook(
        canvas: Canvas, paint: Paint, sx: Float, top: Float, bottom: Float, w: Float, lit: Boolean, animTime: Float,
    ) {
        paint.color = 0xFF64748B.toInt()
        canvas.drawRect(sx + 8f, bottom - 27f, sx + w - 8f, bottom - 2f, paint)
        paint.color = 0xFF1E293B.toInt()
        canvas.drawCircle(sx + w / 2f, bottom - 14.5f, 9.5f, paint)
        paint.color = 0xFF94A3B8.toInt()
        val rot = if (lit && sin(animTime * 16f) > 0f) 1f else 0f
        if (rot > 0.5f) {
            canvas.drawRect(sx + w / 2f - 7f, bottom - 16f, sx + w / 2f + 7f, bottom - 13f, paint)
            canvas.drawRect(sx + w / 2f - 1.5f, bottom - 21.5f, sx + w / 2f + 1.5f, bottom - 7.5f, paint)
        } else {
            canvas.drawRect(sx + w / 2f - 5f, bottom - 19.5f, sx + w / 2f + 5f, bottom - 9.5f, paint)
        }
    }

    private fun drawSubstation(
        canvas: Canvas, paint: Paint, sx: Float, top: Float, bottom: Float, w: Float, lit: Boolean, animTime: Float,
    ) {
        paint.color = 0xFF475569.toInt()
        canvas.drawRect(sx + 16f, bottom - 22f, sx + w - 16f, bottom - 2f, paint)
        // Twin ceramic transformer insulators
        paint.color = 0xFFCBD5E1.toInt()
        canvas.drawRect(sx + 32f, top + 12f, sx + 44f, bottom - 22f, paint)
        canvas.drawRect(sx + w - 44f, top + 12f, sx + w - 32f, bottom - 22f, paint)
        if (lit && sin(animTime * 14f) > 0f) {
            paint.color = 0xFFFACC15.toInt()
            canvas.drawRect(sx + 44f, top + 17f, sx + w - 44f, top + 20f, paint)
        }
    }

    private fun drawMetroStation(canvas: Canvas, paint: Paint, sx: Float, top: Float, bottom: Float, w: Float, lit: Boolean) {
        paint.color = 0xFF1E3A8A.toInt()
        canvas.drawRect(sx + 4f, top + 12f, sx + w - 4f, top + 19f, paint)
        paint.color = 0xFFFACC15.toInt()
        canvas.drawRect(sx + 4f, bottom - 4f, sx + w - 4f, bottom, paint)
        // Parked metro train car silhouettes + benches
        var x = sx + 22f
        while (x < sx + w - 70f) {
            paint.color = 0xFF3B82F6.toInt()
            canvas.drawRect(x, bottom - 26f, x + 58f, bottom - 5f, paint)
            paint.color = if (lit) 0xFFBAE6FD.toInt() else 0xFF1E293B.toInt()
            canvas.drawRect(x + 6f, bottom - 22f, x + 22f, bottom - 13f, paint)
            canvas.drawRect(x + 30f, bottom - 22f, x + 46f, bottom - 13f, paint)
            x += 92f
        }
    }

    private fun drawParking(canvas: Canvas, paint: Paint, sx: Float, top: Float, bottom: Float, w: Float, lit: Boolean) {
        paint.color = 0xFF334155.toInt()
        canvas.drawRect(sx + 2f, bottom - 16f, sx + w - 2f, bottom, paint)
        val cars = intArrayOf(0xFFEF4444.toInt(), 0xFF3B82F6.toInt(), 0xFFFACC15.toInt(), 0xFF22C55E.toInt())
        var cx = sx + 12f
        var idx = 0
        while (cx < sx + w - 46f) {
            paint.color = cars[idx % cars.size]
            canvas.drawRect(cx, bottom - 14f, cx + 36f, bottom - 4f, paint)
            canvas.drawRect(cx + 6f, bottom - 20f, cx + 28f, bottom - 14f, paint)
            paint.color = 0xFF0F172A.toInt()
            canvas.drawCircle(cx + 8f, bottom - 4f, 3.5f, paint)
            canvas.drawCircle(cx + 28f, bottom - 4f, 3.5f, paint)
            cx += 54f
            idx++
        }
    }

    private fun drawWaterPlant(canvas: Canvas, paint: Paint, sx: Float, top: Float, bottom: Float, w: Float, lit: Boolean) {
        paint.color = 0xFF0284C7.toInt()
        canvas.drawRect(sx + 12f, top + 16f, sx + 54f, bottom - 2f, paint)
        canvas.drawRect(sx + 68f, top + 16f, sx + 110f, bottom - 2f, paint)
        paint.color = 0xFF7DD3FC.toInt()
        canvas.drawRect(sx + 54f, bottom - 18f, sx + 68f, bottom - 12f, paint)
        canvas.drawRect(sx + 18f, top + 22f, sx + 48f, bottom - 8f, paint)
    }

    private fun drawMedicalCenter(
        canvas: Canvas, paint: Paint, sx: Float, top: Float, bottom: Float, w: Float, lit: Boolean, animTime: Float,
    ) {
        // Red medical cross emblem on back wall
        paint.color = 0xFFEF4444.toInt()
        val cx = sx + w * 0.5f
        canvas.drawRect(cx - 8f, top + 18f, cx + 8f, top + 23f, paint)
        canvas.drawRect(cx - 2.5f, top + 13f, cx + 2.5f, top + 28f, paint)
        // Hospital bed
        paint.color = 0xFFE2E8F0.toInt()
        canvas.drawRect(sx + 10f, bottom - 12f, sx + 48f, bottom - 4f, paint)
        paint.color = 0xFF38BDF8.toInt()
        canvas.drawRect(sx + 20f, bottom - 13f, sx + 46f, bottom - 7f, paint)
        // Heartbeat monitor on right
        paint.color = 0xFF1E293B.toInt()
        canvas.drawRect(sx + w - 34f, bottom - 22f, sx + w - 12f, bottom - 10f, paint)
        if (lit) {
            paint.color = 0xFF4ADE80.toInt()
            val yOff = sin(animTime * 8f) * 2f
            canvas.drawRect(sx + w - 31f, bottom - 16f + yOff, sx + w - 15f, bottom - 14.5f + yOff, paint)
        }
    }

    private fun drawGreenhouse(canvas: Canvas, paint: Paint, sx: Float, top: Float, bottom: Float, w: Float, lit: Boolean) {
        paint.color = if (lit) 0x55BAE6FD else 0x331E3A5F
        canvas.drawRect(sx + 6f, top + 10f, sx + w - 6f, bottom - 6f, paint)
        var px = sx + 14f
        while (px < sx + w - 18f) {
            drawPottedPlant(canvas, paint, px, bottom, lit)
            px += 26f
        }
    }

    private fun drawConcierge(canvas: Canvas, paint: Paint, sx: Float, top: Float, bottom: Float, w: Float, lit: Boolean) {
        // Marble reception desk
        paint.color = 0xFF78350F.toInt()
        canvas.drawRect(sx + 14f, bottom - 15f, sx + 74f, bottom, paint)
        paint.color = 0xFFFACC15.toInt()
        canvas.drawRect(sx + 14f, bottom - 16.5f, sx + 74f, bottom - 14f, paint)
        // Gold luggage trolley
        paint.color = 0xFFFACC15.toInt()
        canvas.drawRect(sx + w - 42f, bottom - 24f, sx + w - 16f, bottom - 22f, paint)
        canvas.drawRect(sx + w - 42f, bottom - 24f, sx + w - 40f, bottom - 4f, paint)
        canvas.drawRect(sx + w - 18f, bottom - 24f, sx + w - 16f, bottom - 4f, paint)
        paint.color = 0xFFDC2626.toInt()
        canvas.drawRect(sx + w - 37f, bottom - 16f, sx + w - 22f, bottom - 4f, paint)
    }

    private fun drawExcavation(
        canvas: Canvas, paint: Paint, sx: Float, top: Float, bottom: Float, w: Float, lit: Boolean, animTime: Float,
    ) {
        paint.color = 0xFF78350F.toInt()
        canvas.drawRect(sx + 6f, bottom - 16f, sx + 56f, bottom, paint)
        paint.color = 0xFFFACC15.toInt()
        canvas.drawRect(sx + 70f, bottom - 24f, sx + 116f, bottom - 6f, paint)
        paint.color = 0xFF94A3B8.toInt()
        val drillShift = if (lit) abs(sin(animTime * 18f)) * 3f else 0f
        canvas.drawRect(sx + 116f, bottom - 18f, sx + 140f + drillShift, bottom - 12f, paint)
    }

    private fun drawGeothermalPlant(
        canvas: Canvas, paint: Paint, sx: Float, top: Float, bottom: Float, w: Float, lit: Boolean, animTime: Float,
    ) {
        // Glowing magma trough
        paint.color = 0xFFEA580C.toInt()
        canvas.drawRect(sx + 16f, bottom - 8f, sx + w - 16f, bottom, paint)
        paint.color = 0xFFFACC15.toInt()
        canvas.drawRect(sx + 26f, bottom - 6f, sx + w - 26f, bottom - 2f, paint)
        // Steam turbine pipes
        paint.color = 0xFF94A3B8.toInt()
        canvas.drawRect(sx + 28f, top + 14f, sx + 42f, bottom - 8f, paint)
        canvas.drawRect(sx + w - 42f, top + 14f, sx + w - 28f, bottom - 8f, paint)
        if (lit) {
            val puff = (animTime * 10f) % 8f
            paint.color = 0xCCFFFFFF.toInt()
            canvas.drawCircle(sx + 35f, top + 14f - puff * 0.6f, 5f, paint)
            canvas.drawCircle(sx + w - 35f, top + 14f - puff * 0.6f, 5f, paint)
        }
    }

    private fun drawElevator(canvas: Canvas, paint: Paint, sx: Float, top: Float, bottom: Float, w: Float, lit: Boolean) {
        paint.color = 0xFF3B4354.toInt()
        canvas.drawRect(sx + 6f, top + 5f, sx + w - 6f, bottom, paint)
        paint.color = 0xFFCBD5E1.toInt()
        canvas.drawRect(sx + 9f, top + 12f, sx + w / 2f - 1f, bottom, paint)
        canvas.drawRect(sx + w / 2f + 1f, top + 12f, sx + w - 9f, bottom, paint)
        paint.color = if (lit) 0xFF4ADE80.toInt() else 0xFFE53935.toInt()
        canvas.drawRect(sx + w / 2f - 4f, top + 7f, sx + w / 2f + 4f, top + 10f, paint)
    }

    private fun drawDecorGarden(canvas: Canvas, paint: Paint, sx: Float, top: Float, bottom: Float, w: Float, lit: Boolean) {
        drawPottedPlant(canvas, paint, sx + w / 2f, bottom, lit)
        if (w >= 86f) {
            drawPottedPlant(canvas, paint, sx + 18f, bottom, lit)
            drawPottedPlant(canvas, paint, sx + w - 18f, bottom, lit)
        }
    }

    private fun drawPottedPlant(canvas: Canvas, paint: Paint, cx: Float, bottom: Float, lit: Boolean) {
        paint.color = 0xFFB45309.toInt()
        canvas.drawRect(cx - 5f, bottom - 8f, cx + 5f, bottom, paint)
        paint.color = if (lit) 0xFF22C55E.toInt() else 0xFF14532D.toInt()
        canvas.drawRect(cx - 8f, bottom - 19f, cx + 8f, bottom - 8f, paint)
        paint.color = if (lit) 0xFF4ADE80.toInt() else 0xFF166534.toInt()
        canvas.drawRect(cx - 5f, bottom - 24f, cx + 5f, bottom - 17f, paint)
    }

    private fun drawSleepingZzz(canvas: Canvas, labelPaint: Paint, x: Float, y: Float, animTime: Float) {
        val phase = (animTime * 0.9f) % 1f
        val y1 = y - phase * 12f
        val alpha1 = ((1f - phase) * 255).toInt().coerceIn(40, 255)
        labelPaint.color = withAlpha(0xFFBAE6FD.toInt(), alpha1)
        labelPaint.textSize = 7f
        canvas.drawText("z", x + sin(animTime * 3f) * 2f, y1, labelPaint)

        val phase2 = ((animTime * 0.9f) + 0.5f) % 1f
        val y2 = y - 4f - phase2 * 12f
        val alpha2 = ((1f - phase2) * 255).toInt().coerceIn(40, 255)
        labelPaint.color = withAlpha(0xFFE0F2FE.toInt(), alpha2)
        labelPaint.textSize = 8.5f
        canvas.drawText("Z", x + 5f + sin(animTime * 3f + 1.5f) * 2f, y2, labelPaint)
    }
}
