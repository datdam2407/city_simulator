package com.skytower.tycoon.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skytower.tycoon.FloorBuildUiState
import com.skytower.tycoon.RoomUiItem
import com.skytower.tycoon.simulation.GameConfig
import com.skytower.tycoon.simulation.RoomStatus

/**
 * Room Inspector Card modeled after Screenshots:
 * - For permanent Lobby: renders sleek dark popover card ("Lobby — Main entrance. Cannot be demolished.")
 *   matching Lobby_adn_Ui_nav.jpg
 * - For normal rooms: renders star rating, upgrade stat diff, vibrant upgrade CTA, and red demolish button
 */
@Composable
fun RoomInspectorSheet(
    room: RoomUiItem,
    coins: Double,
    gems: Int,
    hasFreeBuilder: Boolean,
    onLevelUp: () -> Unit,
    onSpeedUp: () -> Unit,
    onDemolish: () -> Unit,
    onDismiss: () -> Unit,
) {
    if (room.type.id == GameConfig.LOBBY_ID) {
        LobbyTooltipCard(onDismiss = onDismiss)
        return
    }

    Surface(
        color = TowerColors.NavyDeep.copy(alpha = 0.97f),
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(2.dp, TowerColors.NavyBorder, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
            .testTag("room_inspector_sheet"),
    ) {
        Column(
            modifier = Modifier
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Header: Room name + Lv + block span + Close X
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = room.type.name,
                            color = TowerColors.TextPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Black,
                        )
                        Text(
                            text = "Lv ${room.level}",
                            color = TowerColors.TextMuted,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        StatusBadge(room.status, room.isUpgrading)
                    }
                    Text(
                        text = "${room.floorLabel} · ${room.cellRangeLabel} (${room.widthSlots} blocks)",
                        color = TowerColors.TextMuted,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("inspector_close_button")) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = TowerColors.TextPrimary)
                }
            }

            // Star Level Progress Row (matching Screenshot 5!)
            val starsMax = room.type.maxLevel.coerceAtMost(5)
            val filledStars = ((room.level.toFloat() / room.type.maxLevel) * starsMax).toInt().coerceIn(1, starsMax)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(starsMax) { idx ->
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = if (idx < filledStars) TowerColors.Gold else Color(0xFF334166),
                        modifier = Modifier.size(28.dp),
                    )
                }
            }

            // Stat Upgrade Diff Row (e.g. "+350/m -> +490/m" or "Builders 2 -> 3")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(TowerColors.NavyCard)
                    .border(1.dp, TowerColors.NavyBorder, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        text = if (room.incomePerMin > 0) "INCOME / MIN" else "OUTPUT",
                        color = TowerColors.TextMuted,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        val currentLabel = when {
                            room.incomePerMin > 0 -> "+${formatCompactNumber(room.incomePerMin)}"
                            room.type.builderDelta > 0 -> "${room.type.builderDelta * room.level} Builders"
                            room.type.powerDelta > 0 -> "+${room.type.powerDelta}⚡"
                            room.type.waterDelta > 0 -> "+${room.type.waterDelta}💧"
                            else -> "Active"
                        }
                        Text(currentLabel, color = TowerColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Black)
                        if (room.canUpgrade && room.nextIncomePerMin > room.incomePerMin) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = TowerColors.TextMuted, modifier = Modifier.size(14.dp))
                            Text(
                                "+${formatCompactNumber(room.nextIncomePerMin)}",
                                color = TowerColors.Green,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Black,
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "${if (room.type.powerDelta > 0) "+" else ""}${room.type.powerDelta}⚡",
                        color = if (room.status == RoomStatus.NO_POWER) TowerColors.RedAlert else TowerColors.Gold,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "${if (room.type.waterDelta > 0) "+" else ""}${room.type.waterDelta}💧",
                        color = if (room.status == RoomStatus.NO_WATER) TowerColors.RedAlert else Color(0xFF38BDF8),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }

            // Construction / Upgrade timer bar
            if (room.isBusy) {
                val frac = (1.0 - room.remainingSec / room.totalSec.coerceAtLeast(0.01)).toFloat().coerceIn(0f, 1f)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            if (room.isUpgrading) "Upgrading to Lv.${room.level + 1}..." else "Building ${room.type.name}...",
                            color = TowerColors.Gold,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(formatDuration(room.remainingSec), color = TowerColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF0C1224)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(frac)
                                .height(8.dp)
                                .background(TowerColors.Green),
                        )
                    }
                }
            }

            // Primary Action CTA + Red Trash Square Button (matching Screenshot 5!)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (room.isBusy) {
                    Button(
                        onClick = onSpeedUp,
                        enabled = gems >= room.speedUpGems,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TowerColors.PurpleUpgrade,
                            contentColor = Color.White,
                            disabledContainerColor = TowerColors.LockedGray,
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("inspector_speedup_button"),
                    ) {
                        Icon(Icons.Rounded.FlashOn, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("SPEED UP", fontWeight = FontWeight.Black, fontSize = 13.sp)
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.Rounded.Diamond, contentDescription = null, tint = TowerColors.GemEmerald, modifier = Modifier.size(16.dp))
                        Text(" ${room.speedUpGems}", fontWeight = FontWeight.Black, fontSize = 13.sp)
                    }
                } else if (room.canUpgrade) {
                    val canAfford = coins >= room.upgradeCost && hasFreeBuilder
                    Button(
                        onClick = onLevelUp,
                        enabled = canAfford,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TowerColors.Green,
                            contentColor = Color.White,
                            disabledContainerColor = TowerColors.LockedGray,
                            disabledContentColor = TowerColors.TextMuted,
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("inspector_upgrade_button"),
                    ) {
                        Text("UPGRADE  ", fontWeight = FontWeight.Black, fontSize = 13.sp)
                        Icon(Icons.Rounded.MonetizationOn, contentDescription = null, tint = TowerColors.Gold, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(formatCompactNumber(room.upgradeCost), fontWeight = FontWeight.Black, fontSize = 14.sp)
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(TowerColors.NavyPanel),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("MAX LEVEL", fontFamily = PixelFontFamily, color = TowerColors.Gold, fontSize = 13.sp)
                    }
                }

                // Red Square Trash Button (48.dp+ touch target)
                Button(
                    onClick = onDemolish,
                    colors = ButtonDefaults.buttonColors(containerColor = TowerColors.RedAlert, contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                    modifier = Modifier
                        .size(50.dp)
                        .testTag("inspector_demolish_button"),
                ) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Demolish Room", modifier = Modifier.size(22.dp))
                }
            }
        }
    }
}

@Composable
fun StatusBadge(status: RoomStatus, isUpgrading: Boolean) {
    val (label, bg) = when {
        status == RoomStatus.UNDER_CONSTRUCTION -> "BUILDING" to TowerColors.GoldDark
        isUpgrading -> "UPGRADING" to TowerColors.GoldDark
        status == RoomStatus.NO_POWER -> "NO POWER" to TowerColors.RedAlert
        status == RoomStatus.NO_WATER -> "NO WATER" to TowerColors.RedAlert
        else -> "ACTIVE" to TowerColors.GreenDark
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(label, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
    }
}

/**
 * Sleek dark Lobby info popover matching Lobby_adn_Ui_nav.jpg:
 * "Lobby" + close X + "Main entrance. Cannot be demolished."
 */
@Composable
private fun LobbyTooltipCard(onDismiss: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
            .navigationBarsPadding()
            .padding(bottom = 12.dp)
            .testTag("lobby_tooltip_card"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Little upward pointer triangle toward the green-outlined Lobby
        Box(
            modifier = Modifier
                .size(12.dp)
                .background(Color(0xFF151E34), RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp)),
        )
        Surface(
            color = Color(0xF5151E34),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.5.dp, Color(0xFF334770), RoundedCornerShape(14.dp)),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 14.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "Lobby",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Black,
                    )
                    Text(
                        text = "Main entrance. Cannot be demolished.",
                        color = Color(0xFFCBD5E1),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("lobby_close_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close Lobby Info",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

/**
 * Speed-up inspector sheet when the player taps an under-construction floor or basement
 * (matching the steel-girder construction progress in UI_processing_upgrade.jpg & UI_Upgrade.jpg).
 */
@Composable
fun FloorBuildInspectorBanner(
    floor: FloorBuildUiState,
    gems: Int,
    onSpeedUp: () -> Unit,
    onDismiss: () -> Unit,
) {
    val frac = (1.0 - floor.remainingSec / floor.totalSec.coerceAtLeast(1.0)).toFloat().coerceIn(0f, 1f)
    Surface(
        color = TowerColors.NavyDeep.copy(alpha = 0.97f),
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(2.dp, TowerColors.NavyBorder, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
            .testTag("floor_build_inspector"),
    ) {
        Column(
            modifier = Modifier
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (floor.isBasement) "Digging ${floor.label}" else "Building ${floor.label}",
                        color = TowerColors.TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Black,
                    )
                    Text(
                        text = "Construction in progress · ${formatDuration(floor.remainingSec)} left",
                        color = TowerColors.Gold,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("floor_build_close_button")) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = TowerColors.TextPrimary)
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF0C1224)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(frac.coerceAtLeast(0.06f))
                        .height(10.dp)
                        .background(TowerColors.ActiveBlue),
                )
            }

            Button(
                onClick = onSpeedUp,
                enabled = gems >= floor.speedUpGems,
                colors = ButtonDefaults.buttonColors(
                    containerColor = TowerColors.PurpleUpgrade,
                    contentColor = Color.White,
                    disabledContainerColor = TowerColors.LockedGray,
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("floor_speedup_button"),
            ) {
                Icon(Icons.Rounded.FlashOn, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("SPEED UP CONSTRUCTION", fontWeight = FontWeight.Black, fontSize = 13.sp)
                Spacer(Modifier.width(8.dp))
                Icon(Icons.Rounded.Diamond, contentDescription = null, tint = TowerColors.GemEmerald, modifier = Modifier.size(16.dp))
                Text(" ${floor.speedUpGems}", fontWeight = FontWeight.Black, fontSize = 13.sp)
            }
        }
    }
}
