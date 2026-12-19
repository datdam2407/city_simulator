package com.skytower.tycoon.ui.celebration

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.skytower.tycoon.ui.PixelFontFamily
import com.skytower.tycoon.ui.catalog.PixelRoomIconBaker
import kotlinx.coroutines.delay

/**
 * Full-screen celebratory **Level-Up Pixel Modal** (`LEVEL {level}!`):
 * - Shared [CelebrationBackdrop] (midnight-navy radial gradient, 12-ray sunburst, pixel confetti).
 * - Spring scale-in gleaming pixel gold star emblem with bold level number centered inside.
 * - Bold outlined gold-orange pixel title, crisp white subtitle, and dark gem reward pill.
 * - `UNLOCKED` auto-wrap grid of square pixel cards (rooms + floor cap).
 * - Side-by-side beveled buttons: Orange `GET x2` (with Video Ad icon) + Emerald Green `COLLECT`.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LevelUpDialog(
    config: LevelUnlockConfig,
    onCollect: (gemsAwarded: Int) -> Unit,
    onCollectDoubled: (gemsAwarded: Int) -> Unit,
) {
    var entered by remember { mutableStateOf(false) }
    var watchingAd by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { entered = true }

    LaunchedEffect(watchingAd) {
        if (!watchingAd) return@LaunchedEffect
        delay(1200L)
        watchingAd = false
        onCollectDoubled(config.gemReward * 2)
    }

    val emblemScale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.25f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "level_up_star_scale",
    )

    Dialog(
        onDismissRequest = { if (!watchingAd) onCollect(config.gemReward) },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        CelebrationBackdrop(
            sunburstColor = Color(0xFFFACC15),
            sunburstCenterYFraction = 0.24f,
            modifier = Modifier
                .fillMaxSize()
                .testTag("level_up_dialog"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 16.dp)
                    .widthIn(max = 520.dp)
                    .align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Spacer(Modifier.height(14.dp))

                    // Large gleaming pixel-art gold star emblem with bold level number centered inside
                    Box(
                        modifier = Modifier
                            .size(132.dp)
                            .scale(emblemScale),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            bitmap = CelebrationPixelArt.goldStarEmblem,
                            contentDescription = "Level ${config.level} Star",
                            filterQuality = FilterQuality.None,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                        // Dark outline offset + bright white level digit
                        Text(
                            text = "${config.level}",
                            fontFamily = PixelFontFamily,
                            color = Color(0xFF78350F),
                            fontSize = 36.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.offset(x = 2.dp, y = 4.dp),
                        )
                        Text(
                            text = "${config.level}",
                            fontFamily = PixelFontFamily,
                            color = Color.White,
                            fontSize = 36.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.offset(y = 2.dp),
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    // Bold gold-orange pixel title with crisp dark outline
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "LEVEL ${config.level}!",
                            fontFamily = PixelFontFamily,
                            color = Color(0xFF451A03),
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.offset(x = 2.dp, y = 3.dp),
                        )
                        Text(
                            text = "LEVEL ${config.level}!",
                            fontFamily = PixelFontFamily,
                            color = Color(0xFFFBBF24),
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }

                    Spacer(Modifier.height(8.dp))

                    Text(
                        text = "Your skyscraper grew up! XP comes from new rooms, floors, room stars and goals.",
                        color = Color(0xFFF8FAFC),
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )

                    Spacer(Modifier.height(14.dp))

                    // Dark translucent Gem Reward Pill
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0x990F172A))
                            .border(2.dp, Color(0xFF22C55E), RoundedCornerShape(999.dp))
                            .padding(horizontal = 18.dp, vertical = 8.dp)
                            .testTag("level_up_gem_pill"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Image(
                            bitmap = CelebrationPixelArt.greenGemIcon,
                            contentDescription = "Gems",
                            filterQuality = FilterQuality.None,
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text = "+${config.gemReward}",
                            fontFamily = PixelFontFamily,
                            color = Color(0xFF4ADE80),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }

                    Spacer(Modifier.height(20.dp))

                    // UNLOCKED Section
                    if (config.unlockedItems.isNotEmpty()) {
                        Text(
                            text = "UNLOCKED",
                            fontFamily = PixelFontFamily,
                            color = Color(0xFF94A3B8),
                            fontSize = 11.sp,
                            letterSpacing = 1.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(10.dp))

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            config.unlockedItems.forEach { item ->
                                CelebrationUnlockSquareCard(item = item, greenTint = false)
                            }
                        }
                    }

                    Spacer(Modifier.height(18.dp))
                }

                // Bottom Action Buttons: Orange GET x2 (Ad) + Emerald Green COLLECT
                if (watchingAd) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF1E293B))
                            .border(2.dp, Color(0xFFF97316), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "CLAIMING ×2 BONUS (+${config.gemReward * 2} GEMS)...",
                            fontFamily = PixelFontFamily,
                            color = Color(0xFFFACC15),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        BeveledPixelActionButton(
                            topColor = Color(0xFFF97316),
                            bottomEdgeColor = Color(0xFFC2410C),
                            borderColor = Color(0xFFFDBA74),
                            onClick = { watchingAd = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("level_up_get_2x_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayCircle,
                                contentDescription = "Watch ad for double reward",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "GET x2",
                                fontFamily = PixelFontFamily,
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Black,
                            )
                        }

                        BeveledPixelActionButton(
                            topColor = Color(0xFF22C55E),
                            bottomEdgeColor = Color(0xFF15803D),
                            borderColor = Color(0xFF86EFAC),
                            onClick = { onCollect(config.gemReward) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("level_up_collect_button"),
                        ) {
                            Text(
                                text = "COLLECT",
                                fontFamily = PixelFontFamily,
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Black,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun CelebrationUnlockSquareCard(
    item: UnlockCardItem,
    greenTint: Boolean,
) {
    val bgColor = if (greenTint || item.isDecorBuff) Color(0xFF064E3B) else Color(0xFF1E293B)
    val borderColor = if (greenTint || item.isDecorBuff) Color(0xFF4ADE80) else Color(0xFF475569)
    val iconBitmap = remember(item.iconKey, item.isFloorCap) {
        if (item.isFloorCap) {
            CelebrationPixelArt.floorCapIcon
        } else {
            PixelRoomIconBaker.roomIcon(item.iconKey)
        }
    }

    Column(
        modifier = Modifier
            .width(86.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor.copy(alpha = 0.94f))
            .border(2.dp, borderColor, RoundedCornerShape(12.dp))
            .padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Image(
            bitmap = iconBitmap,
            contentDescription = item.title,
            filterQuality = FilterQuality.None,
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(44.dp),
        )
        Text(
            text = item.title,
            color = Color.White,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            lineHeight = 13.sp,
            overflow = TextOverflow.Ellipsis,
        )
        if (item.subtitle.isNotEmpty()) {
            Text(
                text = item.subtitle,
                color = Color(0xFF86EFAC),
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}

/**
 * Reusable tactile beveled pixel button with a solid 4.dp bottom shadow edge and >= 52.dp touch height.
 */
@Composable
fun BeveledPixelActionButton(
    topColor: Color,
    bottomEdgeColor: Color,
    borderColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val activeTop = if (enabled) topColor else Color(0xFF334155)
    val activeBottom = if (enabled) bottomEdgeColor else Color(0xFF1E293B)
    val activeBorder = if (enabled) borderColor else Color(0xFF475569)

    Box(
        modifier = modifier
            .height(54.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(activeBottom)
            .border(2.dp, activeBorder, RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 5.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(activeTop),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            content()
        }
    }
}
