package com.skytower.tycoon.engine.environment

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.sin

/**
 * Allocation-free procedural parallax city skyline, pixel clouds, twinkling stars, rising sun,
 * and crescent moon renderer for Jetpack Compose [DrawScope].
 *
 * All skyscraper geometry, window light thresholds, clouds, and star coordinates are generated
 * once from a fixed deterministic seed into flat primitive arrays—zero heap allocations in
 * [update] or any `draw*()` call.
 */
class SkylineRenderer(seed: Int = 2026) {

    // Deterministic XorShift32 PRNG used ONLY during init.
    private var rng = if (seed == 0) 0x1A2B3C4D else seed

    // --- Stars (42 fixed 1px pixel stars) ---
    private val starNormX = FloatArray(STAR_COUNT)
    private val starNormY = FloatArray(STAR_COUNT)
    private val starPhase = FloatArray(STAR_COUNT)
    private val starSpeed = FloatArray(STAR_COUNT)

    // --- Drifting Pixel Clouds (10 clouds with varying speeds/sizes) ---
    private val cloudNormX = FloatArray(CLOUD_COUNT)
    private val cloudNormY = FloatArray(CLOUD_COUNT)
    private val cloudUnitsW = IntArray(CLOUD_COUNT)
    private val cloudSpeed = FloatArray(CLOUD_COUNT)

    // --- 2 Parallax Skyscraper Layers (Far = 18 buildings, Near = 14 buildings) ---
    private val farX = FloatArray(FAR_BUILDINGS)
    private val farW = FloatArray(FAR_BUILDINGS)
    private val farH = FloatArray(FAR_BUILDINGS)
    private val farHasSpire = BooleanArray(FAR_BUILDINGS)

    private val nearX = FloatArray(NEAR_BUILDINGS)
    private val nearW = FloatArray(NEAR_BUILDINGS)
    private val nearH = FloatArray(NEAR_BUILDINGS)
    private val nearCols = IntArray(NEAR_BUILDINGS)
    private val nearRows = IntArray(NEAR_BUILDINGS)

    private var elapsedTimeSec = 0f

    init {
        for (i in 0 until STAR_COUNT) {
            starNormX[i] = nextFloat()
            starNormY[i] = nextFloat() * 0.56f
            starPhase[i] = nextFloat() * (PI.toFloat() * 2f)
            starSpeed[i] = 1.4f + nextFloat() * 2.6f
        }

        for (i in 0 until CLOUD_COUNT) {
            cloudNormX[i] = nextFloat()
            cloudNormY[i] = 0.08f + nextFloat() * 0.34f
            cloudUnitsW[i] = 10 + nextInt(10)
            cloudSpeed[i] = 0.008f + nextFloat() * 0.018f
        }

        var cursorFar = -0.05f
        for (i in 0 until FAR_BUILDINGS) {
            val w = 0.055f + nextFloat() * 0.055f
            farX[i] = cursorFar
            farW[i] = w
            farH[i] = 0.22f + nextFloat() * 0.30f
            farHasSpire[i] = nextFloat() > 0.62f
            cursorFar += w * 0.88f
        }

        var cursorNear = -0.06f
        for (i in 0 until NEAR_BUILDINGS) {
            val w = 0.07f + nextFloat() * 0.07f
            val h = 0.16f + nextFloat() * 0.22f
            nearX[i] = cursorNear
            nearW[i] = w
            nearH[i] = h
            nearCols[i] = 3 + nextInt(3)
            nearRows[i] = 4 + nextInt(6)
            cursorNear += w * 0.92f
        }
    }

    /** Advances drifting clouds & star twinkle phase with zero allocations. */
    fun update(dt: Float) {
        if (dt <= 0f) return
        elapsedTimeSec += dt
        for (i in 0 until CLOUD_COUNT) {
            var nx = cloudNormX[i] + cloudSpeed[i] * dt
            if (nx > 1.25f) nx = -0.25f
            cloudNormX[i] = nx
        }
    }

    /**
     * Renders the 3-stop pixel-stepped sky gradient with zero [Brush]/[List] allocations per frame.
     */
    fun drawSky(
        scope: DrawScope,
        palette: EnvironmentPalette,
        horizonY: Float,
    ) {
        val w = scope.size.width
        val h = horizonY.coerceAtLeast(1f)
        val bandH = h / SKY_BANDS
        val halfBands = SKY_BANDS / 2

        for (i in 0 until SKY_BANDS) {
            val col = if (i < halfBands) {
                val t = i.toFloat() / halfBands.toFloat()
                lerp(palette.skyTop, palette.skyMid, t)
            } else {
                val t = (i - halfBands).toFloat() / (SKY_BANDS - halfBands).toFloat()
                lerp(palette.skyMid, palette.skyBottom, t)
            }
            scope.drawRect(
                color = col,
                topLeft = Offset(0f, i * bandH),
                size = Size(w, bandH + 1f),
            )
        }
    }

    /** Renders twinkling 1px pixel stars, crescent pixel moon, and rising/arcing pixel sun. */
    fun drawCelestials(
        scope: DrawScope,
        palette: EnvironmentPalette,
        horizonY: Float,
        pixelSize: Float,
        rainIntensity: Float,
    ) {
        val w = scope.size.width
        val clearSkyFactor = (1f - rainIntensity * 0.85f).coerceIn(0f, 1f)

        // 1. Twinkling 1px pixel stars during Dusk/Night
        val starVisibility = ((palette.nightFactor - 0.25f) / 0.75f).coerceIn(0f, 1f) * clearSkyFactor
        if (starVisibility > 0.02f) {
            for (i in 0 until STAR_COUNT) {
                val twinkle = 0.4f + 0.6f * ((sin(elapsedTimeSec * starSpeed[i] + starPhase[i]) + 1f) * 0.5f)
                val alpha = (starVisibility * twinkle).coerceIn(0f, 1f)
                scope.drawRect(
                    color = Color.White.copy(alpha = alpha),
                    topLeft = Offset(starNormX[i] * w, starNormY[i] * horizonY),
                    size = Size(pixelSize, pixelSize),
                )
            }
        }

        // 2. Rising / arcing pixel Sun (Morning through Afternoon)
        if (palette.sunAltitude > 0.01f && clearSkyFactor > 0.05f) {
            val sx = w * (0.12f + palette.sunProgressX * 0.76f)
            val sy = horizonY * (0.72f - palette.sunAltitude * 0.56f)
            val sunAlpha = (palette.sunAltitude * 2.2f).coerceIn(0f, 1f) * clearSkyFactor
            val sunCore = lerp(SUN_MORNING_CORE, SUN_NOON_CORE, palette.sunAltitude)
            val u = pixelSize
            // Soft outer halo
            scope.drawRect(
                color = sunCore.copy(alpha = sunAlpha * 0.22f),
                topLeft = Offset(sx - 6f * u, sy - 6f * u),
                size = Size(12f * u, 12f * u),
            )
            // Pixel-stepped circular sun disc
            scope.drawRect(sunCore.copy(alpha = sunAlpha), Offset(sx - 3f * u, sy - 4f * u), Size(6f * u, 8f * u))
            scope.drawRect(sunCore.copy(alpha = sunAlpha), Offset(sx - 4f * u, sy - 3f * u), Size(8f * u, 6f * u))
            scope.drawRect(Color.White.copy(alpha = sunAlpha * 0.75f), Offset(sx - 2f * u, sy - 2f * u), Size(3f * u, 3f * u))
        }

        // 3. Crescent pixel Moon at Night
        if (starVisibility > 0.05f) {
            val mx = w * 0.80f
            val my = horizonY * 0.16f
            val u = pixelSize
            val moonCol = MOON_CREAM.copy(alpha = starVisibility)
            // Crescent moon constructed from crisp pixel blocks (no offscreen cutout layer needed!)
            scope.drawRect(moonCol, Offset(mx + 1f * u, my), Size(3f * u, 1f * u))
            scope.drawRect(moonCol, Offset(mx, my + 1f * u), Size(2f * u, 1f * u))
            scope.drawRect(moonCol, Offset(mx - 1f * u, my + 2f * u), Size(2f * u, 4f * u))
            scope.drawRect(moonCol, Offset(mx, my + 6f * u), Size(2f * u, 1f * u))
            scope.drawRect(moonCol, Offset(mx + 1f * u, my + 7f * u), Size(3f * u, 1f * u))
        }
    }

    /** Renders drifting pixel clouds that automatically darken as rain intensity increases. */
    fun drawClouds(
        scope: DrawScope,
        palette: EnvironmentPalette,
        horizonY: Float,
        pixelSize: Float,
    ) {
        val w = scope.size.width
        val u = pixelSize
        for (i in 0 until CLOUD_COUNT) {
            val cx = cloudNormX[i] * w
            val cy = cloudNormY[i] * horizonY
            val cw = cloudUnitsW[i] * u

            // Cloud underside shadow
            scope.drawRect(
                color = palette.cloudShadowColor,
                topLeft = Offset(cx, cy + 2f * u),
                size = Size(cw, 2f * u),
            )
            // Main fluffy pixel crown
            scope.drawRect(
                color = palette.cloudColor,
                topLeft = Offset(cx + u, cy + u),
                size = Size(cw - 2f * u, 2f * u),
            )
            scope.drawRect(
                color = palette.cloudColor,
                topLeft = Offset(cx + cw * 0.22f, cy),
                size = Size(cw * 0.48f, u),
            )
        }
    }

    /**
     * Renders both parallax city skyline layers with deterministic window grids that progressively
     * light up in warm amber (`#FDE68A`) during Dusk and Night.
     */
    fun drawSkyline(
        scope: DrawScope,
        palette: EnvironmentPalette,
        horizonY: Float,
        cameraOffsetX: Float,
        pixelSize: Float,
    ) {
        val w = scope.size.width
        val u = pixelSize

        // Layer 1 (Far Silhouette — slower 0.15x parallax)
        val farParallax = (cameraOffsetX * 0.15f) % w
        for (i in 0 until FAR_BUILDINGS) {
            val bx = wrapX(farX[i] * w - farParallax, w)
            val bw = farW[i] * w
            val bh = farH[i] * horizonY
            val by = horizonY - bh

            scope.drawRect(
                color = palette.farCityColor,
                topLeft = Offset(bx, by),
                size = Size(bw + 1f, bh),
            )
            if (farHasSpire[i]) {
                scope.drawRect(
                    color = palette.farCityColor,
                    topLeft = Offset(bx + bw * 0.45f, by - 5f * u),
                    size = Size(u, 5f * u),
                )
            }

            // Subtle distant amber windows at dusk/night
            if (palette.windowGlowFactor > 0.15f) {
                val winAlpha = ((palette.windowGlowFactor - 0.15f) * 0.65f).coerceIn(0f, 0.7f)
                val winCol = DayNightController.WINDOW_AMBER.copy(alpha = winAlpha)
                val cols = 3
                val rows = 5
                val stepX = bw / (cols + 1)
                val stepY = bh / (rows + 1)
                for (r in 1..rows) {
                    for (c in 1..cols) {
                        val threshold = deterministicCellHash(i, r, c)
                        if (palette.windowGlowFactor > threshold) {
                            scope.drawRect(
                                color = winCol,
                                topLeft = Offset(bx + c * stepX, by + r * stepY),
                                size = Size(u * 0.9f, u * 0.9f),
                            )
                        }
                    }
                }
            }
        }

        // Layer 2 (Near Silhouette — 0.35x parallax with sharper progressive amber window grids)
        val nearParallax = (cameraOffsetX * 0.35f) % w
        for (i in 0 until NEAR_BUILDINGS) {
            val bx = wrapX(nearX[i] * w - nearParallax, w)
            val bw = nearW[i] * w
            val bh = nearH[i] * horizonY
            val by = horizonY - bh

            scope.drawRect(
                color = palette.nearCityColor,
                topLeft = Offset(bx, by),
                size = Size(bw + 1f, bh),
            )
            // Crisp roof parapet rim
            scope.drawRect(
                color = palette.farCityColor,
                topLeft = Offset(bx, by),
                size = Size(bw + 1f, u),
            )

            val cols = nearCols[i]
            val rows = nearRows[i]
            val stepX = (bw - 2f * u) / cols.coerceAtLeast(1)
            val stepY = (bh - 3f * u) / rows.coerceAtLeast(1)
            val unlitWin = lerp(palette.nearCityColor, DayNightController.NIGHT_CITY_DARK, 0.35f)

            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    val threshold = deterministicCellHash(i + 37, r, c)
                    val isLit = palette.windowGlowFactor > threshold
                    val col = if (isLit) {
                        val brightness = ((palette.windowGlowFactor - threshold) * 3.5f).coerceIn(0.35f, 1f)
                        DayNightController.WINDOW_AMBER.copy(alpha = brightness)
                    } else {
                        unlitWin
                    }
                    scope.drawRect(
                        color = col,
                        topLeft = Offset(bx + u + c * stepX + u * 0.5f, by + 2f * u + r * stepY),
                        size = Size((stepX * 0.45f).coerceAtLeast(u), (stepY * 0.42f).coerceAtLeast(u)),
                    )
                }
            }
        }
    }

    private fun wrapX(x: Float, width: Float): Float {
        val margin = width * 0.16f
        val span = width + margin * 2f
        var wx = (x + margin) % span
        if (wx < 0f) wx += span
        return wx - margin
    }

    private fun deterministicCellHash(b: Int, r: Int, c: Int): Float {
        var h = (b * 73856093) xor (r * 19349663) xor (c * 83492791)
        h = (h xor (h ushr 13)) * 1274126177
        val norm = ((h xor (h ushr 16)) and 0x7FFF) / 32767f
        // Map into [0.12 .. 1.35] so ~70% of windows illuminate progressively during Dusk/Night
        return 0.12f + norm * 1.23f
    }

    private fun nextInt(bound: Int): Int {
        var x = rng
        x = x xor (x shl 13)
        x = x xor (x ushr 17)
        x = x xor (x shl 5)
        rng = x
        return (x and 0x7FFFFFFF) % bound
    }

    private fun nextFloat(): Float {
        var x = rng
        x = x xor (x shl 13)
        x = x xor (x ushr 17)
        x = x xor (x shl 5)
        rng = x
        return (x and 0x00FFFFFF) / 16777216f
    }

    companion object {
        private const val SKY_BANDS = 28
        private const val STAR_COUNT = 42
        private const val CLOUD_COUNT = 10
        private const val FAR_BUILDINGS = 18
        private const val NEAR_BUILDINGS = 14

        private val SUN_MORNING_CORE = Color(0xFFFFD166)
        private val SUN_NOON_CORE = Color(0xFFFFF3B0)
        private val MOON_CREAM = Color(0xFFFEF9C3)
    }
}
