package com.skytower.tycoon.engine

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import com.skytower.tycoon.simulation.Floor
import com.skytower.tycoon.simulation.GameConfig
import com.skytower.tycoon.simulation.Room
import com.skytower.tycoon.simulation.RoomCategory
import com.skytower.tycoon.simulation.RoomStatus
import com.skytower.tycoon.simulation.RoomType
import com.skytower.tycoon.simulation.TowerQueries
import com.skytower.tycoon.simulation.WorldState
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.sin

/**
 * Pixel-art renderer for the 13-cell wide vertical skyscraper:
 * - Renders individual numbered square cells (1..13) on empty spans
 * - Renders multi-block rooms with rich interiors (via RoomInteriorRenderer),
 *   top-left green upgrade button (for any room below max level),
 *   and top-right income (+coin) & resident count (👥 N) badges
 * - Drives organic per-room light ON / light OFF sleeping states based on citizen rest cycle
 */
class TowerRenderer(
    private val transitSprites: TransitSprites? = null,
) {

    private val paint = pixelPaint()
    private val bitmapPaint = pixelPaint()
    private val conePaint = pixelPaint()
    private val trainDst = RectF()
    private val coneDst = RectF()
    private val sparkSrc = Rect()
    private val sparkDst = RectF()

    private val labelPaint = Paint().apply {
        isAntiAlias = true
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
        textSize = 8f
    }

    private var animTime = 0f
    private var lastDt = 0.016f
    private val liveCrane = com.skytower.tycoon.engine.construction.TowerCraneController(initialCompletedFloors = 3)
    private val liveVipController = com.skytower.tycoon.engine.vip.VipSystemController(startInCooldown = false).apply {
        towerLeftNorm = 0.08f
        towerRightNorm = 0.66f
        lobbyDoorNorm = 0.64f
        carParkNorm = 0.80f
        carOffscreenRightNorm = 1.28f
    }
    private val liveVipRenderer = com.skytower.tycoon.engine.vip.VipPixelRenderer()

    // Reusable buffers for zero-allocation Decor buff aura calculation during placement preview
    private val reusablePlacedRooms = ArrayList<com.skytower.tycoon.engine.decor.PlacedRoom>(32)
    private val reusableAffectedRooms = ArrayList<com.skytower.tycoon.engine.decor.PlacedRoom>(12)
    private val auraPillRect = RectF()
    private val auraBorderPaint = Paint().apply {
        isAntiAlias = false
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }

    // Multi-livery underground metro cycle (cycles RED -> BLACK -> YELLOW -> BROWN on each departure)
    private var metroPhase = 0 // 0=APPROACHING, 1=BRAKING, 2=DOORS_OPEN, 3=DEPARTING
    private var metroLiveryIndex = 0
    private var trainX = -520f
    private var trainSpeed = 240f
    private var metroHoldTimer = 0f
    private var brakeSparkFrame = 0
    private var sparkTimer = 0f
    private val metroStopX = 118f // Aligns 4-car consist (396px wide at 2x) nicely centered under the tower

    fun update(dt: Float) {
        val safeDt = dt.coerceIn(0f, 0.05f)
        lastDt = safeDt
        animTime += safeDt
        liveVipController.update(safeDt)

        when (metroPhase) {
            0 -> { // APPROACHING
                trainSpeed = 245f
                trainX += trainSpeed * safeDt
                if (trainX >= metroStopX - 130f) {
                    metroPhase = 1
                }
            }
            1 -> { // BRAKING with wheel sparks
                val dist = metroStopX - trainX
                trainSpeed = (dist * 2.4f).coerceAtLeast(22f)
                trainX += trainSpeed * safeDt
                sparkTimer += safeDt
                if (sparkTimer >= 0.06f) {
                    sparkTimer = 0f
                    brakeSparkFrame = (brakeSparkFrame + 1) and 3
                }
                if (trainX >= metroStopX) {
                    trainX = metroStopX
                    trainSpeed = 0f
                    metroPhase = 2
                    metroHoldTimer = 0f
                }
            }
            2 -> { // DOORS OPEN at platform
                metroHoldTimer += safeDt
                if (metroHoldTimer >= 2.6f) {
                    metroPhase = 3
                    trainSpeed = 16f
                }
            }
            else -> { // DEPARTING
                trainSpeed = (trainSpeed + 185f * safeDt).coerceAtMost(310f)
                trainX += trainSpeed * safeDt
                if (trainX > 1180f) {
                    trainX = -620f
                    metroPhase = 0
                    metroLiveryIndex = (metroLiveryIndex + 1) % MetroLivery.entries.size
                }
            }
        }
    }

    fun hitTestAndClaimVip(
        worldX: Float,
        worldY: Float,
        slotsPerFloor: Int,
        towerIncomePerMin: Double,
    ): com.skytower.tycoon.engine.vip.VipRewardEvent? {
        val left = TowerLayout.buildingLeft()
        val right = TowerLayout.buildingRight(slotsPerFloor)
        liveVipController.towerIncomePerMin = towerIncomePerMin.coerceAtLeast(400.0)
        return liveVipController.onWorldTap(
            worldX = worldX,
            worldY = worldY,
            towerLeftPx = left,
            towerWidthPx = right - left,
            streetYPx = -8f,
            floorHeightPx = TowerLayout.FLOOR_H,
            minHitRadiusWorldPx = 28f,
        )
    }

    fun draw(
        canvas: Canvas,
        world: WorldState,
        config: GameConfig,
        placementTypeId: String?,
        placementPreview: PlacementPreview?,
        inspectedRoomId: Long?,
        nightFactor: Float,
        clockText: String,
        now: Long,
        elevatorCabinY: Float = TowerLayout.floorWalkY(0),
        elevatorDoorsOpen: Boolean = true,
    ) {
        val slots = world.slotsPerFloor
        val left = TowerLayout.buildingLeft()
        val right = TowerLayout.buildingRight(slots)
        val subwayTop = TowerLayout.subwayTop(world)
        val subwayBottom = TowerLayout.subwayBottom(world)

        // Update tall yellow Tower Crane state from live world floors (zero allocations)
        var maxReadyAbove = 0
        var activeBuildAbove = -1
        for (f in world.floors) {
            if (!f.isBasement) {
                val floorNum = f.index + 1
                if (f.isConstructing) {
                    if (floorNum > activeBuildAbove) activeBuildAbove = floorNum
                } else if (floorNum > maxReadyAbove) {
                    maxReadyAbove = floorNum
                }
            }
        }
        val cranePhase = if (activeBuildAbove > 0) {
            com.skytower.tycoon.engine.construction.FloorConstructionPhase.BUILDING
        } else {
            com.skytower.tycoon.engine.construction.FloorConstructionPhase.IDLE
        }
        liveCrane.update(
            dt = lastDt,
            phase = cranePhase,
            completedFloors = maxReadyAbove.coerceAtLeast(1),
            activeFloorNumber = if (activeBuildAbove > 0) activeBuildAbove else maxReadyAbove + 1,
        )

        // 1. Underground earth, foundation columns & street
        drawUndergroundAndStreet(canvas, left, right, world, subwayTop, subwayBottom, nightFactor)

        // 2. Subway tunnel and moving multi-livery pixel metro train
        drawSubway(canvas, subwayTop, subwayBottom, nightFactor)

        // 3. Tall animated yellow Tower Crane rising beside the skyscraper
        TowerStructureRenderer.drawYellowTowerCrane(
            canvas = canvas,
            paint = paint,
            buildingLeft = left,
            buildingRight = right,
            crane = liveCrane,
            nightFactor = nightFactor,
        )

        // 4. Tower outer structural frame
        val roofTop = TowerLayout.roofTop(world)
        val towerBottom = TowerLayout.floorBottom(world.bottomFloorIndex)
        paint.color = lerpColor(0xFF28334A.toInt(), 0xFF151C2E.toInt(), nightFactor)
        canvas.drawRect(left - 2f, roofTop, right + 2f, towerBottom + 3f, paint)

        // Dashed vertical & horizontal expansion boundary frame (matches UI_and_entrance_from_train.jpg!)
        TowerStructureRenderer.drawDashedExpansionBoundary(canvas, paint, left, right, roofTop, nightFactor)

        // Roof ledge & rooftop lift machinery above the Lift Core (matches Lift_UI_and_VIP_guess.jpg!)
        paint.color = lerpColor(0xFF4B5873.toInt(), 0xFF2B354D.toInt(), nightFactor)
        canvas.drawRect(left - 4f, roofTop, right + 4f, roofTop + TowerLayout.ROOF_H, paint)
        paint.color = lerpColor(0xFF6B7B99.toInt(), 0xFF3D4B6B.toInt(), nightFactor)
        canvas.drawRect(left - 4f, roofTop, right + 4f, roofTop + 3f, paint)
        TowerStructureRenderer.drawRooftopLiftMachinery(canvas, paint, roofTop)

        // Ground-floor right exterior side entrance door + striped awning + bushes + glowing streetlamp!
        TowerStructureRenderer.drawGroundSideEntranceAndStreet(canvas, paint, right, nightFactor)

        // Green '+' Roof button (+ Floor) & Purple '+' Basement button (+ Basement)
        drawAddFloorButton(canvas, world, config, slots)
        drawDigBasementButton(canvas, world, config, slots)

        // 5. Draw each floor (stairwell + Lift Core + either constructing steel zone or 13 grid cells)
        for (floor in world.floors) {
            drawFloor(canvas, floor, world, config, placementTypeId, inspectedRoomId, nightFactor, clockText, now)
        }

        // 6. Draw live snapped placement preview overlay (including Decor Buff Aura on affected neighbors!)
        if (placementPreview != null) {
            drawPlacementPreview(canvas, placementPreview, world, config, clockText)
        }

        // 7. Animated silver double-door cabin in the dedicated Lift Core synced with ElevatorSystem
        TowerStructureRenderer.drawCoreLiftCabin(canvas, paint, world, elevatorCabinY, elevatorDoorsOpen)
        drawElevatorCars(canvas, world, slots)

        // 8. Live Black Limousine & VIP Guest arrival on Floor 1 street curb (zero allocation)
        liveVipController.availableFloorCount = maxReadyAbove.coerceAtLeast(1)
        liveVipController.towerLevel = world.level
        liveVipRenderer.drawOnAndroidCanvas(
            canvas = canvas,
            controller = liveVipController,
            towerLeftPx = left,
            towerWidthPx = right - left,
            streetYPx = -8f,
            floorHeightPx = TowerLayout.FLOOR_H,
            elapsedSec = animTime,
        )
    }

    private fun drawUndergroundAndStreet(
        canvas: Canvas,
        buildingLeft: Float,
        buildingRight: Float,
        world: WorldState,
        subwayTop: Float,
        subwayBottom: Float,
        nightFactor: Float,
    ) {
        paint.color = lerpColor(0xFF4F5D75.toInt(), 0xFF2B3447.toInt(), nightFactor)
        canvas.drawRect(-1400f, -8f, 2200f, 0f, paint)
        paint.color = lerpColor(0xFF8D99AE.toInt(), 0xFF475569.toInt(), nightFactor)
        canvas.drawRect(-1400f, -10f, 2200f, -8f, paint)

        paint.color = lerpColor(0xFF4EA858.toInt(), 0xFF1F5432.toInt(), nightFactor)
        canvas.drawRect(-1400f, -12f, buildingLeft - 4f, -9f, paint)
        canvas.drawRect(buildingRight + 4f, -12f, 2200f, -9f, paint)

        paint.color = 0xFF4B3D36.toInt()
        canvas.drawRect(-1400f, 0f, 2200f, subwayTop, paint)
        paint.color = 0xFF3A2F2A.toInt()
        canvas.drawRect(-1400f, subwayBottom, 2200f, subwayBottom + 420f, paint)

        val pilTop = TowerLayout.floorBottom(world.bottomFloorIndex)
        val pilBot = subwayTop - 2f
        paint.color = 0xFF3E3538.toInt()
        canvas.drawRect(buildingLeft, pilTop, buildingRight, pilBot, paint)
        paint.color = 0xFFC85A38.toInt()
        var px = buildingLeft + 36f
        while (px < buildingRight - 16f) {
            canvas.drawRect(px, pilTop, px + 5f, pilBot, paint)
            px += 96f
        }
        paint.color = 0xFF232836.toInt()
        canvas.drawRect(-1400f, pilBot - 3f, 2200f, subwayTop, paint)
    }

    private fun drawSubway(canvas: Canvas, top: Float, bottom: Float, nightFactor: Float) {
        paint.color = 0xFF1D222E.toInt()
        canvas.drawRect(-1400f, top, 2200f, bottom, paint)
        paint.color = 0xFF2D3446.toInt()
        canvas.drawRect(-1400f, top, 2200f, top + 6f, paint)
        canvas.drawRect(-1400f, bottom - 8f, 2200f, bottom, paint)

        var px = -600f
        while (px < 1600f) {
            paint.color = 0xFF2E3548.toInt()
            canvas.drawRect(px, top + 6f, px + 7f, bottom - 8f, paint)
            paint.color = 0xFFFFE599.toInt()
            canvas.drawRect(px + 34f, top + 7f, px + 42f, top + 10f, paint)
            px += 84f
        }

        // Gleaming twin steel rails
        paint.color = 0xFF94A3B8.toInt()
        canvas.drawRect(-1400f, bottom - 11f, 2200f, bottom - 9.5f, paint)
        paint.color = 0xFF64748B.toInt()
        canvas.drawRect(-1400f, bottom - 9.5f, 2200f, bottom - 8f, paint)

        val liverySprites = transitSprites?.liverySprites(metroLiveryIndex)
        val doorsOpen = metroPhase == 2
        if (transitSprites != null && liverySprites != null) {
            val consistBmp = if (doorsOpen) liverySprites.consistOpen else liverySprites.consistClosed
            val pixelScale = 2.0f
            val drawW = consistBmp.width * pixelScale
            val drawH = consistBmp.height * pixelScale
            val trainTop = bottom - 10f - drawH

            // Volumetric headlight cone ahead of the aerodynamic nose (brighter at dusk/night)
            val coneBmp = transitSprites.headlightCone
            val coneW = coneBmp.width * pixelScale
            val coneH = coneBmp.height * pixelScale
            conePaint.alpha = (135 + nightFactor * 120f).toInt().coerceIn(135, 255)
            coneDst.set(trainX + drawW - 2f, trainTop, trainX + drawW - 2f + coneW, trainTop + coneH)
            canvas.drawBitmap(coneBmp, null, coneDst, conePaint)

            // Crisp 4-car consist loaded with inScaled = false (RED / BLACK / YELLOW / BROWN)
            trainDst.set(trainX, trainTop, trainX + drawW, trainTop + drawH)
            canvas.drawBitmap(consistBmp, null, trainDst, bitmapPaint)

            // Animated braking wheel sparks during BRAKING phase
            if (metroPhase == 1) {
                val sparksBmp = transitSprites.brakeSparksSheet
                val fx = brakeSparkFrame * 8
                sparkSrc.set(fx, 0, fx + 8, 8)
                val sw = 8f * pixelScale
                val sh = 8f * pixelScale
                val railY = bottom - 10f
                // Render sparks at front and middle bogies
                for (bogieIdx in 0..3) {
                    val sx = trainX + 26f + bogieIdx * 102f
                    sparkDst.set(sx - sw, railY - sh + 2f, sx, railY + 2f)
                    canvas.drawBitmap(sparksBmp, sparkSrc, sparkDst, bitmapPaint)
                }
            }
        } else {
            // Minimal fallback if assets unavailable in headless test
            val carW = 86f
            val carH = 26f
            val carTop = bottom - 11f - carH
            for (c in 0..3) {
                val cx = trainX + c * (carW + 4f)
                paint.color = 0xFFDC2626.toInt()
                canvas.drawRect(cx, carTop, cx + carW, carTop + carH, paint)
                paint.color = 0xFFFDE68A.toInt()
                for (w in 0..3) {
                    val wx = cx + 8f + w * 19f
                    canvas.drawRect(wx, carTop + 5f, wx + 13f, carTop + 13f, paint)
                }
            }
        }
    }

    private fun drawAddFloorButton(canvas: Canvas, world: WorldState, config: GameConfig, slots: Int) {
        if (world.floorsAbove >= config.economy.maxFloorsAbove) return
        val rect = TowerLayout.craneSignRect(world, slots)
        val cx = (rect[0] + rect[2]) / 2f
        val cy = (rect[1] + rect[3]) / 2f
        val r = TowerLayout.ADD_BTN_R

        val extra = max(0, world.floorsAbove - config.economy.startingFloorsAbove)
        val cost = Math.round(config.economy.floorBaseCost * Math.pow(config.economy.floorCostMultiplier, extra.toDouble()))
        val canAfford = world.coins >= cost

        paint.color = if (canAfford) 0xFF15803D.toInt() else 0xFF334155.toInt()
        canvas.drawCircle(cx, cy + 2f, r, paint)
        paint.color = if (canAfford) 0xFF22C55E.toInt() else 0xFF475569.toInt()
        canvas.drawCircle(cx, cy, r, paint)
        paint.color = 0xFFFFFFFF.toInt()
        canvas.drawRect(cx - 6f, cy - 2f, cx + 6f, cy + 2f, paint)
        canvas.drawRect(cx - 2f, cy - 6f, cx + 2f, cy + 6f, paint)

        paint.color = 0xCC0E1630.toInt()
        canvas.drawRect(cx - 28f, cy - r - 14f, cx + 28f, cy - r - 3f, paint)
        labelPaint.color = if (canAfford) 0xFFFFE066.toInt() else 0xFFFF8A8A.toInt()
        labelPaint.textSize = 7f
        canvas.drawText("+F${world.floorsAbove + 1} $${formatCompact(cost.toDouble())}", cx, cy - r - 6f, labelPaint)
    }

    private fun drawDigBasementButton(canvas: Canvas, world: WorldState, config: GameConfig, slots: Int) {
        if (world.basements >= config.economy.maxBasements) return
        val rect = TowerLayout.digSignRect(world, slots)
        val cx = (rect[0] + rect[2]) / 2f
        val cy = (rect[1] + rect[3]) / 2f
        val r = TowerLayout.ADD_BTN_R

        val extra = max(0, world.basements - config.economy.startingBasements)
        val cost = Math.round(config.economy.basementBaseCost * Math.pow(config.economy.basementCostMultiplier, extra.toDouble()))
        val canAfford = world.coins >= cost

        paint.color = if (canAfford) 0xFF6D28D9.toInt() else 0xFF334155.toInt()
        canvas.drawCircle(cx, cy + 2f, r, paint)
        paint.color = if (canAfford) 0xFF8B5CF6.toInt() else 0xFF475569.toInt()
        canvas.drawCircle(cx, cy, r, paint)
        paint.color = 0xFFFFFFFF.toInt()
        canvas.drawRect(cx - 6f, cy - 2f, cx + 6f, cy + 2f, paint)
        canvas.drawRect(cx - 2f, cy - 6f, cx + 2f, cy + 6f, paint)

        paint.color = 0xCC0E1630.toInt()
        canvas.drawRect(cx - 28f, cy + r + 2f, cx + 28f, cy + r + 13f, paint)
        labelPaint.color = if (canAfford) 0xFFE9D5FF.toInt() else 0xFFFF8A8A.toInt()
        labelPaint.textSize = 7f
        canvas.drawText("+B${world.basements + 1} $${formatCompact(cost.toDouble())}", cx, cy + r + 10f, labelPaint)
    }

    private fun drawFloor(
        canvas: Canvas,
        floor: Floor,
        world: WorldState,
        config: GameConfig,
        placementTypeId: String?,
        inspectedRoomId: Long?,
        nightFactor: Float,
        clockText: String,
        now: Long,
    ) {
        val top = TowerLayout.floorTop(floor.index)
        val bottom = TowerLayout.floorBottom(floor.index)
        val innerBottom = bottom - TowerLayout.SLAB
        val slots = floor.slots.size

        // Left Stairwell + Dedicated 2-bay Lift Core
        TowerStructureRenderer.drawStairAndLiftCore(
            canvas, paint, labelPaint, floor, world, top, innerBottom, nightFactor, animTime,
        )

        // Floor slab
        paint.color = if (floor.isBasement) 0xFF474E63.toInt() else 0xFF55627A.toInt()
        canvas.drawRect(0f, innerBottom, TowerLayout.buildingRight(slots), bottom, paint)
        paint.color = 0xFF283044.toInt()
        canvas.drawRect(0f, innerBottom, TowerLayout.buildingRight(slots), innerBottom + 1.5f, paint)

        // If this floor/basement is currently under construction, draw the steel I-beam zone + timer pill!
        if (floor.isConstructing) {
            TowerStructureRenderer.drawConstructingFloorZone(
                canvas, paint, labelPaint, floor, top, innerBottom, animTime, now,
            )
            return
        }

        val placementType = placementTypeId?.let { config.roomTypeOrNull(it) }

        // Pass 1: Draw all 13 individual square cells for unoccupied positions
        for (cellIdx in 0 until slots) {
            if (floor.roomCovering(cellIdx) == null) {
                val sx = TowerLayout.slotLeft(cellIdx)
                val canHost = placementType != null &&
                    placementType.allowedOn(floor.index) &&
                    canFitCoveringCell(floor, cellIdx, placementType.widthSlots)
                drawEmptyCell(canvas, sx, top, innerBottom, cellIdx, floor, canHost, placementType != null, nightFactor)
            }
        }

        // Pass 2: Draw multi-block rooms at their exact [slotIndex .. slotIndex + widthSlots) spans
        for (cellIdx in 0 until slots) {
            val room = floor.slots[cellIdx] ?: continue
            val sx = TowerLayout.slotLeft(room.slotIndex)
            val w = room.widthSlots.coerceAtLeast(1) * TowerLayout.SLOT_W
            val isSelected = room.id == inspectedRoomId
            drawRoom(canvas, sx, top, innerBottom, w, room, world, config, isSelected, nightFactor, clockText, now)
        }
    }

    private fun canFitCoveringCell(floor: Floor, cellIdx: Int, widthSlots: Int): Boolean {
        val w = widthSlots.coerceAtLeast(1)
        val minStart = (cellIdx - w + 1).coerceAtLeast(0)
        val maxStart = cellIdx.coerceAtMost(floor.slots.size - w)
        for (s in minStart..maxStart) {
            if (floor.isRangeFree(s, w)) return true
        }
        return false
    }

    private fun drawEmptyCell(
        canvas: Canvas,
        sx: Float,
        top: Float,
        bottom: Float,
        cellIdx: Int,
        floor: Floor,
        highlightValid: Boolean,
        inPlacementMode: Boolean,
        nightFactor: Float,
    ) {
        val w = TowerLayout.SLOT_W
        val isBasement = floor.isBasement

        paint.color = when {
            highlightValid && isBasement -> 0xFF4C2E7A.toInt()
            highlightValid -> 0xFF2D7A56.toInt()
            isBasement -> lerpColor(0xFF2E3347.toInt(), 0xFF1F2436.toInt(), nightFactor * 0.5f)
            else -> lerpColor(0xFF334059.toInt(), 0xFF1F293F.toInt(), nightFactor * 0.6f)
        }
        canvas.drawRect(sx + 1f, top + 1f, sx + w - 1f, bottom - 1f, paint)

        paint.color = when {
            highlightValid && isBasement -> 0xFF9F67FF.toInt()
            highlightValid -> 0xFF4ADE80.toInt()
            else -> 0xFF232C40.toInt()
        }
        canvas.drawRect(sx, top, sx + 1.5f, bottom, paint)
        canvas.drawRect(sx + w - 1.5f, top, sx + w, bottom, paint)

        if (inPlacementMode) {
            labelPaint.color = if (highlightValid) 0xCCFFFFFF.toInt() else 0x44FFFFFF
            labelPaint.textSize = 7f
            canvas.drawText("${cellIdx + 1}", sx + w / 2f, top + 12f, labelPaint)
            if (highlightValid) {
                val pulse = (150 + 80 * sin(animTime * 5.5f)).toInt().coerceIn(90, 255)
                paint.color = withAlpha(if (isBasement) 0xFFD8B4FE.toInt() else 0xFF86EFAC.toInt(), pulse)
                val cx = sx + w / 2f
                val cy = top + (bottom - top) / 2f + 3f
                canvas.drawRect(cx - 5f, cy - 1.5f, cx + 5f, cy + 1.5f, paint)
                canvas.drawRect(cx - 1.5f, cy - 5f, cx + 1.5f, cy + 5f, paint)
            }
        } else {
            labelPaint.color = 0x26FFFFFF
            labelPaint.textSize = 6.5f
            canvas.drawText("${cellIdx + 1}", sx + w / 2f, bottom - 5f, labelPaint)
        }
    }

    private fun drawPlacementPreview(
        canvas: Canvas,
        preview: PlacementPreview,
        world: WorldState,
        config: GameConfig,
        clockText: String,
    ) {
        val type = config.roomTypeOrNull(preview.typeId) ?: return
        val sx = TowerLayout.slotLeft(preview.startSlot)
        val top = TowerLayout.floorTop(preview.floorIndex)
        val bottom = TowerLayout.floorBottom(preview.floorIndex) - TowerLayout.SLAB
        val w = preview.widthSlots.coerceAtLeast(1) * TowerLayout.SLOT_W
        val baseColor = parseHexColor(type.colorHex)

        // If placing a Decor room, compute & illuminate all affected neighbor rooms with buff aura + pill!
        val decorDef = com.skytower.tycoon.engine.decor.DecorCatalog.fromRoomType(type)
        if (decorDef != null) {
            reusablePlacedRooms.clear()
            for (fi in world.floors.indices) {
                val floorSlots = world.floors[fi].slots
                for (si in floorSlots.indices) {
                    val r = floorSlots[si] ?: continue
                    val rt = config.roomTypeOrNull(r.typeId) ?: continue
                    reusablePlacedRooms.add(
                        com.skytower.tycoon.engine.decor.PlacedRoom(
                            id = r.id,
                            typeId = r.typeId,
                            name = rt.name,
                            floorIndex = r.floorIndex,
                            startSlot = r.slotIndex,
                            slotWidth = rt.widthSlots,
                            isIncomeBearing = rt.baseIncomePerMin > 0.0 || rt.category != RoomCategory.DECOR,
                            isDecor = rt.category == RoomCategory.DECOR,
                        ),
                    )
                }
            }
            com.skytower.tycoon.engine.decor.BuffCalculator.calculateAffectedRoomsInto(
                candidateSlot = com.skytower.tycoon.engine.decor.CandidateSlot(
                    floorIndex = preview.floorIndex,
                    startSlot = preview.startSlot,
                    slotWidth = preview.widthSlots,
                ),
                decorDef = decorDef,
                towerRooms = reusablePlacedRooms,
                outAffected = reusableAffectedRooms,
            )

            val badgeText = decorDef.badgeLabel
            for (i in reusableAffectedRooms.indices) {
                val neighbor = reusableAffectedRooms[i]
                val nx = TowerLayout.slotLeft(neighbor.startSlot)
                val nTop = TowerLayout.floorTop(neighbor.floorIndex)
                val nBot = TowerLayout.floorBottom(neighbor.floorIndex) - TowerLayout.SLAB
                val nw = neighbor.slotWidth.coerceAtLeast(1) * TowerLayout.SLOT_W

                // #4ADE80 at 25% alpha overlay
                paint.color = 0x404ADE80
                canvas.drawRect(nx + 1f, nTop + 1f, nx + nw - 1f, nBot - 1f, paint)

                // Crisp 2px #86EFAC border
                auraBorderPaint.color = 0xFF86EFAC.toInt()
                canvas.drawRect(nx + 1f, nTop + 1f, nx + nw - 1f, nBot - 1f, auraBorderPaint)

                // Centered floating dark-green pill ("+10% income" / "+20% income")
                val ncx = nx + nw * 0.5f
                val ncy = nTop + (nBot - nTop) * 0.5f
                val pW = (badgeText.length * 4.2f + 12f).coerceAtMost(nw - 4f).coerceAtLeast(42f)
                auraPillRect.set(ncx - pW * 0.5f, ncy - 7f, ncx + pW * 0.5f, ncy + 7f)
                paint.color = 0xEE064E3B.toInt()
                canvas.drawRoundRect(auraPillRect, 6f, 6f, paint)
                auraBorderPaint.color = 0xFF4ADE80.toInt()
                canvas.drawRoundRect(auraPillRect, 6f, 6f, auraBorderPaint)

                labelPaint.color = 0xFFFFFFFF.toInt()
                labelPaint.textSize = 7f
                canvas.drawText(badgeText, ncx, ncy + 2.4f, labelPaint)
            }
        }

        paint.color = withAlpha(lighten(baseColor, 0.25f), 190)
        canvas.drawRect(sx + 1f, top + 1f, sx + w - 1f, bottom - 1f, paint)

        RoomInteriorRenderer.drawFurniture(
            canvas, paint, labelPaint, sx, top, bottom, w, type.id,
            lit = true, sleeping = false, animTime = animTime, clockText = clockText,
        )

        // Crisp translucent emerald fill (#22C55E @ 30% alpha) + bright green border (#4ADE80)
        paint.color = 0x4D22C55E
        canvas.drawRect(sx + 1f, top + 1f, sx + w - 1f, bottom - 1f, paint)

        val pulse = (180 + 75 * sin(animTime * 7f)).toInt().coerceIn(130, 255)
        paint.color = withAlpha(0xFF4ADE80.toInt(), pulse)
        canvas.drawRect(sx, top, sx + w, top + 2.5f, paint)
        canvas.drawRect(sx, bottom - 2.5f, sx + w, bottom, paint)
        canvas.drawRect(sx, top, sx + 2.5f, bottom, paint)
        canvas.drawRect(sx + w - 2.5f, top, sx + w, bottom, paint)

        val cx = sx + w / 2f
        val cy = top + (bottom - top) / 2f
        val label = type.name
        val pillW = (label.length * 4.4f + 12f).coerceAtMost(w - 4f).coerceAtLeast(36f)
        paint.color = 0xCC10192D.toInt()
        canvas.drawRect(cx - pillW / 2f, cy - 8f, cx + pillW / 2f, cy + 7f, paint)
        labelPaint.color = 0xFFFFFFFF.toInt()
        labelPaint.textSize = 7.5f
        canvas.drawText(label, cx, cy + 2.5f, labelPaint)
    }

    /**
     * Computes whether a room's lights are ON or OFF (sleeping) based on nightFactor
     * and each room's staggered resident schedule so apartments turn off lights organically one by one.
     */
    private fun computeRoomLighting(room: Room, type: RoomType, nightFactor: Float): Pair<Boolean, Boolean> {
        if (room.status != RoomStatus.ACTIVE) return false to false

        // 24/7 lobby, security, servers, medical & basement utilities stay warmly lit all night
        val alwaysLit = type.id in setOf(
            GameConfig.LOBBY_ID,
            "security_room", "server_room", "data_center", "medical_center",
            "diesel_generator", "water_pump", "substation", "water_plant", "geothermal_plant",
        )
        if (alwaysLit) return true to false

        // Staggered bedtime threshold per room (0.52 .. 0.84) so rooms switch lights off naturally
        val stagger = ((room.id * 37L + room.slotIndex * 19L) % 100L).toFloat() / 100f
        return when (type.category) {
            RoomCategory.HOME -> {
                val sleepThreshold = 0.54f + stagger * 0.28f
                val sleeping = nightFactor >= sleepThreshold
                (!sleeping) to sleeping
            }
            RoomCategory.OFFICE, RoomCategory.FOOD -> {
                val closeThreshold = 0.68f + stagger * 0.22f
                val closedForNight = nightFactor >= closeThreshold
                (!closedForNight) to false
            }
            else -> {
                val dimThreshold = 0.78f + stagger * 0.15f
                (nightFactor < dimThreshold) to false
            }
        }
    }

    private fun drawRoom(
        canvas: Canvas,
        sx: Float,
        top: Float,
        bottom: Float,
        w: Float,
        room: Room,
        world: WorldState,
        config: GameConfig,
        isSelected: Boolean,
        nightFactor: Float,
        clockText: String,
        now: Long,
    ) {
        val type = config.roomType(room.typeId)
        val baseColor = parseHexColor(type.colorHex)

        if (room.isConstructing) {
            paint.color = 0xFF282E3F.toInt()
            canvas.drawRect(sx + 1f, top + 1f, sx + w - 1f, bottom, paint)
            paint.color = 0xFFC68B59.toInt()
            canvas.drawRect(sx + 6f, top + 6f, sx + 9f, bottom, paint)
            canvas.drawRect(sx + w - 9f, top + 6f, sx + w - 6f, bottom, paint)
            canvas.drawRect(sx + 5f, top + 22f, sx + w - 5f, top + 25f, paint)
            paint.color = 0xFFD93838.toInt()
            canvas.drawRect(sx + w * 0.5f - 8f, bottom - 8f, sx + w * 0.5f + 8f, bottom, paint)
            paint.color = 0xFFFFC107.toInt()
            canvas.drawRect(sx + 3f, bottom - 4f, sx + w - 3f, bottom, paint)
            drawProgressBar(canvas, sx, top, w, room, now)
            return
        }

        val (lit, sleeping) = computeRoomLighting(room, type, nightFactor)
        val isLobby = type.id == GameConfig.LOBBY_ID

        // Warm lit interior wall vs cool dark sleeping / power-out wall
        val litWallColor = when (type.id) {
            GameConfig.LOBBY_ID -> 0xFFF5E6CA.toInt()
            "studio" -> 0xFFF2DE91.toInt()
            "apartment" -> 0xFFDDD0F5.toInt()
            "family_flat" -> 0xFFF6D5E0.toInt()
            "loft" -> 0xFFD3E4EE.toInt()
            "penthouse" -> 0xFFFAEBBE.toInt()
            "hotel_room" -> 0xFFF3DEC0.toInt()
            "small_office" -> 0xFFD0DFF2.toInt()
            "tech_startup" -> 0xFFD8D0F5.toInt()
            "security_room" -> 0xFFC2E5DE.toInt()
            "cafe", "bistro" -> 0xFFF4D9C8.toInt()
            "crew_room" -> 0xFFD0E6F7.toInt()
            "medical_center" -> 0xFFF1F5F9.toInt()
            "diesel_generator", "water_pump", "substation", "water_plant" -> 0xFFCDE2F3.toInt()
            "server_room", "data_center" -> 0xFF334155.toInt()
            "parking", "metro_station" -> 0xFF475569.toInt()
            else -> lighten(baseColor, 0.45f)
        }
        val wallColor = when {
            room.status != RoomStatus.ACTIVE -> 0xFF23293A.toInt()
            !lit -> lerpColor(darken(litWallColor, 0.62f), 0xFF1A2542.toInt(), 0.48f)
            else -> litWallColor
        }
        paint.color = wallColor
        canvas.drawRect(sx + 1f, top + 1f, sx + w - 1f, bottom, paint)

        // Subtle wainscoting baseboard
        paint.color = darken(wallColor, 0.12f)
        canvas.drawRect(sx + 1f, bottom - 11f, sx + w - 1f, bottom, paint)

        // Ceiling trim & ceiling lamps (glowing yellow when lit, dark gray when turned off to sleep)
        paint.color = if (lit) darken(baseColor, 0.35f) else 0xFF172038.toInt()
        canvas.drawRect(sx + 1f, top + 1f, sx + w - 1f, top + 4f, paint)

        if (!isLobby) {
            val lamps = max(1, room.widthSlots)
            for (i in 0 until lamps) {
                val lx = sx + (i + 0.5f) * TowerLayout.SLOT_W
                if (lit) {
                    paint.color = 0x22FFF3B0
                    canvas.drawRect(lx - 14f, top + 6f, lx + 14f, top + 28f, paint)
                    paint.color = 0xFFFFF5B8.toInt()
                } else {
                    paint.color = 0xFF475569.toInt()
                }
                canvas.drawRect(lx - 4f, top + 4f, lx + 4f, top + 6f, paint)
            }
        }

        // Rich room-specific pixel furniture + sleeping resident Zzz + live Lobby clock
        RoomInteriorRenderer.drawFurniture(
            canvas, paint, labelPaint, sx, top, bottom, w, room.typeId, lit, sleeping, animTime, clockText,
        )

        // Subtle cool night veil over sleeping/dark rooms so lit rooms pop warmly across the skyscraper!
        if (!lit && room.status == RoomStatus.ACTIVE) {
            paint.color = 0x350B1430
            canvas.drawRect(sx + 1f, top + 4f, sx + w - 1f, bottom, paint)
        }

        // Top-left Upgrade Button ('⬆' square) whenever room is NOT Lobby and NOT at maxLevel
        if (!isLobby && !room.isBusy && room.level < type.maxLevel) {
            val upgradeCost = Math.round(type.buildCost * Math.pow(type.upgradeCostMultiplier, room.level.toDouble()))
            val canAfford = world.coins >= upgradeCost && world.busyBuilders < world.maxBuilders
            drawRoomUpgradeButton(canvas, sx, top, canAfford)
        }

        // Top-right HUD Badges inside the room: Income (+coin) + Resident Count (👥 N) or Supply output!
        if (!isLobby) {
            drawRoomTopRightBadges(canvas, sx, top, w, room, type)
        }

        // Room separator walls
        paint.color = 0xFF1F273B.toInt()
        canvas.drawRect(sx, top, sx + 1.5f, bottom, paint)
        canvas.drawRect(sx + w - 1.5f, top, sx + w, bottom, paint)

        // Bright green highlight border if selected/inspected
        if (isSelected) {
            paint.color = 0xFF4ADE80.toInt()
            canvas.drawRect(sx, top, sx + w, top + 2.5f, paint)
            canvas.drawRect(sx, bottom - 2.5f, sx + w, bottom, paint)
            canvas.drawRect(sx, top, sx + 2.5f, bottom, paint)
            canvas.drawRect(sx + w - 2.5f, top, sx + w, bottom, paint)
        }

        if (room.isUpgrading) {
            drawProgressBar(canvas, sx, top, w, room, now)
        }

        // Alert badge if missing power or water
        if (room.status == RoomStatus.NO_POWER || room.status == RoomStatus.NO_WATER) {
            val blink = sin(animTime * 8f) > -0.2f
            if (blink) {
                val cx = sx + w / 2f
                val cy = top + 28f
                paint.color = 0xFFE53935.toInt()
                canvas.drawRect(cx - 17f, cy - 8f, cx + 17f, cy + 8f, paint)
                labelPaint.color = 0xFFFFFFFF.toInt()
                labelPaint.textSize = 7f
                val tag = if (room.status == RoomStatus.NO_POWER) "NO PWR" else "NO H2O"
                canvas.drawText(tag, cx, cy + 2.5f, labelPaint)
            }
        }
    }

    private fun drawRoomUpgradeButton(canvas: Canvas, sx: Float, top: Float, canAfford: Boolean) {
        // Crisp rounded-feel pixel square matching IMG_7920 & IMG_7926
        val bx = sx + 3f
        val by = top + 5f
        val size = 12f
        paint.color = if (canAfford) 0xFF15803D.toInt() else 0xFF334155.toInt()
        canvas.drawRect(bx, by + 1f, bx + size, by + size + 1f, paint)
        paint.color = if (canAfford) 0xFF22C55E.toInt() else 0xFF475569.toInt()
        canvas.drawRect(bx, by, bx + size, by + size, paint)
        // White up-arrow pixel glyph
        paint.color = if (canAfford) 0xFFFFFFFF.toInt() else 0xFFCBD5E1.toInt()
        canvas.drawRect(bx + 5f, by + 3.5f, bx + 7f, by + 9.5f, paint)
        canvas.drawRect(bx + 3f, by + 4.5f, bx + 9f, by + 6f, paint)
        canvas.drawRect(bx + 4f, by + 3f, bx + 8f, by + 4.5f, paint)
    }

    /**
     * Draws in-room top-right pill badges matching IMG_7920 (`🪙+34 👥2`) & IMG_7926 (`⚡+25`, `🪙+47`):
     * - Shows resident count pill (purple person dot + count) whenever populationDelta > 0
     * - Shows income pill (gold coin dot + income/min) or Supply output (+power⚡ / +water💧 / +builders)
     */
    private fun drawRoomTopRightBadges(
        canvas: Canvas,
        sx: Float,
        top: Float,
        w: Float,
        room: Room,
        type: RoomType,
    ) {
        var cursorRight = sx + w - 3f
        val pyTop = top + 5f
        val pyBot = top + 15.5f
        val textY = top + 12.8f

        // 1. Resident / People count badge on far right if room houses/employs people (like `👥 2` in IMG_7920!)
        if (type.populationDelta > 0 && w >= 72f) {
            val popText = "${type.populationDelta}"
            val popW = 14f + popText.length * 4f
            val left = cursorRight - popW
            paint.color = 0xCC111827.toInt()
            canvas.drawRect(left, pyTop, cursorRight, pyBot, paint)
            // Purple mini person pixel icon
            paint.color = 0xFFA855F7.toInt()
            canvas.drawRect(left + 3f, pyTop + 2f, left + 6f, pyTop + 4.8f, paint)
            canvas.drawRect(left + 2f, pyTop + 5.2f, left + 7f, pyTop + 8.5f, paint)
            labelPaint.color = 0xFFFFFFFF.toInt()
            labelPaint.textSize = 6.8f
            canvas.drawText(popText, left + 9.5f + popText.length * 2f, textY, labelPaint)
            cursorRight = left - 2f
        }

        // 2. Primary Output Badge: Coin income OR Supply Power/Water/Builder output
        val inBasement = room.floorIndex < 0
        val (dotColor, textColor, label) = when {
            type.baseIncomePerMin > 0 -> {
                val inc = type.baseIncomePerMin * Math.pow(type.upgradeIncomeMultiplier, (room.level - 1).toDouble())
                Triple(0xFFFACC15.toInt(), 0xFFFFF3B0.toInt(), "+${formatCompact(inc)}")
            }
            type.powerDelta > 0 -> {
                val pwr = (type.powerDelta * Math.pow(type.upgradeIncomeMultiplier, (room.level - 1).toDouble())).toInt() +
                    (if (inBasement) type.basementPowerBonus else 0)
                Triple(0xFFFACC15.toInt(), 0xFF4ADE80.toInt(), "+$pwr⚡")
            }
            type.waterDelta > 0 -> {
                val wat = (type.waterDelta * Math.pow(type.upgradeIncomeMultiplier, (room.level - 1).toDouble())).toInt() +
                    (if (inBasement) type.basementWaterBonus else 0)
                Triple(0xFF38BDF8.toInt(), 0xFF7DD3FC.toInt(), "+$wat💧")
            }
            type.builderDelta > 0 -> {
                Triple(0xFFFB923C.toInt(), 0xFFFFFFFF.toInt(), "+${type.builderDelta * room.level}👷")
            }
            else -> Triple(0xFF94A3B8.toInt(), 0xFFFFFFFF.toInt(), "Lv${room.level}")
        }

        val maxPillW = (cursorRight - (sx + 17f)).coerceAtLeast(18f)
        val pillW = (label.length * 4.3f + 12f).coerceAtMost(maxPillW).coerceAtLeast(22f)
        val left = cursorRight - pillW
        paint.color = 0xCC111827.toInt()
        canvas.drawRect(left, pyTop, cursorRight, pyBot, paint)
        // Mini coin/icon dot on left of pill
        paint.color = dotColor
        canvas.drawCircle(left + 4.5f, (pyTop + pyBot) / 2f, 2.7f, paint)
        labelPaint.color = textColor
        labelPaint.textSize = 6.5f
        canvas.drawText(label, left + 8.5f + (pillW - 9f) / 2f, textY, labelPaint)
    }

    private fun drawElevatorCars(canvas: Canvas, world: WorldState, slots: Int) {
        for (s in 0 until slots) {
            val elevFloors = world.floors.filter { f ->
                val r = f.roomCovering(s)
                r != null && r.typeId == TowerQueries.ELEVATOR_ID && r.status == RoomStatus.ACTIVE
            }.map { it.index }
            if (elevFloors.size < 2) continue

            val minF = elevFloors.min()
            val maxF = elevFloors.max()
            val t = (sin(animTime * 0.9f + s) + 1f) * 0.5f
            val minY = TowerLayout.floorTop(maxF) + 10f
            val maxY = TowerLayout.floorBottom(minF) - TowerLayout.SLAB - 22f
            val cy = minY + (maxY - minY) * t
            val cx = TowerLayout.slotCenterX(s)

            paint.color = 0xFFCBD5E1.toInt()
            canvas.drawRect(cx - 1f, TowerLayout.floorTop(maxF) + 6f, cx + 1f, cy, paint)
            paint.color = 0xFFFFE066.toInt()
            canvas.drawRect(cx - 9f, cy, cx + 9f, cy + 18f, paint)
            paint.color = 0xFF1E293B.toInt()
            canvas.drawRect(cx - 6.5f, cy + 3f, cx + 6.5f, cy + 13f, paint)
        }
    }

    private fun drawProgressBar(
        canvas: Canvas,
        sx: Float,
        top: Float,
        w: Float,
        room: Room,
        now: Long,
    ) {
        val total = max(1L, room.constructionEndsAt - room.constructionStartedAt)
        val elapsed = (now - room.constructionStartedAt).coerceIn(0L, total)
        val frac = elapsed.toFloat() / total.toFloat()
        val remSec = ceil(max(0L, room.constructionEndsAt - now) / 1000.0).toInt()

        val barLeft = sx + 6f
        val barRight = sx + w - 6f
        val barTop = top + 20f
        paint.color = 0xDD0E1630.toInt()
        canvas.drawRect(barLeft - 2f, barTop - 8f, barRight + 2f, barTop + 10f, paint)
        paint.color = 0xFF1F2B46.toInt()
        canvas.drawRect(barLeft, barTop + 1f, barRight, barTop + 7f, paint)
        paint.color = 0xFF4ADE80.toInt()
        canvas.drawRect(barLeft, barTop + 1f, barLeft + (barRight - barLeft) * frac, barTop + 7f, paint)

        labelPaint.color = 0xFFFFFFFF.toInt()
        labelPaint.textSize = 7.5f
        canvas.drawText("${remSec}s", sx + w / 2f, barTop - 1f, labelPaint)
    }

    private fun parseHexColor(hex: String): Int = try {
        Color.parseColor(hex)
    } catch (_: Throwable) {
        0xFF607D8B.toInt()
    }

    private fun formatCompact(v: Double): String = when {
        v >= 1_000_000 -> String.format("%.1fM", v / 1_000_000)
        v >= 1_000 -> String.format("%.1fK", v / 1_000)
        else -> v.toLong().toString()
    }
}
