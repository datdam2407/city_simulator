package com.skytower.tycoon.engine

import android.graphics.Canvas
import android.graphics.Paint
import com.skytower.tycoon.simulation.Floor
import com.skytower.tycoon.simulation.WorldState
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.sin

/**
 * Modular pixel-art renderer for the tower's architectural shell elements:
 *  - Crisp white dashed vertical & horizontal expansion boundary frame (UI_and_entrance_from_train.jpg)
 *  - Right exterior Floor 1 Side Entrance door with striped awning, warm bulb, bushes & glowing streetlamp
 *  - Dedicated 2-bay Lift / Elevator Core shaft, rooftop machinery, silver cabin, green '+' extend icon, & yellow scaffolding
 *  - Full-width orange-red steel I-beam Floor / Basement construction zone with props & live countdown pill
 */
internal object TowerStructureRenderer {

    /** Draws tall vertical white dashed boundary lines along tower edges + horizontal next-floor skyline guide. */
    fun drawDashedExpansionBoundary(
        canvas: Canvas,
        paint: Paint,
        left: Float,
        right: Float,
        roofTop: Float,
        nightFactor: Float,
    ) {
        val alpha = (145 + nightFactor * 75).toInt().coerceIn(135, 225)
        paint.color = withAlpha(0xFFFFFFFF.toInt(), alpha)

        // Vertical dashed lines rising high above both left and right tower edges
        val topLimit = roofTop - 320f
        var y = roofTop - 6f
        while (y > topLimit) {
            val segTop = (y - 11f).coerceAtLeast(topLimit)
            canvas.drawRect(left - 2.5f, segTop, left - 0.5f, y, paint)
            canvas.drawRect(right + 0.5f, segTop, right + 2.5f, y, paint)
            y -= 20f
        }

        // Horizontal dashed floor ceiling line for the next buildable floor above the roof
        val nextFloorY = roofTop - TowerLayout.FLOOR_H + 6f
        var x = left
        while (x < right) {
            val segRight = (x + 11f).coerceAtMost(right)
            canvas.drawRect(x, nextFloorY, segRight, nextFloorY + 2f, paint)
            x += 20f
        }
    }

    /** Draws the Floor 1 right exterior side entrance door, striped awning, warm bulb, trees & glowing streetlamp. */
    fun drawGroundSideEntranceAndStreet(
        canvas: Canvas,
        paint: Paint,
        right: Float,
        nightFactor: Float,
    ) {
        val groundY = -8f
        val doorTop = groundY - 30f

        // Lush dark-green trees & bushes behind the sidewalk outside the side entrance
        val bushDark = lerpColor(0xFF2D6A4F.toInt(), 0xFF17352D.toInt(), nightFactor)
        val bushLight = lerpColor(0xFF40916C.toInt(), 0xFF214A3D.toInt(), nightFactor)
        paint.color = bushDark
        canvas.drawRect(right + 4f, groundY - 26f, right + 34f, groundY, paint)
        canvas.drawRect(right + 10f, groundY - 34f, right + 28f, groundY - 24f, paint)
        paint.color = bushLight
        canvas.drawRect(right + 8f, groundY - 28f, right + 24f, groundY - 12f, paint)

        // Blue steel exterior entrance door flush against the right side of Floor 1
        paint.color = lerpColor(0xFF3B669C.toInt(), 0xFF264573.toInt(), nightFactor)
        canvas.drawRect(right - 2f, doorTop, right + 5f, groundY, paint)
        paint.color = 0xFF93C5FD.toInt()
        canvas.drawRect(right + 2f, doorTop + 14f, right + 4f, doorTop + 19f, paint)

        // Striped salmon-pink & cream entrance awning protruding from right wall
        val awningY = doorTop - 4f
        paint.color = 0xFF334155.toInt()
        canvas.drawRect(right - 1f, awningY - 1f, right + 21f, awningY + 4f, paint)
        for (i in 0..4) {
            paint.color = if (i % 2 == 0) 0xFFF4A29E.toInt() else 0xFFFFF5EB.toInt()
            canvas.drawRect(right + i * 4f, awningY, right + i * 4f + 4f, awningY + 3.5f, paint)
        }

        // Tiny glowing porch bulb right underneath the awning
        if (nightFactor > 0.25f) {
            paint.color = withAlpha(0xFFFFF3B0.toInt(), (nightFactor * 75f).toInt())
            canvas.drawCircle(right + 10f, awningY + 7f, 11f, paint)
        }
        paint.color = if (nightFactor > 0.2f) 0xFFFFF59D.toInt() else 0xFFCBD5E1.toInt()
        canvas.drawRect(right + 9f, awningY + 4f, right + 11.5f, awningY + 6.5f, paint)

        // Pixel streetlamp standing on the sidewalk to the right of the bushes
        val lampX = right + 64f
        paint.color = 0xFF1E293B.toInt()
        canvas.drawRect(lampX - 4f, groundY - 4f, lampX + 4f, groundY, paint)
        canvas.drawRect(lampX - 1.5f, groundY - 44f, lampX + 1.5f, groundY - 4f, paint)
        canvas.drawRect(lampX - 5f, groundY - 48f, lampX + 5f, groundY - 43f, paint)
        if (nightFactor > 0.2f) {
            paint.color = withAlpha(0xFFFFD166.toInt(), (nightFactor * 80f).toInt())
            canvas.drawCircle(lampX, groundY - 40f, 16f, paint)
        }
        paint.color = if (nightFactor > 0.15f) 0xFFFFE066.toInt() else 0xFF94A3B8.toInt()
        canvas.drawRect(lampX - 3f, groundY - 43f, lampX + 3f, groundY - 38f, paint)
    }

    /** Draws rooftop lift motor housing directly above the Lift Core column (matching Lift_UI_and_VIP_guess.jpg). */
    fun drawRooftopLiftMachinery(canvas: Canvas, paint: Paint, roofTop: Float) {
        val lx = TowerLayout.liftLeft() + 6f
        // Yellow/dark caution base plate
        paint.color = 0xFFFACC15.toInt()
        canvas.drawRect(lx, roofTop - 2.5f, lx + 40f, roofTop, paint)
        // Left vent box
        paint.color = 0xFF64748B.toInt()
        canvas.drawRect(lx + 2f, roofTop - 10f, lx + 14f, roofTop - 2.5f, paint)
        paint.color = 0xFF334155.toInt()
        canvas.drawRect(lx + 4f, roofTop - 8f, lx + 12f, roofTop - 6.5f, paint)
        canvas.drawRect(lx + 4f, roofTop - 5.5f, lx + 12f, roofTop - 4f, paint)
        // Center motor unit
        paint.color = 0xFF475569.toInt()
        canvas.drawRect(lx + 16f, roofTop - 13f, lx + 27f, roofTop - 2.5f, paint)
        paint.color = 0xFF94A3B8.toInt()
        canvas.drawRect(lx + 18f, roofTop - 11f, lx + 25f, roofTop - 9.5f, paint)
        // Right exhaust unit
        paint.color = 0xFF64748B.toInt()
        canvas.drawRect(lx + 29f, roofTop - 9f, lx + 38f, roofTop - 2.5f, paint)
        paint.color = 0xFF1E293B.toInt()
        canvas.drawRect(lx + 31f, roofTop - 7f, lx + 36f, roofTop - 4.5f, paint)
    }

    /** Draws the left Stairwell + dedicated 2-bay Lift Core for a single floor. */
    fun drawStairAndLiftCore(
        canvas: Canvas,
        paint: Paint,
        labelPaint: Paint,
        floor: Floor,
        world: WorldState,
        top: Float,
        innerBottom: Float,
        nightFactor: Float,
        animTime: Float,
    ) {
        // 1. Stairwell Column (0 .. STAIR_W)
        paint.color = lerpColor(
            if (floor.isBasement) 0xFF343B4F.toInt() else 0xFF46526B.toInt(),
            0xFF20283B.toInt(),
            nightFactor * 0.45f,
        )
        canvas.drawRect(0f, top, TowerLayout.STAIR_W, innerBottom, paint)

        // Zigzag white staircase (or roof access ladder on top ready floor)
        val isTopReadyFloor = !floor.isConstructing && floor.index == world.floors.filter { !it.isConstructing }.maxOfOrNull { it.index }
        if (isTopReadyFloor) {
            // Vertical rooftop ladder + safety landing rail (matching Lift_UI_and_VIP_guess.jpg Floor 2!)
            paint.color = 0xFFE2E8F0.toInt()
            canvas.drawRect(7f, top + 6f, 9f, innerBottom, paint)
            canvas.drawRect(15f, top + 6f, 17f, innerBottom, paint)
            var ry = top + 11f
            while (ry < innerBottom - 4f) {
                canvas.drawRect(8f, ry, 16f, ry + 2f, paint)
                ry += 7f
            }
            // Landing railing
            canvas.drawRect(7f, innerBottom - 15f, 34f, innerBottom - 13f, paint)
            for (p in 0..3) {
                canvas.drawRect(10f + p * 7f, innerBottom - 15f, 12f + p * 7f, innerBottom, paint)
            }
        } else {
            paint.color = 0xFFE2E8F0.toInt()
            val dir = if (floor.index % 2 == 0) 1 else -1
            for (step in 0..6) {
                val t = step / 6f
                val sx = if (dir > 0) 5f + t * 28f else 33f - t * 28f
                val sy = innerBottom - (step + 1) * 6.4f
                canvas.drawRect(sx, sy, sx + 6.5f, sy + 2.4f, paint)
                paint.color = 0xFF94A3B8.toInt()
                canvas.drawRect(sx + 2.5f, sy - 6.5f, sx + 4f, sy, paint)
                paint.color = 0xFFE2E8F0.toInt()
            }
        }

        // Crisp cream floor label tag ('2', '1', 'B1', 'B2')
        paint.color = 0xFFF5F0D8.toInt()
        canvas.drawRect(3f, top + 4f, 19f, top + 14.5f, paint)
        labelPaint.color = 0xFF1E293B.toInt()
        labelPaint.textSize = 7.5f
        canvas.drawText(floor.label, 11f, top + 11.8f, labelPaint)

        // 2. Dedicated 2-Bay Lift Core Column (STAIR_W .. STAIR_W + LIFT_W)
        val liftL = TowerLayout.liftLeft()
        val liftMid = liftL + 38f
        val liftR = TowerLayout.slotsLeft()

        // Structural divider walls
        paint.color = 0xFF283044.toInt()
        canvas.drawRect(liftL, top, liftR, innerBottom, paint)

        // Primary Bay (left, width 38)
        paint.color = 0xFF2E384D.toInt()
        canvas.drawRect(liftL + 2f, top + 1f, liftMid - 1f, innerBottom, paint)
        // Secondary Express Bay (right, width 28)
        paint.color = 0xFF232B3D.toInt()
        canvas.drawRect(liftMid + 1f, top + 1f, liftR - 2f, innerBottom, paint)

        when {
            floor.isConstructing -> {
                // Yellow wooden scaffolding inside the lift bay while floor/basement is building (UI_processing_upgrade.jpg!)
                drawLiftYellowScaffolding(canvas, paint, liftL + 5f, top + 5f, liftMid - 5f, innerBottom)
            }
            floor.hasLift -> {
                // Vertical steel guide cables + tiny amber/green floor call arrows
                paint.color = 0xFF52607A.toInt()
                canvas.drawRect(liftL + 11f, top + 1f, liftL + 12.5f, innerBottom, paint)
                canvas.drawRect(liftMid - 12.5f, top + 1f, liftMid - 11f, innerBottom, paint)
                paint.color = 0xFFF59E0B.toInt()
                canvas.drawRect(liftL + 15f, top + 4f, liftL + 18f, top + 7f, paint)
                paint.color = 0xFF4ADE80.toInt()
                canvas.drawRect(liftL + 20f, top + 4f, liftL + 23f, top + 7f, paint)
            }
            else -> {
                // Unextended lift floor -> vibrant pulsing green '+' icon (matching B2 in Lift_UI_and_VIP_guess.jpg!)
                val cx = TowerLayout.liftCenterX()
                val cy = top + (innerBottom - top) * 0.56f
                val pulse = (210 + 45 * sin(animTime * 5f)).toInt().coerceIn(180, 255)
                paint.color = 0xFF14532D.toInt()
                canvas.drawRect(cx - 8f, cy - 2f, cx + 8f, cy + 4f, paint)
                canvas.drawRect(cx - 2.5f, cy - 7.5f, cx + 2.5f, cy + 9.5f, paint)
                paint.color = withAlpha(0xFF4ADE80.toInt(), pulse)
                canvas.drawRect(cx - 7.5f, cy - 2.5f, cx + 7.5f, cy + 2.5f, paint)
                canvas.drawRect(cx - 2.5f, cy - 7.5f, cx + 2.5f, cy + 7.5f, paint)
                // Small cable stub at top
                paint.color = 0xFFF59E0B.toInt()
                canvas.drawRect(cx - 6f, top + 4f, cx - 2f, top + 7f, paint)
            }
        }
    }

    private fun drawLiftYellowScaffolding(
        canvas: Canvas,
        paint: Paint,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
    ) {
        paint.color = 0xFFEAB308.toInt()
        // Vertical poles
        canvas.drawRect(left, top, left + 3f, bottom, paint)
        canvas.drawRect(right - 3f, top, right, bottom, paint)
        // Horizontal planks
        canvas.drawRect(left, top + 4f, right, top + 7f, paint)
        canvas.drawRect(left, top + 20f, right, top + 23f, paint)
        canvas.drawRect(left, bottom - 6f, right, bottom - 3f, paint)
        // Diagonal cross braces
        paint.color = 0xFFCA8A04.toInt()
        canvas.drawRect(left + 5f, top + 9f, left + 11f, top + 12f, paint)
        canvas.drawRect(left + 11f, top + 14f, left + 17f, top + 17f, paint)
        canvas.drawRect(left + 17f, top + 25f, left + 23f, top + 28f, paint)
        // Small toolbox/sack at base
        paint.color = 0xFFCBD5E1.toInt()
        canvas.drawRect(left + 7f, bottom - 11f, right - 7f, bottom - 6f, paint)
    }

    /** Draws the sleek silver double-door elevator cabin synced directly with [ElevatorSystem]. */
    fun drawCoreLiftCabin(
        canvas: Canvas,
        paint: Paint,
        world: WorldState,
        elevatorCabinWalkY: Float,
        doorsOpen: Boolean,
    ) {
        var maxF = Int.MIN_VALUE
        var minF = Int.MAX_VALUE
        for (f in world.floors) {
            if (!f.isConstructing && f.hasLift) {
                if (f.index > maxF) maxF = f.index
                if (f.index < minF) minF = f.index
            }
        }
        if (maxF == Int.MIN_VALUE) return

        val cx = TowerLayout.liftCenterX()
        val cabW = 30f
        val cabH = 36f
        val cabL = cx - cabW / 2f
        val cabR = cx + cabW / 2f

        val minY = TowerLayout.floorTop(maxF) + 7f
        val maxY = TowerLayout.floorBottom(minF) - TowerLayout.SLAB - cabH
        val cy = (elevatorCabinWalkY - cabH).coerceIn(minY, maxY.coerceAtLeast(minY))

        // Suspension cables from top shaft down to cabin roof
        paint.color = 0xFF94A3B8.toInt()
        canvas.drawRect(cx - 5f, TowerLayout.floorTop(maxF) + 2f, cx - 3.5f, cy, paint)
        canvas.drawRect(cx + 3.5f, TowerLayout.floorTop(maxF) + 2f, cx + 5f, cy, paint)

        // Bright silver metallic lift cabin frame
        paint.color = 0xFF94A3B8.toInt()
        canvas.drawRect(cabL - 1f, cy - 1f, cabR + 1f, cy + cabH + 1f, paint)
        paint.color = 0xFFE2E8F0.toInt()
        canvas.drawRect(cabL, cy, cabR, cy + cabH, paint)
        // Top header bar
        paint.color = 0xFFCBD5E1.toInt()
        canvas.drawRect(cabL + 1f, cy + 1f, cabR - 1f, cy + 6f, paint)

        // Warm lit cabin interior visible behind doors when doors open for boarding/alighting
        paint.color = if (doorsOpen) 0xFFFEF3C7.toInt() else 0xFF475569.toInt()
        canvas.drawRect(cabL + 3f, cy + 7f, cabR - 3f, cy + cabH - 2f, paint)

        // Double sliding steel doors (retract cleanly toward edges when doorsOpen)
        val doorGap = if (doorsOpen) 8f else 0.8f
        paint.color = 0xFFD6E0EC.toInt()
        canvas.drawRect(cabL + 3f, cy + 7f, (cx - doorGap).coerceAtLeast(cabL + 4f), cy + cabH - 2f, paint)
        canvas.drawRect((cx + doorGap).coerceAtMost(cabR - 4f), cy + 7f, cabR - 3f, cy + cabH - 2f, paint)

        if (!doorsOpen) {
            paint.color = 0xFF64748B.toInt()
            canvas.drawRect(cx - 0.8f, cy + 7f, cx + 0.8f, cy + cabH - 2f, paint)
            paint.color = 0xFFFFFFFF.toInt()
            canvas.drawRect(cx - 7f, cy + 16f, cx - 4f, cy + 18f, paint)
            canvas.drawRect(cx + 4f, cy + 16f, cx + 7f, cy + 18f, paint)
        }
    }

    /**
     * Draws a full-width steel I-beam Floor / Basement construction zone with crates, lumber,
     * wheelbarrows, cones, bricks, an active pixel builder, and a centered countdown pill!
     * Matches UI_processing_upgrade_093fc065.jpg & UI_Upgrade_6a6d1820.jpg!
     */
    fun drawConstructingFloorZone(
        canvas: Canvas,
        paint: Paint,
        labelPaint: Paint,
        floor: Floor,
        top: Float,
        innerBottom: Float,
        animTime: Float,
        now: Long,
    ) {
        val slots = floor.slots.size
        val startX = TowerLayout.slotsLeft()
        val totalW = slots * TowerLayout.SLOT_W
        val endX = startX + totalW

        // Dark excavated / open-air backdrop
        paint.color = if (floor.isBasement) 0xFF3E3538.toInt() else 0x55202A40
        canvas.drawRect(startX, top + 1f, endX, innerBottom, paint)

        // Iconic orange-red top I-beam girder running across all 13 cells
        paint.color = 0xFFC85A38.toInt()
        canvas.drawRect(startX, top + 2f, endX, top + 6f, paint)
        paint.color = 0xFFE07A5F.toInt()
        canvas.drawRect(startX, top + 2f, endX, top + 3.5f, paint)

        // Vertical orange-red steel girders & diagonal tension wires every cell
        for (c in 0..slots) {
            val gx = startX + c * TowerLayout.SLOT_W
            paint.color = 0xFFC85A38.toInt()
            canvas.drawRect(gx - 1.5f, top + 2f, gx + 2.5f, innerBottom, paint)
            if (c < slots) {
                // Subtle diagonal bracing line across bay
                paint.color = 0x66C85A38
                for (step in 0..5) {
                    val bx = gx + 6f + step * 6.5f
                    val by = top + 8f + step * 6.5f
                    canvas.drawRect(bx, by, bx + 4f, by + 2f, paint)
                }
                drawConstructionBayProps(canvas, paint, gx + 4f, innerBottom, c)
            }
        }

        // Animated hard-hat builder patrolling & working inside the construction zone
        val walkSpan = (5 * TowerLayout.SLOT_W)
        val bx = startX + 32f + ((sin(animTime * 0.8f) + 1f) * 0.5f) * walkSpan
        val bob = kotlin.math.abs(sin(animTime * 9f)) * 1.5f
        paint.color = 0xFF2B4C7E.toInt()
        canvas.drawRect(bx - 3f, innerBottom - 6f, bx + 3f, innerBottom, paint)
        paint.color = 0xFF4ADE80.toInt()
        canvas.drawRect(bx - 3.5f, innerBottom - 13f - bob, bx + 3.5f, innerBottom - 6f - bob, paint)
        paint.color = 0xFFF1C27D.toInt()
        canvas.drawRect(bx - 3f, innerBottom - 18f - bob, bx + 3f, innerBottom - 13f - bob, paint)
        paint.color = 0xFFFFD60A.toInt()
        canvas.drawRect(bx - 4f, innerBottom - 21f - bob, bx + 4f, innerBottom - 17.5f - bob, paint)

        // Centered dark translucent countdown pill (`🕒 0:24`) matching UI_Upgrade.jpg!
        val remSec = ceil(max(0L, floor.constructionEndsAt - now) / 1000.0).toInt()
        val mm = remSec / 60
        val ss = remSec % 60
        val timeText = String.format("%d:%02d", mm, ss)
        val pillCx = startX + 2.5f * TowerLayout.SLOT_W
        val pillCy = top + (innerBottom - top) * 0.32f

        paint.color = 0xDD111827.toInt()
        canvas.drawRect(pillCx - 22f, pillCy - 7.5f, pillCx + 22f, pillCy + 7.5f, paint)
        paint.color = 0xFF64748B.toInt()
        canvas.drawCircle(pillCx - 13f, pillCy, 4f, paint)
        paint.color = 0xFF111827.toInt()
        canvas.drawCircle(pillCx - 13f, pillCy, 2.5f, paint)
        paint.color = 0xFFFFFFFF.toInt()
        canvas.drawRect(pillCx - 13.5f, pillCy - 2f, pillCx - 12.5f, pillCy + 0.5f, paint)
        labelPaint.color = 0xFFFFFFFF.toInt()
        labelPaint.textSize = 7.5f
        canvas.drawText(timeText, pillCx + 5f, pillCy + 2.8f, labelPaint)
    }

    private fun drawConstructionBayProps(canvas: Canvas, paint: Paint, x: Float, bottom: Float, bayIndex: Int) {
        when (bayIndex % 5) {
            0 -> {
                // Red toolbox + green wheelbarrow
                paint.color = 0xFFDC2626.toInt()
                canvas.drawRect(x + 2f, bottom - 8f, x + 15f, bottom, paint)
                paint.color = 0xFF22C55E.toInt()
                canvas.drawRect(x + 22f, bottom - 10f, x + 36f, bottom - 4f, paint)
                paint.color = 0xFF1E293B.toInt()
                canvas.drawCircle(x + 34f, bottom - 2.5f, 2.5f, paint)
            }
            1 -> {
                // Leaning lumber planks + wooden crate
                paint.color = 0xFFD9B382.toInt()
                canvas.drawRect(x + 4f, bottom - 22f, x + 8f, bottom, paint)
                canvas.drawRect(x + 9f, bottom - 20f, x + 13f, bottom, paint)
                paint.color = 0xFFE6BE8A.toInt()
                canvas.drawRect(x + 20f, bottom - 14f, x + 36f, bottom, paint)
                paint.color = 0xFFB08454.toInt()
                canvas.drawRect(x + 22f, bottom - 12f, x + 34f, bottom - 2f, paint)
            }
            2 -> {
                // Stacked cardboard/wood boxes + orange traffic cone
                paint.color = 0xFFE6BE8A.toInt()
                canvas.drawRect(x + 3f, bottom - 12f, x + 17f, bottom, paint)
                canvas.drawRect(x + 7f, bottom - 20f, x + 16f, bottom - 12f, paint)
                paint.color = 0xFFF97316.toInt()
                canvas.drawRect(x + 26f, bottom - 11f, x + 32f, bottom, paint)
                paint.color = 0xFFFFFFFF.toInt()
                canvas.drawRect(x + 27f, bottom - 7f, x + 31f, bottom - 5f, paint)
            }
            3 -> {
                // Stack of red bricks + wooden crate
                paint.color = 0xFFDC6843.toInt()
                canvas.drawRect(x + 4f, bottom - 10f, x + 22f, bottom, paint)
                paint.color = 0xFFFCA5A5.toInt()
                canvas.drawRect(x + 4f, bottom - 6f, x + 22f, bottom - 5f, paint)
                paint.color = 0xFF22C55E.toInt()
                canvas.drawRect(x + 26f, bottom - 9f, x + 38f, bottom - 4f, paint)
            }
            else -> {
                // Wooden sawhorse & brick pallet
                paint.color = 0xFFC68B59.toInt()
                canvas.drawRect(x + 6f, bottom - 12f, x + 28f, bottom - 9f, paint)
                canvas.drawRect(x + 8f, bottom - 9f, x + 11f, bottom, paint)
                canvas.drawRect(x + 23f, bottom - 9f, x + 26f, bottom, paint)
                paint.color = 0xFFCBD5E1.toInt()
                canvas.drawRect(x + 30f, bottom - 8f, x + 39f, bottom, paint)
            }
        }
    }

    /**
     * Draws the tall yellow pixel-art lattice Tower Crane (`#FACC15` / `#CA8A04`) mounted beside
     * the right side of the skyscraper in the live game world, extending upward dynamically as
     * floors are added and swinging its suspended terracotta steel beam / pallet via [crane].
     */
    fun drawYellowTowerCrane(
        canvas: Canvas,
        paint: Paint,
        buildingLeft: Float,
        buildingRight: Float,
        crane: com.skytower.tycoon.engine.construction.TowerCraneController,
        nightFactor: Float,
    ) {
        val groundY = -8f
        val mastLeft = buildingRight + 22f
        val mastW = 16f
        val mastRight = mastLeft + mastW
        val mastCx = mastLeft + mastW * 0.5f
        val mastTopY = groundY - crane.mastTopFloor * TowerLayout.FLOOR_H

        val yellowMain = lerpColor(0xFFFACC15.toInt(), 0xFFD4A017.toInt(), nightFactor * 0.45f)
        val yellowHi = lerpColor(0xFFFEF08A.toInt(), 0xFFEAB308.toInt(), nightFactor * 0.45f)
        val yellowShade = lerpColor(0xFFCA8A04.toInt(), 0xFF926008.toInt(), nightFactor * 0.45f)
        val darkSteel = 0xFF1E293B.toInt()
        val cableColor = 0xFF334155.toInt()

        // Concrete base pad on the sidewalk
        paint.color = 0xFF64748B.toInt()
        canvas.drawRect(mastLeft - 6f, groundY - 7f, mastRight + 6f, groundY, paint)
        paint.color = 0xFF94A3B8.toInt()
        canvas.drawRect(mastLeft - 6f, groundY - 7f, mastRight + 6f, groundY - 5f, paint)

        // Vertical lattice mast bays rising dynamically
        var y = groundY - 7f
        val segH = 16f
        var flip = false
        paint.strokeWidth = 2.2f
        while (y > mastTopY) {
            val topSeg = (y - segH).coerceAtLeast(mastTopY)
            paint.color = yellowShade
            if (flip) {
                canvas.drawLine(mastLeft + 2f, y, mastRight - 2f, topSeg, paint)
            } else {
                canvas.drawLine(mastRight - 2f, y, mastLeft + 2f, topSeg, paint)
            }
            paint.color = yellowMain
            canvas.drawRect(mastLeft, topSeg, mastRight, topSeg + 2.2f, paint)
            y = topSeg
            flip = !flip
        }

        // Main vertical mast chords
        paint.color = yellowMain
        canvas.drawRect(mastLeft, mastTopY, mastLeft + 3f, groundY - 7f, paint)
        paint.color = yellowHi
        canvas.drawRect(mastLeft, mastTopY, mastLeft + 1.2f, groundY - 7f, paint)
        paint.color = yellowShade
        canvas.drawRect(mastRight - 3f, mastTopY, mastRight, groundY - 7f, paint)

        // Horizontal lattice jib arm spanning across the top of the skyscraper
        val jibH = 13f
        val jibTop = mastTopY - jibH * 0.5f
        val jibBot = jibTop + jibH
        val jibLeft = buildingLeft + 18f
        val counterRight = mastRight + 52f

        // Peaked cathead + steel tension tie-rods
        val apexY = jibTop - 28f
        paint.strokeWidth = 2.6f
        paint.color = yellowMain
        canvas.drawLine(mastLeft + 1f, jibTop, mastCx, apexY, paint)
        paint.color = yellowShade
        canvas.drawLine(mastRight - 1f, jibTop, mastCx, apexY, paint)
        paint.strokeWidth = 1.6f
        paint.color = cableColor
        canvas.drawLine(mastCx, apexY, jibLeft + (mastLeft - jibLeft) * 0.35f, jibTop, paint)
        canvas.drawLine(mastCx, apexY, counterRight - 6f, jibTop, paint)

        // Jib lattice diagonal web
        paint.strokeWidth = 2f
        var jx = jibLeft
        var jFlip = false
        while (jx < counterRight - 4f) {
            val jNext = (jx + 15f).coerceAtMost(counterRight)
            paint.color = yellowShade
            if (jFlip) {
                canvas.drawLine(jx, jibBot - 1f, jNext, jibTop + 1f, paint)
            } else {
                canvas.drawLine(jx, jibTop + 1f, jNext, jibBot - 1f, paint)
            }
            jx = jNext
            jFlip = !jFlip
        }

        // Top & bottom jib chords
        paint.color = yellowMain
        canvas.drawRect(jibLeft, jibTop, counterRight, jibTop + 2.8f, paint)
        paint.color = yellowHi
        canvas.drawRect(jibLeft, jibTop, counterRight, jibTop + 1.2f, paint)
        paint.color = yellowShade
        canvas.drawRect(jibLeft, jibBot - 2.6f, counterRight, jibBot, paint)

        // Counterweight blocks on counter-jib
        paint.color = 0xFF64748B.toInt()
        canvas.drawRect(counterRight - 22f, jibTop - 4f, counterRight - 2f, jibBot + 5f, paint)
        paint.color = 0xFF94A3B8.toInt()
        canvas.drawRect(counterRight - 22f, jibTop - 4f, counterRight - 2f, jibTop - 1f, paint)

        // Operator cabin on front of mast
        paint.color = yellowMain
        canvas.drawRect(mastLeft - 14f, jibBot, mastLeft + 4f, jibBot + 15f, paint)
        paint.color = darkSteel
        canvas.drawRect(mastLeft - 12f, jibBot + 3f, mastLeft - 2f, jibBot + 10f, paint)
        paint.color = 0xFF38BDF8.toInt()
        canvas.drawRect(mastLeft - 11f, jibBot + 4f, mastLeft - 3f, jibBot + 9f, paint)

        // Trolley gliding horizontally along the jib
        val spanStart = mastLeft - 14f
        val spanEnd = jibLeft + 18f
        val trolleyX = spanStart + (spanEnd - spanStart) * crane.trolleyNormX
        paint.color = darkSteel
        canvas.drawRect(trolleyX - 8f, jibBot - 1f, trolleyX + 8f, jibBot + 5f, paint)
        paint.color = yellowMain
        canvas.drawRect(trolleyX - 5f, jibBot + 1f, trolleyX + 5f, jibBot + 4f, paint)

        // Swaying steel cable + hook + suspended terracotta-red steel beam or brick pallet
        val cableStartY = jibBot + 5f
        val cableLen = (TowerLayout.FLOOR_H * 1.15f) * crane.cableDropNorm
        val angle = crane.pendulumAngleRad
        val hookX = trolleyX + sin(angle) * cableLen
        val hookY = cableStartY + kotlin.math.cos(angle) * cableLen

        paint.color = cableColor
        paint.strokeWidth = 1.6f
        canvas.drawLine(trolleyX - 1.5f, cableStartY, hookX - 1f, hookY, paint)
        canvas.drawLine(trolleyX + 1.5f, cableStartY, hookX + 1f, hookY, paint)

        // Pulley block & hook
        paint.color = yellowMain
        canvas.drawRect(hookX - 3.5f, hookY - 2f, hookX + 3.5f, hookY + 3.5f, paint)
        paint.color = darkSteel
        canvas.drawRect(hookX - 1.5f, hookY + 3.5f, hookX + 1.5f, hookY + 7f, paint)

        // Suspended red steel beam or brick pallet when carrying a load
        if (crane.carryingLoad && crane.loadAlpha > 0.05f) {
            val a = (crane.loadAlpha * 255f).toInt().coerceIn(0, 255)
            val loadY = hookY + 13f
            paint.color = withAlpha(cableColor, a)
            canvas.drawLine(hookX, hookY + 6f, hookX - 14f, loadY, paint)
            canvas.drawLine(hookX, hookY + 6f, hookX + 14f, loadY, paint)

            if (crane.currentLoadType == com.skytower.tycoon.engine.construction.TowerCraneController.LOAD_RED_STEEL_BEAM) {
                paint.color = withAlpha(0xFFC85032.toInt(), a)
                canvas.drawRect(hookX - 20f, loadY, hookX + 20f, loadY + 6f, paint)
                paint.color = withAlpha(0xFFE06D4F.toInt(), a)
                canvas.drawRect(hookX - 20f, loadY, hookX + 20f, loadY + 2f, paint)
            } else {
                paint.color = withAlpha(0xFFC85032.toInt(), a)
                canvas.drawRect(hookX - 12f, loadY, hookX + 12f, loadY + 8f, paint)
                paint.color = withAlpha(0xFFE6BE8A.toInt(), a)
                canvas.drawRect(hookX - 14f, loadY + 8f, hookX + 14f, loadY + 11f, paint)
            }
        }
    }
}
