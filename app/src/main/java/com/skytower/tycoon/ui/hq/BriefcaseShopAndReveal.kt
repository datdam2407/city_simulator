package com.skytower.tycoon.ui.hq

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.skytower.tycoon.hq.BriefcasePullCard
import com.skytower.tycoon.hq.BriefcaseRollResult
import com.skytower.tycoon.hq.BriefcaseTier
import com.skytower.tycoon.hq.ManagerRarity
import com.skytower.tycoon.ui.PixelFontFamily
import com.skytower.tycoon.ui.celebration.BeveledPixelActionButton
import com.skytower.tycoon.ui.celebration.CelebrationBackdrop
import com.skytower.tycoon.ui.tutorial.TutorialPixelArt
import kotlinx.coroutines.delay
import kotlin.math.sin

/**
 * Briefcase Shop Section UI (`+ Managers +`):
 * 3 side-by-side beveled dark-blue cards (`Basic` x2, `Business` x3, `Golden` x4) with
 * top-left quantity badges, top-right `i` drop-rate info buttons, crisp pixel briefcase art,
 * and vibrant green `FREE` (with Foreman Max pointer hand on first open) or gem price buttons.
 */
@Composable
fun BriefcaseShopRow(
    gems: Int,
    isFirstFreeBriefcaseAvailable: Boolean,
    onOpenBriefcase: (BriefcaseTier) -> Unit,
    modifier: Modifier = Modifier,
) {
    var inspectedRatesTier by remember { mutableStateOf<BriefcaseTier?>(null) }

    val pulse by rememberInfiniteTransition(label = "free_briefcase_pulse").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(750, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "hand_bob",
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF0F172A))
            .border(2.dp, Color(0xFF334155), RoundedCornerShape(16.dp))
            .padding(12.dp)
            .testTag("briefcase_shop_row"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Header: + Managers +
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "+ Managers +",
                fontFamily = PixelFontFamily,
                color = Color(0xFFFACC15),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0xFF1E293B))
                    .border(1.5.dp, Color(0xFF22C55E), RoundedCornerShape(999.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(Icons.Rounded.Diamond, contentDescription = "Gems", tint = Color(0xFF4ADE80), modifier = Modifier.size(14.dp))
                Text(text = "$gems", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black)
            }
        }

        // 3 Side-by-Side Briefcase Cards
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BriefcaseTier.entries.forEach { tier ->
                val isFree = tier == BriefcaseTier.BASIC && isFirstFreeBriefcaseAvailable
                val canAfford = isFree || gems >= tier.gemCost
                val cardBorder = when {
                    isFree -> Color(0xFF4ADE80)
                    tier == BriefcaseTier.GOLDEN -> Color(0xFFFACC15)
                    tier == BriefcaseTier.BUSINESS -> Color(0xFF38BDF8)
                    else -> Color(0xFF475569)
                }

                Box(modifier = Modifier.weight(1f)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF1E293B))
                            .border(2.dp, cardBorder, RoundedCornerShape(12.dp))
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        // Top row: x2/x3/x4 quantity badge + info (i) button (48.dp touch target via Box)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFF0F172A))
                                    .border(1.dp, cardBorder, RoundedCornerShape(6.dp))
                                    .padding(horizontal = 5.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = "x${tier.pullCount}",
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                )
                            }

                            IconButton(
                                onClick = { inspectedRatesTier = tier },
                                modifier = Modifier.testTag("briefcase_info_${tier.id}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Info,
                                    contentDescription = "${tier.title} Drop Rates",
                                    tint = Color(0xFF94A3B8),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }

                        // Crisp pixel briefcase art
                        Image(
                            bitmap = HqPixelArt.briefcaseFor(tier),
                            contentDescription = tier.title,
                            filterQuality = FilterQuality.None,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(width = 60.dp, height = 48.dp),
                        )

                        Text(
                            text = tier.title.replace(" Briefcase", ""),
                            color = Color.White,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                        )

                        // Beveled Action Button: green FREE or purple/slate gem price
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    when {
                                        isFree -> Color(0xFF15803D)
                                        canAfford -> Color(0xFF5B21B6)
                                        else -> Color(0xFF334155)
                                    },
                                )
                                .border(
                                    1.5.dp,
                                    if (isFree) Color(0xFF86EFAC) else if (canAfford) Color(0xFFC084FC) else Color(0xFF475569),
                                    RoundedCornerShape(10.dp),
                                )
                                .clickable(enabled = canAfford) { onOpenBriefcase(tier) }
                                .testTag("briefcase_open_${tier.id}"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(bottom = 4.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        when {
                                            isFree -> Color(0xFF22C55E)
                                            canAfford -> Color(0xFF7C3AED)
                                            else -> Color(0xFF475569)
                                        },
                                    ),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                if (isFree) {
                                    Text(
                                        text = "FREE",
                                        fontFamily = PixelFontFamily,
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Black,
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Diamond,
                                        contentDescription = null,
                                        tint = if (canAfford) Color(0xFF4ADE80) else Color(0xFF94A3B8),
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Spacer(Modifier.width(3.dp))
                                    Text(
                                        text = "${tier.gemCost}",
                                        color = if (canAfford) Color.White else Color(0xFF94A3B8),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Black,
                                    )
                                }
                            }
                        }
                    }

                    // Animated Foreman Max pointer hand highlighting the FREE first briefcase!
                    if (isFree) {
                        Image(
                            bitmap = TutorialPixelArt.pointerHand,
                            contentDescription = "Tap free briefcase",
                            filterQuality = FilterQuality.None,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .offset(x = 6.dp, y = (10 - pulse * 6f).dp)
                                .size(32.dp),
                        )
                    }
                }
            }
        }
    }

    inspectedRatesTier?.let { tier ->
        DropRatesDialog(tier = tier, onDismiss = { inspectedRatesTier = null })
    }
}

/**
 * Crisp **Drop Rates Tooltip Dialog** displaying exact percentages per rarity and guarantee rules.
 */
@Composable
fun DropRatesDialog(
    tier: BriefcaseTier,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = Color(0xFF0F172A),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(2.dp, Color(0xFF38BDF8), RoundedCornerShape(16.dp))
                .testTag("drop_rates_dialog"),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${tier.title.uppercase()} RATES",
                        fontFamily = PixelFontFamily,
                        color = Color(0xFFFACC15),
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color(0xFF94A3B8))
                    }
                }

                Text(
                    text = "${tier.guaranteeLabel} · Includes Building, Sales, Service & IT",
                    color = Color(0xFFCBD5E1),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )

                val rows = listOf(
                    Triple(ManagerRarity.COMMON, tier.commonRatePct, "75%"),
                    Triple(ManagerRarity.RARE, tier.rareRatePct, "20%"),
                    Triple(ManagerRarity.EPIC, tier.epicRatePct, "4.5%"),
                    Triple(ManagerRarity.LEGENDARY, tier.legendaryRatePct, "0.5%"),
                )
                rows.forEach { (rarity, pct, _) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF1E293B))
                            .border(1.dp, rarity.borderColor.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(rarity.label, color = rarity.borderColor, fontSize = 13.sp, fontWeight = FontWeight.Black)
                        Text("${pct}%", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
}

/**
 * Full-screen **Pack-Opening Animation & Reveal Overlay**:
 * - **Phase 1 — Anticipation (`0.6s`)**: Centered briefcase over rotating sunburst tinted by
 *   `result.highestRarity`, shaking with accelerating speed + bright rising burst.
 * - **Phase 2 — Burst & Card Flip**: Screen flash + pixel confetti; 2 to 4 manager cards fly out
 *   and flip open sequentially (`150ms` stagger) with rarity frames, Legendary shimmer sweep,
 *   department badge, green `new` or blue `+XP` pill, and role name + rarity below.
 * - **Bottom Actions**: Purple beveled `MORE 💎 {cost}` reroll button + top-right red `X` and `COLLECT`.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BriefcaseRevealOverlay(
    result: BriefcaseRollResult,
    playerGems: Int,
    onRollMore: (BriefcaseTier) -> Unit,
    onClose: () -> Unit,
) {
    // Phase 0 = 0.6s anticipation shake, Phase 1 = flash + staggered card reveals
    var phase by remember(result) { mutableIntStateOf(0) }
    var flashAlpha by remember(result) { mutableFloatStateOf(0f) }
    var shakeProgress by remember(result) { mutableFloatStateOf(0f) }
    var revealedCount by remember(result) { mutableIntStateOf(0) }

    LaunchedEffect(result) {
        phase = 0
        revealedCount = 0
        flashAlpha = 0f
        // 0.6s accelerating shake anticipation
        val steps = 30
        for (i in 1..steps) {
            shakeProgress = i / steps.toFloat()
            delay(20L)
        }
        // Burst flash!
        phase = 1
        flashAlpha = 0.85f
        delay(90L)
        flashAlpha = 0f
        // Sequential 150ms card flip stagger
        for (idx in 1..result.cards.size) {
            revealedCount = idx
            delay(150L)
        }
    }

    val shimmerPhase by rememberInfiniteTransition(label = "legendary_shimmer").animateFloat(
        initialValue = -1f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shimmer_sweep",
    )

    val canRollMore = playerGems >= result.tier.gemCost

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        CelebrationBackdrop(
            sunburstColor = result.highestRarity.borderColor,
            sunburstCenterYFraction = if (phase == 0) 0.45f else 0.34f,
            modifier = Modifier
                .fillMaxSize()
                .testTag("briefcase_reveal_overlay"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 14.dp)
                    .widthIn(max = 520.dp)
                    .align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                // Top Row: Title + Red Pixel [X] Close Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = result.tier.title.uppercase(),
                        fontFamily = PixelFontFamily,
                        color = result.highestRarity.borderColor,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("briefcase_reveal_close_x"),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFFDC2626))
                                .border(2.dp, Color(0xFFFCA5A5), RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close Reveal", tint = Color.White)
                        }
                    }
                }

                // Center Stage: Phase 0 Shaking Briefcase OR Phase 1 Staggered Card Reveal
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    if (phase == 0) {
                        val freq = 18f + shakeProgress * 36f
                        val amp = 6f + shakeProgress * 14f
                        val shakeX = sin(shakeProgress * freq) * amp
                        val shakeRot = sin(shakeProgress * freq * 0.9f) * (6f + shakeProgress * 12f)
                        val scale = 1f + shakeProgress * 0.25f

                        Image(
                            bitmap = HqPixelArt.briefcaseFor(result.tier),
                            contentDescription = "Opening ${result.tier.title}",
                            filterQuality = FilterQuality.None,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .size(width = 160.dp, height = 132.dp)
                                .graphicsLayer {
                                    translationX = shakeX
                                    rotationZ = shakeRot
                                    scaleX = scale
                                    scaleY = scale
                                },
                        )
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            result.cards.forEachIndexed { idx, card ->
                                RevealManagerFlipCard(
                                    card = card,
                                    isFlippedOpen = idx < revealedCount,
                                    shimmerPhase = shimmerPhase,
                                )
                            }
                        }
                    }
                }

                // Bottom Actions: Purple beveled MORE 💎 {cost} + Emerald COLLECT
                if (phase == 1) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        BeveledPixelActionButton(
                            topColor = Color(0xFF7C3AED),
                            bottomEdgeColor = Color(0xFF4C1D95),
                            borderColor = Color(0xFFC084FC),
                            enabled = canRollMore,
                            onClick = { onRollMore(result.tier) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("briefcase_reveal_more_button"),
                        ) {
                            Text(
                                text = "MORE ",
                                fontFamily = PixelFontFamily,
                                color = if (canRollMore) Color.White else Color(0xFF94A3B8),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Black,
                            )
                            Icon(
                                imageVector = Icons.Rounded.Diamond,
                                contentDescription = null,
                                tint = if (canRollMore) Color(0xFF4ADE80) else Color(0xFF94A3B8),
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = "${result.tier.gemCost}",
                                color = if (canRollMore) Color.White else Color(0xFF94A3B8),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Black,
                            )
                        }

                        BeveledPixelActionButton(
                            topColor = Color(0xFF22C55E),
                            bottomEdgeColor = Color(0xFF15803D),
                            borderColor = Color(0xFF86EFAC),
                            onClick = onClose,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("briefcase_reveal_collect_button"),
                        ) {
                            Text(
                                text = "COLLECT",
                                fontFamily = PixelFontFamily,
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Black,
                            )
                        }
                    }
                } else {
                    Spacer(Modifier.height(54.dp))
                }
            }

            // Crisp brief burst flash overlay on phase transition
            if (flashAlpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(flashAlpha)
                        .background(Color.White),
                )
            }
        }
    }
}

@Composable
private fun RevealManagerFlipCard(
    card: BriefcasePullCard,
    isFlippedOpen: Boolean,
    shimmerPhase: Float,
) {
    val def = card.definition
    val rotation by animateFloatAsState(
        targetValue = if (isFlippedOpen) 0f else 180f,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "manager_card_flip",
    )
    val showFront = rotation < 90f

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier.width(124.dp),
    ) {
        Box(
            modifier = Modifier
                .size(width = 114.dp, height = 128.dp)
                .graphicsLayer {
                    rotationY = rotation
                    cameraDistance = 12f * density
                },
        ) {
            if (!showFront) {
                // Card back before sequential flip
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF1E293B))
                        .border(2.5.dp, def.rarity.borderColor, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "?",
                        fontFamily = PixelFontFamily,
                        color = def.rarity.borderColor,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Black,
                    )
                }
            } else {
                // Revealed Manager Front Card
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF0F172A))
                        .border(3.dp, def.rarity.borderColor, RoundedCornerShape(14.dp))
                        .padding(6.dp),
                ) {
                    Image(
                        bitmap = HqPixelArt.portraitFor(def),
                        contentDescription = def.name,
                        filterQuality = FilterQuality.None,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(84.dp)
                            .align(Alignment.Center),
                    )

                    // Legendary shimmer sweep
                    if (def.rarity == ManagerRarity.LEGENDARY) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            Color(0x55FEF08A),
                                            Color.Transparent,
                                        ),
                                        start = androidx.compose.ui.geometry.Offset(shimmerPhase * 120f, 0f),
                                        end = androidx.compose.ui.geometry.Offset(shimmerPhase * 120f + 70f, 130f),
                                    ),
                                ),
                        )
                    }

                    // Top-left department badge
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .clip(RoundedCornerShape(5.dp))
                            .background(def.department.badgeBgColor)
                            .border(1.dp, def.department.accentColor, RoundedCornerShape(5.dp))
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                    ) {
                        Text(
                            text = def.department.shortLabel,
                            color = def.department.accentColor,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }

                    // Top-right green "new" OR blue "+XP" pill
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (card.isNew) Color(0xFF22C55E) else Color(0xFF2563EB))
                            .border(
                                1.dp,
                                if (card.isNew) Color(0xFF86EFAC) else Color(0xFF7DD3FC),
                                RoundedCornerShape(6.dp),
                            )
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                    ) {
                        Text(
                            text = if (card.isNew) "new" else "+${card.duplicateXpValue}XP",
                            color = Color.White,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }

                    // Bottom stat pill inside card
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color(0xCC0B1026))
                            .padding(horizontal = 6.dp, vertical = 1.dp),
                    ) {
                        Text(
                            text = def.formatStatAtLevel(1),
                            color = Color(0xFF4ADE80),
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }
                }
            }
        }

        if (showFront) {
            Text(
                text = def.name,
                color = Color.White,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = def.rarity.label,
                color = def.rarity.borderColor,
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
            )
        }
    }
}
