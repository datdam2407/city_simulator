package com.skytower.tycoon.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Help
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.sin

/**
 * Pixel-art entry / loading screen modeled directly after Screenshot 14:
 * - Dusk purple-pink pixel city skyline with glowing aircraft beacons, overpass bridge & foreground buildings
 * - Top-left Support button (48.dp touch target)
 * - Pixel tower silhouette logo above bold SKYSCRAPER / SIMULATOR pixel wordmark
 * - Animated Foreman Max walking along the top of the striped green loading bar
 * - Smooth 0% -> 100% progress + instant PLAY button once ready (or auto-enter)
 */
@Composable
fun SplashScreen(
    onEnterGame: () -> Unit,
) {
    var progress by remember { mutableFloatStateOf(0f) }
    var readyToPlay by remember { mutableStateOf(false) }
    var showSupport by remember { mutableStateOf(false) }

    val statusText = when {
        progress < 0.30f -> "Raising the steel..."
        progress < 0.60f -> "Wiring power & water..."
        progress < 0.88f -> "Preparing 13-block floors..."
        else -> "Tower ready!"
    }

    LaunchedEffect(Unit) {
        val steps = 50
        for (i in 1..steps) {
            delay(36L)
            progress = i / steps.toFloat()
        }
        readyToPlay = true
    }

    val infinite = rememberInfiniteTransition(label = "splash_anim")
    val walkPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 6.283f,
        animationSpec = infiniteRepeatable(tween(700, easing = LinearEasing), RepeatMode.Restart),
        label = "walk_phase",
    )
    val spinAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1200, easing = LinearEasing), RepeatMode.Restart),
        label = "spin_angle",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("splash_screen"),
    ) {
        // 1. Dusk Pixel City Skyline Canvas Backdrop
        DuskPixelCityBackdrop(walkPhase = walkPhase)

        // 2. Top-left Support button (matching Screenshot 14)
        Box(
            modifier = Modifier
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .align(Alignment.TopStart),
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(TowerColors.NavyDeep.copy(alpha = 0.94f))
                    .border(2.dp, TowerColors.NavyBorder, RoundedCornerShape(10.dp))
                    .clickable { showSupport = true }
                    .padding(horizontal = 14.dp, vertical = 11.dp)
                    .testTag("splash_support_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(TowerColors.ActiveBlue),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Help,
                        contentDescription = "Support",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Text(
                    text = "Support",
                    color = TowerColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        }

        // 3. Center Logo + Walking Foreman + Loading Bar Card / Play CTA
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .align(Alignment.Center)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Pixel Tower Crown Silhouette Logo
            PixelSkylineEmblem(
                modifier = Modifier
                    .width(210.dp)
                    .height(74.dp),
            )

            // Stacked Pixel Game Title with thick dark shadow/outline feel
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = "SKY TOWER",
                    fontFamily = PixelFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 34.sp,
                    color = TowerColors.NavyDeep,
                    modifier = Modifier.offset(x = 3.dp, y = 4.dp),
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "SKY TOWER",
                    fontFamily = PixelFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 34.sp,
                    color = Color(0xFFFFF8DF),
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(Modifier.height(4.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .width(26.dp)
                        .height(6.dp)
                        .background(TowerColors.GoldAmber)
                        .border(1.5.dp, TowerColors.NavyDeep),
                )
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "SIMULATOR",
                        fontFamily = PixelFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        color = TowerColors.NavyDeep,
                        modifier = Modifier.offset(x = 2.dp, y = 3.dp),
                    )
                    Text(
                        text = "SIMULATOR",
                        fontFamily = PixelFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        color = TowerColors.Gold,
                    )
                }
                Box(
                    modifier = Modifier
                        .width(26.dp)
                        .height(6.dp)
                        .background(TowerColors.GoldAmber)
                        .border(1.5.dp, TowerColors.NavyDeep),
                )
            }

            Spacer(Modifier.height(62.dp))

            // Walking Foreman Max perched on top of the loading bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
            ) {
                val foremanOffsetFraction = (progress * 0.78f).coerceIn(0.05f, 0.78f)
                Row(modifier = Modifier.fillMaxWidth()) {
                    if (foremanOffsetFraction > 0.01f) {
                        Spacer(Modifier.weight(foremanOffsetFraction))
                    }
                    PixelForemanSprite(
                        walkPhase = walkPhase,
                        modifier = Modifier.size(44.dp),
                    )
                    Spacer(Modifier.weight((1f - foremanOffsetFraction).coerceAtLeast(0.05f)))
                }
            }

            // Dark Navy Loading Progress Card (matching Screenshot 14)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(TowerColors.NavyDeep.copy(alpha = 0.96f))
                    .border(2.5.dp, TowerColors.NavyBorder, RoundedCornerShape(10.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Striped Green Pixel Progress Track
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(26.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color(0xFF0D1426))
                        .border(1.5.dp, Color(0xFF283659), RoundedCornerShape(5.dp)),
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth(progress.coerceIn(0.04f, 1f))
                            .height(26.dp),
                    ) {
                        drawRect(Color(0xFF56E35E))
                        drawRect(Color(0xFF8CFF78), size = Size(size.width, 6f))
                        // Diagonal light green stripes
                        val stripeW = 14f
                        var sx = -size.height
                        while (sx < size.width + size.height) {
                            val path = Path().apply {
                                moveTo(sx, size.height)
                                lineTo(sx + stripeW * 0.6f, size.height)
                                lineTo(sx + stripeW * 0.6f + size.height * 0.75f, 0f)
                                lineTo(sx + size.height * 0.75f, 0f)
                                close()
                            }
                            drawPath(path, Color(0x44FFFFFF))
                            sx += stripeW * 1.45f
                        }
                    }
                }

                // Bottom row: Status text + spinning icon + percentage
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = statusText,
                        color = TowerColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Sync,
                            contentDescription = null,
                            tint = TowerColors.Gold,
                            modifier = Modifier
                                .size(18.dp)
                                .rotate(if (readyToPlay) 0f else spinAngle),
                        )
                        Text(
                            text = "${(progress * 100).toInt()}%",
                            fontFamily = PixelFontFamily,
                            color = TowerColors.Gold,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            // Enter Tower CTA button (enabled cleanly once loaded, or tap to enter immediately)
            Button(
                onClick = onEnterGame,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (readyToPlay) TowerColors.Green else TowerColors.NavyElevated,
                    contentColor = if (readyToPlay) TowerColors.NavyDeep else TowerColors.TextPrimary,
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .border(
                        width = 2.dp,
                        color = if (readyToPlay) Color(0xFF86EFAC) else TowerColors.NavyBorder,
                        shape = RoundedCornerShape(12.dp),
                    )
                    .testTag("splash_enter_game_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (readyToPlay) "PLAY TOWER" else "SKIP & PLAY",
                    fontFamily = PixelFontFamily,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }

    if (showSupport) {
        AlertDialog(
            onDismissRequest = { showSupport = false },
            containerColor = TowerColors.NavyCard,
            titleContentColor = TowerColors.Gold,
            textContentColor = TowerColors.TextPrimary,
            title = { Text("Sky Tower Support", fontWeight = FontWeight.ExtraBold) },
            text = {
                Text(
                    "Mỗi tầng tòa nhà gồm 13 ô vuông ngang. Chọn BUILD để mua Studio (2 ô), Apartment (3 ô), Security Room (3 ô) hoặc Utility Nook (1 ô) và chạm ô xanh để đặt.\n\nTiến trình game được tự động lưu trên thiết bị.",
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                )
            },
            confirmButton = {
                TextButton(onClick = { showSupport = false }) {
                    Text("ĐÃ HIỂU", color = TowerColors.Green, fontWeight = FontWeight.ExtraBold)
                }
            },
        )
    }
}

@Composable
private fun DuskPixelCityBackdrop(walkPhase: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        // Dusk sky gradient (purple-indigo -> dusty rose -> warm twilight horizon)
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF5A4E74),
                    Color(0xFF7D5F7D),
                    Color(0xFF9C7280),
                    Color(0xFF745A73),
                ),
            ),
        )

        // Tiny pixel stars in upper sky
        val starCoords = listOf(0.12f to 0.06f, 0.28f to 0.04f, 0.44f to 0.09f, 0.71f to 0.05f, 0.86f to 0.11f, 0.62f to 0.14f)
        for ((sx, sy) in starCoords) {
            drawRect(Color(0x88FFF6E5), Offset(w * sx, h * sy), Size(4f, 4f))
        }

        // Far background tall skyscrapers silhouette
        val farColor = Color(0xFF6B536E)
        drawRect(farColor, Offset(w * 0.05f, h * 0.42f), Size(w * 0.16f, h * 0.45f))
        drawRect(farColor, Offset(w * 0.26f, h * 0.34f), Size(w * 0.22f, h * 0.53f))
        drawRect(farColor, Offset(w * 0.33f, h * 0.29f), Size(w * 0.08f, h * 0.06f))
        drawRect(farColor, Offset(w * 0.72f, h * 0.24f), Size(w * 0.18f, h * 0.62f))
        drawRect(farColor, Offset(w * 0.78f, h * 0.20f), Size(w * 0.06f, h * 0.05f))

        // Blinking red aircraft beacon light
        val beaconAlpha = if (sin(walkPhase) > 0f) 0.9f else 0.3f
        drawCircle(Color(0xFFFF4D4D).copy(alpha = beaconAlpha), radius = 6f, center = Offset(w * 0.20f, h * 0.54f))

        // Elevated highway truss bridge across lower third
        val bridgeY = h * 0.68f
        drawRect(Color(0xFF7E607A), Offset(0f, bridgeY), Size(w, 24f))
        drawRect(Color(0xFF634B65), Offset(0f, bridgeY + 24f), Size(w, 8f))

        // Midground apartment buildings & pixel trees
        val midColor = Color(0xFF7A637B)
        drawRect(midColor, Offset(w * 0.08f, h * 0.73f), Size(w * 0.24f, h * 0.22f))
        drawRect(midColor, Offset(w * 0.42f, h * 0.75f), Size(w * 0.28f, h * 0.20f))
        drawRect(midColor, Offset(w * 0.74f, h * 0.72f), Size(w * 0.22f, h * 0.23f))

        // Lit windows on midground buildings
        val winColor = Color(0x55FFF0C4)
        for (row in 0..3) {
            for (col in 0..3) {
                drawRect(
                    winColor,
                    Offset(w * 0.45f + col * 24f, h * 0.77f + row * 24f),
                    Size(12f, 16f),
                )
            }
        }

        // Foreground street & dark foundation strip
        val streetY = h * 0.92f
        drawRect(Color(0xFF5D6B53), Offset(0f, streetY - 6f), Size(w, 8f))
        drawRect(Color(0xFF6B5F55), Offset(0f, streetY), Size(w, h - streetY))
        drawRect(Color(0xFF3A4154), Offset(0f, streetY + 26f), Size(w, h - streetY))
    }
}

@Composable
private fun PixelSkylineEmblem(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val u = size.width / 32f
        val cream = Color(0xFFFFF8DF)
        val outline = Color(0xFF1A2440)

        fun block(gx: Float, gy: Float, gw: Float, gh: Float, color: Color) {
            drawRect(color, Offset(gx * u, gy * u), Size(gw * u, gh * u))
        }

        // Dark outline silhouette behind buildings
        block(12.2f, 0.8f, 7.6f, 10.6f, outline)
        block(7.2f, 4.2f, 5.4f, 7.2f, outline)
        block(19.4f, 3.8f, 5.4f, 7.6f, outline)
        block(3.4f, 6.2f, 4.4f, 5.2f, outline)
        block(24.2f, 6.8f, 4.2f, 4.6f, outline)

        // Cream pixel skyscrapers
        block(15.2f, 0.2f, 1.6f, 1.6f, cream) // antenna spire
        block(13.0f, 1.6f, 6.0f, 9.6f, cream) // center tallest tower
        block(8.0f, 5.0f, 4.4f, 6.2f, cream) // left mid
        block(19.8f, 4.6f, 4.4f, 6.6f, cream) // right mid
        block(4.2f, 7.0f, 3.2f, 4.2f, cream) // far left
        block(24.8f, 7.6f, 3.0f, 3.6f, cream) // far right

        // Dark pixel windows
        for (r in 0..4) {
            block(14.2f, 2.6f + r * 1.6f, 1.0f, 1.0f, outline)
            block(16.8f, 2.6f + r * 1.6f, 1.0f, 1.0f, outline)
        }
        for (r in 0..2) {
            block(9.2f, 6.0f + r * 1.6f, 0.9f, 1.0f, outline)
            block(10.8f, 6.0f + r * 1.6f, 0.9f, 1.0f, outline)
            block(21.0f, 5.6f + r * 1.6f, 0.9f, 1.0f, outline)
            block(22.6f, 5.6f + r * 1.6f, 0.9f, 1.0f, outline)
        }
    }
}

@Composable
private fun PixelForemanSprite(walkPhase: Float, modifier: Modifier = Modifier) {
    val bob = abs(sin(walkPhase)) * 4f
    val stride = sin(walkPhase) * 3f
    Canvas(modifier = modifier) {
        val u = size.width / 12f
        fun px(gx: Float, gy: Float, gw: Float, gh: Float, color: Color) {
            drawRect(color, Offset(gx * u, gy * u - bob), Size(gw * u, gh * u))
        }
        // White hard hat
        px(2.5f, 1.0f, 7f, 2.4f, Color.White)
        px(1.8f, 2.8f, 8.6f, 1.0f, Color(0xFFE2E8F0))
        // Face + hair + eye + mustache
        px(2.8f, 3.8f, 6.4f, 3.2f, Color(0xFFFFCFA0))
        px(2.2f, 3.8f, 1.6f, 2.2f, Color(0xFF6B4226))
        px(6.8f, 4.6f, 1.0f, 1.2f, Color(0xFF1E293B))
        px(8.4f, 4.6f, 0.9f, 1.2f, Color(0xFF1E293B))
        px(6.6f, 6.0f, 2.6f, 0.9f, Color(0xFF6B4226))
        // Green shirt + blue overalls
        px(2.8f, 7.0f, 6.4f, 3.2f, Color(0xFF4ADE80))
        px(3.6f, 7.6f, 4.8f, 2.6f, Color(0xFF3B82F6))
        // Boots with walking stride
        px(3.0f + stride * 0.25f, 10.2f, 2.2f, 1.6f, Color(0xFF5C3A21))
        px(6.6f - stride * 0.25f, 10.2f, 2.2f, 1.6f, Color(0xFF5C3A21))
    }
}
