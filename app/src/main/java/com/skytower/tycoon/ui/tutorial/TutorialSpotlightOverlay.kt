package com.skytower.tycoon.ui.tutorial

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skytower.tycoon.ui.PixelFontFamily
import kotlin.math.roundToInt

/**
 * Full-screen **Guided Build Spotlight Overlay** synced to the target room card's `boundsInRoot()`:
 * - Softly dims the modal background (black alpha `0.35f`) while punching a crisp rounded cutout
 *   so the target room card stays 100% bright and interactive.
 * - Draws a pulsing warm-gold double outline (`#FACC15` outer glow + `#FEF08A` crisp inner border).
 * - Renders an animated pixel pointer hand (white glove + blue cuff, `FilterQuality.None`) with
 *   an expanding white tap-ripple circle (`alpha 0.6f -> 0f` every `1.1s`) aimed directly at the
 *   card's Build button.
 * - Positions [ForemanMaxDialog] directly above or below the target card without overlapping the
 *   Build CTA, and lets taps outside (or "X") dismiss gracefully without locking the UI.
 */
@Composable
fun TutorialSpotlightOverlay(
    tutorialState: TutorialUiState,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val visible = tutorialState.isSpotlightActive
    val cardRect = tutorialState.targetCardBounds
    val hasValidTarget = visible && cardRect.width > 8f && cardRect.height > 8f

    val infinite = rememberInfiniteTransition(label = "tutorial_spotlight_anim")
    val glowPulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "gold_outline_pulse",
    )
    // 1.1s expanding tap ripple & synchronized hand tap bob
    val ripplePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "pointer_tap_ripple",
    )

    var overlayRootOffset by remember { mutableStateOf(Offset.Zero) }
    var dialogBoundsInRoot by remember { mutableStateOf(Rect.Zero) }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(150)),
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                val r = coords.boundsInRoot()
                overlayRootOffset = Offset(r.left, r.top)
            },
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                // Pass-through pointer detector: taps inside the highlighted card or Foreman Max dialog
                // pass straight through to the real controls; tapping anywhere else dismisses cleanly!
                .pointerInput(hasValidTarget, cardRect, dialogBoundsInRoot, overlayRootOffset) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        val rootPt = down.position + overlayRootOffset
                        val insideCard = hasValidTarget && cardRect.inflate(10f).contains(rootPt)
                        val insideDialog = dialogBoundsInRoot != Rect.Zero && dialogBoundsInRoot.contains(rootPt)
                        if (!insideCard && !insideDialog) {
                            val up = waitForUpOrCancellation(pass = PointerEventPass.Initial)
                            if (up != null) {
                                onDismiss()
                            }
                        }
                    }
                }
                .testTag("tutorial_spotlight_overlay"),
        ) {
            val density = LocalDensity.current
            val screenH = with(density) { maxHeight.toPx() }
            val localCard = if (hasValidTarget) {
                cardRect.translate(-overlayRootOffset.x, -overlayRootOffset.y)
            } else {
                Rect.Zero
            }
            val localBtn = if (tutorialState.targetButtonBounds.width > 4f) {
                tutorialState.targetButtonBounds.translate(-overlayRootOffset.x, -overlayRootOffset.y)
            } else if (hasValidTarget) {
                Rect(
                    left = localCard.left + localCard.width * 0.10f,
                    top = localCard.bottom - localCard.height * 0.24f,
                    right = localCard.right - localCard.width * 0.10f,
                    bottom = localCard.bottom - localCard.height * 0.04f,
                )
            } else {
                Rect.Zero
            }

            // 1. Soft Black Scrim (0.35f) + Cutout + Pulsing Warm-Gold Double Outline + Tap Ripple
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen),
            ) {
                // Soft modal dim
                drawRect(color = Color.Black.copy(alpha = 0.35f))

                if (hasValidTarget) {
                    val pad = 3.dp.toPx()
                    val radius = 15.dp.toPx()
                    val cutoutTopLeft = Offset(localCard.left - pad, localCard.top - pad)
                    val cutoutSize = Size(localCard.width + pad * 2f, localCard.height + pad * 2f)

                    // Punch crystal-clear spotlight cutout so target room card stays 100% lit
                    drawRoundRect(
                        color = Color.Transparent,
                        topLeft = cutoutTopLeft,
                        size = cutoutSize,
                        cornerRadius = CornerRadius(radius, radius),
                        blendMode = BlendMode.Clear,
                    )

                    // Outer soft pulsing warm-gold aura (#FACC15)
                    val outerAlpha = 0.32f + glowPulse * 0.34f
                    val outerExpand = (4.dp + (glowPulse * 3.dp.value).dp).toPx()
                    drawRoundRect(
                        color = Color(0xFFFACC15).copy(alpha = outerAlpha),
                        topLeft = Offset(cutoutTopLeft.x - outerExpand * 0.5f, cutoutTopLeft.y - outerExpand * 0.5f),
                        size = Size(cutoutSize.width + outerExpand, cutoutSize.height + outerExpand),
                        cornerRadius = CornerRadius(radius + 3.dp.toPx(), radius + 3.dp.toPx()),
                        style = Stroke(width = (5.dp + (glowPulse * 2.dp.value).dp).toPx()),
                    )

                    // Mid solid warm-gold ring (#FACC15)
                    drawRoundRect(
                        color = Color(0xFFFACC15),
                        topLeft = cutoutTopLeft,
                        size = cutoutSize,
                        cornerRadius = CornerRadius(radius, radius),
                        style = Stroke(width = 3.2.dp.toPx()),
                    )

                    // Crisp inner warm-gold highlight border (#FEF08A)
                    val inset = 2.dp.toPx()
                    drawRoundRect(
                        color = Color(0xFFFEF08A),
                        topLeft = Offset(cutoutTopLeft.x + inset, cutoutTopLeft.y + inset),
                        size = Size(cutoutSize.width - inset * 2f, cutoutSize.height - inset * 2f),
                        cornerRadius = CornerRadius((radius - inset).coerceAtLeast(2f), (radius - inset).coerceAtLeast(2f)),
                        style = Stroke(width = 1.6.dp.toPx()),
                    )

                    // Subtle expanding white tap-ripple circle on the target Build button (alpha 0.6f -> 0f every 1.1s)
                    if (localBtn.width > 4f) {
                        val tapCenter = Offset(localBtn.center.x, localBtn.center.y)
                        val rippleRadius = (6.dp.toPx() + ripplePhase * 24.dp.toPx())
                        val rippleAlpha = ((1f - ripplePhase) * 0.60f).coerceIn(0f, 0.60f)
                        drawCircle(
                            color = Color.White.copy(alpha = rippleAlpha),
                            radius = rippleRadius,
                            center = tapCenter,
                            style = Stroke(width = 2.5.dp.toPx()),
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = rippleAlpha * 0.30f),
                            radius = rippleRadius * 0.65f,
                            center = tapCenter,
                        )
                    }
                }
            }

            // 2. Animated Crisp Pixel Pointer Hand (FilterQuality.None) pointing directly at the Build button
            if (hasValidTarget && localBtn.width > 4f) {
                val handBmp = remember { TutorialPixelArt.pointerHand }
                // Gentle downward tap press synced with the 1.1s ripple start
                val tapDipPx = with(density) {
                    val pressCurve = if (ripplePhase < 0.25f) (1f - ripplePhase / 0.25f) else 0f
                    ((1f - pressCurve) * 7f).dp.toPx()
                }
                val handLeftPx = (localBtn.center.x - with(density) { 12.dp.toPx() }).roundToInt()
                val handTopPx = (localBtn.center.y - with(density) { 2.dp.toPx() } + tapDipPx).roundToInt()

                Image(
                    bitmap = handBmp,
                    contentDescription = "Tap Build button",
                    filterQuality = FilterQuality.None,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .offset { IntOffset(handLeftPx, handTopPx) }
                        .size(width = 40.dp, height = 45.dp)
                        .testTag("tutorial_pointer_hand"),
                )
            }

            // 3. Foreman Max Dialog Card positioned cleanly above or below target card (never overlapping CTA)
            val dialogMarginPx = with(density) { 14.dp.toPx() }
            val estimatedDialogH = with(density) { 104.dp.toPx() }
            val placeAbove = hasValidTarget && (localCard.bottom + estimatedDialogH + dialogMarginPx * 2f > screenH)
            val dialogY = when {
                !hasValidTarget -> (screenH * 0.16f).roundToInt()
                placeAbove -> (localCard.top - estimatedDialogH - dialogMarginPx).coerceAtLeast(with(density) { 42.dp.toPx() }).roundToInt()
                else -> (localCard.bottom + dialogMarginPx + with(density) { 18.dp.toPx() }).coerceAtMost(screenH - estimatedDialogH - dialogMarginPx).roundToInt()
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset { IntOffset(0, dialogY) }
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.TopCenter,
            ) {
                ForemanMaxDialog(
                    title = tutorialState.title,
                    message = tutorialState.instructionText.ifEmpty { "Here's the card: tap it and pick a spot" },
                    onDismiss = onDismiss,
                    modifier = Modifier
                        .widthIn(max = 460.dp)
                        .onGloballyPositioned { dialogBoundsInRoot = it.boundsInRoot() },
                )
            }
        }
    }
}

/**
 * Crisp white pixel dialog card featuring a zoomed `FilterQuality.None` portrait of **Foreman Max**
 * on the left, bold blue title `FOREMAN MAX`, concise guidance copy, and a `48.dp` dismiss button.
 */
@Composable
fun ForemanMaxDialog(
    title: String = "FOREMAN MAX",
    message: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val portrait = remember { TutorialPixelArt.foremanMaxPortrait }

    Surface(
        color = Color.White,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .shadow(elevation = 10.dp, shape = RoundedCornerShape(14.dp))
            .border(2.5.dp, Color(0xFF1E293B), RoundedCornerShape(14.dp))
            .testTag("foreman_max_dialog"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Left zoomed crisp pixel portrait of Foreman Max
            Box(
                modifier = Modifier
                    .size(width = 58.dp, height = 66.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFFE0F2FE))
                    .border(2.dp, Color(0xFF38BDF8), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.BottomCenter,
            ) {
                Image(
                    bitmap = portrait,
                    contentDescription = "Foreman Max",
                    filterQuality = FilterQuality.None,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(width = 54.dp, height = 62.dp),
                )
            }

            // Right bold blue title + crisp readable instruction text
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = title,
                    fontFamily = PixelFontFamily,
                    color = Color(0xFF1D4ED8),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = message,
                    color = Color(0xFF1E293B),
                    fontSize = 12.5.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            // 48.dp touch target dismiss button
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("foreman_max_dismiss_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss guide",
                    tint = Color(0xFF64748B),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

/**
 * Compact floating Foreman Max reminder shown during [TutorialStep.PICK_SPOT_ON_TOWER]
 * after the Build modal closes and valid green tower slots are illuminated.
 */
@Composable
fun PickSpotTutorialBanner(
    tutorialState: TutorialUiState,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = tutorialState.isPickSpotActive,
        enter = fadeIn() + scaleIn(
            initialScale = 0.92f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        ),
        exit = fadeOut() + scaleOut(targetScale = 0.94f),
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp),
    ) {
        ForemanMaxDialog(
            title = tutorialState.title,
            message = tutorialState.instructionText,
            onDismiss = onDismiss,
        )
    }
}
