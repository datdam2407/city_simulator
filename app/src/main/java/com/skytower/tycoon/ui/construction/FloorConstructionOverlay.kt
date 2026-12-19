package com.skytower.tycoon.ui.construction

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skytower.tycoon.engine.construction.ConstructionPixelBaker
import com.skytower.tycoon.engine.construction.FloorConstructionController
import com.skytower.tycoon.engine.construction.FloorConstructionPhase
import com.skytower.tycoon.engine.construction.FloorConstructionRenderer
import com.skytower.tycoon.engine.construction.TowerCraneController
import com.skytower.tycoon.ui.PixelFontFamily
import com.skytower.tycoon.ui.TowerColors
import kotlin.math.roundToInt

/**
 * Ready-to-run Jetpack Compose **Floor Construction & Upgrade UI/UX** overlay combining:
 * - Zero-allocation 60 FPS sunlit pixel-art skyscraper + terracotta-red truss (`#C85032` / `#E06D4F`)
 *   + construction props & hard-hat workers + animated yellow tower crane (`TowerCraneController`)
 * - Floating crisp pixel progress badge directly over the active construction floor with a
 *   green progress bar, live countdown timer (`00:45`), and one-tap **Instant Finish** button
 * - Completion celebration burst (2px screen shake, rising pixel dust puffs, sparkle particles,
 *   and slide-in fade transition revealing the finished room slab)
 * - State machine (`IDLE`, `BUILDING`, `COMPLETING`, `DONE`) + interactive debug **"Upgrade Next Floor"** button
 */
@Composable
fun FloorConstructionOverlay(
    modifier: Modifier = Modifier,
    initialCompletedFloors: Int = 3,
    defaultBuildDurationSec: Float = 45f,
    autoStartBuild: Boolean = true,
    showDebugControls: Boolean = true,
    onFloorCompleted: ((Int) -> Unit)? = null,
    onBack: (() -> Unit)? = null,
) {
    val controller = remember(initialCompletedFloors, defaultBuildDurationSec) {
        FloorConstructionController(
            initialFloors = initialCompletedFloors,
            defaultBuildDurationSec = defaultBuildDurationSec,
        ).also {
            if (autoStartBuild) {
                it.startUpgradeNextFloor(defaultBuildDurationSec)
            }
        }
    }
    val crane = remember(initialCompletedFloors) {
        TowerCraneController(initialCompletedFloors = initialCompletedFloors)
    }
    val sprites = remember { ConstructionPixelBaker.bake() }

    // Monotonic draw-only invalidator (read ONLY inside Canvas so Compose skips per-frame recomposition)
    val frameTick = remember { mutableLongStateOf(0L) }
    val sceneMetrics = remember { FloatArray(FloorConstructionRenderer.METRIC_COUNT) }
    val canvasBounds = remember { FloatArray(2) }

    // Low-frequency Compose UI mirror states (updated only when phase/second/percent/floor changes)
    var uiPhase by remember { mutableStateOf(controller.phase) }
    var uiCountdown by remember { mutableStateOf(controller.formattedCountdown) }
    var uiProgressPct by remember { mutableIntStateOf((controller.progress * 100f).roundToInt()) }
    var uiCompletedFloors by remember { mutableIntStateOf(controller.completedFloors) }
    var uiActiveFloor by remember { mutableIntStateOf(controller.activeFloorNumber) }
    var badgeCenterXPx by remember { mutableFloatStateOf(0f) }
    var badgeAnchorYPx by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(controller, crane) {
        var lastNanos = withFrameNanos { it }
        var lastReportedFloor = controller.completedFloors
        while (true) {
            withFrameNanos { nowNanos ->
                val dt = ((nowNanos - lastNanos) * 1e-9f).coerceIn(0f, 0.05f)
                lastNanos = nowNanos

                controller.update(dt)
                crane.update(
                    dt = dt,
                    phase = controller.phase,
                    completedFloors = controller.completedFloors,
                    activeFloorNumber = controller.activeFloorNumber,
                )

                val w = canvasBounds[0]
                val h = canvasBounds[1]
                if (w > 0f && h > 0f) {
                    FloorConstructionRenderer.computeMetrics(
                        width = w,
                        height = h,
                        controller = controller,
                        crane = crane,
                        outMetrics = sceneMetrics,
                    )
                    val cx = (sceneMetrics[FloorConstructionRenderer.METRIC_TOWER_LEFT] +
                        sceneMetrics[FloorConstructionRenderer.METRIC_TOWER_RIGHT]) * 0.5f
                    val ay = sceneMetrics[FloorConstructionRenderer.METRIC_ACTIVE_FLOOR_TOP]
                    if (kotlin.math.abs(cx - badgeCenterXPx) > 1f) badgeCenterXPx = cx
                    if (kotlin.math.abs(ay - badgeAnchorYPx) > 1f) badgeAnchorYPx = ay
                }

                // Sync reactive UI snapshots ONLY on discrete state changes
                if (uiPhase != controller.phase) uiPhase = controller.phase
                if (uiCountdown != controller.formattedCountdown) uiCountdown = controller.formattedCountdown
                val pct = (controller.progress * 100f).roundToInt().coerceIn(0, 100)
                if (uiProgressPct != pct) uiProgressPct = pct
                if (uiActiveFloor != controller.activeFloorNumber) uiActiveFloor = controller.activeFloorNumber
                if (uiCompletedFloors != controller.completedFloors) {
                    uiCompletedFloors = controller.completedFloors
                    if (controller.completedFloors > lastReportedFloor) {
                        lastReportedFloor = controller.completedFloors
                        onFloorCompleted?.invoke(controller.completedFloors)
                    }
                }

                frameTick.longValue = nowNanos
            }
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val maxWidthPx = with(density) { maxWidth.toPx() }
        val maxHeightPx = with(density) { maxHeight.toPx() }

        // 1. Full-bleed 60 FPS pixel-art Canvas scene (FilterQuality.None, zero allocations)
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (frameTick.longValue < 0L) return@Canvas
            canvasBounds[0] = size.width
            canvasBounds[1] = size.height
            FloorConstructionRenderer.computeMetrics(
                width = size.width,
                height = size.height,
                controller = controller,
                crane = crane,
                outMetrics = sceneMetrics,
            )
            with(FloorConstructionRenderer) {
                drawScene(
                    controller = controller,
                    crane = crane,
                    sprites = sprites,
                    metrics = sceneMetrics,
                )
            }
        }

        // 2. Top Header Bar (Phase indicator + Floor counter + Optional Back Button)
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
                if (onBack != null) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(TowerColors.NavyDeep.copy(alpha = 0.90f))
                            .border(1.5.dp, TowerColors.NavyBorder, RoundedCornerShape(10.dp))
                            .testTag("construction_overlay_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to tower",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                PixelStatusChip(
                    label = "TOWER FL $uiCompletedFloors",
                    accent = Color(0xFFFACC15),
                )
            }

            PixelStatusChip(
                label = uiPhase.name,
                accent = when (uiPhase) {
                    FloorConstructionPhase.IDLE -> Color(0xFF94A3B8)
                    FloorConstructionPhase.BUILDING -> Color(0xFFE06D4F)
                    FloorConstructionPhase.COMPLETING -> Color(0xFF22C55E)
                    FloorConstructionPhase.DONE -> Color(0xFFFACC15)
                },
                modifier = Modifier.testTag("construction_phase_pill"),
            )
        }

        // 3. Floating Crisp Pixel Progress Badge anchored directly above the active construction truss
        val badgeW = 248.dp
        val badgeWPx = with(density) { badgeW.toPx() }
        val badgeOffsetXPx = if (badgeCenterXPx > 0f) {
            (badgeCenterXPx - badgeWPx * 0.5f).coerceIn(
                with(density) { 12.dp.toPx() },
                (maxWidthPx - badgeWPx - with(density) { 12.dp.toPx() }).coerceAtLeast(0f),
            )
        } else {
            (maxWidthPx - badgeWPx) * 0.5f
        }
        val badgeOffsetYPx = if (badgeAnchorYPx > 0f) {
            (badgeAnchorYPx - with(density) { 112.dp.toPx() }).coerceIn(
                with(density) { 72.dp.toPx() },
                (maxHeightPx * 0.58f),
            )
        } else {
            maxHeightPx * 0.24f
        }

        AnimatedVisibility(
            visible = uiPhase == FloorConstructionPhase.BUILDING,
            enter = fadeIn() + scaleIn(
                initialScale = 0.88f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
            ),
            exit = fadeOut() + scaleOut(targetScale = 0.9f),
            modifier = Modifier.offset { IntOffset(badgeOffsetXPx.roundToInt(), badgeOffsetYPx.roundToInt()) },
        ) {
            FloatingConstructionBadge(
                floorNumber = uiActiveFloor,
                countdownText = uiCountdown,
                progressFraction = uiProgressPct / 100f,
                onInstantFinish = { controller.instantFinish() },
                modifier = Modifier.width(badgeW),
            )
        }

        // 4. Celebration Ribbon on Completion
        AnimatedVisibility(
            visible = uiPhase == FloorConstructionPhase.COMPLETING || uiPhase == FloorConstructionPhase.DONE,
            enter = fadeIn() + slideInVertically(initialOffsetY = { it / 2 }) + scaleIn(
                initialScale = 0.84f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
            ),
            exit = fadeOut() + scaleOut(targetScale = 0.92f),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 66.dp),
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF14532D).copy(alpha = 0.96f))
                    .border(2.dp, Color(0xFF4ADE80), RoundedCornerShape(12.dp))
                    .padding(horizontal = 16.dp, vertical = 9.dp)
                    .testTag("floor_completed_banner"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Star,
                    contentDescription = "Floor completed",
                    tint = Color(0xFFFACC15),
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = "FLOOR $uiCompletedFloors COMPLETE!",
                    fontFamily = PixelFontFamily,
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
                Icon(
                    imageVector = Icons.Rounded.Star,
                    contentDescription = null,
                    tint = Color(0xFFFACC15),
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        // 5. Interactive Debug / Control Bar ("Upgrade Next Floor" + "-15s Speed Up")
        if (showDebugControls) {
            val canUpgradeNext = uiPhase == FloorConstructionPhase.IDLE || uiPhase == FloorConstructionPhase.DONE
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 560.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(TowerColors.NavyDeep.copy(alpha = 0.93f))
                        .border(2.dp, Color(0xFF334155), RoundedCornerShape(14.dp))
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BeveledPixelActionButton(
                        label = if (canUpgradeNext) "UPGRADE NEXT FLOOR" else "BUILDING FL $uiActiveFloor...",
                        icon = Icons.Rounded.Construction,
                        enabled = canUpgradeNext,
                        fillColor = if (canUpgradeNext) Color(0xFFFACC15) else Color(0xFF334155),
                        lipColor = if (canUpgradeNext) Color(0xFFCA8A04) else Color(0xFF1E293B),
                        contentColor = if (canUpgradeNext) Color(0xFF1E293B) else Color(0xFF94A3B8),
                        onClick = { controller.startUpgradeNextFloor(defaultBuildDurationSec) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("debug_upgrade_next_floor_button"),
                    )

                    if (uiPhase == FloorConstructionPhase.BUILDING) {
                        BeveledPixelActionButton(
                            label = "-15s",
                            icon = Icons.Rounded.FastForward,
                            enabled = true,
                            fillColor = Color(0xFF38BDF8),
                            lipColor = Color(0xFF0284C7),
                            contentColor = Color(0xFF082F49),
                            onClick = { controller.speedUp(15f) },
                            modifier = Modifier.testTag("debug_speed_up_15s_button"),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingConstructionBadge(
    floorNumber: Int,
    countdownText: String,
    progressFraction: Float,
    onInstantFinish: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val clamped = progressFraction.coerceIn(0f, 1f)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xF2141D36))
            .border(2.dp, Color(0xFFFACC15), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag("floating_construction_badge"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // Header row: Floor label + crisp countdown clock
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "FLOOR $floorNumber",
                fontFamily = PixelFontFamily,
                color = Color(0xFFFACC15),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF0F172A))
                    .border(1.dp, Color(0xFF334155), RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = "Remaining time",
                    tint = Color(0xFF38BDF8),
                    modifier = Modifier.size(13.dp),
                )
                Text(
                    text = countdownText,
                    fontFamily = PixelFontFamily,
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.testTag("construction_countdown_text"),
                )
            }
        }

        // Crisp Green Pixel Progress Bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0xFF0F172A))
                .border(1.dp, Color(0xFF334155), RoundedCornerShape(4.dp))
                .padding(2.dp),
        ) {
            if (clamped > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(clamped)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color(0xFF22C55E)),
                ) {
                    // Top pixel specular highlight strip
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(Color(0xFF86EFAC)),
                    )
                }
            }
        }

        // One-tap Speed Up / Instant Finish CTA (48.dp touch target)
        BeveledPixelActionButton(
            label = "INSTANT FINISH",
            icon = Icons.Rounded.Bolt,
            enabled = true,
            fillColor = Color(0xFF22C55E),
            lipColor = Color(0xFF15803D),
            contentColor = Color.White,
            onClick = onInstantFinish,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("construction_instant_finish_button"),
        )
    }
}

@Composable
private fun BeveledPixelActionButton(
    label: String,
    icon: ImageVector,
    enabled: Boolean,
    fillColor: Color,
    lipColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.96f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh),
        label = "beveled_cta_scale",
    )
    val lipHeight = if (pressed && enabled) 1.dp else 4.dp

    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(9.dp))
            .background(lipColor)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(bottom = lipHeight),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(fillColor)
                .border(1.dp, Color.White.copy(alpha = if (enabled) 0.25f else 0.08f), RoundedCornerShape(8.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                fontFamily = PixelFontFamily,
                color = contentColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PixelStatusChip(
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(TowerColors.NavyDeep.copy(alpha = 0.92f))
            .border(1.5.dp, accent, RoundedCornerShape(9.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(accent),
        )
        Text(
            text = label,
            fontFamily = PixelFontFamily,
            color = Color.White,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}
