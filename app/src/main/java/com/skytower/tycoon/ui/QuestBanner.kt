package com.skytower.tycoon.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.Bed
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.Elevator
import androidx.compose.material.icons.rounded.Engineering
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Weekend
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skytower.tycoon.GameUiState
import com.skytower.tycoon.QuestUiState

/**
 * Stage Progress Track + 3-Card House Mission Strip modeled after Screenshots 1, 2, 4, 5, 15.
 * Completed cards glow bright green with a one-tap COLLECT action; tapping an active card jumps
 * directly to building that room! Collapsible so users can maximize tower visibility anytime.
 */
@Composable
fun MissionStageStrip(
    state: GameUiState,
    onMissionClick: (QuestUiState) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (state.activeMissions.isEmpty()) return
    var expanded by remember { mutableStateOf(true) }
    val frac = (state.completedMissionsCount.toFloat() / state.totalMissionsCount.coerceAtLeast(1)).coerceIn(0f, 1f)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp)
            .testTag("mission_stage_strip"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // Stage Progress Bar matching Lobby_adn_Ui_nav.jpg (green progress fill + 34.5K / +5 milestones + briefcase)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(TowerColors.NavyDeep.copy(alpha = 0.74f))
                .border(1.2.dp, Color(0x558DA4D0), RoundedCornerShape(10.dp))
                .clickable { expanded = !expanded }
                .padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Stage 1/6 dark pill
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .background(Color(0xFF0E1528))
                    .border(1.dp, Color(0xFF2B3A5E), RoundedCornerShape(7.dp))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "${state.stageNumber}/6",
                    color = TowerColors.TextPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                )
                Text(
                    text = "STAGE",
                    color = TowerColors.TextMuted,
                    fontSize = 6.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }

            // Progress bar with bright green fill & coin/gem milestone markers
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(20.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF0C1326)),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(frac.coerceAtLeast(0.06f))
                        .height(20.dp)
                        .align(Alignment.CenterStart)
                        .clip(RoundedCornerShape(10.dp))
                        .background(TowerColors.Green),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        Icon(Icons.Rounded.MonetizationOn, contentDescription = null, tint = TowerColors.Gold, modifier = Modifier.size(13.dp))
                        Text("34.5K", color = TowerColors.Gold, fontSize = 9.5.sp, fontWeight = FontWeight.Black)
                    }
                    Text(
                        text = "${state.completedMissionsCount}/${state.totalMissionsCount}",
                        color = TowerColors.TextPrimary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        Icon(Icons.Rounded.Diamond, contentDescription = null, tint = TowerColors.GemEmerald, modifier = Modifier.size(13.dp))
                        Text("+5", color = TowerColors.GemEmerald, fontSize = 9.5.sp, fontWeight = FontWeight.Black)
                    }
                }
            }

            // Briefcase stage reward badge + expand indicator
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(Color(0xFF8B4513))
                    .border(1.2.dp, Color(0xFFD97706), RoundedCornerShape(7.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (expanded) Icons.Rounded.Work else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Hide missions" else "Show missions",
                    tint = Color(0xFFFFE4B5),
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        // 3 Side-by-side Mission Cards
        AnimatedVisibility(visible = expanded) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                state.activeMissions.forEach { mission ->
                    MissionCard(
                        mission = mission,
                        onClick = { onMissionClick(mission) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun MissionCard(
    mission: QuestUiState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val q = mission.quest
    val isBuilding = !mission.completed && mission.buildingRemainingSec != null

    if (mission.completed) {
        // Vibrant Green COLLECT card matching Screenshots 4 & 5!
        Column(
            modifier = modifier
                .height(66.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(TowerColors.Green)
                .border(2.dp, Color(0xFF86EFAC), RoundedCornerShape(10.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 6.dp, vertical = 6.dp)
                .testTag("mission_collect_${q.id}"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.MonetizationOn,
                    contentDescription = null,
                    tint = TowerColors.Gold,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "+${formatCompactNumber(q.rewardCoins.toDouble())}",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Black,
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = "COLLECT",
                fontFamily = PixelFontFamily,
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        return
    }

    // Standard crisp cream card matching Screenshots 1, 2, 15
    Column(
        modifier = modifier
            .height(66.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(TowerColors.CreamCard)
            .border(1.5.dp, Color(0xFFCFD8EC), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 5.dp)
            .testTag("mission_card_${q.id}"),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = missionIconFor(q.targetId),
                contentDescription = null,
                tint = missionTintFor(q.targetId),
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = q.title,
                color = TowerColors.DarkInk,
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                lineHeight = 12.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Bottom progress bar pill
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(16.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(TowerColors.CreamSubtle),
            contentAlignment = Alignment.Center,
        ) {
            if (isBuilding) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.45f)
                        .height(16.dp)
                        .align(Alignment.CenterStart)
                        .background(TowerColors.ActiveBlue.copy(alpha = 0.25f)),
                )
                Text(
                    text = "Building ${formatMmSs(mission.buildingRemainingSec!!.toLong())}",
                    color = TowerColors.DarkInk,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                )
            } else {
                val frac = (mission.progress.toFloat() / q.targetValue.coerceAtLeast(1)).coerceIn(0f, 1f)
                if (frac > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(frac)
                            .height(16.dp)
                            .align(Alignment.CenterStart)
                            .background(TowerColors.ActiveBlue.copy(alpha = 0.3f)),
                    )
                }
                Text(
                    text = "${mission.progress}/${q.targetValue}",
                    color = TowerColors.DarkInk,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

private fun missionIconFor(targetId: String?): ImageVector = when (targetId) {
    "studio" -> Icons.Rounded.Bed
    "apartment", "family_flat", "loft", "penthouse" -> Icons.Rounded.Weekend
    "security_room" -> Icons.Rounded.Security
    "cafe", "bistro" -> Icons.Rounded.Coffee
    "small_office", "tech_startup" -> Icons.Rounded.Work
    "diesel_generator", "water_pump", "utility_nook" -> Icons.Rounded.Bolt
    "crew_room" -> Icons.Rounded.Engineering
    "elevator_shaft" -> Icons.Rounded.Elevator
    else -> Icons.Rounded.Apartment
}

private fun missionTintFor(targetId: String?): Color = when (targetId) {
    "studio" -> Color(0xFFD97706)
    "apartment" -> Color(0xFF7C3AED)
    "security_room" -> Color(0xFF2563EB)
    "cafe", "bistro" -> Color(0xFFDC2626)
    "small_office", "tech_startup" -> Color(0xFF2563EB)
    "diesel_generator", "water_pump", "utility_nook" -> Color(0xFF0891B2)
    "crew_room" -> Color(0xFFEA580C)
    else -> Color(0xFF475569)
}
