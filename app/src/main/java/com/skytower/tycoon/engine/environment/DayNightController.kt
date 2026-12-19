package com.skytower.tycoon.engine.environment

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.sin

/** Debug time presets for instant keyframe inspection. */
enum class DayTimePreset(val hour: Float, val label: String) {
    MORNING(7.5f, "Morning"),
    NOON(12.5f, "Noon"),
    DUSK(17.8f, "Dusk"),
    NIGHT(22.5f, "Night"),
}

/**
 * Reusable, mutable color & factor container updated in place by [DayNightController.update]
 * so zero heap allocations occur inside the 60 FPS update/draw loop.
 */
class EnvironmentPalette {
    var skyTop: Color = Color(0xFF6BB5E8)
    var skyMid: Color = Color(0xFFB3C6C4)
    var skyBottom: Color = Color(0xFFFAD7A0)

    var farCityColor: Color = Color(0xFF8DA4BE)
    var nearCityColor: Color = Color(0xFF7088A4)
    var cloudColor: Color = Color(0xFFF8FAFC)
    var cloudShadowColor: Color = Color(0xFFCBD5E1)

    /** 0f during day -> 1f at night. Drives twinkling stars & crescent moon visibility. */
    var nightFactor: Float = 0f

    /** 0f during day -> 1f during dusk/night. Progressively illuminates skyline windows in amber. */
    var windowGlowFactor: Float = 0f

    /** 0f..1f brightness multiplier for exterior tower shell / parallax tinting (never applied to built room interiors). */
    var exteriorNightTintAlpha: Float = 0f

    /** Normalized sun altitude (0f = horizon, 1f = zenith, <0f = below horizon). */
    var sunAltitude: Float = 0.5f

    /** Normalized sun horizontal travel across the sky (0f..1f from 06:00 to 19:00). */
    var sunProgressX: Float = 0.2f
}

/**
 * Allocation-free continuous 24-hour Day-Night Cycle controller.
 *
 * Smoothly interpolates across 4 pixel-art sky keyframes:
 * - Morning (06:00–10:00): `#6BB5E8` -> `#FAD7A0`, city `#8DA4BE`, rising pixel sun
 * - Noon    (10:00–15:00): `#85C7F2` -> `#D6EEFC`, city `#A8C0D6`
 * - Dusk    (15:00–19:00): 3-stop `#3D3460` -> `#B85D78` -> `#E59866`, city `#6A4B6E`, amber windows
 * - Night   (19:00–06:00): `#0F172A` -> `#242B4D`, city `#1E243B`, twinkling stars + crescent moon
 *
 * Also blends slate gray (`#475569`) overcast tint dynamically from [WeatherController.rainIntensity].
 */
class DayNightController(
    initialTimeOfDay: Float = DayTimePreset.MORNING.hour,
    var realSecondsPerGameDay: Float = 120f,
) {
    var timeOfDay: Float = wrapHour(initialTimeOfDay)
        private set

    var isTimePaused: Boolean = false

    /** Single pre-allocated output palette mutated in place each frame. */
    val palette = EnvironmentPalette()

    init {
        recomputePalette(rainIntensity = 0f)
    }

    /** Advances [timeOfDay] by [dt] seconds and updates [palette] in place with zero allocations. */
    fun update(dt: Float, rainIntensity: Float = 0f) {
        if (!isTimePaused && dt > 0f && realSecondsPerGameDay > 0f) {
            val hoursPerSec = 24f / realSecondsPerGameDay
            timeOfDay = wrapHour(timeOfDay + dt * hoursPerSec)
        }
        recomputePalette(rainIntensity.coerceIn(0f, 1f))
    }

    /** Directly sets [timeOfDay] (e.g., from a debug slider) and refreshes [palette] immediately. */
    fun setTimeOfDay(hour: Float, rainIntensity: Float = 0f) {
        timeOfDay = wrapHour(hour)
        recomputePalette(rainIntensity.coerceIn(0f, 1f))
    }

    /** Debug shortcut to jump straight to Morning (7.5f), Noon (12.5f), Dusk (17.8f), or Night (22.5f). */
    fun jumpToPreset(preset: DayTimePreset, rainIntensity: Float = 0f) {
        setTimeOfDay(preset.hour, rainIntensity)
    }

    private fun recomputePalette(rainIntensity: Float) {
        val h = timeOfDay

        var top: Color
        var mid: Color
        var bot: Color
        var city: Color
        var night: Float
        var windowGlow: Float

        when {
            // Dawn transition (05:00 -> 06:30): Night -> Morning
            h in 5.0f..6.5f -> {
                val t = smoothstep((h - 5.0f) / 1.5f)
                top = lerp(NIGHT_SKY_TOP, MORNING_SKY_TOP, t)
                mid = lerp(NIGHT_SKY_MID, MORNING_SKY_MID, t)
                bot = lerp(NIGHT_SKY_BOT, MORNING_SKY_BOT, t)
                city = lerp(NIGHT_CITY, MORNING_CITY, t)
                night = 1f - t
                windowGlow = 1f - t * 0.9f
            }
            // Morning (06:30 -> 10:00): Morning -> Noon
            h in 6.5f..10.0f -> {
                val t = smoothstep((h - 6.5f) / 3.5f)
                top = lerp(MORNING_SKY_TOP, NOON_SKY_TOP, t)
                mid = lerp(MORNING_SKY_MID, NOON_SKY_MID, t)
                bot = lerp(MORNING_SKY_BOT, NOON_SKY_BOT, t)
                city = lerp(MORNING_CITY, NOON_CITY, t)
                night = 0f
                windowGlow = (1f - t) * 0.1f
            }
            // Noon (10:00 -> 15:00): Crisp bright midday sky
            h in 10.0f..15.0f -> {
                top = NOON_SKY_TOP
                mid = NOON_SKY_MID
                bot = NOON_SKY_BOT
                city = NOON_CITY
                night = 0f
                windowGlow = 0f
            }
            // Afternoon into Dusk (15:00 -> 17.8): Noon -> 3-stop Sunset
            h in 15.0f..17.8f -> {
                val t = smoothstep((h - 15.0f) / 2.8f)
                top = lerp(NOON_SKY_TOP, DUSK_SKY_TOP, t)
                mid = lerp(NOON_SKY_MID, DUSK_SKY_MID, t)
                bot = lerp(NOON_SKY_BOT, DUSK_SKY_BOT, t)
                city = lerp(NOON_CITY, DUSK_CITY, t)
                night = t * 0.25f
                windowGlow = smoothstep((h - 15.8f) / 2.0f) * 0.72f
            }
            // Late Dusk into Night (17.8 -> 19.8): Sunset -> Deep Night
            h in 17.8f..19.8f -> {
                val t = smoothstep((h - 17.8f) / 2.0f)
                top = lerp(DUSK_SKY_TOP, NIGHT_SKY_TOP, t)
                mid = lerp(DUSK_SKY_MID, NIGHT_SKY_MID, t)
                bot = lerp(DUSK_SKY_BOT, NIGHT_SKY_BOT, t)
                city = lerp(DUSK_CITY, NIGHT_CITY, t)
                night = 0.25f + t * 0.75f
                windowGlow = 0.72f + t * 0.28f
            }
            // Deep Night (19:48 -> 05:00)
            else -> {
                top = NIGHT_SKY_TOP
                mid = NIGHT_SKY_MID
                bot = NIGHT_SKY_BOT
                city = NIGHT_CITY
                night = 1f
                windowGlow = 1f
            }
        }

        // Overcast rain/storm slate-gray (#475569) blending
        val overcastBlend = rainIntensity * 0.62f
        if (overcastBlend > 0.001f) {
            val overcastTop = lerp(OVERCAST_SLATE, OVERCAST_STORM_DARK, night * 0.65f + rainIntensity * 0.35f)
            val overcastBot = lerp(OVERCAST_SLATE_LIGHT, OVERCAST_SLATE, night * 0.75f)
            top = lerp(top, overcastTop, overcastBlend)
            mid = lerp(mid, lerp(overcastTop, overcastBot, 0.5f), overcastBlend)
            bot = lerp(bot, overcastBot, overcastBlend)
            city = lerp(city, OVERCAST_CITY, overcastBlend * 0.55f)
        }

        palette.skyTop = top
        palette.skyMid = mid
        palette.skyBottom = bot
        palette.farCityColor = city
        palette.nearCityColor = lerp(city, NIGHT_CITY_DARK, 0.26f)

        val baseCloud = lerp(CLOUD_DAY, CLOUD_NIGHT, night * 0.75f)
        val tintedCloud = lerp(baseCloud, CLOUD_RAIN, rainIntensity * 0.78f)
        palette.cloudColor = tintedCloud
        palette.cloudShadowColor = lerp(tintedCloud, NIGHT_CITY_DARK, 0.32f)

        palette.nightFactor = night
        palette.windowGlowFactor = (windowGlow + rainIntensity * 0.25f).coerceIn(0f, 1f)
        // Exterior-only ambient tint (applied to sky, skyline, outer frame—never built room interiors)
        palette.exteriorNightTintAlpha = (night * 0.42f + rainIntensity * 0.14f).coerceIn(0f, 0.52f)

        // Sun arc across 06:00..19:00
        if (h in 5.8f..19.2f) {
            val p = ((h - 6.0f) / 13.0f).coerceIn(0f, 1f)
            palette.sunProgressX = p
            palette.sunAltitude = sin(p * PI.toFloat()).coerceIn(0f, 1f)
        } else {
            palette.sunProgressX = 0f
            palette.sunAltitude = -1f
        }
    }

    private fun wrapHour(hour: Float): Float {
        var h = hour % 24f
        if (h < 0f) h += 24f
        return h
    }

    private fun smoothstep(x: Float): Float {
        val t = x.coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    companion object {
        // Keyframe 1: Morning (06:00–10:00)
        val MORNING_SKY_TOP = Color(0xFF6BB5E8)
        val MORNING_SKY_MID = Color(0xFFB3C6C4)
        val MORNING_SKY_BOT = Color(0xFFFAD7A0)
        val MORNING_CITY = Color(0xFF8DA4BE)

        // Keyframe 2: Noon (10:00–15:00)
        val NOON_SKY_TOP = Color(0xFF85C7F2)
        val NOON_SKY_MID = Color(0xFFAEE0F7)
        val NOON_SKY_BOT = Color(0xFFD6EEFC)
        val NOON_CITY = Color(0xFFA8C0D6)

        // Keyframe 3: Dusk (15:00–19:00) — 3-stop Sunset gradient
        val DUSK_SKY_TOP = Color(0xFF3D3460)
        val DUSK_SKY_MID = Color(0xFFB85D78)
        val DUSK_SKY_BOT = Color(0xFFE59866)
        val DUSK_CITY = Color(0xFF6A4B6E)

        // Keyframe 4: Night (19:00–06:00)
        val NIGHT_SKY_TOP = Color(0xFF0F172A)
        val NIGHT_SKY_MID = Color(0xFF19213C)
        val NIGHT_SKY_BOT = Color(0xFF242B4D)
        val NIGHT_CITY = Color(0xFF1E243B)
        val NIGHT_CITY_DARK = Color(0xFF111629)

        // Overcast Rain/Storm Slate Gray (#475569)
        val OVERCAST_SLATE = Color(0xFF475569)
        val OVERCAST_SLATE_LIGHT = Color(0xFF64748B)
        val OVERCAST_STORM_DARK = Color(0xFF273244)
        val OVERCAST_CITY = Color(0xFF3B4759)

        val CLOUD_DAY = Color(0xFFF8FAFC)
        val CLOUD_NIGHT = Color(0xFF3B4666)
        val CLOUD_RAIN = Color(0xFF475569)
        val WINDOW_AMBER = Color(0xFFFDE68A)
        val EXTERIOR_NIGHT_TINT = Color(0xFF0B1124)
    }
}
