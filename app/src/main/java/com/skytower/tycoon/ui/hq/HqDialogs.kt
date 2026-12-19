package com.skytower.tycoon.ui.hq

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.skytower.tycoon.hq.ManagerDefinition
import com.skytower.tycoon.hq.ManagerRoster
import com.skytower.tycoon.hq.OwnedManager
import com.skytower.tycoon.ui.PixelFontFamily
import com.skytower.tycoon.ui.celebration.BeveledPixelActionButton
import com.skytower.tycoon.ui.celebration.CelebrationBackdrop

/**
 * Celebratory **Stage 1 Complete Reward Modal**:
 * Uses [CelebrationBackdrop] (sunburst + pixel confetti) to reveal 2 starter managers
 * with green `new` badges, unlocking the `HQ` tab on the bottom navigation bar.
 */
@Composable
fun StageRewardDialog(
    starterManagers: List<ManagerDefinition>,
    onCollect: () -> Unit,
) {
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val scale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.35f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "stage_reward_scale",
    )

    Dialog(
        onDismissRequest = onCollect,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        CelebrationBackdrop(
            sunburstColor = Color(0xFF38BDF8),
            sunburstCenterYFraction = 0.28f,
            modifier = Modifier
                .fillMaxSize()
                .testTag("stage1_reward_dialog"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 22.dp, vertical = 20.dp)
                    .widthIn(max = 500.dp)
                    .align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Spacer(Modifier.height(16.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xFF1E3A8A))
                            .border(2.dp, Color(0xFF38BDF8), RoundedCornerShape(999.dp))
                            .padding(horizontal = 14.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = "STAGE 1 COMPLETE!",
                            fontFamily = PixelFontFamily,
                            color = Color(0xFF7DD3FC),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "HQ UNLOCKED!",
                            fontFamily = PixelFontFamily,
                            color = Color(0xFF451A03),
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.offset(x = 2.dp, y = 3.dp),
                        )
                        Text(
                            text = "HQ UNLOCKED!",
                            fontFamily = PixelFontFamily,
                            color = Color(0xFFFACC15),
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }

                    Text(
                        text = "Your Headquarters is now open! Assign managers to Building, Sales, Service, and IT to supercharge your tower.",
                        color = Color(0xFFF8FAFC),
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        textAlign = TextAlign.Center,
                        fontWeight = FontWeight.SemiBold,
                    )

                    Spacer(Modifier.height(10.dp))

                    // Revealed Starter Managers with crisp green "new" badges
                    Row(
                        modifier = Modifier.scale(scale),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        starterManagers.forEach { def ->
                            Column(
                                modifier = Modifier
                                    .width(126.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0xFF0F172A).copy(alpha = 0.94f))
                                    .border(2.5.dp, def.rarity.borderColor, RoundedCornerShape(14.dp))
                                    .padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box {
                                    Image(
                                        bitmap = HqPixelArt.portraitFor(def),
                                        contentDescription = def.name,
                                        filterQuality = FilterQuality.None,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .size(68.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .border(2.dp, def.rarity.borderColor, RoundedCornerShape(10.dp)),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .offset(x = 6.dp, y = (-6).dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color(0xFF22C55E))
                                            .border(1.5.dp, Color(0xFF86EFAC), RoundedCornerShape(6.dp))
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                    ) {
                                        Text(
                                            text = "new",
                                            color = Color.White,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Black,
                                        )
                                    }
                                }
                                Text(
                                    text = def.name,
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Black,
                                    textAlign = TextAlign.Center,
                                )
                                Text(
                                    text = "${def.department.label} · ${def.formatStatAtLevel(1)}",
                                    color = def.department.accentColor,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }

                BeveledPixelActionButton(
                    topColor = Color(0xFF22C55E),
                    bottomEdgeColor = Color(0xFF15803D),
                    borderColor = Color(0xFF86EFAC),
                    onClick = onCollect,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("stage1_reward_collect_button"),
                ) {
                    Text(
                        text = "COLLECT",
                        fontFamily = PixelFontFamily,
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Black,
                    )
                }
            }
        }
    }
}

/**
 * Dark-navy **Manager Detail Modal**:
 * Displays manager title, sunburst-glowing portrait, Rarity label, `{Department} · Lv {level}`,
 * central stat panel (`All Profit: +3%`), XP progress bar fueled by same-department spares,
 * and **`REMOVE`/`ASSIGN`** + green **`UPGRADE`** buttons.
 */
@Composable
fun ManagerDetailDialog(
    manager: OwnedManager,
    availableSpareXp: Int,
    onAssign: () -> Unit,
    onRemove: () -> Unit,
    onUpgrade: () -> Unit,
    onDismiss: () -> Unit,
) {
    val def = remember(manager.definitionId) { ManagerRoster.get(manager.definitionId) }
    val neededXp = manager.xpNeededForNextLevel
    val totalPotentialXp = manager.currentXp + availableSpareXp
    val canUpgrade = totalPotentialXp >= neededXp
    val xpFraction = (totalPotentialXp.toFloat() / neededXp.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = Color(0xFF0F172A),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(2.5.dp, def.rarity.borderColor, RoundedCornerShape(18.dp))
                .testTag("manager_detail_dialog"),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Header: Title + 48.dp close button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text(
                            text = def.name.uppercase(),
                            fontFamily = PixelFontFamily,
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Black,
                        )
                        Text(
                            text = "${def.rarity.label}  ·  ${def.department.label} · Lv ${manager.level}",
                            color = def.rarity.borderColor,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("manager_detail_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close Manager Detail",
                            tint = Color(0xFF94A3B8),
                        )
                    }
                }

                // Sunburst-glowing pixel portrait
                Box(
                    modifier = Modifier
                        .size(106.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.radialGradient(
                                listOf(def.rarity.glowColor.copy(alpha = 0.45f), Color(0xFF1E293B)),
                            ),
                        )
                        .border(3.dp, def.rarity.borderColor, RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        bitmap = HqPixelArt.portraitFor(def),
                        contentDescription = def.name,
                        filterQuality = FilterQuality.None,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(84.dp),
                    )
                }

                // Central Stat Panel ("All Profit: +3%" -> next level preview)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF1E293B))
                        .border(1.5.dp, Color(0xFF334155), RoundedCornerShape(12.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "${def.statType.displayLabel}: ${def.formatStatAtLevel(manager.level)}",
                        color = Color(0xFF4ADE80),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Black,
                    )
                    Text(
                        text = "Next Lv ${manager.level + 1}: ${def.formatStatAtLevel(manager.level + 1)}",
                        color = Color(0xFF94A3B8),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = def.description,
                        color = Color(0xFFCBD5E1),
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center,
                    )
                }

                // Spare Managers -> XP Progress Bar
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "XP FROM ${def.department.label.uppercase()} SPARES",
                            color = Color(0xFF94A3B8),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = "$totalPotentialXp / $neededXp XP",
                            color = if (canUpgrade) Color(0xFF4ADE80) else Color(0xFFE2E8F0),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(20.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFF111827))
                            .border(1.5.dp, Color(0xFF334155), RoundedCornerShape(6.dp)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(xpFraction)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(5.dp))
                                .background(if (canUpgrade) Color(0xFF22C55E) else Color(0xFF38BDF8)),
                        )
                    }
                    Text(
                        text = "Spares of the same department become their XP",
                        color = Color(0xFF94A3B8),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                // Bottom Action Buttons: REMOVE (or ASSIGN) + green UPGRADE
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (manager.isAssigned) {
                        BeveledPixelActionButton(
                            topColor = Color(0xFF475569),
                            bottomEdgeColor = Color(0xFF1E293B),
                            borderColor = Color(0xFF94A3B8),
                            onClick = onRemove,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("manager_detail_remove_button"),
                        ) {
                            Text(
                                text = "REMOVE",
                                fontFamily = PixelFontFamily,
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    } else {
                        BeveledPixelActionButton(
                            topColor = Color(0xFF2563EB),
                            bottomEdgeColor = Color(0xFF1E3A8A),
                            borderColor = Color(0xFF7DD3FC),
                            onClick = onAssign,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("manager_detail_assign_button"),
                        ) {
                            Text(
                                text = "ASSIGN",
                                fontFamily = PixelFontFamily,
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                    BeveledPixelActionButton(
                        topColor = Color(0xFF22C55E),
                        bottomEdgeColor = Color(0xFF15803D),
                        borderColor = Color(0xFF86EFAC),
                        enabled = canUpgrade,
                        onClick = onUpgrade,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("manager_detail_upgrade_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowUpward,
                            contentDescription = null,
                            tint = if (canUpgrade) Color.White else Color(0xFF94A3B8),
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "UPGRADE",
                            fontFamily = PixelFontFamily,
                            color = if (canUpgrade) Color.White else Color(0xFF94A3B8),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}
