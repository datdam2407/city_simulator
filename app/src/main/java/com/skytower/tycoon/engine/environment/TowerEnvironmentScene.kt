package com.skytower.tycoon.engine.environment

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.floor

/**
 * Drop-in Jetpack Compose integration demo combining [DayNightController], [SkylineRenderer],
 * [WeatherController], and [MetroTrainController] inside a single 60 FPS `LaunchedEffect` +
 * `withFrameNanos` loop.
 *
 * Performance architecture:
 * - [frameTick] is read ONLY inside the [Canvas] draw lambda, so Compose skips recomposing the
 *   UI hierarchy on every frame and exclusively invalidates the draw phase.
 * - Zero object allocations occur inside `update(dt)` or `onDraw()`.
 * - Demonstrates the **Interior Protection Rule**: night ambient tint darkens sky, skyline, and
 *   outer tower frame while keeping built room interiors bright and vibrant.
 */
@Composable
fun TowerEnvironmentScene(
    modifier: Modifier = Modifier,
    metroSprites: MetroSpriteSet? = null,
    showDebugHud: Boolean = true,
) {
    val dayNight = remember { DayNightController(initialTimeOfDay = DayTimePreset.DUSK.hour, realSecondsPerGameDay = 90f) }
    val skyline = remember { SkylineRenderer(seed = 2026) }
    val weather = remember { WeatherController(seed = 9001) }
    val metro = remember { MetroTrainController() }
    val sprites = remember(metroSprites) { metroSprites ?: MetroSpriteBaker.bakeDefault() }

    // Monotonic draw invalidator read strictly inside Canvas
    val frameTick = remember { mutableLongStateOf(0L) }
    // Cached canvas bounds updated once per layout without allocating objects
    val bounds = remember { FloatArray(2) }

    // Debug HUD reactive controls (only update on user interaction, never per-frame)
    var sliderHour by remember { mutableFloatStateOf(dayNight.timeOfDay) }
    var selectedWeather by remember { mutableStateOf(WeatherState.CLEAR) }
    var timePaused by remember { mutableStateOf(false) }

    LaunchedEffect(dayNight, skyline, weather, metro) {
        var lastNanos = withFrameNanos { it }
        while (true) {
            withFrameNanos { nowNanos ->
                val dt = ((nowNanos - lastNanos) * 1e-9f).coerceIn(0f, 0.05f)
                lastNanos = nowNanos

                val w = bounds[0]
                val h = bounds[1]
                if (w > 0f && h > 0f) {
                    val pixelScale = (w / 140f).coerceIn(2f, 4.5f)
                    val horizonY = h * 0.66f
                    val towerW = w * 0.56f
                    val towerLeft = (w - towerW) * 0.5f
                    val towerRight = towerLeft + towerW
                    val towerRoofY = horizonY - 3f * 36f * pixelScale * 0.35f
                    val subwayTrackY = horizonY + 14f * pixelScale + 17f * pixelScale

                    weather.update(
                        dt = dt,
                        viewportWidth = w,
                        viewportHeight = h,
                        towerLeftX = towerLeft,
                        towerRightX = towerRight,
                        towerRoofY = towerRoofY,
                        subwayTrackY = subwayTrackY,
                    )
                    dayNight.update(dt = dt, rainIntensity = weather.rainIntensity)
                    skyline.update(dt = dt)
                    metro.update(dt = dt, viewportWidth = w, pixelScale = pixelScale)
                }

                frameTick.longValue = nowNanos
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Subscribe draw phase to frameTick (prevents Composable recomposition)
            if (frameTick.longValue < 0L) return@Canvas

            val w = size.width
            val h = size.height
            bounds[0] = w
            bounds[1] = h

            val pixelScale = (w / 140f).coerceIn(2f, 4.5f)
            val horizonY = h * 0.66f
            val palette = dayNight.palette

            // 1. Sky + Stars/Sun/Moon + Far Rain + Drifting Clouds + 2-Layer Parallax City Skyline
            skyline.drawSky(this, palette, horizonY)
            skyline.drawCelestials(this, palette, horizonY, pixelScale, weather.rainIntensity)
            weather.drawFarRain(this, pixelScale)
            skyline.drawClouds(this, palette, horizonY, pixelScale)
            skyline.drawSkyline(this, palette, horizonY, cameraOffsetX = 0f, pixelSize = pixelScale)

            // 2. Central Tower Shell (ambient night tint applies to outer frame ONLY; built room interiors stay bright!)
            val towerW = w * 0.56f
            val towerLeft = (w - towerW) * 0.5f
            val floorH = 36f * pixelScale * 0.35f
            val towerRoofY = horizonY - floorH * 3f
            drawProtectedTowerDemo(
                towerLeft = towerLeft,
                towerTop = towerRoofY,
                towerW = towerW,
                floorH = floorH,
                pixelScale = pixelScale,
                exteriorNightTintAlpha = palette.exteriorNightTintAlpha,
            )

            // 3. Underground Foundation Pillars + Track + Metro Train + Soil Strata
            val pillarTopY = horizonY
            val pillarH = 14f * pixelScale
            val trackTopY = pillarTopY + pillarH
            val trackH = 20f * pixelScale
            val soilTopY = trackTopY + trackH

            drawUndergroundLayers(
                pillarTopY = pillarTopY,
                pillarH = pillarH,
                trackTopY = trackTopY,
                trackH = trackH,
                soilTopY = soilTopY,
                pixelScale = pixelScale,
            )

            metro.draw(
                scope = this,
                sprites = sprites,
                trackTopY = trackTopY,
                pixelScale = pixelScale,
                nightFactor = palette.nightFactor,
                rainIntensity = weather.rainIntensity,
            )

            // 4. Near Rain + Roof & Track Pixel Splashes + Storm Lightning Flash
            weather.drawNearRainAndSplashes(this, pixelScale)
            weather.drawLightningFlash(this)
        }

        if (showDebugHud) {
            EnvironmentDebugHud(
                timeHour = sliderHour,
                isPaused = timePaused,
                weatherState = selectedWeather,
                onTimeChange = { hour ->
                    sliderHour = hour
                    timePaused = true
                    dayNight.isTimePaused = true
                    dayNight.setTimeOfDay(hour, weather.rainIntensity)
                },
                onPresetClick = { preset ->
                    sliderHour = preset.hour
                    timePaused = true
                    dayNight.isTimePaused = true
                    dayNight.jumpToPreset(preset, weather.rainIntensity)
                },
                onTogglePause = {
                    timePaused = !timePaused
                    dayNight.isTimePaused = timePaused
                },
                onWeatherClick = { wState ->
                    selectedWeather = wState
                    weather.setWeather(wState)
                },
                onSummonTrain = {
                    metro.summonTrain(bounds[0], (bounds[0] / 140f).coerceIn(2f, 4.5f))
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .statusBarsPadding()
                    .padding(12.dp),
            )
        }
    }
}

/**
 * Draws a 3-story mini tower illustrating the **Interior Protection Rule**:
 * Outer structural masonry & roof parapet receive [exteriorNightTintAlpha],
 * whereas the warm built room interiors stay vibrant and un-darkened at night.
 */
private fun DrawScope.drawProtectedTowerDemo(
    towerLeft: Float,
    towerTop: Float,
    towerW: Float,
    floorH: Float,
    pixelScale: Float,
    exteriorNightTintAlpha: Float,
) {
    val towerH = floorH * 3f
    val wallPad = 3f * pixelScale

    // Outer structural frame
    drawRect(TOWER_SHELL_COLOR, Offset(towerLeft, towerTop), Size(towerW, towerH))
    drawRect(TOWER_ROOF_CAP, Offset(towerLeft - wallPad, towerTop - 3f * pixelScale), Size(towerW + wallPad * 2f, 3f * pixelScale))

    // Ambient night tint applied ONLY to the exterior structural shell
    if (exteriorNightTintAlpha > 0.01f) {
        drawRect(
            color = DayNightController.EXTERIOR_NIGHT_TINT.copy(alpha = exteriorNightTintAlpha),
            topLeft = Offset(towerLeft - wallPad, towerTop - 3f * pixelScale),
            size = Size(towerW + wallPad * 2f, towerH + 3f * pixelScale),
        )
    }

    // Built room interiors (drawn AFTER exterior tint -> stay bright & cozy at night!)
    val innerW = (towerW - wallPad * 3f) * 0.5f
    val slabH = 3f * pixelScale
    for (fl in 0 until 3) {
        val ry = towerTop + fl * floorH + pixelScale
        val rh = floorH - slabH
        for (col in 0 until 2) {
            val rx = towerLeft + wallPad + col * (innerW + wallPad)
            drawRect(ROOM_DEMO_COLORS[fl * 2 + col], Offset(rx, ry), Size(innerW, rh))
            // Warm ceiling light bar inside each built room
            drawRect(ROOM_LAMP_GLOW, Offset(rx + innerW * 0.35f, ry + pixelScale), Size(innerW * 0.3f, 1.5f * pixelScale))
        }
    }
}

private fun DrawScope.drawUndergroundLayers(
    pillarTopY: Float,
    pillarH: Float,
    trackTopY: Float,
    trackH: Float,
    soilTopY: Float,
    pixelScale: Float,
) {
    val w = size.width
    val h = size.height

    // Foundation Pillars band
    drawRect(PILLAR_BG, Offset(0f, pillarTopY), Size(w, pillarH))
    drawRect(PILLAR_BEAM, Offset(0f, pillarTopY), Size(w, 2.5f * pixelScale))
    val spacing = 24f * pixelScale
    var px = 6f * pixelScale
    while (px < w) {
        drawRect(TERRACOTTA_PILLAR, Offset(px, pillarTopY + 2.5f * pixelScale), Size(5f * pixelScale, pillarH - 2.5f * pixelScale))
        drawRect(TERRACOTTA_HI, Offset(px, pillarTopY + 2.5f * pixelScale), Size(pixelScale, pillarH - 2.5f * pixelScale))
        px += spacing
    }

    // Subway Track Tunnel band
    drawRect(TUNNEL_WALL, Offset(0f, trackTopY), Size(w, trackH))
    drawRect(BALLAST_COLOR, Offset(0f, trackTopY + 13f * pixelScale), Size(w, 7f * pixelScale))
    drawRect(RAIL_STEEL, Offset(0f, trackTopY + 17f * pixelScale), Size(w, 1.5f * pixelScale))

    // Layered Underground Soil Strata
    val remainingH = (h - soilTopY).coerceAtLeast(0f)
    if (remainingH > 0f) {
        val b1 = remainingH * 0.30f
        val b2 = remainingH * 0.35f
        drawRect(SOIL_TOP, Offset(0f, soilTopY), Size(w, b1))
        drawRect(SOIL_MID, Offset(0f, soilTopY + b1), Size(w, b2))
        drawRect(SOIL_DEEP, Offset(0f, soilTopY + b1 + b2), Size(w, remainingH - b1 - b2))
    }
}

@Composable
private fun EnvironmentDebugHud(
    timeHour: Float,
    isPaused: Boolean,
    weatherState: WeatherState,
    onTimeChange: (Float) -> Unit,
    onPresetClick: (DayTimePreset) -> Unit,
    onTogglePause: () -> Unit,
    onWeatherClick: (WeatherState) -> Unit,
    onSummonTrain: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hh = floor(timeHour).toInt() % 24
    val mm = ((timeHour - floor(timeHour)) * 60f).toInt().coerceIn(0, 59)
    val clockLabel = remember(hh, mm) { String.format("%02d:%02d", hh, mm) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = Color(0xD9101829),
        tonalElevation = 6.dp,
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "TIME $clockLabel ${if (isPaused) "(MANUAL)" else "(AUTO)"}",
                    color = Color(0xFFF8FAFC),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                )
                FilledTonalButton(
                    onClick = onTogglePause,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("toggle_time_pause_button"),
                ) {
                    Text(if (isPaused) "Resume Day" else "Pause Day", fontSize = 12.sp)
                }
            }

            Slider(
                value = timeHour,
                onValueChange = onTimeChange,
                valueRange = 0f..23.99f,
                colors = SliderDefaults.colors(
                    thumbColor = Color(0xFFFDE68A),
                    activeTrackColor = Color(0xFF38BDF8),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("time_of_day_slider"),
            )

            // Keyframe jump buttons: Morning / Noon / Dusk / Night
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                for (preset in DayTimePreset.entries) {
                    FilledTonalButton(
                        onClick = { onPresetClick(preset) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("preset_${preset.name.lowercase()}_button"),
                    ) {
                        Text(preset.label, fontSize = 11.sp, maxLines = 1)
                    }
                }
            }

            // Weather controls + Summon Train
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                for (w in WeatherState.entries) {
                    val active = w == weatherState
                    Button(
                        onClick = { onWeatherClick(w) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (active) Color(0xFF38BDF8) else Color(0xFF25324B),
                            contentColor = if (active) Color(0xFF082F49) else Color(0xFFE2E8F0),
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("weather_${w.name.lowercase()}_button"),
                    ) {
                        Text(w.label, fontSize = 12.sp, maxLines = 1)
                    }
                }

                Button(
                    onClick = onSummonTrain,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF22C55E),
                        contentColor = Color(0xFF052E16),
                    ),
                    modifier = Modifier
                        .weight(1.2f)
                        .heightIn(min = 48.dp)
                        .testTag("summon_train_button"),
                ) {
                    Text("Train", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }
    }
}

private val TOWER_SHELL_COLOR = Color(0xFF475569)
private val TOWER_ROOF_CAP = Color(0xFF64748B)
private val ROOM_OFFICE_WALL = Color(0xFFC9D8E8)
private val ROOM_STUDIO_WALL = Color(0xFFF5E5B8)
private val ROOM_COFFEE_WALL = Color(0xFFE9C79B)
private val ROOM_CREW_WALL = Color(0xFFB2BCC7)
private val ROOM_LOBBY_WALL = Color(0xFFF5E6CA)
private val ROOM_DEMO_COLORS = arrayOf(
    ROOM_OFFICE_WALL, ROOM_STUDIO_WALL,
    ROOM_COFFEE_WALL, ROOM_CREW_WALL,
    ROOM_LOBBY_WALL, ROOM_STUDIO_WALL,
)
private val ROOM_LAMP_GLOW = Color(0xFFFFF3B0)
private val PILLAR_BG = Color(0xFF2A2F3A)
private val PILLAR_BEAM = Color(0xFF3B4454)
private val TERRACOTTA_PILLAR = Color(0xFFC85032)
private val TERRACOTTA_HI = Color(0xFFE06D4F)
private val TUNNEL_WALL = Color(0xFF252A34)
private val BALLAST_COLOR = Color(0xFF374151)
private val RAIL_STEEL = Color(0xFFCBD5E1)
private val SOIL_TOP = Color(0xFF6E5D4F)
private val SOIL_MID = Color(0xFF5A4B3E)
private val SOIL_DEEP = Color(0xFF241F1B)
