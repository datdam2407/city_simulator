package com.skytower.tycoon.ui.vip

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skytower.tycoon.engine.vip.VipPixelRenderer
import com.skytower.tycoon.engine.vip.VipRewardEvent
import com.skytower.tycoon.engine.vip.VipRewardKind
import com.skytower.tycoon.engine.vip.VipState
import com.skytower.tycoon.engine.vip.VipSystemController
import com.skytower.tycoon.ui.PixelFontFamily
import com.skytower.tycoon.ui.TowerColors
import kotlinx.coroutines.delay
import kotlin.math.ceil

/**
 * Crisp floating pixel reward toast / popup shown immediately when the player taps a VIP guest.
 */
@Composable
fun VipRewardPopup(
    event: VipRewardEvent,
    modifier: Modifier = Modifier,
) {
    val isGems = event.rewardKind == VipRewardKind.GEMS_PLUS_2
    val borderColor = if (isGems) Color(0xFF4ADE80) else Color(0xFFFACC15)
    val bgTop = if (isGems) Color(0xFF064E3B) else Color(0xFF1E293B)

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bgTop.copy(alpha = 0.96f))
            .border(2.dp, borderColor, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("vip_reward_popup"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = if (isGems) Icons.Rounded.Diamond else Icons.Rounded.AutoAwesome,
            contentDescription = null,
            tint = borderColor,
            modifier = Modifier.size(22.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "${event.profile.title.uppercase()} REWARD CLAIMED!",
                fontFamily = PixelFontFamily,
                color = borderColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "${event.formattedBurstLabel}  ·  ×${event.tipMultiplier} VIP Tip Burst (${event.boostDurationSec.toInt()}s)",
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
            )
        }
    }
}

/**
 * Interactive Jetpack Compose Canvas showcase & inspector for the **Tap-to-Claim VIP Guest & Limousine System**.
 *
 * Features:
 * - Black Limousine arrives on street, parks, and dispatches a freshly randomized non-repeating VIP.
 * - While in `VIP_STAYING` (max 120s), VIP displays a bouncing golden gift/coin badge + tiny circular
 *   radial countdown ring.
 * - Exact expanded touch hit-testing (`onCanvasTap` >= 48.dp touch target): tapping claims 5x income/min
 *   Cash OR +2 Gems + x1.5 VIP Tip burst, fires pixel sparkle burst + rising `+$XX.XK!`, locks
 *   `rewardClaimed = true`, and smoothly walks the VIP back to their limousine.
 * - Debug controls: **Trigger VIP Now** and **Fast-Forward 60s**.
 */
@Composable
fun VipLimousineOverlay(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    towerLevel: Int = 3,
    towerIncomePerMin: Double = 2400.0,
    onRewardGranted: ((VipRewardEvent) -> Unit)? = null,
) {
    val controller = remember {
        VipSystemController(startInCooldown = false).apply {
            this.towerLevel = towerLevel
            this.towerIncomePerMin = towerIncomePerMin.coerceAtLeast(400.0)
            this.availableFloorCount = 4
        }
    }
    val renderer = remember { VipPixelRenderer() }
    val density = LocalDensity.current
    // Enforce >= 48.dp (exceeds 44.dp spec) expanded touch bounding box for effortless mobile taps
    val minTouchTargetPx = with(density) { 48.dp.toPx() }

    var animTimeSec by remember { mutableFloatStateOf(0f) }
    var snapshot by remember { mutableStateOf(controller.snapshot()) }
    var lastRewardPopup by remember { mutableStateOf<VipRewardEvent?>(null) }

    // 60 FPS delta-time loop
    LaunchedEffect(controller) {
        var lastNanos = withFrameNanos { it }
        var uiSyncAccum = 0f
        while (true) {
            val now = withFrameNanos { it }
            val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.1f)
            lastNanos = now
            controller.update(dt)
            animTimeSec += dt
            uiSyncAccum += dt
            if (uiSyncAccum >= 0.10f) {
                uiSyncAccum = 0f
                snapshot = controller.snapshot()
            }
        }
    }

    // Auto-clear reward popup after 3.4s
    LaunchedEffect(lastRewardPopup) {
        if (lastRewardPopup != null) {
            delay(3400L)
            lastRewardPopup = null
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0F172A), Color(0xFF1E293B), Color(0xFF111827)),
                ),
            )
            .testTag("vip_limousine_overlay"),
    ) {
        // Live Pixel-Art Street + Tower Lobby + Limousine Canvas with exact onCanvasTap hit-testing
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(controller, minTouchTargetPx) {
                    detectTapGestures { tapOffset ->
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val h = size.height.toFloat().coerceAtLeast(1f)
                        val streetY = h * 0.72f
                        val floorH = (h * 0.105f).coerceIn(72f, 128f)
                        val px = (floorH / 30f).coerceIn(2.2f, 5.2f)

                        val reward = controller.onCanvasTap(
                            tapOffset = tapOffset,
                            canvasWidth = w,
                            streetY = streetY,
                            floorHeight = floorH,
                            pixelScale = px,
                            minTouchTargetPx = minTouchTargetPx,
                        )
                        if (reward != null) {
                            lastRewardPopup = reward
                            snapshot = controller.snapshot()
                            onRewardGranted?.invoke(reward)
                        }
                    }
                },
        ) {
            val w = size.width
            val h = size.height
            val streetY = h * 0.72f
            val floorH = (h * 0.105f).coerceIn(72f, 128f)
            val px = (floorH / 30f).coerceIn(2.2f, 5.2f)

            for (s in 0 until 18) {
                val sx = ((s * 97 + 31) % 100) / 100f * w
                val sy = ((s * 53 + 17) % 45) / 100f * h
                drawRect(Color(0x66FEF08A), Offset(sx, sy), Size(px * 0.8f, px * 0.8f))
            }

            val towerLeft = w * 0.06f
            val towerRight = w * 0.66f
            val towerW = towerRight - towerLeft
            val towerTop = streetY - floorH * 4f

            drawRect(Color(0xFF334155), Offset(towerLeft - 6f, towerTop - 10f), Size(towerW + 12f, floorH * 4f + 10f))
            for (f in 0 until 4) {
                val fBottom = streetY - f * floorH
                val fTop = fBottom - floorH
                val wallColor = when (f) {
                    0 -> Color(0xFFFEF3C7)
                    1 -> Color(0xFFE0F2FE)
                    2 -> Color(0xFFFCE7F3)
                    else -> Color(0xFFDCFCE7)
                }
                drawRect(wallColor, Offset(towerLeft, fTop + 6f), Size(towerW, floorH - 10f))
                drawRect(Color(0xFF5E6D7E), Offset(towerLeft - 6f, fBottom - 5f), Size(towerW + 12f, 5f))
                drawRect(Color(0x553B4654), Offset(towerLeft + towerW * 0.34f, fTop + 6f), Size(3f, floorH - 11f))
                drawRect(Color(0x553B4654), Offset(towerLeft + towerW * 0.67f, fTop + 6f), Size(3f, floorH - 11f))
            }

            val doorW = px * 11f
            val doorH = floorH * 0.62f
            val doorX = w * controller.lobbyDoorNorm - doorW * 0.5f
            drawRect(Color(0xFF0F172A), Offset(doorX - 3f, streetY - doorH - 3f), Size(doorW + 6f, doorH + 3f))
            drawRect(Color(0xFF38BDF8), Offset(doorX, streetY - doorH), Size(doorW, doorH))
            drawRect(Color(0xFFFACC15), Offset(doorX - 6f, streetY - doorH - 8f), Size(doorW + 12f, 6f))

            val lampX = w * 0.68f
            drawRect(Color(0xFF475569), Offset(lampX, streetY - floorH * 0.85f), Size(px * 1.4f, floorH * 0.85f))
            drawRect(Color(0xFFFEF08A), Offset(lampX - px * 1.8f, streetY - floorH * 0.92f), Size(px * 5f, px * 3f))
            drawCircle(
                color = Color(0x28FEF08A),
                radius = px * 14f,
                center = Offset(lampX + px * 0.7f, streetY - floorH * 0.86f),
            )

            drawRect(Color(0xFF94A3B8), Offset(0f, streetY - px * 2f), Size(w, px * 2.5f))
            drawRect(Color(0xFF1E293B), Offset(0f, streetY), Size(w, h - streetY))
            var dashX = 12f
            while (dashX < w) {
                drawRect(Color(0x88FACC15), Offset(dashX, streetY + px * 4f), Size(px * 8f, px * 1.2f))
                dashX += px * 16f
            }

            renderer.drawOnComposeCanvas(
                scope = this,
                controller = controller,
                canvasWidth = w,
                streetY = streetY,
                floorHeight = floorH,
                pixelScale = px,
                elapsedAnimSec = animTimeSec,
            )
        }

        // Top Bar: Back + State Pill + Total Tips & Gems
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .align(Alignment.TopCenter),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("vip_overlay_back_button"),
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(TowerColors.NavyDeep.copy(alpha = 0.9f))
                            .border(1.5.dp, TowerColors.NavyBorder, RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to Tower",
                            tint = Color.White,
                        )
                    }
                }
                Column {
                    Text(
                        text = "VIP LIMOUSINE ARRIVAL",
                        fontFamily = PixelFontFamily,
                        color = Color(0xFFFACC15),
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = formatVipStatusSubtitle(snapshot.state, snapshot.stateRemainingSec, snapshot.rewardClaimed),
                        color = Color(0xFFE2E8F0),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(TowerColors.NavyDeep.copy(alpha = 0.92f))
                        .border(1.5.dp, Color(0xFFFACC15), RoundedCornerShape(10.dp))
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Icon(Icons.Rounded.MonetizationOn, contentDescription = null, tint = Color(0xFFFACC15), modifier = Modifier.size(15.dp))
                        Text(
                            text = VipSystemController.formatShortCash(snapshot.totalTipsEarned),
                            color = Color.White,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }
                }
                if (snapshot.totalGemsEarned > 0) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(TowerColors.NavyDeep.copy(alpha = 0.92f))
                            .border(1.5.dp, Color(0xFF4ADE80), RoundedCornerShape(10.dp))
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Icon(Icons.Rounded.Diamond, contentDescription = null, tint = Color(0xFF4ADE80), modifier = Modifier.size(14.dp))
                            Text(
                                text = "+${snapshot.totalGemsEarned}",
                                color = Color.White,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Black,
                            )
                        }
                    }
                }
            }
        }

        // Crisp VipRewardPopup when player taps the VIP guest
        AnimatedVisibility(
            visible = lastRewardPopup != null,
            enter = fadeIn() + scaleIn(initialScale = 0.9f) + slideInVertically { -it / 2 },
            exit = fadeOut() + scaleOut(targetScale = 0.95f) + slideOutVertically { -it / 2 },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 66.dp, start = 16.dp, end = 16.dp),
        ) {
            lastRewardPopup?.let { ev -> VipRewardPopup(event = ev) }
        }

        // Bottom VIP Card (with remaining countdown) + Debug Controls ("Trigger VIP Now", "Fast-Forward 60s")
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            snapshot.activeProfile?.let { profile ->
                val isGem = profile.rewardKind == VipRewardKind.GEMS_PLUS_2
                val previewReward = if (isGem) "+2 GEMS" else "+$${VipSystemController.formatShortCash(maxOf(towerIncomePerMin * 5.0, profile.cashTipAmount))}"
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF0F172A).copy(alpha = 0.95f))
                        .border(2.dp, if (isGem) Color(0xFF4ADE80) else Color(0xFFFACC15), RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("vip_guest_profile_card"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = null,
                                tint = Color(profile.badgeColorArgb),
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = "${profile.title.uppercase()} · ${profile.displayName}",
                                color = Color(0xFFFACC15),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Black,
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "${profile.suitStyle.label} · ×1.5 Tip Burst",
                                color = Color(0xFFCBD5E1),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            if (snapshot.state == VipState.VIP_STAYING) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Icon(Icons.Rounded.Schedule, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(12.dp))
                                    Text(
                                        text = formatMmSs(snapshot.stateRemainingSec),
                                        color = Color(0xFF38BDF8),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                }
                            }
                        }
                    }

                    Button(
                        onClick = {
                            controller.tapActiveVipOrLimo()?.let { ev ->
                                lastRewardPopup = ev
                                snapshot = controller.snapshot()
                                onRewardGranted?.invoke(ev)
                            }
                        },
                        enabled = snapshot.isBonusTapReady,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isGem) Color(0xFF16A34A) else Color(0xFFD97706),
                            contentColor = Color.White,
                            disabledContainerColor = Color(0xFF334155),
                            disabledContentColor = Color(0xFF94A3B8),
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("vip_collect_tip_button"),
                    ) {
                        Text(
                            text = when {
                                snapshot.isBonusTapReady -> "CLAIM $previewReward"
                                snapshot.rewardClaimed -> "CLAIMED"
                                else -> "ARRIVING"
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }
                }
            }

            // Debug Controls Row: Trigger VIP Now & Fast-Forward 60s
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = {
                        controller.triggerVipNow()
                        snapshot = controller.snapshot()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF2563EB),
                        contentColor = Color.White,
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("vip_debug_summon_button"),
                ) {
                    Icon(Icons.Rounded.DirectionsCar, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("TRIGGER VIP NOW", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                }

                Button(
                    onClick = {
                        controller.fastForwardTimer(60f)
                        snapshot = controller.snapshot()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF7C3AED),
                        contentColor = Color.White,
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("vip_debug_fast_forward_button"),
                ) {
                    Icon(Icons.Rounded.FastForward, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("FAST-FORWARD 60S", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
}

private fun formatMmSs(remainingSec: Float): String {
    val sec = ceil(remainingSec.toDouble()).toInt().coerceAtLeast(0)
    val mins = sec / 60
    val rem = sec % 60
    return "$mins:${rem.toString().padStart(2, '0')}"
}

private fun formatVipStatusSubtitle(state: VipState, remainingSec: Float, claimed: Boolean): String {
    val mmss = formatMmSs(remainingSec)
    return when (state) {
        VipState.WAITING_COOLDOWN -> "Next Limousine in $mmss (2m cooldown)"
        VipState.CAR_ARRIVING -> "Black Limousine arriving at tower entrance..."
        VipState.VIP_EXITING_CAR -> "VIP guest stepping out into lobby..."
        VipState.VIP_STAYING -> "Tap the glowing VIP guest to claim gift! ($mmss left)"
        VipState.VIP_RETURNING_TO_CAR -> if (claimed) "Reward claimed! VIP returning to limousine..." else "Time's up! VIP returning to limousine..."
        VipState.CAR_DEPARTING -> "Limousine departing street..."
    }
}
