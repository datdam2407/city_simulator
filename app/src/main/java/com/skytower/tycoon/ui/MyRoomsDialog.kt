package com.skytower.tycoon.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.skytower.tycoon.GameUiState
import com.skytower.tycoon.RoomUiItem
import com.skytower.tycoon.simulation.RoomCategory

private enum class MyRoomsFilter(val label: String) {
    ALL("ALL"),
    ALERTS("ALERTS"),
    HOME("HOME"),
    OFFICE("OFFICE"),
    FOOD("FOOD"),
    SUPPLY("SUPPLY"),
}

/**
 * My Rooms Manager modeled after IMG_7927:
 * - Header + Red Close [X]
 * - 3 Summary Stat Tiles: ROOMS | INCOME/min | NEED HELP
 * - Filter tabs: ALL, ALERTS, HOME, OFFICE, FOOD, SUPPLY
 * - Full-width blue "UPGRADE ALL (N) 🪙 cost" one-tap batch upgrade button
 * - Room rows with pixel icon art, Lv + stars, income diff, and blue price CTA
 */
@Composable
fun MyRoomsDialog(
    state: GameUiState,
    onFixRoom: (RoomUiItem) -> Unit,
    onUpgradeRoom: (Long) -> Unit,
    onUpgradeAll: () -> Unit,
    onSpeedUpRoom: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    var filter by remember {
        mutableStateOf(if (state.alertCount > 0) MyRoomsFilter.ALERTS else MyRoomsFilter.ALL)
    }

    val manageableRooms = state.rooms.filter { it.type.id != com.skytower.tycoon.simulation.GameConfig.LOBBY_ID }
    val filtered = manageableRooms.filter { r ->
        when (filter) {
            MyRoomsFilter.ALL -> true
            MyRoomsFilter.ALERTS -> r.hasAlert
            MyRoomsFilter.HOME -> r.type.category == RoomCategory.HOME || r.type.category == RoomCategory.DECOR
            MyRoomsFilter.OFFICE -> r.type.category == RoomCategory.OFFICE
            MyRoomsFilter.FOOD -> r.type.category == RoomCategory.FOOD
            MyRoomsFilter.SUPPLY -> r.type.category == RoomCategory.SUPPLY || r.type.category == RoomCategory.INFRA
        }
    }
    val hasFreeBuilder = state.busyBuilders < state.maxBuilders

    // Compute how many rooms can be upgraded right now with current coins
    val (upgradeAllCount, upgradeAllCost) = remember(manageableRooms, state.coins) {
        var rem = state.coins
        var count = 0
        var costSum = 0.0
        manageableRooms
            .filter { it.canUpgrade }
            .sortedBy { it.upgradeCost }
            .forEach { r ->
                if (rem >= r.upgradeCost) {
                    rem -= r.upgradeCost
                    costSum += r.upgradeCost
                    count++
                }
            }
        count to costSum
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            color = TowerColors.NavyDeep,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .border(2.dp, TowerColors.NavyBorder, RoundedCornerShape(18.dp))
                .testTag("my_rooms_dialog"),
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "My Rooms",
                        fontFamily = PixelFontFamily,
                        color = TowerColors.TextPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("my_rooms_close_button"),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(TowerColors.RedAlert)
                                .border(1.5.dp, Color(0xFFFF9AA2), RoundedCornerShape(8.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                    }
                }

                // 3 Summary Stat Tiles (matching IMG_7927!)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SummaryStatTile(
                        icon = Icons.Rounded.Apartment,
                        iconTint = Color(0xFF60A5FA),
                        value = "${state.rooms.size}",
                        label = "ROOMS",
                        modifier = Modifier.weight(0.85f),
                    )
                    SummaryStatTile(
                        icon = Icons.Rounded.MonetizationOn,
                        iconTint = TowerColors.Gold,
                        value = "+${formatCompactNumber(state.incomePerMin)}/m",
                        label = "INCOME",
                        modifier = Modifier.weight(1.3f),
                    )
                    SummaryStatTile(
                        icon = Icons.Rounded.Warning,
                        iconTint = if (state.alertCount > 0) TowerColors.RedAlert else TowerColors.Gold,
                        value = "${state.alertCount}",
                        label = "NEED HELP",
                        modifier = Modifier.weight(0.9f),
                    )
                }

                // Filter Tabs: ALL, ALERTS, HOME, OFFICE, FOOD, SUPPLY
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    MyRoomsFilter.entries.forEach { tab ->
                        val active = tab == filter
                        val isAlertTab = tab == MyRoomsFilter.ALERTS && state.alertCount > 0
                        val bg = when {
                            active && isAlertTab -> TowerColors.RedAlert
                            active -> TowerColors.ActiveBlue
                            else -> TowerColors.NavyCard
                        }
                        val fg = when {
                            active -> Color.White
                            isAlertTab -> TowerColors.RedAlert
                            else -> TowerColors.TextMuted
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .height(38.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(bg)
                                .border(
                                    1.dp,
                                    if (active) Color(0xFF93C5FD) else TowerColors.NavyBorder,
                                    RoundedCornerShape(8.dp),
                                )
                                .clickable { filter = tab }
                                .testTag("my_rooms_tab_${tab.name.lowercase()}"),
                            contentAlignment = Alignment.Center,
                        ) {
                            val title = if (tab == MyRoomsFilter.ALERTS && state.alertCount > 0) {
                                "!${state.alertCount}"
                            } else {
                                tab.label
                            }
                            Text(
                                text = title,
                                color = fg,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                // One-Tap Blue UPGRADE ALL Button (matching IMG_7927!)
                Button(
                    onClick = onUpgradeAll,
                    enabled = upgradeAllCount > 0,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TowerColors.ActiveBlueLight,
                        contentColor = Color.White,
                        disabledContainerColor = TowerColors.NavyCard,
                        disabledContentColor = TowerColors.TextMuted,
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .border(
                            1.5.dp,
                            if (upgradeAllCount > 0) Color(0xFF93C5FD) else TowerColors.NavyBorder,
                            RoundedCornerShape(10.dp),
                        )
                        .testTag("my_rooms_upgrade_all_button"),
                ) {
                    Text(
                        text = if (upgradeAllCount > 0) "UPGRADE ALL ($upgradeAllCount)  " else "UPGRADE ALL (0)",
                        fontFamily = PixelFontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    if (upgradeAllCount > 0) {
                        Icon(Icons.Rounded.MonetizationOn, contentDescription = null, tint = TowerColors.Gold, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(formatCompactNumber(upgradeAllCost), fontSize = 13.sp, fontWeight = FontWeight.Black)
                    }
                }

                if (filtered.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (filter == MyRoomsFilter.ALERTS) {
                                "Không có phòng nào gặp sự cố điện/nước!"
                            } else {
                                "Chưa có phòng nào thuộc nhóm này."
                            },
                            color = TowerColors.TextMuted,
                            fontSize = 13.sp,
                        )
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                        modifier = Modifier.height(310.dp),
                    ) {
                        items(filtered, key = { it.id }) { room ->
                            MyRoomRow(
                                room = room,
                                coins = state.coins,
                                gems = state.gems,
                                hasFreeBuilder = hasFreeBuilder,
                                onFix = { onFixRoom(room) },
                                onUpgrade = { onUpgradeRoom(room.id) },
                                onSpeedUp = { onSpeedUpRoom(room.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryStatTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(TowerColors.NavyCard)
            .border(1.dp, TowerColors.NavyBorder, RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
        Column {
            Text(
                text = value,
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = label,
                color = TowerColors.TextMuted,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun MyRoomRow(
    room: RoomUiItem,
    coins: Double,
    gems: Int,
    hasFreeBuilder: Boolean,
    onFix: () -> Unit,
    onUpgrade: () -> Unit,
    onSpeedUp: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(TowerColors.NavyCard)
            .border(
                1.2.dp,
                if (room.hasAlert) TowerColors.RedAlert else TowerColors.NavyBorder,
                RoundedCornerShape(12.dp),
            )
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Pixel Room Icon Thumbnail (matching IMG_7927!)
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(if (room.type.preferBasementTint) Color(0xFF7D6242) else Color(0xFF33558A))
                .border(1.dp, TowerColors.NavyBorder, RoundedCornerShape(9.dp)),
            contentAlignment = Alignment.Center,
        ) {
            PixelRoomBadgeArt(
                typeId = room.type.id,
                accentHex = room.type.colorHex,
                modifier = Modifier.size(34.dp),
            )
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    text = room.type.name,
                    color = TowerColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Lv ${room.level}",
                    color = TowerColors.TextMuted,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                )
            }

            // Mini 5-star level indicator
            val starsMax = room.type.maxLevel.coerceAtMost(5)
            val filled = ((room.level.toFloat() / room.type.maxLevel) * starsMax).toInt().coerceIn(1, starsMax)
            Row(horizontalArrangement = Arrangement.spacedBy(1.dp), verticalAlignment = Alignment.CenterVertically) {
                repeat(starsMax) { i ->
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = if (i < filled) TowerColors.Gold else Color(0xFF334166),
                        modifier = Modifier.size(11.dp),
                    )
                }
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "${room.floorLabel} · ${room.widthSlots}ô",
                    color = TowerColors.TextMuted,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            // Income upgrade diff OR Supply output
            if (room.incomePerMin > 0) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    Icon(Icons.Rounded.MonetizationOn, contentDescription = null, tint = TowerColors.Gold, modifier = Modifier.size(12.dp))
                    Text(
                        text = "+${formatCompactNumber(room.incomePerMin)}/m",
                        color = TowerColors.TextPrimary,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    if (room.canUpgrade && room.nextIncomePerMin > room.incomePerMin) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = TowerColors.TextMuted, modifier = Modifier.size(11.dp))
                        Text(
                            text = "+${formatCompactNumber(room.nextIncomePerMin)}/m",
                            color = TowerColors.Green,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
            } else {
                Text(
                    text = room.type.bonusTip.ifEmpty { room.cellRangeLabel },
                    color = TowerColors.Green,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        when {
            room.hasAlert -> {
                Button(
                    onClick = onFix,
                    colors = ButtonDefaults.buttonColors(containerColor = TowerColors.RedAlert, contentColor = Color.White),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.height(48.dp),
                ) {
                    Text("FIX", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
            room.isBusy -> {
                Button(
                    onClick = onSpeedUp,
                    enabled = gems >= room.speedUpGems,
                    colors = ButtonDefaults.buttonColors(containerColor = TowerColors.PurpleUpgrade, contentColor = Color.White),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.height(48.dp),
                ) {
                    Text("${room.speedUpGems}💎", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
            room.canUpgrade -> {
                val canAfford = coins >= room.upgradeCost && hasFreeBuilder
                Button(
                    onClick = onUpgrade,
                    enabled = canAfford,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TowerColors.ActiveBlueLight,
                        contentColor = Color.White,
                        disabledContainerColor = TowerColors.LockedGray,
                        disabledContentColor = TowerColors.TextMuted,
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.height(48.dp),
                ) {
                    Icon(Icons.Rounded.MonetizationOn, contentDescription = null, tint = TowerColors.Gold, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(3.dp))
                    Text(formatCompactNumber(room.upgradeCost), fontSize = 11.sp, fontWeight = FontWeight.Black)
                }
            }
            else -> {
                Text("MAX", color = TowerColors.Gold, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}
