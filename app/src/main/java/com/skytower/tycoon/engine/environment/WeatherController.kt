package com.skytower.tycoon.engine.environment

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope

/** Weather presets controlling overcast tint, rain particle density, splashes, and lightning. */
enum class WeatherState(val targetIntensity: Float, val label: String) {
    CLEAR(0f, "Clear"),
    RAIN(0.68f, "Rain"),
    STORM(1f, "Storm"),
}

/**
 * Strictly allocation-free Rain & Storm Weather controller for Jetpack Compose [DrawScope].
 *
 * Pre-allocates:
 * - **100 slanted raindrops** split into 2 parallax layers: **60 far dim slow drops** + **40 near bright fast drops**.
 * - **48 pixel splash slots** triggering a crisp 2-frame `v`-shaped splash whenever a near raindrop hits
 *   `towerRoofY` or `subwayTrackY`.
 * - **Lightning flash** (in [WeatherState.STORM] only): `alpha = 0.25f`, 80ms peak, 200ms decay, every 15–30s.
 */
class WeatherController(seed: Int = 9001) {

    var weatherState: WeatherState = WeatherState.CLEAR
        private set

    /** Smoothly interpolated 0f..1f intensity driving overcast sky tint & active drop count. */
    var rainIntensity: Float = 0f
        private set

    /** Current lightning screen-flash overlay alpha (0f..0.25f). */
    var lightningAlpha: Float = 0f
        private set

    // Allocation-free XorShift32 PRNG
    private var rng = if (seed == 0) 0x2F6E2B1 else seed

    // --- Pre-allocated 100-drop 2-layer rain pool (indices 0..59 = far, 60..99 = near) ---
    private val dropX = FloatArray(TOTAL_DROPS)
    private val dropY = FloatArray(TOTAL_DROPS)
    private val dropSpeedY = FloatArray(TOTAL_DROPS)
    private val dropSpeedX = FloatArray(TOTAL_DROPS)
    private val dropLen = FloatArray(TOTAL_DROPS)

    // --- Pre-allocated pixel splash pool ---
    private val splashActive = BooleanArray(MAX_SPLASHES)
    private val splashX = FloatArray(MAX_SPLASHES)
    private val splashY = FloatArray(MAX_SPLASHES)
    private val splashAge = FloatArray(MAX_SPLASHES)
    private var nextSplashCursor = 0

    // --- Lightning state machine ---
    private var lightningCooldownSec: Float = 15f + nextFloat() * 15f
    private var lightningTimerSec: Float = -1f

    private var initializedBounds = false

    init {
        for (i in 0 until TOTAL_DROPS) {
            val isNear = i >= FAR_DROP_COUNT
            dropX[i] = nextFloat() * 400f
            dropY[i] = nextFloat() * 600f
            if (isNear) {
                dropSpeedY[i] = 440f + nextFloat() * 140f
                dropSpeedX[i] = -78f - nextFloat() * 26f
                dropLen[i] = 11f + nextFloat() * 5f
            } else {
                dropSpeedY[i] = 240f + nextFloat() * 85f
                dropSpeedX[i] = -42f - nextFloat() * 16f
                dropLen[i] = 6f + nextFloat() * 3f
            }
        }
    }

    /** Transitions smoothly toward [state]. */
    fun setWeather(state: WeatherState) {
        weatherState = state
        if (state == WeatherState.STORM && lightningCooldownSec > 30f) {
            lightningCooldownSec = 15f + nextFloat() * 15f
        }
    }

    /** Immediately triggers a lightning flash (helpful for storm testing or scripted beats). */
    fun triggerLightning() {
        lightningTimerSec = 0f
        lightningAlpha = LIGHTNING_PEAK_ALPHA
    }

    /**
     * Advances rain intensity, 100-drop pool, collision splashes on [towerRoofY] & [subwayTrackY],
     * and storm lightning timing with zero heap allocations.
     */
    fun update(
        dt: Float,
        viewportWidth: Float,
        viewportHeight: Float,
        towerLeftX: Float,
        towerRightX: Float,
        towerRoofY: Float,
        subwayTrackY: Float,
    ) {
        if (dt <= 0f || viewportWidth <= 0f || viewportHeight <= 0f) return
        val clampedDt = if (dt > 0.05f) 0.05f else dt

        // Re-distribute initial normalized drops across real viewport once dimensions are known
        if (!initializedBounds) {
            initializedBounds = true
            for (i in 0 until TOTAL_DROPS) {
                dropX[i] = nextFloat() * viewportWidth
                dropY[i] = nextFloat() * viewportHeight
            }
        }

        // Smooth rainIntensity ramp
        val target = weatherState.targetIntensity
        val diff = target - rainIntensity
        val maxStep = clampedDt * INTENSITY_RAMP_PER_SEC
        rainIntensity = if (kotlin.math.abs(diff) <= maxStep) {
            target
        } else {
            rainIntensity + (if (diff > 0f) maxStep else -maxStep)
        }

        // Update lightning (STORM only: 80ms peak, 200ms decay, every 15..30s)
        updateLightning(clampedDt)

        // Update active splashes (2-frame crisp pixel v-splash)
        for (s in 0 until MAX_SPLASHES) {
            if (!splashActive[s]) continue
            splashAge[s] += clampedDt
            if (splashAge[s] >= SPLASH_TOTAL_SEC) {
                splashActive[s] = false
            }
        }

        if (rainIntensity <= 0.01f) return

        val stormBoost = if (weatherState == WeatherState.STORM) 1.25f else 1f
        val activeFar = (FAR_DROP_COUNT * rainIntensity).toInt()
        val activeNear = (NEAR_DROP_COUNT * rainIntensity).toInt()

        // Update Far Layer (0 .. activeFar - 1)
        for (i in 0 until activeFar) {
            dropX[i] += dropSpeedX[i] * stormBoost * clampedDt
            dropY[i] += dropSpeedY[i] * stormBoost * clampedDt
            if (dropY[i] > subwayTrackY + 12f || dropY[i] > viewportHeight) {
                respawnDrop(i, viewportWidth)
            } else if (dropX[i] < -20f) {
                dropX[i] += viewportWidth + 40f
            }
        }

        // Update Near Layer (FAR_DROP_COUNT .. FAR_DROP_COUNT + activeNear - 1) + Roof/Track Splashes
        val nearEnd = FAR_DROP_COUNT + activeNear
        for (i in FAR_DROP_COUNT until nearEnd) {
            val prevY = dropY[i]
            val nx = dropX[i] + dropSpeedX[i] * stormBoost * clampedDt
            val ny = dropY[i] + dropSpeedY[i] * stormBoost * clampedDt
            dropX[i] = nx
            dropY[i] = ny

            // Check impact with tower roof surface
            val hitRoof = prevY <= towerRoofY && ny >= towerRoofY && nx in towerLeftX..towerRightX
            // Check impact with subway track / ground level
            val hitTrack = prevY <= subwayTrackY && ny >= subwayTrackY

            when {
                hitRoof -> {
                    spawnSplash(nx, towerRoofY)
                    respawnDrop(i, viewportWidth)
                }
                hitTrack -> {
                    spawnSplash(nx, subwayTrackY)
                    respawnDrop(i, viewportWidth)
                }
                ny > viewportHeight -> respawnDrop(i, viewportWidth)
                nx < -24f -> dropX[i] = nx + viewportWidth + 48f
            }
        }
    }

    /** Renders the 60 far dim slow raindrops behind the foreground tower/near skyline. */
    fun drawFarRain(scope: DrawScope, pixelSize: Float) {
        if (rainIntensity <= 0.01f) return
        val activeFar = (FAR_DROP_COUNT * rainIntensity).toInt()
        val color = FAR_RAIN_COLOR.copy(alpha = (0.32f * rainIntensity).coerceIn(0f, 0.35f))
        val strokeW = (pixelSize * 0.55f).coerceAtLeast(1f)

        for (i in 0 until activeFar) {
            val x = dropX[i]
            val y = dropY[i]
            val len = dropLen[i]
            scope.drawLine(
                color = color,
                start = Offset(x, y),
                end = Offset(x - len * 0.22f, y + len),
                strokeWidth = strokeW,
            )
        }
    }

    /** Renders the 40 near bright fast raindrops and crisp 2-frame `v`-shaped pixel splashes. */
    fun drawNearRainAndSplashes(scope: DrawScope, pixelSize: Float) {
        if (rainIntensity > 0.01f) {
            val activeNear = (NEAR_DROP_COUNT * rainIntensity).toInt()
            val nearEnd = FAR_DROP_COUNT + activeNear
            val color = NEAR_RAIN_COLOR.copy(alpha = (0.68f * rainIntensity).coerceIn(0f, 0.75f))
            val strokeW = (pixelSize * 0.85f).coerceAtLeast(1.5f)

            for (i in FAR_DROP_COUNT until nearEnd) {
                val x = dropX[i]
                val y = dropY[i]
                val len = dropLen[i]
                scope.drawLine(
                    color = color,
                    start = Offset(x, y),
                    end = Offset(x - len * 0.24f, y + len),
                    strokeWidth = strokeW,
                )
            }
        }

        // Draw 2-frame pixel `v` splashes
        val u = pixelSize
        for (s in 0 until MAX_SPLASHES) {
            if (!splashActive[s]) continue
            val sx = splashX[s]
            val sy = splashY[s]
            val frame1 = splashAge[s] >= SPLASH_FRAME_SEC

            if (!frame1) {
                // Frame 0: compact bright `v` contact splash
                scope.drawRect(SPLASH_COLOR, Offset(sx - u, sy - 2f * u), Size(u, u))
                scope.drawRect(SPLASH_COLOR, Offset(sx, sy - u), Size(u, u))
                scope.drawRect(SPLASH_COLOR, Offset(sx + u, sy - 2f * u), Size(u, u))
            } else {
                // Frame 1: wider outward `v` droplets fading out
                val fade = SPLASH_FADE_COLOR
                scope.drawRect(fade, Offset(sx - 2f * u, sy - 3f * u), Size(u, u))
                scope.drawRect(fade, Offset(sx - u, sy - u), Size(u, u))
                scope.drawRect(fade, Offset(sx + u, sy - u), Size(u, u))
                scope.drawRect(fade, Offset(sx + 2f * u, sy - 3f * u), Size(u, u))
            }
        }
    }

    /** Renders the subtle storm lightning white flash overlay (`alpha <= 0.25f`). */
    fun drawLightningFlash(scope: DrawScope) {
        if (lightningAlpha <= 0.002f) return
        scope.drawRect(
            color = Color.White.copy(alpha = lightningAlpha),
            topLeft = Offset.Zero,
            size = scope.size,
        )
    }

    private fun updateLightning(dt: Float) {
        if (lightningTimerSec >= 0f) {
            lightningTimerSec += dt
            lightningAlpha = when {
                lightningTimerSec <= LIGHTNING_PEAK_SEC -> LIGHTNING_PEAK_ALPHA
                lightningTimerSec <= LIGHTNING_TOTAL_SEC -> {
                    val decayT = (lightningTimerSec - LIGHTNING_PEAK_SEC) / LIGHTNING_DECAY_SEC
                    LIGHTNING_PEAK_ALPHA * (1f - decayT).coerceIn(0f, 1f)
                }
                else -> {
                    lightningTimerSec = -1f
                    0f
                }
            }
            return
        }

        lightningAlpha = 0f
        if (weatherState != WeatherState.STORM) return

        lightningCooldownSec -= dt
        if (lightningCooldownSec <= 0f) {
            triggerLightning()
            lightningCooldownSec = 15f + nextFloat() * 15f
        }
    }

    private fun respawnDrop(index: Int, viewportWidth: Float) {
        dropX[index] = nextFloat() * (viewportWidth + 60f)
        dropY[index] = -nextFloat() * 40f - 8f
    }

    private fun spawnSplash(x: Float, y: Float) {
        val idx = nextSplashCursor
        nextSplashCursor = (idx + 1) % MAX_SPLASHES
        splashActive[idx] = true
        splashX[idx] = x
        splashY[idx] = y
        splashAge[idx] = 0f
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
        const val FAR_DROP_COUNT = 60
        const val NEAR_DROP_COUNT = 40
        const val TOTAL_DROPS = FAR_DROP_COUNT + NEAR_DROP_COUNT
        const val MAX_SPLASHES = 48

        private const val INTENSITY_RAMP_PER_SEC = 0.65f
        private const val SPLASH_FRAME_SEC = 0.075f
        private const val SPLASH_TOTAL_SEC = 0.16f

        const val LIGHTNING_PEAK_ALPHA = 0.25f
        const val LIGHTNING_PEAK_SEC = 0.080f
        const val LIGHTNING_DECAY_SEC = 0.200f
        private const val LIGHTNING_TOTAL_SEC = LIGHTNING_PEAK_SEC + LIGHTNING_DECAY_SEC

        private val FAR_RAIN_COLOR = Color(0xFF94A3B8)
        private val NEAR_RAIN_COLOR = Color(0xFFBAE6FD)
        private val SPLASH_COLOR = Color(0xCCEEF8FF)
        private val SPLASH_FADE_COLOR = Color(0x66BAE6FD)
    }
}
