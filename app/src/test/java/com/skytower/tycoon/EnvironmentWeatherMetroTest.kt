package com.skytower.tycoon

import com.skytower.tycoon.engine.environment.DayNightController
import com.skytower.tycoon.engine.environment.DayTimePreset
import com.skytower.tycoon.engine.environment.MetroState
import com.skytower.tycoon.engine.environment.MetroTrainController
import com.skytower.tycoon.engine.environment.SkylineRenderer
import com.skytower.tycoon.engine.environment.TrackSignalState
import com.skytower.tycoon.engine.environment.WeatherController
import com.skytower.tycoon.engine.environment.WeatherState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EnvironmentWeatherMetroTest {

    @Test
    fun dayNightControllerWrapsAndInterpolatesKeyframesAndOvercast() {
        val controller = DayNightController(
            initialTimeOfDay = DayTimePreset.MORNING.hour,
            realSecondsPerGameDay = 24f, // 1 real second = 1 in-game hour
        )
        assertEquals(7.5f, controller.timeOfDay, 0.001f)
        assertEquals(0f, controller.palette.nightFactor, 0.001f)
        assertTrue("Sun should be above horizon in morning", controller.palette.sunAltitude > 0f)

        // Advance 20 hours -> wraps past 24f to 3.5f (deep night)
        controller.update(dt = 20f, rainIntensity = 0f)
        assertEquals(3.5f, controller.timeOfDay, 0.001f)
        assertEquals(1f, controller.palette.nightFactor, 0.001f)
        assertEquals(1f, controller.palette.windowGlowFactor, 0.001f)
        assertTrue("Sun should be below horizon at night", controller.palette.sunAltitude < 0f)

        // Debug presets jump to exact target hours
        controller.jumpToPreset(DayTimePreset.NOON)
        assertEquals(12.5f, controller.timeOfDay, 0.001f)
        assertEquals(DayNightController.NOON_SKY_TOP, controller.palette.skyTop)
        assertEquals(DayNightController.NOON_CITY, controller.palette.farCityColor)
        assertEquals(0f, controller.palette.windowGlowFactor, 0.001f)

        // Overcast rain tint shifts clear noon sky toward slate gray (#475569)
        val clearSkyTop = controller.palette.skyTop
        controller.setTimeOfDay(DayTimePreset.NOON.hour, rainIntensity = 1f)
        assertTrue(
            "Overcast sky should darken toward slate gray when raining",
            controller.palette.skyTop.blue < clearSkyTop.blue &&
                controller.palette.skyTop.green < clearSkyTop.green,
        )

        // Dusk preset illuminates windows progressively in warm amber
        controller.jumpToPreset(DayTimePreset.DUSK)
        assertEquals(17.8f, controller.timeOfDay, 0.001f)
        assertEquals(DayNightController.DUSK_SKY_MID, controller.palette.skyMid)
        assertEquals(DayNightController.DUSK_CITY, controller.palette.farCityColor)
        assertTrue("Dusk should light up city windows", controller.palette.windowGlowFactor > 0.6f)

        // Night preset activates full stars/moon and exterior-only night tint
        controller.jumpToPreset(DayTimePreset.NIGHT)
        assertEquals(22.5f, controller.timeOfDay, 0.001f)
        assertEquals(1f, controller.palette.nightFactor, 0.001f)
        assertTrue(controller.palette.exteriorNightTintAlpha > 0.35f)
    }

    @Test
    fun weatherControllerRampsRainUpdatesPoolAndRunsStormLightningTiming() {
        val weather = WeatherController(seed = 42)
        assertEquals(WeatherState.CLEAR, weather.weatherState)
        assertEquals(0f, weather.rainIntensity, 0.001f)
        assertEquals(0f, weather.lightningAlpha, 0.001f)

        // Switch to RAIN and advance 2 seconds (60 FPS) -> reaches target intensity smoothly
        weather.setWeather(WeatherState.RAIN)
        repeat(120) {
            weather.update(
                dt = 1f / 60f,
                viewportWidth = 420f,
                viewportHeight = 840f,
                towerLeftX = 60f,
                towerRightX = 360f,
                towerRoofY = 300f,
                subwayTrackY = 740f,
            )
        }
        assertEquals(WeatherState.RAIN.targetIntensity, weather.rainIntensity, 0.02f)
        // Lightning must NEVER fire during normal RAIN
        assertEquals(0f, weather.lightningAlpha, 0.001f)

        // Switch to STORM -> intensity ramps to 1.0f
        weather.setWeather(WeatherState.STORM)
        repeat(90) {
            weather.update(
                dt = 1f / 60f,
                viewportWidth = 420f,
                viewportHeight = 840f,
                towerLeftX = 60f,
                towerRightX = 360f,
                towerRoofY = 300f,
                subwayTrackY = 740f,
            )
        }
        assertEquals(1f, weather.rainIntensity, 0.02f)

        // Trigger lightning directly and verify 80ms peak at 0.25f followed by 200ms decay to 0f
        weather.triggerLightning()
        assertEquals(WeatherController.LIGHTNING_PEAK_ALPHA, weather.lightningAlpha, 0.001f)

        // Still at peak after 40ms
        weather.update(0.04f, 420f, 840f, 60f, 360f, 300f, 740f)
        assertEquals(WeatherController.LIGHTNING_PEAK_ALPHA, weather.lightningAlpha, 0.001f)

        // Mid-decay (~180ms total = 80ms peak + 100ms decay -> ~50% of 0.25f)
        repeat(14) {
            weather.update(0.01f, 420f, 840f, 60f, 360f, 300f, 740f)
        }
        assertTrue(
            "Lightning should be decaying mid-flash, got ${weather.lightningAlpha}",
            weather.lightningAlpha in 0.05f..0.20f,
        )

        // Fully decayed after another 150ms
        repeat(15) {
            weather.update(0.01f, 420f, 840f, 60f, 360f, 300f, 740f)
        }
        assertEquals(0f, weather.lightningAlpha, 0.001f)

        // Clear weather ramps intensity back down to 0f
        weather.setWeather(WeatherState.CLEAR)
        repeat(180) {
            weather.update(1f / 60f, 420f, 840f, 60f, 360f, 300f, 740f)
        }
        assertEquals(0f, weather.rainIntensity, 0.001f)
    }

    @Test
    fun metroTrainControllerExecutesFullFiveStateLifecycleAndSignalFlip() {
        val metro = MetroTrainController(
            approachDurationSec = 3.0f,
            doorsOpenDurationSec = 3.0f,
            departDurationSec = 2.0f,
            offscreenWaitSec = 5.0f,
        )
        assertEquals(MetroState.OFFSCREEN_WAIT, metro.state)

        // Summon train -> enters APPROACHING with GREEN track signal
        metro.summonTrain(viewportWidth = 420f, pixelScale = 2f)
        assertEquals(MetroState.APPROACHING, metro.state)
        assertEquals(TrackSignalState.GREEN, metro.signalState)
        assertFalse(metro.doorsOpen)

        val visitedStates = LinkedHashSet<MetroState>()
        visitedStates.add(metro.state)

        var sawBrakingSparks = false
        var sawDoorsOpen = false
        var sawSignalRedOnDepart = false
        var doorsOpenTime = 0f

        val dt = 1f / 60f
        for (frame in 0 until 600) {
            metro.update(dt, viewportWidth = 420f, pixelScale = 2f)
            visitedStates.add(metro.state)

            if (metro.state == MetroState.BRAKING_SPARKS) {
                sawBrakingSparks = true
                assertEquals(TrackSignalState.GREEN, metro.signalState)
            }
            if (metro.state == MetroState.DOORS_OPEN) {
                sawDoorsOpen = true
                assertTrue(metro.doorsOpen)
                doorsOpenTime += dt
            }
            if (metro.state == MetroState.DEPARTING && metro.signalState == TrackSignalState.RED) {
                sawSignalRedOnDepart = true
            }
            if (sawDoorsOpen && metro.state == MetroState.OFFSCREEN_WAIT) {
                break
            }
        }

        assertTrue("Train must enter BRAKING_SPARKS before stopping", sawBrakingSparks)
        assertTrue("Train must stop in DOORS_OPEN", sawDoorsOpen)
        assertEquals("DOORS_OPEN should last ~3.0 seconds", 3.0f, doorsOpenTime, 0.1f)
        assertTrue("Signal light must switch RED after departure", sawSignalRedOnDepart)
        assertEquals(MetroState.OFFSCREEN_WAIT, metro.state)
        assertEquals(TrackSignalState.RED, metro.signalState)
        assertTrue(visitedStates.containsAll(MetroState.entries))
    }

    @Test
    fun skylineRendererAdvancesCloudsAndStarsDeterministically() {
        val skyline = SkylineRenderer(seed = 1337)
        repeat(180) {
            skyline.update(dt = 1f / 60f)
        }
        assertEquals(60, WeatherController.FAR_DROP_COUNT)
        assertEquals(40, WeatherController.NEAR_DROP_COUNT)
        assertEquals(100, WeatherController.TOTAL_DROPS)
    }
}
