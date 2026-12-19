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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Engineering
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import com.skytower.tycoon.DailyGoalUiItem
import com.skytower.tycoon.FloorSummary
import com.skytower.tycoon.GameUiState
import com.skytower.tycoon.OfflineEarningsDialogState
import com.skytower.tycoon.QuestUiState
import com.skytower.tycoon.engine.PlacementPreview
import com.skytower.tycoon.simulation.RoomType

/**
 * Floating Placement Confirmation Card matching Screenshots 1 & 9:
 * Shows Room Name, Block Width, Build Duration, Tip, bright green [BUILD Coin Price] CTA, and [X] cancel button.
 */
@Composable
fun PlacementConfirmCard(
    roomType: RoomType,
    preview: PlacementPreview,
    coins: Double,
    freeBuilders: Int,
    onConfirmBuild: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    affectedBuffCount: Int = 0,
    buffPercent: Int = 0,
) {
    val floorLabel = if (preview.floorIndex < 0) "B${-preview.floorIndex}" else "F${preview.floorIndex + 1}"
    val cellRange = if (preview.widthSlots == 1) {
        "Slot ${preview.startSlot + 1}/13"
    } else {
        "Slots ${preview.startSlot + 1}–${preview.startSlot + preview.widthSlots}/13"
    }
    val canAfford = coins >= roomType.buildCost
    val hasBuilder = freeBuilders > 0

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(TowerColors.NavyDeep.copy(alpha = 0.96f))
            .border(2.dp, TowerColors.NavyBorder, RoundedCornerShape(14.dp))
            .padding(12.dp)
            .testTag("placement_confirm_card"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = roomType.name,
                    color = TowerColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black,
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(TowerColors.NavyElevated)
                        .border(1.dp, TowerColors.TextPrimary, RoundedCornerShape(5.dp))
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                ) {
                    Text(
                        text = "${roomType.widthSlots} slot${if (roomType.widthSlots > 1) "s" else ""}",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
                if (buffPercent > 0) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color(0xFF064E3B))
                            .border(1.dp, Color(0xFF4ADE80), RoundedCornerShape(5.dp))
                            .padding(horizontal = 6.dp, vertical = 1.dp),
                    ) {
                        Text(
                            text = "+$buffPercent% income",
                            color = Color(0xFF86EFAC),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Rounded.Schedule, contentDescription = null, tint = TowerColors.TextMuted, modifier = Modifier.size(14.dp))
                Text(formatDuration(roomType.buildTimeSec), color = TowerColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        val statusHint = when {
            !hasBuilder -> "All builders are busy · $floorLabel ($cellRange)"
            !canAfford -> "Need ${formatCompactNumber(roomType.buildCost - coins)} more coins · $floorLabel ($cellRange)"
            buffPercent > 0 && affectedBuffCount > 0 ->
                "Buffs $affectedBuffCount neighbor${if (affectedBuffCount > 1) "s" else ""} (+$buffPercent% income) · $floorLabel ($cellRange)"
            roomType.bonusTip.isNotEmpty() -> "${roomType.bonusTip} · $floorLabel ($cellRange)"
            else -> "Ready to build on $floorLabel · $cellRange"
        }
        val statusColor = when {
            !hasBuilder -> Color(0xFFF59E0B) // Crisp amber
            !canAfford -> TowerColors.RedAlert
            buffPercent > 0 && affectedBuffCount > 0 -> Color(0xFF4ADE80)
            else -> TowerColors.GoldAmber
        }
        Text(
            text = statusHint,
            color = statusColor,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(
                onClick = onConfirmBuild,
                enabled = canAfford && hasBuilder,
                colors = ButtonDefaults.buttonColors(
                    containerColor = TowerColors.Green,
                    contentColor = Color.White,
                    disabledContainerColor = Color(0xFF3B2F63),
                    disabledContentColor = TowerColors.TextMuted,
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("placement_confirm_build_button"),
            ) {
                Text("BUILD  ", fontFamily = PixelFontFamily, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Icon(Icons.Rounded.MonetizationOn, contentDescription = null, tint = TowerColors.Gold, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(formatCompactNumber(roomType.buildCost), fontSize = 14.sp, fontWeight = FontWeight.Black)
            }

            Button(
                onClick = onCancel,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFE2E8F0),
                    contentColor = Color(0xFF0F172A),
                ),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier
                    .size(48.dp)
                    .border(1.5.dp, Color(0xFF94A3B8), RoundedCornerShape(10.dp))
                    .testTag("placement_cancel_button"),
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Cancel Placement", modifier = Modifier.size(22.dp))
            }
        }
    }
}

/** Foreman Max dialogue card matching Screenshots 13 & 15. */
@Composable
fun ForemanTipBanner(
    message: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(TowerColors.CreamCard)
            .border(2.dp, Color(0xFFCBD5E1), RoundedCornerShape(14.dp))
            .clickable(onClick = onDismiss)
            .padding(10.dp)
            .testTag("foreman_tip_banner"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFFFFF3CC))
                .border(1.5.dp, TowerColors.GoldAmber, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Engineering,
                contentDescription = "Foreman Max",
                tint = Color(0xFF2563EB),
                modifier = Modifier.size(32.dp),
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = "FOREMAN MAX",
                color = TowerColors.ActiveBlue,
                fontSize = 11.sp,
                fontWeight = FontWeight.Black,
            )
            Text(
                text = message,
                color = TowerColors.DarkInk,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 16.sp,
            )
            Text(
                text = "TAP TO CONTINUE",
                color = Color(0xFF94A3B8),
                fontSize = 9.5.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.align(Alignment.End),
            )
        }
    }
}

/** Daily Goals Dialog modeled after Screenshot 7 (IMG_7924). */
@Composable
fun DailyGoalsDialog(
    goals: List<DailyGoalUiItem>,
    onClaim: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            color = TowerColors.NavyDeep,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .border(2.dp, TowerColors.NavyBorder, RoundedCornerShape(18.dp))
                .testTag("daily_goals_dialog"),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text(
                            text = "DAILY GOALS",
                            fontFamily = PixelFontFamily,
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Rounded.Schedule, contentDescription = null, tint = TowerColors.TextMuted, modifier = Modifier.size(13.dp))
                            Text("Claim gems as you build your tower", color = TowerColors.TextMuted, fontSize = 11.sp)
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(TowerColors.RedAlert),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                        }
                    }
                }

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.height(380.dp),
                ) {
                    items(goals, key = { it.id }) { goal ->
                        val isMaster = goal.id == "dg_master"
                        val frac = (goal.progress.toFloat() / goal.target.coerceAtLeast(1)).coerceIn(0f, 1f)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isMaster) Color(0xFF5A4519) else TowerColors.NavyCard)
                                .border(
                                    1.5.dp,
                                    if (isMaster) TowerColors.GoldAmber else TowerColors.NavyBorder,
                                    RoundedCornerShape(12.dp),
                                )
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isMaster) TowerColors.Gold.copy(alpha = 0.2f) else TowerColors.NavyPanel),
                                contentAlignment = Alignment.Center,
                            ) {
                                val icon = when (goal.iconKey) {
                                    "trophy" -> Icons.Rounded.EmojiEvents
                                    "coin" -> Icons.Rounded.MonetizationOn
                                    "clock" -> Icons.Rounded.Schedule
                                    "floor" -> Icons.Rounded.Layers
                                    "building" -> Icons.Rounded.Apartment
                                    else -> Icons.Rounded.Construction
                                }
                                Icon(icon, contentDescription = null, tint = if (isMaster) TowerColors.Gold else TowerColors.ActiveBlueLight, modifier = Modifier.size(22.dp))
                            }

                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(goal.title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(14.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF0B1122)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(frac)
                                            .height(14.dp)
                                            .align(Alignment.CenterStart)
                                            .clip(CircleShape)
                                            .background(if (goal.isReady || goal.claimed) TowerColors.Green else TowerColors.ActiveBlue),
                                    )
                                    Text(
                                        "${goal.progress}/${goal.target}",
                                        color = Color.White,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                }
                            }

                            if (goal.isReady) {
                                Button(
                                    onClick = { onClaim(goal.id) },
                                    colors = ButtonDefaults.buttonColors(containerColor = TowerColors.Green, contentColor = Color.White),
                                    shape = RoundedCornerShape(9.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("COLLECT", fontSize = 9.sp, fontWeight = FontWeight.Black)
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Rounded.Diamond, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                                            Text(" ${goal.rewardGems}", fontSize = 11.sp, fontWeight = FontWeight.Black)
                                        }
                                    }
                                }
                            } else {
                                Column(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(TowerColors.NavyPanel)
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(
                                        if (goal.claimed) "DONE" else "REWARD",
                                        color = if (goal.claimed) TowerColors.Green else TowerColors.TextMuted,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.Diamond, contentDescription = null, tint = TowerColors.GemEmerald, modifier = Modifier.size(12.dp))
                                        Text(" ${goal.rewardGems}", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Black)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Quick Floor Navigator & Expansion Sheet opened from footer FLOORS button. */
@Composable
fun FloorNavigatorDialog(
    state: GameUiState,
    onJumpToFloor: (Int) -> Unit,
    onAddFloor: () -> Unit,
    onDigBasement: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            color = TowerColors.NavyDeep,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .border(2.dp, TowerColors.NavyBorder, RoundedCornerShape(18.dp))
                .testTag("floor_navigator_dialog"),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text("TOWER FLOORS", fontFamily = PixelFontFamily, color = Color.White, fontSize = 16.sp)
                        Text("Mỗi tầng gồm 13 ô vuông · Chọn để di chuyển nhanh", color = TowerColors.TextMuted, fontSize = 11.sp)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = TowerColors.TextPrimary)
                    }
                }

                // Quick Expand Buttons (+ New Floor & + Dig Basement)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onAddFloor(); onDismiss() },
                        enabled = state.canBuildMoreFloors && state.coins >= state.nextFloorCost,
                        colors = ButtonDefaults.buttonColors(containerColor = TowerColors.Green, contentColor = Color.White),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(" Floor (${formatCompactNumber(state.nextFloorCost)})", fontSize = 11.sp, fontWeight = FontWeight.Black)
                    }
                    Button(
                        onClick = { onDigBasement(); onDismiss() },
                        enabled = state.canDigMoreBasements && state.coins >= state.nextBasementCost,
                        colors = ButtonDefaults.buttonColors(containerColor = TowerColors.PurpleUpgrade, contentColor = Color.White),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(" Bsmt (${formatCompactNumber(state.nextBasementCost)})", fontSize = 11.sp, fontWeight = FontWeight.Black)
                    }
                }

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.height(260.dp),
                ) {
                    items(state.floors, key = { it.floorIndex }) { floor: FloorSummary ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (floor.isBasement) Color(0xFF281F40) else TowerColors.NavyCard)
                                .border(1.dp, TowerColors.NavyBorder, RoundedCornerShape(10.dp))
                                .clickable { onJumpToFloor(floor.floorIndex) }
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (floor.isBasement) TowerColors.PurpleUpgrade else TowerColors.ActiveBlue)
                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                ) {
                                    Text(floor.label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black)
                                }
                                Text(
                                    if (floor.isBasement) "Basement Utility Floor" else "Tower Floor",
                                    color = TowerColors.TextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Text(
                                "${floor.usedCells}/${floor.totalCells} ô",
                                color = if (floor.usedCells >= floor.totalCells) TowerColors.Gold else TowerColors.Green,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Income breakdown dialog opened from Top HUD ×1/×2 coin pill. */
@Composable
fun IncomeInfoDialog(
    state: GameUiState,
    onActivateBoost: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = TowerColors.NavyCard,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(2.dp, TowerColors.Gold, RoundedCornerShape(18.dp)),
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("TOWER INCOME", fontFamily = PixelFontFamily, color = TowerColors.Gold, fontSize = 16.sp)
                Text(
                    text = "+${formatCompactNumber(state.incomePerMin)} / min (×${state.incomeMultiplier})",
                    color = TowerColors.Green,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                )
                Text(
                    text = "• Active Rooms: ${state.rooms.count { !it.hasAlert && !it.isBusy }}\n• Alert Rooms: ${state.alertCount}\n• Elevator Floor Bonus: +10% on floors with Elevator Shaft\n• High Floor Bonus: +2% per floor from Floor 4",
                    color = TowerColors.TextMuted,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                )
                Button(
                    onClick = { onActivateBoost(); onDismiss() },
                    colors = ButtonDefaults.buttonColors(containerColor = TowerColors.Green, contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Text("ACTIVATE INCOME ×2 (+5m)", fontWeight = FontWeight.Black)
                }
            }
        }
    }
}

/** Quick Menu dialog from Top-Right Hamburger button. */
@Composable
fun TowerMenuDialog(
    state: GameUiState,
    onOpenDailyGoals: () -> Unit,
    onOpenFloors: () -> Unit,
    onOpenConstructionStudio: () -> Unit = {},
    onOpenVipShowcase: () -> Unit = {},
    onOpenDecorPreview: () -> Unit = {},
    onOpenHqAndBriefcases: () -> Unit = {},
    onOpenCelebrationDemo: () -> Unit = {},
    onPreviewOfflineIncome: () -> Unit,
    onBackToSplash: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = TowerColors.NavyCard,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(2.dp, TowerColors.NavyBorder, RoundedCornerShape(18.dp)),
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("TOWER MENU", fontFamily = PixelFontFamily, color = Color.White, fontSize = 16.sp)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = TowerColors.TextPrimary)
                    }
                }
                Text(
                    "Level ${state.level} · ${state.population} cư dân · ${state.rooms.size} phòng · ${state.floors.size} tầng (13 ô/tầng)",
                    color = TowerColors.TextMuted,
                    fontSize = 12.sp,
                )
                Button(
                    onClick = { onDismiss(); onOpenDailyGoals() },
                    colors = ButtonDefaults.buttonColors(containerColor = TowerColors.ActiveBlue, contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Text("DAILY GOALS (${state.claimableDailyGoalsCount} ready)", fontWeight = FontWeight.ExtraBold)
                }
                Button(
                    onClick = { onDismiss(); onOpenFloors() },
                    colors = ButtonDefaults.buttonColors(containerColor = TowerColors.NavyElevated, contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Text("FLOOR NAVIGATOR", fontWeight = FontWeight.ExtraBold)
                }
                Button(
                    onClick = { onDismiss(); onOpenConstructionStudio() },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC85032), contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("menu_construction_studio_button"),
                ) {
                    Text("FLOOR CRANE & UPGRADE DEMO", fontWeight = FontWeight.ExtraBold)
                }
                Button(
                    onClick = { onDismiss(); onOpenVipShowcase() },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1D4ED8), contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("menu_vip_showcase_button"),
                ) {
                    Text("VIP LIMOUSINE ARRIVAL", fontWeight = FontWeight.ExtraBold)
                }
                Button(
                    onClick = { onDismiss(); onOpenDecorPreview() },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF15803D), contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("menu_decor_preview_button"),
                ) {
                    Text("DECOR BUFF AURA PREVIEW", fontWeight = FontWeight.ExtraBold)
                }
                Button(
                    onClick = { onDismiss(); onOpenHqAndBriefcases() },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7C3AED), contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("menu_hq_briefcase_button"),
                ) {
                    Text("HQ MANAGERS & BRIEFCASES", fontWeight = FontWeight.ExtraBold)
                }
                Button(
                    onClick = { onDismiss(); onOpenCelebrationDemo() },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706), contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("menu_celebration_demo_button"),
                ) {
                    Text("LEVEL-UP & MILESTONE DEMO", fontWeight = FontWeight.ExtraBold)
                }
                Button(
                    onClick = { onPreviewOfflineIncome() },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF8C00), contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("menu_offline_preview_button"),
                ) {
                    Icon(Icons.Rounded.SmartDisplay, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("OFFLINE INCOME (TEST ×2 AD)", fontWeight = FontWeight.ExtraBold)
                }
                Button(
                    onClick = { onDismiss(); onBackToSplash() },
                    colors = ButtonDefaults.buttonColors(containerColor = TowerColors.NavyPanel, contentColor = TowerColors.Gold),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Text("TITLE SCREEN", fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
}

@Composable
fun QuestDetailDialog(
    questState: QuestUiState,
    onClaim: () -> Unit,
    onDismiss: () -> Unit,
) {
    val q = questState.quest
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = TowerColors.NavyCard,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.5.dp, TowerColors.Gold, RoundedCornerShape(18.dp)),
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "FOREMAN BRIEFING (${questState.index + 1}/${questState.total})",
                    color = TowerColors.Gold,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(q.title, color = TowerColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                Text(
                    "\"${q.foremanDialogue}\"",
                    color = TowerColors.TextMuted,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(TowerColors.NavyPanel, RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    Text("+${q.rewardCoins} Coins", color = TowerColors.Gold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text("+${q.rewardGems} Gems", color = TowerColors.GemEmerald, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text("+${q.rewardXp} XP", color = TowerColors.Green, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = { if (questState.completed) onClaim() else onDismiss() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (questState.completed) TowerColors.Green else TowerColors.Gold,
                        contentColor = TowerColors.NavyDeep,
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Text(
                        if (questState.completed) "CLAIM REWARDS" else "GOT IT (${questState.progress}/${q.targetValue})",
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
        }
    }
}

/**
 * OFFLINE INCOME receipt modal modeled directly after IMG_7926:
 * - Dark navy pixel frame with "OFFLINE INCOME" header + square [X] button (collects 1x)
 * - Perforated white receipt ticket with coin payout, offline income share %, and time worked bar
 * - Prominent bright orange [▶ COLLECT ×2] rewarded-ad CTA that plays a 3-second ad preview and doubles coins!
 */
@Composable
fun OfflineEarningsDialog(
    data: OfflineEarningsDialogState,
    onCollectNormal: () -> Unit,
    onCollectDoubled: () -> Unit,
) {
    var watchingAd by remember { mutableStateOf(false) }
    var adProgress by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(watchingAd) {
        if (!watchingAd) return@LaunchedEffect
        val steps = 30
        for (i in 1..steps) {
            delay(100L)
            adProgress = i / steps.toFloat()
        }
        watchingAd = false
        onCollectDoubled()
    }

    val maxSec = (data.maxHours * 3600.0).toLong().coerceAtLeast(60L)
    val cappedSec = data.elapsedSeconds.coerceIn(0L, maxSec)
    val timeFrac = (cappedSec.toFloat() / maxSec.toFloat()).coerceIn(0.05f, 1f)
    val maxHoursLabel = "${data.maxHours.toInt()}h"

    Dialog(
        onDismissRequest = { if (!watchingAd) onCollectNormal() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            color = TowerColors.NavyDeep,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .border(2.5.dp, TowerColors.NavyBorder, RoundedCornerShape(18.dp))
                .testTag("offline_income_dialog"),
        ) {
            if (watchingAd) {
                // Interactive 3-second Rewarded Video Ad simulation card
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        text = "SPONSORED REWARD AD",
                        fontFamily = PixelFontFamily,
                        color = TowerColors.Gold,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                Brush.verticalGradient(listOf(Color(0xFF1D3557), Color(0xFF2B4C7E))),
                            )
                            .border(2.dp, TowerColors.GoldAmber, RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayCircle,
                                contentDescription = "Watching Ad",
                                tint = Color(0xFFFFB703),
                                modifier = Modifier.size(48.dp),
                            )
                            Text(
                                text = "Đang xem quảng cáo nhận ×2 tiền...",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "+${formatCompactNumber(data.earnedCoins * 2.0)} xu",
                                fontFamily = PixelFontFamily,
                                color = TowerColors.Green,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(14.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF0A1022)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(adProgress)
                                .height(14.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFFF9F1C)),
                        )
                    }
                    val remSec = ((1f - adProgress) * 3f).toInt().coerceAtLeast(0) + 1
                    Text(
                        text = "Thưởng ×2 tự động cộng sau ${remSec}s...",
                        color = TowerColors.TextMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            } else {
                Column(
                    modifier = Modifier.padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Header: OFFLINE INCOME + square [X] close button (collects 1x)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "OFFLINE INCOME",
                            fontFamily = PixelFontFamily,
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        IconButton(
                            onClick = onCollectNormal,
                            modifier = Modifier.testTag("offline_close_collect_1x"),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(TowerColors.NavyElevated)
                                    .border(1.5.dp, TowerColors.NavyBorder, RoundedCornerShape(8.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Collect 1x", tint = Color.White)
                            }
                        }
                    }

                    // Perforated White Ticket Receipt Card (matching IMG_7926!)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFFFDFBF7))
                            .border(2.dp, Color(0xFFCBD5E1), RoundedCornerShape(10.dp))
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "While you were away, the house earned",
                            color = TowerColors.DarkInk,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Center,
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MonetizationOn,
                                contentDescription = null,
                                tint = TowerColors.GoldAmber,
                                modifier = Modifier.size(34.dp),
                            )
                            Text(
                                text = formatCompactNumber(data.earnedCoins),
                                fontFamily = PixelFontFamily,
                                color = TowerColors.DarkInk,
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }

                        // Dotted divider
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(Color(0xFFCBD5E1)),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Offline income share",
                                color = Color(0xFF475569),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "${data.offlineSharePercent}%",
                                color = TowerColors.DarkInk,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Black,
                            )
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(Color(0xFFCBD5E1)),
                        )

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "The house worked without you",
                                color = Color(0xFF475569),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(22.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(TowerColors.NavyDeep),
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(timeFrac)
                                        .height(22.dp)
                                        .align(Alignment.CenterStart)
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(TowerColors.ActiveBlueLight),
                                )
                                Text(
                                    text = "${formatDuration(cappedSec.toDouble())} / $maxHoursLabel",
                                    color = Color.White,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                        }
                    }

                    // Vibrant Orange Rewarded Ad Button: [▶ COLLECT ×2] (matching IMG_7926!)
                    Button(
                        onClick = { watchingAd = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFFF8C00),
                            contentColor = Color.White,
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth(0.86f)
                            .height(52.dp)
                            .border(2.dp, Color(0xFFFFD166), RoundedCornerShape(12.dp))
                            .testTag("offline_collect_2x_ad_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SmartDisplay,
                            contentDescription = "Watch Ad",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "COLLECT ×2",
                            fontFamily = PixelFontFamily,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    // Clean secondary 1x collect button
                    TextButton(
                        onClick = onCollectNormal,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("offline_collect_1x_button"),
                    ) {
                        Text(
                            text = "Nhận thường (+${formatCompactNumber(data.earnedCoins)})",
                            color = TowerColors.TextMuted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}
