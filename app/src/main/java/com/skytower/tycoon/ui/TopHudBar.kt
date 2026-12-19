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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.Engineering
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skytower.tycoon.GameUiState
import com.skytower.tycoon.engine.TowerLightingMode

/**
 * Ergonomic 2-row Top HUD Navbar inspired directly by the reference screenshots:
 * - Row 1: Star Level + Population | Coins + tappable ×1/×2 Income Pill | Gems + Green '+' button
 * - Row 2: Compact Builders / Power / Water utility pill on left + Day/Night Light toggle & Hamburger Menu on right
 */
@Composable
fun TopHudBar(
    state: GameUiState,
    onIncomeInfoClick: () -> Unit,
    onAddGemsClick: () -> Unit,
    onToggleLighting: () -> Unit,
    onMenuClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("top_hud_bar"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // Row 1: Sleek Floating Primary Resource Strip (matching Lobby_adn_Ui_nav.jpg)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(TowerColors.NavyDeep.copy(alpha = 0.72f))
                .border(1.2.dp, Color(0x558DA4D0), RoundedCornerShape(14.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // Level Star + XP bar
            LevelStarBadge(
                level = state.level,
                xpFraction = if (state.xpForNext > 0) (state.xp.toFloat() / state.xpForNext).coerceIn(0f, 1f) else 0f,
            )

            // Population
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Groups,
                    contentDescription = "Population",
                    tint = Color(0xFF9F7AEA),
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = state.population.toString(),
                    color = TowerColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                )
            }

            HudVerticalDivider()

            // Coins + Multiplier pill (tappable for full income details)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onIncomeInfoClick)
                    .padding(horizontal = 2.dp, vertical = 4.dp)
                    .testTag("hud_income_pill"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.MonetizationOn,
                    contentDescription = "Coins",
                    tint = TowerColors.Gold,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = formatCompactNumber(state.coins),
                    color = TowerColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val boostActive = state.incomeMultiplier > 1
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (boostActive) TowerColors.GoldAmber else Color(0xFF3E352A))
                        .border(
                            1.dp,
                            if (boostActive) TowerColors.Gold else TowerColors.GoldDark.copy(alpha = 0.7f),
                            RoundedCornerShape(7.dp),
                        )
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "×${state.incomeMultiplier}",
                        color = if (boostActive) TowerColors.NavyDeep else TowerColors.Gold,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = "Income Info",
                        tint = if (boostActive) TowerColors.NavyDeep else TowerColors.Gold,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }

            HudVerticalDivider()

            // Gems + Green '+' button
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Diamond,
                    contentDescription = "Gems",
                    tint = TowerColors.GemEmerald,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = state.gems.toString(),
                    color = TowerColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                )
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(TowerColors.Green)
                        .border(1.5.dp, Color(0xFF86EFAC), RoundedCornerShape(8.dp))
                        .clickable(onClick = onAddGemsClick)
                        .testTag("hud_add_gems_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Bonus Gems",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        // Row 2: Utility Resource Pill (Builders / Power / Water) + Menu Button
        val powerNet = state.totalPower - state.usedPower
        val waterNet = state.totalWater - state.usedWater
        val powerDeficit = powerNet < 0
        val waterDeficit = waterNet < 0

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(TowerColors.NavyDeep.copy(alpha = 0.82f))
                    .border(
                        1.dp,
                        if (powerDeficit || waterDeficit) TowerColors.RedAlert else TowerColors.NavyBorder.copy(alpha = 0.7f),
                        RoundedCornerShape(10.dp),
                    )
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Free / Total Builders
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Engineering,
                        contentDescription = "Builders",
                        tint = if (state.freeBuilders == 0) TowerColors.Gold else Color(0xFFFF8C42),
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "${state.freeBuilders}/${state.maxBuilders}",
                        color = TowerColors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }

                // Net Power
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = "Power",
                        tint = if (powerDeficit) TowerColors.RedAlert else TowerColors.Gold,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "$powerNet",
                        color = if (powerDeficit) TowerColors.RedAlert else TowerColors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }

                // Net Water
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WaterDrop,
                        contentDescription = "Water",
                        tint = if (waterDeficit) TowerColors.RedAlert else Color(0xFF38BDF8),
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "$waterNet",
                        color = if (waterDeficit) TowerColors.RedAlert else TowerColors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }

            // Right Controls: Day/Night Light Cycle Toggle + Hamburger Menu (48.dp touch targets)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                val (lightIcon, lightTint, lightDesc) = when (state.lightingMode) {
                    TowerLightingMode.DAY -> Triple(Icons.Rounded.WbSunny, TowerColors.Gold, "Day Lights On")
                    TowerLightingMode.NIGHT -> Triple(Icons.Rounded.DarkMode, Color(0xFFA78BFA), "Night Sleep Mode")
                    TowerLightingMode.AUTO -> Triple(Icons.Rounded.AutoAwesome, Color(0xFF7DD3FC), "Auto Day/Night")
                }
                IconButton(
                    onClick = onToggleLighting,
                    modifier = Modifier.testTag("hud_lighting_toggle"),
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(TowerColors.NavyDeep.copy(alpha = 0.85f))
                            .border(1.2.dp, lightTint.copy(alpha = 0.7f), RoundedCornerShape(9.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = lightIcon,
                            contentDescription = lightDesc,
                            tint = lightTint,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }

                IconButton(
                    onClick = onMenuClick,
                    modifier = Modifier.testTag("hud_menu_button"),
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(TowerColors.NavyDeep.copy(alpha = 0.85f))
                            .border(1.2.dp, TowerColors.NavyBorder, RoundedCornerShape(9.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Menu,
                            contentDescription = "Menu",
                            tint = TowerColors.TextPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LevelStarBadge(level: Int, xpFraction: Float) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(end = 2.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Rounded.Star,
                contentDescription = "Level $level",
                tint = TowerColors.Gold,
                modifier = Modifier.size(34.dp),
            )
            Text(
                text = "$level",
                color = Color(0xFF7A2E00),
                fontSize = 13.sp,
                fontWeight = FontWeight.Black,
            )
        }
        Box(
            modifier = Modifier
                .width(28.dp)
                .height(3.5.dp)
                .clip(CircleShape)
                .background(Color(0xFF0A1022)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(xpFraction.coerceAtLeast(0.08f))
                    .height(3.5.dp)
                    .background(TowerColors.Gold),
            )
        }
    }
}

@Composable
private fun HudVerticalDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(22.dp)
            .background(TowerColors.NavyBorder.copy(alpha = 0.7f)),
    )
}
