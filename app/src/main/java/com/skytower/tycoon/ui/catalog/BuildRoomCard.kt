package com.skytower.tycoon.ui.catalog

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skytower.tycoon.ui.PixelFontFamily
import com.skytower.tycoon.ui.TowerColors
import com.skytower.tycoon.ui.formatCompactNumber
import com.skytower.tycoon.ui.formatDuration

private val TabNavyBg = Color(0xFF1E293B)
private val TabNavyTopHighlight = Color(0xFF334155)
private val ActiveCyan = Color(0xFF38BDF8)
private val EmeraldTop = Color(0xFF4ADE80)
private val EmeraldMain = Color(0xFF22C55E)
private val EmeraldShadow = Color(0xFF15803D)
private val LockedCardBg = Color(0xFF161F31)
private val LockedWellBg = Color(0xFF243047)
private val LockedSlateBtn = Color(0xFF283548)
private val LockedSlateLip = Color(0xFF1A2332)
private val PurplePeople = Color(0xFFA78BFA)

/**
 * Top category navigation bar (`ALL`, `SUPPLY`, `HOME`, `OFFICE`, `FOOD`, `DECOR`)
 * with crisp pixel-art icons (`FilterQuality.None`), dark-navy rounded beveled frames (`#1E293B`),
 * and a glowing cyan-blue active border (`#38BDF8`).
 */
@Composable
fun CatalogCategoryTopBar(
    selectedCategory: CatalogCategory,
    onSelectCategory: (CatalogCategory) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF0B1120))
            .border(1.5.dp, Color(0xFF26344C), RoundedCornerShape(14.dp))
            .padding(5.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        for (category in CatalogCategory.entries) {
            val active = category == selectedCategory
            val interactionSource = remember { MutableInteractionSource() }
            val pressed by interactionSource.collectIsPressedAsState()
            val scale by animateFloatAsState(
                targetValue = when {
                    pressed -> 0.93f
                    active -> 1.02f
                    else -> 1f
                },
                animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow),
                label = "tab_scale_${category.name}",
            )
            val iconBitmap = remember(category) { PixelRoomIconBaker.tabIcon(category) }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 52.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .drawBehind {
                        if (active) {
                            drawRoundRect(
                                color = ActiveCyan.copy(alpha = 0.28f),
                                topLeft = Offset(-2.dp.toPx(), -2.dp.toPx()),
                                size = Size(size.width + 4.dp.toPx(), size.height + 4.dp.toPx()),
                                cornerRadius = CornerRadius(12.dp.toPx()),
                            )
                        }
                    }
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (active) {
                            Brush.verticalGradient(listOf(Color(0xFF243B5C), Color(0xFF17263E)))
                        } else {
                            Brush.verticalGradient(listOf(TabNavyBg, Color(0xFF151E2E)))
                        },
                    )
                    .border(
                        width = if (active) 2.dp else 1.dp,
                        color = if (active) ActiveCyan else Color(0xFF2E3D57),
                        shape = RoundedCornerShape(10.dp),
                    )
                    .clickable(
                        interactionSource = interactionSource,
                        indication = ripple(bounded = true, color = ActiveCyan),
                        onClick = { onSelectCategory(category) },
                    )
                    .testTag("catalog_tab_${category.name.lowercase()}"),
            ) {
                // Subtle beveled top highlight bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            if (active) ActiveCyan.copy(alpha = 0.72f)
                            else TabNavyTopHighlight.copy(alpha = 0.85f),
                        ),
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp, horizontal = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Image(
                        bitmap = iconBitmap,
                        contentDescription = category.label,
                        filterQuality = FilterQuality.None,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(22.dp)
                            .alpha(if (active) 1f else 0.86f),
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = category.label,
                        color = if (active) Color(0xFFE0F2FE) else Color(0xFF94A3B8),
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/**
 * Tactile 2-column Pixel Art Room Card with build duration badge, slot width badge (`1`..`5` / `5x2`),
 * crisp `FilterQuality.None` icon with subtle idle bob & shimmer on unlocked cards, stats/resource rows,
 * neighbor bonus text, and press-scaled emerald or locked padlock CTA button.
 */
@Composable
fun BuildRoomCard(
    room: RoomCatalogItem,
    ownedCount: Int,
    lockReason: String?,
    affordable: Boolean,
    bobOffsetDp: Float,
    shimmerProgress: Float,
    onBuildClick: () -> Unit,
    modifier: Modifier = Modifier,
    onCardBoundsChanged: ((Rect) -> Unit)? = null,
    onCtaBoundsChanged: ((Rect) -> Unit)? = null,
) {
    val isLocked = lockReason != null
    val maxReached = room.maxCount > 0 && ownedCount >= room.maxCount
    val canBuild = !isLocked && !maxReached

    val cardBg = if (isLocked) LockedCardBg else Color(0xFF1A253D)
    val cardBorder = when {
        isLocked -> Color(0xFF28354D)
        affordable && canBuild -> Color(0xFF3E5680)
        else -> Color(0xFF2B3B59)
    }
    val wellBrush = when {
        isLocked -> Brush.verticalGradient(listOf(LockedWellBg, Color(0xFF1C2538)))
        room.isBasementPreferred -> Brush.verticalGradient(listOf(Color(0xFF6B5335), Color(0xFF473624)))
        else -> Brush.verticalGradient(listOf(Color(0xFF2A4978), Color(0xFF1D3357)))
    }
    val iconBitmap = remember(room.id, room.accentHex) {
        PixelRoomIconBaker.roomIcon(room.id, room.accentHex)
    }

    val trackedModifier = if (onCardBoundsChanged != null) {
        modifier.onGloballyPositioned { onCardBoundsChanged(it.boundsInRoot()) }
    } else {
        modifier
    }

    Column(
        modifier = trackedModifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(cardBg)
            .border(1.5.dp, cardBorder, RoundedCornerShape(14.dp))
            .padding(7.dp)
            .testTag("catalog_room_${room.id}"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Preview Well: Duration (top-left), Slot Width Badge (top-right), Pixel Art Icon (center)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(82.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(wellBrush)
                .border(
                    width = 1.dp,
                    color = if (isLocked) Color(0xFF334155) else Color(0xFF4B6B9B).copy(alpha = 0.65f),
                    shape = RoundedCornerShape(10.dp),
                )
                .drawWithContent {
                    drawContent()
                    // Subtle diagonal pixel-glass shimmer sweep on unlocked cards
                    if (!isLocked) {
                        val bandW = size.width * 0.34f
                        val startX = -bandW + (size.width + bandW * 2f) * shimmerProgress
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = 0.12f),
                                    Color.Transparent,
                                ),
                                start = Offset(startX, 0f),
                                end = Offset(startX + bandW, size.height),
                            ),
                        )
                    }
                },
        ) {
            // Top-left Build Duration Badge
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(5.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xAA0F172A))
                    .padding(horizontal = 5.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = "Build duration",
                    tint = if (isLocked) Color(0xFF94A3B8) else Color(0xFFE2E8F0),
                    modifier = Modifier.size(11.dp),
                )
                Text(
                    text = formatDuration(room.buildDurationSec.toDouble()),
                    color = if (isLocked) Color(0xFF94A3B8) else Color(0xFFF8FAFC),
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }

            // Top-right Slot Width Badge (1..5 or 5x2 for Cinema)
            val badgeText = room.slotBadge
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(5.dp)
                    .height(22.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(if (room.heightFloors > 1) Color(0xFF7C2D12) else Color(0xFF152238))
                    .border(
                        width = 1.5.dp,
                        color = if (room.heightFloors > 1) Color(0xFFFDBA74) else Color(0xFFCBD5E1),
                        shape = RoundedCornerShape(5.dp),
                    )
                    .padding(horizontal = if (badgeText.length > 1) 5.dp else 7.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = badgeText,
                    fontFamily = PixelFontFamily,
                    color = Color.White,
                    fontSize = if (badgeText.length > 2) 9.sp else 11.sp,
                    fontWeight = FontWeight.Bold,
                )
            }

            // Centered Crisp Pixel Icon (FilterQuality.None + gentle idle bob when unlocked)
            Image(
                bitmap = iconBitmap,
                contentDescription = room.name,
                filterQuality = FilterQuality.None,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(48.dp)
                    .align(Alignment.Center)
                    .offset(y = (if (isLocked) 4f else 4f + bobOffsetDp).dp)
                    .alpha(if (isLocked) 0.45f else 1f),
            )

            // Padlock corner indicator on locked preview well
            if (isLocked) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(5.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xCC0F172A))
                        .padding(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "Locked",
                        tint = Color(0xFF94A3B8),
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        // Room Title + Owned Count
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Text(
                text = room.name,
                color = if (isLocked) Color(0xFF94A3B8) else TowerColors.TextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (room.maxCount > 0) {
                Spacer(Modifier.width(3.dp))
                Text(
                    text = "($ownedCount/${room.maxCount})",
                    color = TowerColors.TextMuted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                )
            } else if (ownedCount > 0) {
                Spacer(Modifier.width(3.dp))
                Text(
                    text = "($ownedCount)",
                    color = TowerColors.TextMuted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        Spacer(Modifier.height(4.dp))

        // Row 1: Capacity (purple people) + Income/min (gold coin) OR Supply Output
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (room.capacityPeople > 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Groups,
                        contentDescription = "Capacity",
                        tint = if (isLocked) Color(0xFF7C6EA6) else PurplePeople,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = "${room.capacityPeople}",
                        color = if (isLocked) Color(0xFF94A3B8) else TowerColors.TextPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
            when {
                room.incomePerMin > 0.0 -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MonetizationOn,
                            contentDescription = "Income per minute",
                            tint = if (isLocked) Color(0xFF9E8A4F) else TowerColors.Gold,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = "${formatCompactNumber(room.incomePerMin)}/min",
                            color = if (isLocked) Color(0xFF6B8F7A) else EmeraldTop,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
                room.powerDelta > 0 -> {
                    Text(
                        text = "⚡ +${room.powerDelta} Power",
                        color = if (isLocked) Color(0xFF94A3B8) else TowerColors.Gold,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
                room.waterDelta > 0 -> {
                    Text(
                        text = "💧 +${room.waterDelta} Water",
                        color = if (isLocked) Color(0xFF94A3B8) else ActiveCyan,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
        }

        // Row 2: Resource Consumption (⚡ Power, 💧 Water) or Serves badge
        Row(
            modifier = Modifier.padding(top = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (room.powerDelta < 0) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = "Power cost",
                        tint = if (isLocked) Color(0xFF8C7E48) else TowerColors.Gold,
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        text = "-${-room.powerDelta}",
                        color = TowerColors.TextMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            if (room.waterDelta < 0) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.WaterDrop,
                        contentDescription = "Water cost",
                        tint = if (isLocked) Color(0xFF517C96) else ActiveCyan,
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        text = "-${-room.waterDelta}",
                        color = TowerColors.TextMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            if (room.powerDelta >= 0 && room.waterDelta >= 0 && room.servesLabel.isNotEmpty()) {
                Text(
                    text = "Serves: ${room.servesLabel}",
                    color = Color(0xFF93C5FD),
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }

        // Neighbor / Synergy Bonus Tip
        Text(
            text = room.bonusText,
            color = if (isLocked) Color(0xFF64748B) else Color(0xFF86EFAC),
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            minLines = 2,
            lineHeight = 11.5.sp,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
        )

        // Bottom Tactile Press-Scaled CTA Button (48.dp touch target)
        BeveledBuildCtaButton(
            cost = room.buildCost,
            lockReason = lockReason,
            maxReached = maxReached,
            affordable = affordable,
            onClick = onBuildClick,
            testTag = "build_cta_${room.id}",
            onBoundsChanged = onCtaBoundsChanged,
        )
    }
}

@Composable
private fun BeveledBuildCtaButton(
    cost: Double,
    lockReason: String?,
    maxReached: Boolean,
    affordable: Boolean,
    onClick: () -> Unit,
    testTag: String,
    onBoundsChanged: ((Rect) -> Unit)? = null,
) {
    val isLocked = lockReason != null
    val enabled = !isLocked && !maxReached
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "cta_press_scale",
    )

    val faceColor = when {
        maxReached -> LockedSlateBtn
        isLocked -> LockedSlateBtn
        affordable -> EmeraldMain
        else -> Color(0xFF293855)
    }
    val topHighlight = when {
        maxReached || isLocked -> Color(0xFF475569)
        affordable -> EmeraldTop
        else -> Color(0xFF475C85)
    }
    val bottomShadow = when {
        maxReached || isLocked -> LockedSlateLip
        affordable -> EmeraldShadow
        else -> Color(0xFF172136)
    }

    val ctaMod = if (onBoundsChanged != null) {
        Modifier.onGloballyPositioned { onBoundsChanged(it.boundsInRoot()) }
    } else {
        Modifier
    }

    Box(
        modifier = ctaMod
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = Color.White),
                onClick = onClick,
            )
            .padding(vertical = 4.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        // 3D beveled pixel button body (compresses bottom shadow lip on press)
        val lipHeight = if (pressed && enabled) 1.dp else 4.dp
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(bottomShadow)
                .padding(bottom = lipHeight),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(8.dp))
                    .background(faceColor),
                contentAlignment = Alignment.Center,
            ) {
                // Crisp 2.dp top bevel highlight
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .align(Alignment.TopCenter)
                        .background(topHighlight.copy(alpha = 0.85f)),
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 6.dp),
                ) {
                    when {
                        maxReached -> {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Built",
                                tint = EmeraldTop,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "BUILT",
                                fontFamily = PixelFontFamily,
                                color = Color(0xFFCBD5E1),
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        isLocked -> {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = "Locked",
                                tint = Color(0xFF94A3B8),
                                modifier = Modifier.size(13.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = lockReason,
                                color = Color(0xFFCBD5E1),
                                fontSize = if (lockReason.length > 14) 9.5.sp else 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        else -> {
                            Icon(
                                imageVector = Icons.Rounded.MonetizationOn,
                                contentDescription = "Price",
                                tint = TowerColors.Gold,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = formatCompactNumber(cost),
                                color = if (affordable) Color.White else Color(0xFFFCA5A5),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Black,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Shared infinite ambient animation values so all visible cards stay synchronized without per-card timers. */
@Composable
internal fun rememberCatalogCardAmbient(): Pair<Float, Float> {
    val transition = rememberInfiniteTransition(label = "catalog_card_ambient")
    val bobOffset by transition.animateFloat(
        initialValue = -1.6f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "icon_bob_dp",
    )
    val shimmer by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "well_shimmer",
    )
    return bobOffset to shimmer
}
