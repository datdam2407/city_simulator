package com.skytower.tycoon.engine.construction

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Allocation-free Jetpack Compose `DrawScope` renderer for the sunlit 2D pixel-art skyscraper,
 * terracotta-red steel construction truss (`#C85032` / `#E06D4F`), patrolling hard-hat workers,
 * tall animated yellow tower crane (`#FACC15` / `#CA8A04`), finished room slab reveal, and
 * celebration dust/sparkle particle burst.
 *
 * Every bitmap draw strictly enforces [FilterQuality.None] for razor-sharp pixel art.
 */
object FloorConstructionRenderer {

    // Sunlit daytime sky & city palette (pre-allocated Color constants — zero per-frame allocations)
    private val SkyBand0 = Color(0xFF5CAEE8)
    private val SkyBand1 = Color(0xFF7DC4F4)
    private val SkyBand2 = Color(0xFFA7DAFA)
    private val SkyBand3 = Color(0xFFD6EEFC)
    private val SkyHorizonWarm = Color(0xFFFDEBD0)
    private val SunCore = Color(0xFFFFFBEB)
    private val SunHalo = Color(0x44FDE68A)
    private val CloudWhite = Color(0xFFF8FAFC)
    private val CloudShade = Color(0xFFDBEAFE)
    private val CityFar = Color(0xFF8AA8C7)
    private val CityMid = Color(0xFF6F8EAD)
    private val CityWin = Color(0xFFBBD7EE)
    private val StreetAsphalt = Color(0xFF475569)
    private val SidewalkLight = Color(0xFF94A3B8)
    private val GrassEdge = Color(0xFF4ADE80)

    // Tower structure colors
    private val ShellFrame = Color(0xFF3B4654)
    private val SlabConcrete = Color(0xFF5E6D7E)
    private val SlabHighlight = Color(0xFF8CA0B5)
    private val WallCream = Color(0xFFF5ECD7)
    private val WallMint = Color(0xFFDEF2E8)
    private val WallSky = Color(0xFFE3EEF8)
    private val WindowGlass = Color(0xFF7DD3FC)
    private val WindowGlint = Color(0xFFE0F2FE)
    private val FurnitureWood = Color(0xFFB97A4A)
    private val PlantGreen = Color(0xFF22C55E)

    // Terracotta-red steel construction truss colors (exact prompt palette)
    private val TrussMain = Color(0xFFC85032)
    private val TrussHighlight = Color(0xFFE06D4F)
    private val TrussShadow = Color(0xFF8F321C)
    private val TrussBackdrop = Color(0x2E1E293B)

    // Yellow Tower Crane palette (exact prompt palette)
    private val CraneYellow = Color(0xFFFACC15)
    private val CraneYellowHi = Color(0xFFFEF08A)
    private val CraneAmberShade = Color(0xFFCA8A04)
    private val CraneDark = Color(0xFF1E293B)
    private val CableSteel = Color(0xFF334155)
    private val CounterweightGray = Color(0xFF64748B)
    private val CounterweightHi = Color(0xFF94A3B8)

    // Celebration dust & sparkle colors
    private val Dust0 = Color(0xFFF8FAFC)
    private val Dust1 = Color(0xFFE2E8F0)
    private val Dust2 = Color(0xFFFEF3C7)

    /** Computed pixel-snapped scene metrics stored into a caller-owned FloatArray (zero allocation). */
    const val METRIC_TOWER_LEFT = 0
    const val METRIC_TOWER_RIGHT = 1
    const val METRIC_GROUND_Y = 2
    const val METRIC_FLOOR_H = 3
    const val METRIC_PIXEL_SCALE = 4
    const val METRIC_ACTIVE_FLOOR_TOP = 5
    const val METRIC_COUNT = 6

    /** Populates [outMetrics] from viewport dimensions and current tower height without allocations. */
    fun computeMetrics(
        width: Float,
        height: Float,
        controller: FloorConstructionController,
        crane: TowerCraneController,
        outMetrics: FloatArray,
    ) {
        val px = (width / 155f).coerceIn(2f, 4.5f)
        val towerW = (width * 0.64f).coerceIn(px * 74f, px * 112f)
        val towerLeft = ((width - towerW) * 0.40f).roundToInt().toFloat()
        val towerRight = (towerLeft + towerW).roundToInt().toFloat()
        val groundY = (height * 0.84f).roundToInt().toFloat()

        // Dynamically scale floor height so even a tall 8+ floor tower + crane stays comfortably framed
        val visibleFloorsTop = (crane.mastTopFloor + 1.0f).coerceAtLeast(controller.completedFloors + 2.5f)
        val availH = (groundY - height * 0.14f).coerceAtLeast(120f)
        val floorH = (availH / visibleFloorsTop).coerceIn(px * 13f, px * 24f).roundToInt().toFloat()

        val activeIdx = when (controller.phase) {
            FloorConstructionPhase.BUILDING -> controller.activeFloorNumber
            else -> controller.completedFloors
        }
        val activeFloorTop = groundY - activeIdx * floorH

        outMetrics[METRIC_TOWER_LEFT] = towerLeft
        outMetrics[METRIC_TOWER_RIGHT] = towerRight
        outMetrics[METRIC_GROUND_Y] = groundY
        outMetrics[METRIC_FLOOR_H] = floorH
        outMetrics[METRIC_PIXEL_SCALE] = px
        outMetrics[METRIC_ACTIVE_FLOOR_TOP] = activeFloorTop
    }

    /** Full scene draw pass — guaranteed zero heap allocations. */
    fun DrawScope.drawScene(
        controller: FloorConstructionController,
        crane: TowerCraneController,
        sprites: ConstructionSpritePack,
        metrics: FloatArray,
    ) {
        val towerLeft = metrics[METRIC_TOWER_LEFT]
        val towerRight = metrics[METRIC_TOWER_RIGHT]
        val groundY = metrics[METRIC_GROUND_Y]
        val floorH = metrics[METRIC_FLOOR_H]
        val px = metrics[METRIC_PIXEL_SCALE]

        // Apply subtle 2px completion screen-shake across the scene
        translate(left = controller.shakeOffsetX, top = controller.shakeOffsetY) {
            // 1. Sunlit pixel sky, sun, drifting clouds & skyline
            drawSunlitBackdrop(groundY = groundY, px = px, elapsedSec = controller.elapsedSec)

            // 2. Tall animated Yellow Tower Crane rising beside the right edge of the skyscraper
            drawYellowTowerCrane(
                towerLeft = towerLeft,
                towerRight = towerRight,
                groundY = groundY,
                floorH = floorH,
                px = px,
                crane = crane,
                sprites = sprites,
            )

            // 3. Built tower floors (with slide-in + fade transition for the newly finished top floor)
            drawCompletedTowerFloors(
                towerLeft = towerLeft,
                towerRight = towerRight,
                groundY = groundY,
                floorH = floorH,
                px = px,
                controller = controller,
            )

            // 4. Active terracotta-red steel truss construction floor + props + hard-hat workers
            if (controller.phase == FloorConstructionPhase.BUILDING) {
                val buildTop = groundY - controller.activeFloorNumber * floorH
                drawConstructionTrussFloor(
                    left = towerLeft,
                    right = towerRight,
                    top = buildTop,
                    floorH = floorH,
                    px = px,
                    controller = controller,
                    sprites = sprites,
                )
            }

            // 5. Celebration dust puffs & golden pixel sparkles bursting across the finished slab
            if (controller.activeParticleCount > 0) {
                val burstFloorBottom = groundY - (controller.completedFloors - 1).coerceAtLeast(0) * floorH
                drawCelebrationParticles(
                    left = towerLeft,
                    right = towerRight,
                    floorBottomY = burstFloorBottom,
                    px = px,
                    controller = controller,
                    sprites = sprites,
                )
            }
        }
    }

    private fun DrawScope.drawSunlitBackdrop(groundY: Float, px: Float, elapsedSec: Float) {
        val w = size.width
        val h = size.height
        val bandH = groundY / 5f
        drawRect(SkyBand0, Offset(0f, 0f), Size(w, bandH + 1f))
        drawRect(SkyBand1, Offset(0f, bandH), Size(w, bandH + 1f))
        drawRect(SkyBand2, Offset(0f, bandH * 2f), Size(w, bandH + 1f))
        drawRect(SkyBand3, Offset(0f, bandH * 3f), Size(w, bandH + 1f))
        drawRect(SkyHorizonWarm, Offset(0f, bandH * 4f), Size(w, groundY - bandH * 4f + 2f))

        // Pixel sunlit sun upper-left
        val sunX = w * 0.14f
        val sunY = h * 0.13f
        val haloS = px * 11f
        val coreS = px * 6f
        drawRect(SunHalo, Offset(sunX - haloS * 0.5f, sunY - haloS * 0.5f), Size(haloS, haloS))
        drawRect(SunCore, Offset(sunX - coreS * 0.5f, sunY - coreS * 0.5f), Size(coreS, coreS))

        // Crisp slow-drifting pixel clouds
        val drift = (elapsedSec * px * 1.4f) % (w + px * 42f)
        drawPixelCloud((drift - px * 28f), h * 0.17f, px * 1.1f)
        drawPixelCloud(((drift + w * 0.52f) % (w + px * 42f)) - px * 24f, h * 0.25f, px * 0.9f)

        // Distant sunlit city silhouette
        var bx = 0f
        var idx = 0
        while (bx < w) {
            val bw = px * (10f + (idx * 5 % 9))
            val bh = px * (14f + (idx * 11 % 22))
            val isMid = (idx and 1) == 0
            drawRect(
                color = if (isMid) CityMid else CityFar,
                topLeft = Offset(bx, groundY - bh),
                size = Size(bw - px * 0.8f, bh),
            )
            // Subtle sunlit window dots
            var wy = groundY - bh + px * 2f
            while (wy < groundY - px * 3f) {
                var wx = bx + px * 2f
                while (wx < bx + bw - px * 3f) {
                    drawRect(CityWin, Offset(wx, wy), Size(px * 1.4f, px * 1.6f))
                    wx += px * 3.2f
                }
                wy += px * 3.6f
            }
            bx += bw
            idx++
        }

        // Ground street, sidewalk & grass strip
        drawRect(GrassEdge, Offset(0f, groundY - px * 1.2f), Size(w, px * 1.4f))
        drawRect(SidewalkLight, Offset(0f, groundY), Size(w, px * 2.5f))
        drawRect(StreetAsphalt, Offset(0f, groundY + px * 2.5f), Size(w, (h - groundY).coerceAtLeast(0f)))
    }

    private fun DrawScope.drawPixelCloud(x: Float, y: Float, unit: Float) {
        drawRect(CloudShade, Offset(x + unit, y + unit * 2.4f), Size(unit * 14f, unit * 1.6f))
        drawRect(CloudWhite, Offset(x, y + unit * 1.2f), Size(unit * 15f, unit * 2f))
        drawRect(CloudWhite, Offset(x + unit * 3f, y), Size(unit * 8f, unit * 1.6f))
    }

    private fun DrawScope.drawCompletedTowerFloors(
        towerLeft: Float,
        towerRight: Float,
        groundY: Float,
        floorH: Float,
        px: Float,
        controller: FloorConstructionController,
    ) {
        val towerW = towerRight - towerLeft
        val completed = controller.completedFloors
        val isRevealingTop = controller.phase == FloorConstructionPhase.COMPLETING

        // Outer structural shell behind permanently settled floors
        val stableCount = if (isRevealingTop) (completed - 1).coerceAtLeast(0) else completed
        if (stableCount > 0) {
            val stableTop = groundY - stableCount * floorH
            drawRect(
                color = ShellFrame,
                topLeft = Offset(towerLeft - px, stableTop - px),
                size = Size(towerW + px * 2f, stableCount * floorH + px),
            )
        }

        for (floorNum in 1..completed) {
            val isNewTop = isRevealingTop && floorNum == completed
            val floorTop = groundY - floorNum * floorH
            val alpha = if (isNewTop) controller.slabRevealProgress.coerceIn(0f, 1f) else 1f
            val slideOffsetY = if (isNewTop) (1f - controller.slabRevealProgress) * (-floorH * 0.35f) else 0f

            // If still revealing top floor, keep fading red truss silhouette underneath for seamless transition
            if (isNewTop && alpha < 0.92f) {
                val trussFade = (1f - alpha).coerceIn(0f, 1f)
                drawRect(
                    color = TrussMain.copy(alpha = trussFade * 0.7f),
                    topLeft = Offset(towerLeft, floorTop),
                    size = Size(towerW, px * 1.6f),
                )
            }

            translate(left = 0f, top = slideOffsetY) {
                drawFinishedRoomFloor(
                    left = towerLeft,
                    top = floorTop,
                    width = towerW,
                    floorH = floorH,
                    px = px,
                    floorNum = floorNum,
                    alpha = alpha,
                )
            }
        }

        // Crisp concrete roof parapet on top of the highest stable/completed floor when NOT building
        if (controller.phase != FloorConstructionPhase.BUILDING && completed > 0) {
            val roofY = groundY - completed * floorH
            val roofAlpha = if (isRevealingTop) controller.slabRevealProgress else 1f
            drawRect(
                color = SlabConcrete.copy(alpha = roofAlpha),
                topLeft = Offset(towerLeft - px * 1.5f, roofY - px * 2.2f),
                size = Size(towerW + px * 3f, px * 2.4f),
            )
            drawRect(
                color = SlabHighlight.copy(alpha = roofAlpha),
                topLeft = Offset(towerLeft - px * 1.5f, roofY - px * 2.2f),
                size = Size(towerW + px * 3f, px * 0.9f),
            )
        }
    }

    private fun DrawScope.drawFinishedRoomFloor(
        left: Float,
        top: Float,
        width: Float,
        floorH: Float,
        px: Float,
        floorNum: Int,
        alpha: Float,
    ) {
        val slabH = (px * 1.8f).coerceAtLeast(3f)
        val wallColor = when (floorNum % 3) {
            1 -> WallCream
            2 -> WallSky
            else -> WallMint
        }.copy(alpha = alpha)

        // Outer side pillars
        drawRect(ShellFrame.copy(alpha = alpha), Offset(left - px, top), Size(width + px * 2f, floorH))
        // Interior room back wall
        drawRect(wallColor, Offset(left, top + slabH), Size(width, floorH - slabH))

        // Divided bays (3 sunlit rooms per floor)
        val bays = 3
        val bayW = width / bays
        for (b in 0 until bays) {
            val bx = left + b * bayW
            if (b > 0) {
                drawRect(ShellFrame.copy(alpha = alpha), Offset(bx - px * 0.5f, top + slabH), Size(px, floorH - slabH))
            }
            // Sunlit window
            val winW = bayW * 0.42f
            val winH = (floorH - slabH) * 0.44f
            val winX = bx + bayW * 0.14f
            val winY = top + slabH + (floorH - slabH) * 0.16f
            drawRect(ShellFrame.copy(alpha = alpha), Offset(winX - 1f, winY - 1f), Size(winW + 2f, winH + 2f))
            drawRect(WindowGlass.copy(alpha = alpha), Offset(winX, winY), Size(winW, winH))
            drawRect(WindowGlint.copy(alpha = alpha), Offset(winX + px * 0.6f, winY + px * 0.6f), Size(winW * 0.25f, winH * 0.45f))

            // Cozy desk/sofa + potted plant interior silhouettes
            val floorY = top + floorH
            drawRect(
                color = FurnitureWood.copy(alpha = alpha),
                topLeft = Offset(bx + bayW * 0.58f, floorY - px * 3.4f),
                size = Size(bayW * 0.28f, px * 3.4f),
            )
            drawRect(
                color = PlantGreen.copy(alpha = alpha),
                topLeft = Offset(bx + bayW * 0.16f, floorY - px * 4.2f),
                size = Size(px * 2.6f, px * 2.4f),
            )
            drawRect(
                color = TrussMain.copy(alpha = alpha),
                topLeft = Offset(bx + bayW * 0.19f, floorY - px * 1.8f),
                size = Size(px * 2.0f, px * 1.8f),
            )
        }

        // Top floor slab + 1px highlight
        drawRect(SlabConcrete.copy(alpha = alpha), Offset(left, top), Size(width, slabH))
        drawRect(SlabHighlight.copy(alpha = alpha), Offset(left, top), Size(width, (px * 0.6f).coerceAtLeast(1.5f)))
    }

    /**
     * Renders the terracotta-red industrial steel truss frame (`#C85032` with `#E06D4F` highlights
     * and diagonal X cross-bracing), stacked props, and hard-hat pixel workers walking along the girder.
     */
    private fun DrawScope.drawConstructionTrussFloor(
        left: Float,
        right: Float,
        top: Float,
        floorH: Float,
        px: Float,
        controller: FloorConstructionController,
        sprites: ConstructionSpritePack,
    ) {
        val width = right - left
        val bottom = top + floorH
        val beamThick = (px * 2.0f).coerceAtLeast(4f)
        val hiThick = (px * 0.7f).coerceAtLeast(1.5f)
        val braceStroke = (px * 0.9f).coerceAtLeast(2f)

        // Subtle airy construction site tint behind the open steel truss
        drawRect(TrussBackdrop, Offset(left, top), Size(width, floorH))

        // 5 structural truss bays across the top floor width
        val bayCount = 5
        val bayW = width / bayCount
        for (i in 0 until bayCount) {
            val bx0 = left + i * bayW
            val bx1 = bx0 + bayW

            // Diagonal X cross-bracing inside each bay
            drawLine(
                color = TrussShadow,
                start = Offset(bx0 + beamThick * 0.4f, top + beamThick),
                end = Offset(bx1 - beamThick * 0.4f, bottom - beamThick * 0.6f),
                strokeWidth = braceStroke,
            )
            drawLine(
                color = TrussMain,
                start = Offset(bx0 + beamThick * 0.4f, top + beamThick - 1f),
                end = Offset(bx1 - beamThick * 0.4f, bottom - beamThick * 0.6f - 1f),
                strokeWidth = braceStroke * 0.7f,
            )
            drawLine(
                color = TrussMain,
                start = Offset(bx1 - beamThick * 0.4f, top + beamThick),
                end = Offset(bx0 + beamThick * 0.4f, bottom - beamThick * 0.6f),
                strokeWidth = braceStroke * 0.8f,
            )
            drawLine(
                color = TrussHighlight,
                start = Offset(bx1 - beamThick * 0.4f, top + beamThick - 1f),
                end = Offset(bx0 + beamThick * 0.4f, bottom - beamThick * 0.6f - 1f),
                strokeWidth = braceStroke * 0.35f,
            )
        }

        // Vertical steel I-beam columns at every bay divider
        for (i in 0..bayCount) {
            val vx = left + i * bayW - beamThick * 0.5f
            drawRect(TrussShadow, Offset(vx, top), Size(beamThick, floorH))
            drawRect(TrussMain, Offset(vx, top), Size(beamThick * 0.82f, floorH))
            drawRect(TrussHighlight, Offset(vx, top), Size(hiThick, floorH))
        }

        // Top & bottom horizontal terracotta steel I-beams
        drawRect(TrussShadow, Offset(left - px, top), Size(width + px * 2f, beamThick))
        drawRect(TrussMain, Offset(left - px, top), Size(width + px * 2f, beamThick * 0.78f))
        drawRect(TrussHighlight, Offset(left - px, top), Size(width + px * 2f, hiThick))

        val girderTop = bottom - beamThick
        drawRect(TrussShadow, Offset(left - px, girderTop), Size(width + px * 2f, beamThick))
        drawRect(TrussMain, Offset(left - px, girderTop), Size(width + px * 2f, beamThick * 0.78f))
        drawRect(TrussHighlight, Offset(left - px, girderTop), Size(width + px * 2f, hiThick))

        // Construction Props resting on top of the lower steel girder (FilterQuality.None)
        val deckY = girderTop
        val propScale = (px * 0.72f).coerceIn(1.5f, 3.2f)
        drawCrispSprite(
            image = sprites.woodPallet,
            left = left + width * 0.08f,
            bottom = deckY,
            scale = propScale,
        )
        drawCrispSprite(
            image = sprites.redToolbox,
            left = left + width * 0.32f,
            bottom = deckY,
            scale = propScale,
        )
        drawCrispSprite(
            image = sprites.brickPile,
            left = left + width * 0.56f,
            bottom = deckY,
            scale = propScale,
        )
        drawCrispSprite(
            image = sprites.trafficCone,
            left = left + width * 0.78f,
            bottom = deckY,
            scale = propScale,
        )
        drawCrispSprite(
            image = sprites.redToolbox,
            left = left + width * 0.86f,
            bottom = deckY,
            scale = propScale * 0.9f,
        )

        // Patrolling pixel workers in yellow hard hats walking along the girder
        val workerScale = (px * 0.75f).coerceIn(1.6f, 3.4f)
        val wDrawW = (sprites.workerWalkFrames[0].width * workerScale).roundToInt()
        val wDrawH = (sprites.workerWalkFrames[0].height * workerScale).roundToInt()
        for (i in 0 until FloorConstructionController.WORKER_COUNT) {
            val wx = left + controller.workerNormX[i] * width
            val frameIdx = if (controller.workerPauseTimer[i] > 0f) {
                1
            } else {
                ((controller.workerWalkPhase[i].toInt()) and 3)
            }
            val sprite = sprites.workerWalkFrames[frameIdx]
            val dstLeft = (wx - wDrawW * 0.5f).roundToInt()
            val dstTop = (deckY - wDrawH).roundToInt()
            if (controller.workerDir[i] < 0f) {
                scale(scaleX = -1f, scaleY = 1f, pivot = Offset(wx, deckY - wDrawH * 0.5f)) {
                    drawImage(
                        image = sprite,
                        dstOffset = IntOffset(dstLeft, dstTop),
                        dstSize = IntSize(wDrawW, wDrawH),
                        filterQuality = FilterQuality.None,
                    )
                }
            } else {
                drawImage(
                    image = sprite,
                    dstOffset = IntOffset(dstLeft, dstTop),
                    dstSize = IntSize(wDrawW, wDrawH),
                    filterQuality = FilterQuality.None,
                )
            }
        }
    }

    /**
     * Draws the tall yellow lattice Tower Crane beside the right side of the skyscraper with:
     * - Dynamic mast extending upward as floors grow
     * - Operator cab, peaked cathead, counter-jib & concrete counterweight
     * - Horizontal jib arm spanning over the building + moving trolley
     * - Swaying steel cable + hook + suspended red steel beam / brick pallet (`sin(time)`)
     */
    private fun DrawScope.drawYellowTowerCrane(
        towerLeft: Float,
        towerRight: Float,
        groundY: Float,
        floorH: Float,
        px: Float,
        crane: TowerCraneController,
        sprites: ConstructionSpritePack,
    ) {
        val mastW = (px * 5.2f).coerceAtLeast(11f)
        val mastLeft = towerRight + px * 3.5f
        val mastRight = mastLeft + mastW
        val mastCenterX = mastLeft + mastW * 0.5f
        val mastTopY = groundY - crane.mastTopFloor * floorH
        val railW = (px * 1.15f).coerceAtLeast(2.2f)
        val braceW = (px * 0.8f).coerceAtLeast(1.6f)

        // Concrete crane foundation pad at ground level
        drawRect(
            color = CounterweightGray,
            topLeft = Offset(mastLeft - px * 2f, groundY - px * 2.5f),
            size = Size(mastW + px * 4f, px * 2.8f),
        )
        drawRect(
            color = CounterweightHi,
            topLeft = Offset(mastLeft - px * 2f, groundY - px * 2.5f),
            size = Size(mastW + px * 4f, px * 0.8f),
        )

        // Vertical lattice mast segments (yellow #FACC15 / #CA8A04)
        val segH = mastW * 1.05f
        var sy = groundY - px * 2.5f
        var flip = false
        while (sy > mastTopY) {
            val segTop = (sy - segH).coerceAtLeast(mastTopY)
            // Diagonal lattice brace
            if (flip) {
                drawLine(CraneAmberShade, Offset(mastLeft + railW * 0.5f, sy), Offset(mastRight - railW * 0.5f, segTop), braceW)
                drawLine(CraneYellow, Offset(mastLeft + railW * 0.5f, sy - 1f), Offset(mastRight - railW * 0.5f, segTop - 1f), braceW * 0.6f)
            } else {
                drawLine(CraneAmberShade, Offset(mastRight - railW * 0.5f, sy), Offset(mastLeft + railW * 0.5f, segTop), braceW)
                drawLine(CraneYellow, Offset(mastRight - railW * 0.5f, sy - 1f), Offset(mastLeft + railW * 0.5f, segTop - 1f), braceW * 0.6f)
            }
            // Horizontal rung
            drawRect(CraneAmberShade, Offset(mastLeft, segTop), Size(mastW, railW * 0.85f))
            drawRect(CraneYellow, Offset(mastLeft, segTop), Size(mastW, railW * 0.5f))
            sy = segTop
            flip = !flip
        }

        // Left & right main yellow vertical mast chords
        drawRect(CraneYellow, Offset(mastLeft, mastTopY), Size(railW, groundY - px * 2.5f - mastTopY))
        drawRect(CraneYellowHi, Offset(mastLeft, mastTopY), Size(railW * 0.45f, groundY - px * 2.5f - mastTopY))
        drawRect(CraneAmberShade, Offset(mastRight - railW, mastTopY), Size(railW, groundY - px * 2.5f - mastTopY))
        drawRect(CraneYellow, Offset(mastRight - railW, mastTopY), Size(railW * 0.5f, groundY - px * 2.5f - mastTopY))

        // Horizontal lattice jib arm stretching left across the full skyscraper width
        val jibH = (px * 4.2f).coerceAtLeast(9f)
        val jibTopY = mastTopY - jibH * 0.5f
        val jibBotY = jibTopY + jibH
        val jibLeftX = (towerLeft - px * 2f).coerceAtLeast(px * 2f)
        val counterRightX = (mastRight + px * 14f).coerceAtMost(size.width - px * 1.5f)
        val totalJibW = counterRightX - jibLeftX

        // Peaked cathead apex above mast
        val apexY = jibTopY - px * 9f
        drawLine(CraneYellow, Offset(mastLeft, jibTopY), Offset(mastCenterX, apexY), railW)
        drawLine(CraneAmberShade, Offset(mastRight, jibTopY), Offset(mastCenterX, apexY), railW)
        // Tension stay cables from apex to jib & counter-jib
        drawLine(CableSteel, Offset(mastCenterX, apexY), Offset(jibLeftX + totalJibW * 0.22f, jibTopY), braceW * 0.7f)
        drawLine(CableSteel, Offset(mastCenterX, apexY), Offset(counterRightX - px * 2f, jibTopY), braceW * 0.7f)

        // Jib lattice zig-zag web
        val jibStep = jibH * 1.15f
        var jx = jibLeftX
        var jFlip = false
        while (jx < counterRightX - jibStep * 0.3f) {
            val jNext = (jx + jibStep).coerceAtMost(counterRightX)
            if (jFlip) {
                drawLine(CraneAmberShade, Offset(jx, jibBotY), Offset(jNext, jibTopY), braceW)
                drawLine(CraneYellow, Offset(jx, jibBotY - 1f), Offset(jNext, jibTopY - 1f), braceW * 0.55f)
            } else {
                drawLine(CraneAmberShade, Offset(jx, jibTopY), Offset(jNext, jibBotY), braceW)
                drawLine(CraneYellow, Offset(jx, jibTopY - 1f), Offset(jNext, jibBotY - 1f), braceW * 0.55f)
            }
            jx = jNext
            jFlip = !jFlip
        }

        // Top & bottom jib chords
        drawRect(CraneYellow, Offset(jibLeftX, jibTopY), Size(totalJibW, railW))
        drawRect(CraneYellowHi, Offset(jibLeftX, jibTopY), Size(totalJibW, railW * 0.45f))
        drawRect(CraneAmberShade, Offset(jibLeftX, jibBotY - railW), Size(totalJibW, railW))
        drawRect(CraneYellow, Offset(jibLeftX, jibBotY - railW), Size(totalJibW, railW * 0.55f))

        // Concrete counterweight block on counter-jib right end
        val cwW = (counterRightX - mastRight - px * 2f).coerceAtLeast(px * 6f)
        drawRect(CounterweightGray, Offset(counterRightX - cwW, jibTopY - px * 1.5f), Size(cwW, jibH + px * 2.2f))
        drawRect(CounterweightHi, Offset(counterRightX - cwW, jibTopY - px * 1.5f), Size(cwW, px * 1.1f))
        drawRect(CraneDark, Offset(counterRightX - cwW, jibBotY + px * 0.3f), Size(cwW, px * 0.8f))

        // Crane operator cab mounted on front of mast right beneath the jib (FilterQuality.None)
        val cabScale = (px * 0.55f).coerceIn(1.3f, 2.5f)
        val cabW = (sprites.craneCab.width * cabScale).roundToInt()
        val cabH = (sprites.craneCab.height * cabScale).roundToInt()
        drawImage(
            image = sprites.craneCab,
            dstOffset = IntOffset((mastLeft - cabW * 0.65f).roundToInt(), (jibBotY - px * 0.5f).roundToInt()),
            dstSize = IntSize(cabW, cabH),
            filterQuality = FilterQuality.None,
        )

        // Horizontal trolley sliding along jib arm above the tower
        val spanStart = mastLeft - px * 3f
        val spanEnd = jibLeftX + px * 5f
        val trolleyX = spanStart + (spanEnd - spanStart) * crane.trolleyNormX
        val trolleyW = px * 5.2f
        val trolleyH = px * 2.2f
        drawRect(CraneDark, Offset(trolleyX - trolleyW * 0.5f, jibBotY - px * 0.4f), Size(trolleyW, trolleyH))
        drawRect(CraneYellow, Offset(trolleyX - trolleyW * 0.36f, jibBotY), Size(trolleyW * 0.72f, trolleyH * 0.6f))

        // Swaying twin steel cable + pulley hook + suspended load (pendulum via sin(time))
        val cableAnchorX = trolleyX
        val cableAnchorY = jibBotY + trolleyH * 0.8f
        val maxCableLen = (floorH * 1.18f).coerceAtLeast(px * 12f)
        val cableLen = maxCableLen * crane.cableDropNorm
        val angle = crane.pendulumAngleRad
        val hookCenterX = cableAnchorX + sin(angle) * cableLen
        val hookCenterY = cableAnchorY + cos(angle) * cableLen

        drawLine(
            color = CableSteel,
            start = Offset(cableAnchorX - px * 0.6f, cableAnchorY),
            end = Offset(hookCenterX - px * 0.4f, hookCenterY),
            strokeWidth = (px * 0.5f).coerceAtLeast(1.2f),
        )
        drawLine(
            color = CableSteel,
            start = Offset(cableAnchorX + px * 0.6f, cableAnchorY),
            end = Offset(hookCenterX + px * 0.4f, hookCenterY),
            strokeWidth = (px * 0.5f).coerceAtLeast(1.2f),
        )

        val deg = angle * (180f / kotlin.math.PI.toFloat())
        val hookScale = (px * 0.7f).coerceIn(1.5f, 3.0f)
        val hookW = (sprites.craneHook.width * hookScale).roundToInt()
        val hookH = (sprites.craneHook.height * hookScale).roundToInt()

        rotate(degrees = -deg, pivot = Offset(hookCenterX, hookCenterY)) {
            drawImage(
                image = sprites.craneHook,
                dstOffset = IntOffset((hookCenterX - hookW * 0.5f).roundToInt(), (hookCenterY - hookH * 0.25f).roundToInt()),
                dstSize = IntSize(hookW, hookH),
                filterQuality = FilterQuality.None,
            )

            // Suspended red steel beam or brick pallet while actively building/completing
            if (crane.carryingLoad && crane.loadAlpha > 0.02f) {
                val loadSprite = if (crane.currentLoadType == TowerCraneController.LOAD_RED_STEEL_BEAM) {
                    sprites.suspendedBeam
                } else {
                    sprites.suspendedPallet
                }
                val loadScale = (px * 0.82f).coerceIn(1.7f, 3.5f)
                val loadW = (loadSprite.width * loadScale).roundToInt()
                val loadH = (loadSprite.height * loadScale).roundToInt()
                drawImage(
                    image = loadSprite,
                    dstOffset = IntOffset(
                        (hookCenterX - loadW * 0.5f).roundToInt(),
                        (hookCenterY + hookH * 0.55f).roundToInt(),
                    ),
                    dstSize = IntSize(loadW, loadH),
                    alpha = crane.loadAlpha,
                    filterQuality = FilterQuality.None,
                )
            }
        }
    }

    /** Draws rising pixel dust puffs & golden star sparkles during completion bursts. */
    private fun DrawScope.drawCelebrationParticles(
        left: Float,
        right: Float,
        floorBottomY: Float,
        px: Float,
        controller: FloorConstructionController,
        sprites: ConstructionSpritePack,
    ) {
        val width = right - left
        for (i in 0 until FloorConstructionController.MAX_PARTICLES) {
            if (!controller.particleActive[i]) continue
            val lifeRatio = (controller.particleLife[i] / controller.particleMaxLife[i]).coerceIn(0f, 1f)
            val pxX = left + controller.particleNormX[i] * width
            val pxY = floorBottomY + controller.particleOffsetY[i] * (px * 0.55f)

            if (controller.particleType[i] == FloorConstructionController.PARTICLE_DUST) {
                val puffSize = controller.particleSize[i] * px * (1.25f - lifeRatio * 0.35f)
                val dustColor = when (controller.particleColorVariant[i]) {
                    0 -> Dust0
                    1 -> Dust1
                    else -> Dust2
                }.copy(alpha = (lifeRatio * 0.85f).coerceIn(0f, 1f))
                drawRect(
                    color = dustColor,
                    topLeft = Offset(pxX - puffSize * 0.5f, pxY - puffSize * 0.5f),
                    size = Size(puffSize, puffSize),
                )
            } else {
                val starSize = (sprites.sparkleStar.width * controller.particleSize[i] * px * 0.38f)
                    .roundToInt()
                    .coerceAtLeast(4)
                drawImage(
                    image = sprites.sparkleStar,
                    dstOffset = IntOffset((pxX - starSize * 0.5f).roundToInt(), (pxY - starSize * 0.5f).roundToInt()),
                    dstSize = IntSize(starSize, starSize),
                    alpha = lifeRatio,
                    filterQuality = FilterQuality.None,
                )
            }
        }
    }

    private fun DrawScope.drawCrispSprite(
        image: androidx.compose.ui.graphics.ImageBitmap,
        left: Float,
        bottom: Float,
        scale: Float,
    ) {
        val dw = (image.width * scale).roundToInt()
        val dh = (image.height * scale).roundToInt()
        drawImage(
            image = image,
            dstOffset = IntOffset(left.roundToInt(), (bottom - dh).roundToInt()),
            dstSize = IntSize(dw, dh),
            filterQuality = FilterQuality.None,
        )
    }
}
