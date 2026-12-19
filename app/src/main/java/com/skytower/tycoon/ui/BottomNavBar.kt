package com.skytower.tycoon.ui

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material.icons.rounded.DoubleArrow
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class ActiveFooterTab { NONE, BUILD, ROOMS, HQ, GOALS, FLOORS }

/**
 * Ergonomic Footer Navigation Bar:
 *  - BUILD, ROOMS, INCOME ×2 (+5m), HQ (unlocked after Stage 1), GOALS, FLOORS
 */
@Composable
fun BottomNavBar(
    activeTab: ActiveFooterTab,
    alertCount: Int,
    claimableGoalsCount: Int,
    incomeBoostRemainingSec: Long,
    onBuildClick: () -> Unit,
    onRoomsClick: () -> Unit,
    onIncomeBoostClick: () -> Unit,
    onGoalsClick: () -> Unit,
    onFloorsClick: () -> Unit,
    modifier: Modifier = Modifier,
    hqUnlocked: Boolean = false,
    hqBadgeCount: Int = 0,
    onHqClick: () -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0x0010182E), TowerColors.NavyDeep.copy(alpha = 0.96f)),
                ),
            )
            .navigationBarsPadding()
            .padding(horizontal = 8.dp, vertical = 8.dp)
            .testTag("bottom_footer_bar"),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FooterTileButton(
            label = "BUILD",
            icon = Icons.Rounded.Construction,
            active = activeTab == ActiveFooterTab.BUILD,
            badgeCount = 0,
            onClick = onBuildClick,
            testTag = "footer_build_button",
            modifier = Modifier.weight(0.95f),
        )

        FooterTileButton(
            label = "ROOMS",
            icon = Icons.Rounded.MeetingRoom,
            active = activeTab == ActiveFooterTab.ROOMS,
            badgeCount = alertCount,
            onClick = onRoomsClick,
            testTag = "footer_rooms_button",
            modifier = Modifier.weight(0.95f),
        )

        // Wide Center INCOME x2 Boost Button (matching Screenshots 2, 3, 4, 5, 6, 7, 15!)
        val boostActive = incomeBoostRemainingSec > 0L
        Row(
            modifier = Modifier
                .weight(1.75f)
                .height(58.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    if (boostActive) {
                        Brush.verticalGradient(listOf(Color(0xFF28B463), Color(0xFF198749)))
                    } else {
                        Brush.verticalGradient(listOf(Color(0xFF334A78), Color(0xFF24355C)))
                    },
                )
                .border(
                    width = 2.dp,
                    color = if (boostActive) Color(0xFF86EFAC) else TowerColors.NavyBorder,
                    shape = RoundedCornerShape(12.dp),
                )
                .clickable(onClick = onIncomeBoostClick)
                .padding(horizontal = 8.dp)
                .testTag("footer_income_boost_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.DoubleArrow,
                contentDescription = "Income 2x Boost",
                tint = if (boostActive) TowerColors.Gold else TowerColors.TextPrimary,
                modifier = Modifier.size(26.dp),
            )
            Spacer(Modifier.width(4.dp))
            Column(horizontalAlignment = Alignment.Start) {
                Text(
                    text = "INCOME ×2",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                )
                Text(
                    text = if (boostActive) formatMmSs(incomeBoostRemainingSec) else "+5m FREE",
                    color = if (boostActive) TowerColors.Gold else TowerColors.GemEmerald,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                )
            }
        }

        if (hqUnlocked) {
            FooterTileButton(
                label = "HQ",
                icon = Icons.Rounded.Business,
                active = activeTab == ActiveFooterTab.HQ,
                badgeCount = hqBadgeCount,
                onClick = onHqClick,
                testTag = "footer_hq_button",
                modifier = Modifier.weight(0.9f),
            )
        }

        FooterTileButton(
            label = "GOALS",
            icon = Icons.Rounded.EmojiEvents,
            active = activeTab == ActiveFooterTab.GOALS,
            badgeCount = claimableGoalsCount,
            onClick = onGoalsClick,
            testTag = "footer_goals_button",
            modifier = Modifier.weight(0.95f),
        )

        FooterTileButton(
            label = "FLOORS",
            icon = Icons.Rounded.Layers,
            active = activeTab == ActiveFooterTab.FLOORS,
            badgeCount = 0,
            onClick = onFloorsClick,
            testTag = "footer_floors_button",
            modifier = Modifier.weight(0.95f),
        )
    }
}

@Composable
private fun FooterTileButton(
    label: String,
    icon: ImageVector,
    active: Boolean,
    badgeCount: Int,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val bgBrush = if (active) {
        Brush.verticalGradient(listOf(TowerColors.ActiveBlueLight, TowerColors.ActiveBlue))
    } else {
        Brush.verticalGradient(listOf(Color(0xFF314672), Color(0xFF223257)))
    }
    val borderColor = if (active) Color(0xFF93D5FF) else TowerColors.NavyBorder

    Box(modifier = modifier, contentAlignment = Alignment.TopEnd) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(bgBrush)
                .border(2.dp, borderColor, RoundedCornerShape(12.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 4.dp, vertical = 6.dp)
                .testTag(testTag),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                color = Color.White,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (badgeCount > 0) {
            Box(
                modifier = Modifier
                    .offset(x = 3.dp, y = (-5).dp)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(TowerColors.RedAlert)
                    .border(1.5.dp, TowerColors.NavyDeep, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (badgeCount > 9) "9+" else "$badgeCount",
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        }
    }
}
