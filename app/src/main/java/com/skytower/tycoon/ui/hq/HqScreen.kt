package com.skytower.tycoon.ui.hq

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.RoomService
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skytower.tycoon.hq.BriefcaseTier
import com.skytower.tycoon.hq.Department
import com.skytower.tycoon.hq.HqTotalBonuses
import com.skytower.tycoon.hq.HqTutorialStep
import com.skytower.tycoon.hq.HqUiState
import com.skytower.tycoon.hq.ManagerRoster
import com.skytower.tycoon.hq.OwnedManager
import com.skytower.tycoon.ui.PixelFontFamily
import com.skytower.tycoon.ui.celebration.BeveledPixelActionButton
import com.skytower.tycoon.ui.tutorial.ForemanMaxDialog

/**
 * Full pixel-art **Headquarters (HQ) & Manager Assistant Screen**:
 * - Top 4-column Active Slots Panel (`Building`, `Sales`, `Service`, `IT`) with rarity frames,
 *   `+` placeholder, green `↑` upgrade indicator, and active bonus label (`Lv 1 · +3%`).
 * - Sub-tabs: `Managers` | `Bonuses`.
 * - Filter chips: `ALL`, `Building`, `Sales`, `Service`, `IT`.
 * - 5-column scrollable Reserve Managers portrait grid.
 * - Contextual Foreman Max HQ tutorial card.
 * - Integrated Briefcase Shop (`HIRE` toggle) + **`ASSIGN THE BEST`** button with red `!` dot.
 */
@Composable
fun HqScreen(
    hqState: HqUiState,
    playerGems: Int,
    onSelectFilter: (Department?) -> Unit,
    onTapManagerCard: (OwnedManager) -> Unit,
    onAssignManager: (String) -> Unit,
    onRemoveAssigned: (Department) -> Unit,
    onUpgradeManager: (String) -> Unit,
    onAssignTheBest: () -> Unit,
    onOpenBriefcase: (BriefcaseTier) -> Unit,
    onDismissBriefcaseReveal: () -> Unit,
    onCloseManagerDetail: () -> Unit,
    onDismissTutorial: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var activeSubTab by remember { mutableIntStateOf(0) } // 0 = Managers, 1 = Bonuses
    var showBriefcaseShop by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0B1026))
            .testTag("hq_screen"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Top Header: Back + HEADQUARTERS + Sub-tabs (Managers | Bonuses)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("hq_back_button"),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF1E293B))
                                .border(1.5.dp, Color(0xFF334155), RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                        }
                    }
                    Column {
                        Text(
                            text = "HEADQUARTERS",
                            fontFamily = PixelFontFamily,
                            color = Color(0xFFFACC15),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "4 Departments · ${hqState.ownedManagers.size} Managers",
                            color = Color(0xFF94A3B8),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                // Sub-tabs: Managers | Bonuses
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF1E293B))
                        .border(1.5.dp, Color(0xFF334155), RoundedCornerShape(10.dp))
                        .padding(3.dp),
                ) {
                    listOf("Managers", "Bonuses").forEachIndexed { idx, label ->
                        val selected = activeSubTab == idx
                        Box(
                            modifier = Modifier
                                .height(40.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) Color(0xFF2563EB) else Color.Transparent)
                                .clickable { activeSubTab = idx }
                                .padding(horizontal = 12.dp)
                                .testTag("hq_subtab_${label.lowercase()}"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                color = if (selected) Color.White else Color(0xFF94A3B8),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                    }
                }
            }

            // Top Active Slots Panel: 4-column horizontal row (Building, Sales, Service, IT)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF111827))
                    .border(2.dp, Color(0xFF1E293B), RoundedCornerShape(14.dp))
                    .padding(8.dp)
                    .testTag("hq_active_slots_panel"),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Department.entries.forEach { dept ->
                    val assigned = hqState.assignedIn(dept)
                    val canUpgrade = dept in hqState.upgradeableDepartments
                    ActiveDepartmentSlotCard(
                        department = dept,
                        assigned = assigned,
                        canUpgrade = canUpgrade,
                        onClick = {
                            if (assigned != null) {
                                onTapManagerCard(assigned)
                            } else {
                                onSelectFilter(dept)
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Foreman Max contextual HQ tutorial coach mark
            val tutorialMessage = when (hqState.tutorialStep) {
                HqTutorialStep.TAP_RESERVE_MANAGER ->
                    "Tap any manager in your Reserve grid below (or press ASSIGN THE BEST) to put them to work!"
                HqTutorialStep.EXPLAIN_SPARE_XP ->
                    "Spares of the same department become XP! Tap a manager with a green ↑ arrow to level them up."
                HqTutorialStep.PERFORM_FIRST_UPGRADE ->
                    "Open a manager with spare XP and press UPGRADE to boost their tower multiplier!"
                else -> null
            }
            if (tutorialMessage != null) {
                ForemanMaxDialog(
                    title = "FOREMAN MAX",
                    message = tutorialMessage,
                    onDismiss = onDismissTutorial,
                )
            }

            // Optional expandable Briefcase Shop panel when HIRE is toggled open
            if (showBriefcaseShop) {
                BriefcaseShopRow(
                    gems = playerGems,
                    isFirstFreeBriefcaseAvailable = hqState.isFirstFreeBriefcaseAvailable,
                    onOpenBriefcase = onOpenBriefcase,
                )
            }

            if (activeSubTab == 0) {
                // Filter Chips Row: ALL, Building, Sales, Service, IT
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    HqFilterChip(
                        label = "ALL",
                        selected = hqState.selectedFilter == null,
                        onClick = { onSelectFilter(null) },
                        testTag = "hq_filter_all",
                    )
                    Department.entries.forEach { dept ->
                        HqFilterChip(
                            label = dept.label,
                            selected = hqState.selectedFilter == dept,
                            onClick = { onSelectFilter(dept) },
                            testTag = "hq_filter_${dept.name.lowercase()}",
                        )
                    }
                }

                // 5-Column Scrollable Reserve Managers Grid
                val reserves = hqState.filteredReserveManagers
                if (reserves.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF111827))
                            .border(1.5.dp, Color(0xFF1E293B), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "No reserve managers here — tap HIRE to open a Briefcase!",
                            color = Color(0xFF94A3B8),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(5),
                        contentPadding = PaddingValues(2.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag("hq_reserve_grid"),
                    ) {
                        items(reserves, key = { it.instanceId }) { mgr ->
                            ReserveManagerCell(
                                manager = mgr,
                                onClick = { onTapManagerCard(mgr) },
                            )
                        }
                    }
                }
            } else {
                // Bonuses Sub-Tab: Clean breakdown of all active tower multipliers
                HqBonusesPanel(
                    bonuses = hqState.totalBonuses,
                    hqState = hqState,
                    modifier = Modifier.weight(1f),
                )
            }

            // Bottom Action Row: Blue HIRE button + Green ASSIGN THE BEST button (with red ! dot)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    BeveledPixelActionButton(
                        topColor = Color(0xFF2563EB),
                        bottomEdgeColor = Color(0xFF1E3A8A),
                        borderColor = Color(0xFF7DD3FC),
                        onClick = { showBriefcaseShop = !showBriefcaseShop },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("hq_hire_button"),
                    ) {
                        Icon(Icons.Rounded.Work, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (showBriefcaseShop) "HIDE SHOP" else "HIRE",
                            fontFamily = PixelFontFamily,
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }
                    if (hqState.isFirstFreeBriefcaseAvailable && !showBriefcaseShop) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = 4.dp, y = (-4).dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFF22C55E))
                                .border(1.dp, Color.White, RoundedCornerShape(6.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp),
                        ) {
                            Text("FREE", color = Color.White, fontSize = 8.5.sp, fontWeight = FontWeight.Black)
                        }
                    }
                }

                Box(modifier = Modifier.weight(1.25f)) {
                    BeveledPixelActionButton(
                        topColor = Color(0xFF22C55E),
                        bottomEdgeColor = Color(0xFF15803D),
                        borderColor = Color(0xFF86EFAC),
                        onClick = onAssignTheBest,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("hq_assign_best_button"),
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "ASSIGN THE BEST",
                            fontFamily = PixelFontFamily,
                            color = Color.White,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }
                    // Red '!' notification dot when a stronger manager sits in reserve
                    if (hqState.hasBetterReserveManager) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = 4.dp, y = (-5).dp)
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFEF4444))
                                .border(2.dp, Color.White, CircleShape)
                                .testTag("hq_assign_best_dot"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("!", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black)
                        }
                    }
                }
            }
        }

        // Manager Detail Modal
        hqState.selectedManager()?.let { selected ->
            val dept = ManagerRoster.get(selected.definitionId).department
            val spareXp = hqState.spareXpForDepartment(dept) -
                if (!selected.isAssigned) ManagerRoster.get(selected.definitionId).rarity.spareXpValue else 0
            ManagerDetailDialog(
                manager = selected,
                availableSpareXp = spareXp.coerceAtLeast(0),
                onAssign = {
                    onAssignManager(selected.instanceId)
                    onCloseManagerDetail()
                },
                onRemove = { onRemoveAssigned(dept) },
                onUpgrade = { onUpgradeManager(selected.instanceId) },
                onDismiss = onCloseManagerDetail,
            )
        }

        // Pack-Opening Briefcase Reveal Overlay
        hqState.activeBriefcaseReveal?.let { reveal ->
            BriefcaseRevealOverlay(
                result = reveal,
                playerGems = playerGems,
                onRollMore = onOpenBriefcase,
                onClose = onDismissBriefcaseReveal,
            )
        }
    }
}

@Composable
private fun ActiveDepartmentSlotCard(
    department: Department,
    assigned: OwnedManager?,
    canUpgrade: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val def = assigned?.let { ManagerRoster.get(it.definitionId) }
    val borderColor = def?.rarity?.borderColor ?: Color(0xFF334155)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF1E293B))
            .border(2.dp, borderColor, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 4.dp)
            .testTag("hq_slot_${department.name.lowercase()}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Icon(
                imageVector = departmentIcon(department),
                contentDescription = department.label,
                tint = department.accentColor,
                modifier = Modifier.size(12.dp),
            )
            Text(
                text = department.label,
                color = department.accentColor,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
            )
        }

        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF0F172A))
                .border(1.5.dp, borderColor, RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (def != null && assigned != null) {
                Image(
                    bitmap = HqPixelArt.portraitFor(def),
                    contentDescription = def.name,
                    filterQuality = FilterQuality.None,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(48.dp),
                )
                if (canUpgrade) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(2.dp)
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF22C55E))
                            .border(1.dp, Color.White, CircleShape)
                            .testTag("hq_slot_upgrade_arrow_${department.name.lowercase()}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowUpward,
                            contentDescription = "Upgrade ready",
                            tint = Color.White,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                }
            } else {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Assign ${department.label} Manager",
                    tint = Color(0xFF64748B),
                    modifier = Modifier.size(24.dp),
                )
            }
        }

        Text(
            text = if (def != null && assigned != null) {
                "Lv ${assigned.level} · ${def.formatStatAtLevel(assigned.level)}"
            } else {
                "Empty"
            },
            color = if (def != null) Color(0xFF86EFAC) else Color(0xFF64748B),
            fontSize = 9.5.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ReserveManagerCell(
    manager: OwnedManager,
    onClick: () -> Unit,
) {
    val def = remember(manager.definitionId) { ManagerRoster.get(manager.definitionId) }
    Box(
        modifier = Modifier
            .height(64.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF1E293B))
            .border(2.dp, def.rarity.borderColor, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag("hq_reserve_${manager.instanceId}"),
    ) {
        Image(
            bitmap = HqPixelArt.portraitFor(def),
            contentDescription = def.name,
            filterQuality = FilterQuality.None,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .size(48.dp)
                .align(Alignment.Center),
        )
        // Top-left Lv X badge
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .clip(RoundedCornerShape(bottomEnd = 6.dp))
                .background(Color(0xCC0F172A))
                .padding(horizontal = 4.dp, vertical = 1.dp),
        ) {
            Text(
                text = "Lv ${manager.level}",
                color = Color.White,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Black,
            )
        }
        // Bottom-right tiny department dot
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(3.dp)
                .size(8.dp)
                .clip(CircleShape)
                .background(def.department.accentColor),
        )
    }
}

@Composable
private fun HqFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    Box(
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) Color(0xFF1D4ED8) else Color(0xFF1E293B))
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) Color(0xFF38BDF8) else Color(0xFF334155),
                shape = RoundedCornerShape(10.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else Color(0xFFCBD5E1),
            fontSize = 11.5.sp,
            fontWeight = FontWeight.ExtraBold,
        )
    }
}

@Composable
private fun HqBonusesPanel(
    bonuses: HqTotalBonuses,
    hqState: HqUiState,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF111827))
            .border(1.5.dp, Color(0xFF1E293B), RoundedCornerShape(14.dp))
            .padding(14.dp)
            .testTag("hq_bonuses_panel"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = "ACTIVE TOWER MULTIPLIERS",
            fontFamily = PixelFontFamily,
            color = Color(0xFF38BDF8),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
        )
        val rows = listOf(
            Triple("Building · Build Time Reduction", "-${bonuses.buildTimeReductionPct.toInt()}%", Department.BUILDING.accentColor),
            Triple("Building · Build Cost Reduction", "-${bonuses.buildCostReductionPct.toInt()}%", Department.BUILDING.accentColor),
            Triple("Sales · Office & Food Income", "+${bonuses.officeFoodIncomeBonusPct.toInt()}%", Department.SALES.accentColor),
            Triple("Service · All Tower Profit", "+${bonuses.allProfitBonusPct.toInt()}%", Department.SERVICE.accentColor),
            Triple("IT · Power/Water Savings", "-${bonuses.utilitySavingsPct.toInt()}%", Department.IT.accentColor),
            Triple("IT · Office & Server Efficiency", "+${bonuses.itEfficiencyBonusPct.toInt()}%", Department.IT.accentColor),
            Triple("IT · Global Automation & Profit", "+${bonuses.globalAutomationBonusPct.toInt()}%", Department.IT.accentColor),
        )
        rows.forEach { (label, value, color) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF1E293B))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(label, color = Color(0xFFE2E8F0), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text(value, color = color, fontSize = 13.sp, fontWeight = FontWeight.Black)
            }
        }
        Text(
            text = "Combined Tower Profit Multiplier: ×${String.format(java.util.Locale.US, "%.2f", bonuses.overallIncomeMultiplier)} (${hqState.ownedManagers.count { it.isAssigned }}/4 active)",
            color = Color(0xFF4ADE80),
            fontSize = 12.sp,
            fontWeight = FontWeight.ExtraBold,
        )
    }
}

private fun departmentIcon(department: Department): ImageVector = when (department) {
    Department.BUILDING -> Icons.Rounded.Build
    Department.SALES -> Icons.Rounded.Storefront
    Department.SERVICE -> Icons.Rounded.RoomService
    Department.IT -> Icons.Rounded.Computer
}
