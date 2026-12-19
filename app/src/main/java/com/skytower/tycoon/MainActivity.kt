package com.skytower.tycoon

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.skytower.tycoon.engine.GameSurfaceView
import com.skytower.tycoon.ui.ActiveFooterTab
import com.skytower.tycoon.ui.BottomNavBar
import com.skytower.tycoon.ui.BuildCatalogSheet
import com.skytower.tycoon.ui.DailyGoalsDialog
import com.skytower.tycoon.ui.FloorBuildInspectorBanner
import com.skytower.tycoon.ui.FloorNavigatorDialog
import com.skytower.tycoon.ui.ForemanTipBanner
import com.skytower.tycoon.ui.IncomeInfoDialog
import com.skytower.tycoon.ui.MissionStageStrip
import com.skytower.tycoon.ui.MyRoomsDialog
import com.skytower.tycoon.ui.OfflineEarningsDialog
import com.skytower.tycoon.ui.PlacementConfirmCard
import com.skytower.tycoon.ui.QuestDetailDialog
import com.skytower.tycoon.ui.RoomInspectorSheet
import com.skytower.tycoon.ui.SkyTowerTheme
import com.skytower.tycoon.ui.SplashScreen
import com.skytower.tycoon.ui.TopHudBar
import com.skytower.tycoon.ui.TowerColors
import com.skytower.tycoon.engine.decor.BuffCalculator
import com.skytower.tycoon.engine.decor.CandidateSlot
import com.skytower.tycoon.engine.decor.DecorCatalog
import com.skytower.tycoon.engine.decor.PlacedRoom
import com.skytower.tycoon.simulation.RoomCategory
import com.skytower.tycoon.ui.TowerMenuDialog
import com.skytower.tycoon.ui.celebration.CelebrationEvent
import com.skytower.tycoon.ui.celebration.LevelUpDialog
import com.skytower.tycoon.ui.celebration.PopulationMilestoneDialog
import com.skytower.tycoon.ui.construction.FloorConstructionOverlay
import com.skytower.tycoon.ui.decor.DecorPlacementOverlay
import com.skytower.tycoon.ui.hq.HqScreen
import com.skytower.tycoon.ui.hq.StageRewardDialog
import com.skytower.tycoon.ui.tutorial.PickSpotTutorialBanner
import com.skytower.tycoon.ui.tutorial.TutorialSpotlightOverlay
import com.skytower.tycoon.ui.vip.VipLimousineOverlay

class MainActivity : ComponentActivity() {

    private val viewModel: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SkyTowerTheme {
                var showSplash by remember { mutableStateOf(true) }
                AnimatedContent(
                    targetState = showSplash,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "root_screen_transition",
                ) { isSplash ->
                    if (isSplash) {
                        SplashScreen(onEnterGame = { showSplash = false })
                    } else {
                        SkyTowerScreen(
                            viewModel = viewModel,
                            onBackToSplash = { showSplash = true },
                        )
                    }
                }
            }
        }
    }

    override fun onPause() {
        super.onPause()
        viewModel.onAppPaused()
    }

    override fun onResume() {
        super.onResume()
        viewModel.onAppResumed()
    }
}

@Composable
private fun SkyTowerScreen(
    viewModel: GameViewModel,
    onBackToSplash: () -> Unit,
) {
    val state by viewModel.uiState.collectAsState()
    val tutorialState by viewModel.tutorialManager.state.collectAsState()
    val activeCelebration by viewModel.celebrationQueue.current.collectAsState()
    val hqState by viewModel.hqViewModel.uiState.collectAsState()
    var surfaceRef by remember { mutableStateOf<GameSurfaceView?>(null) }
    var showConstructionStudio by remember { mutableStateOf(false) }
    var showVipShowcase by remember { mutableStateOf(false) }
    var showDecorPreview by remember { mutableStateOf(false) }
    var showHqScreen by remember { mutableStateOf(false) }

    LaunchedEffect(state.focusFloorRequest) {
        val req = state.focusFloorRequest ?: return@LaunchedEffect
        surfaceRef?.focusOnFloor(req.first, req.second)
    }

    // Intercept system back button to dismiss overlays smoothly before exiting.
    val hasActiveOverlay = showConstructionStudio ||
        showVipShowcase ||
        showDecorPreview ||
        showHqScreen ||
        tutorialState.isActive ||
        state.showBuildSheet ||
        state.inspectedRoom != null ||
        state.inspectedConstructingFloor != null ||
        state.placementTypeId != null ||
        state.showMyRooms ||
        state.showDailyGoals ||
        state.showFloorJump ||
        state.showMenuDialog ||
        state.showIncomeInfoDialog ||
        state.showQuestDialog ||
        state.foremanTip != null

    BackHandler(enabled = hasActiveOverlay) {
        when {
            showHqScreen -> showHqScreen = false
            showConstructionStudio -> showConstructionStudio = false
            showVipShowcase -> showVipShowcase = false
            showDecorPreview -> showDecorPreview = false
            tutorialState.isSpotlightActive -> viewModel.tutorialManager.dismiss()
            state.showMenuDialog -> viewModel.closeMenuDialog()
            state.showIncomeInfoDialog -> viewModel.closeIncomeInfoDialog()
            state.showQuestDialog -> viewModel.closeQuestDialog()
            state.showMyRooms -> viewModel.closeMyRooms()
            state.showDailyGoals -> viewModel.closeDailyGoals()
            state.showFloorJump -> viewModel.closeFloorJump()
            state.showBuildSheet -> viewModel.closeBuildMenu()
            state.inspectedConstructingFloor != null -> viewModel.dismissConstructingFloorInspector()
            state.inspectedRoom != null -> viewModel.closeRoomInspector()
            state.placementTypeId != null -> viewModel.cancelPlacement()
            tutorialState.isActive -> viewModel.tutorialManager.dismiss()
            state.foremanTip != null -> viewModel.dismissForemanTip()
        }
    }

    val activeFooterTab = when {
        showHqScreen -> ActiveFooterTab.HQ
        state.showBuildSheet -> ActiveFooterTab.BUILD
        state.showMyRooms -> ActiveFooterTab.ROOMS
        state.showDailyGoals -> ActiveFooterTab.GOALS
        state.showFloorJump -> ActiveFooterTab.FLOORS
        else -> ActiveFooterTab.NONE
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Full-screen 60 FPS SurfaceView Game World (13 cells per floor)
        AndroidView(
            factory = { ctx -> GameSurfaceView(ctx, viewModel).also { surfaceRef = it } },
            modifier = Modifier.fillMaxSize(),
        )

        // Top HUD Navbar + Mission Stage Strip + Floating Toast
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            TopHudBar(
                state = state,
                onIncomeInfoClick = viewModel::openIncomeInfoDialog,
                onAddGemsClick = viewModel::grantFreeGemBonus,
                onToggleLighting = viewModel::cycleLightingMode,
                onMenuClick = viewModel::openMenuDialog,
            )

            // Hide mission cards while build catalog is open to keep viewport uncluttered
            if (!state.showBuildSheet) {
                MissionStageStrip(
                    state = state,
                    onMissionClick = viewModel::onMissionCardClicked,
                )
            }

            state.toastMessage?.let { msg ->
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(TowerColors.NavyDeep.copy(alpha = 0.94f))
                        .border(1.5.dp, TowerColors.Gold, RoundedCornerShape(10.dp))
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                        .testTag("game_toast_banner"),
                ) {
                    Text(
                        text = msg,
                        color = TowerColors.TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        // Bottom Overlays: Room Inspector OR (Build Catalog / Placement Confirm / Foreman Tip + Persistent Footer)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (state.inspectedConstructingFloor != null) {
                val floorBuild = state.inspectedConstructingFloor!!
                FloorBuildInspectorBanner(
                    floor = floorBuild,
                    gems = state.gems,
                    onSpeedUp = { viewModel.speedUpConstructingFloor(floorBuild.floorIndex) },
                    onDismiss = viewModel::dismissConstructingFloorInspector,
                )
            } else if (state.inspectedRoom != null) {
                val room = state.inspectedRoom!!
                RoomInspectorSheet(
                    room = room,
                    coins = state.coins,
                    gems = state.gems,
                    hasFreeBuilder = state.busyBuilders < state.maxBuilders,
                    onLevelUp = { viewModel.upgradeRoom(room.id) },
                    onSpeedUp = { viewModel.speedUpRoom(room.id) },
                    onDemolish = { viewModel.demolishRoom(room.id) },
                    onDismiss = viewModel::closeRoomInspector,
                )
            } else {
                when {
                    state.showBuildSheet -> {
                        BuildCatalogSheet(
                            state = state,
                            roomTypes = viewModel.config.roomTypes,
                            onSelect = viewModel::selectRoomTypeToBuild,
                            onDismiss = viewModel::closeBuildMenu,
                            tutorialState = tutorialState,
                            onTutorialTargetCardBounds = viewModel.tutorialManager::updateTargetCardBounds,
                            onTutorialTargetButtonBounds = viewModel.tutorialManager::updateTargetButtonBounds,
                        )
                    }
                    state.placementPreview != null -> {
                        val preview = state.placementPreview!!
                        val roomType = viewModel.config.roomTypeOrNull(preview.typeId)
                        if (roomType != null) {
                            val decorDef = remember(roomType) { DecorCatalog.fromRoomType(roomType) }
                            val affectedCount = remember(decorDef, preview, state.rooms) {
                                if (decorDef == null) {
                                    0
                                } else {
                                    val placed = state.rooms.map { r ->
                                        PlacedRoom(
                                            id = r.id,
                                            typeId = r.type.id,
                                            name = r.type.name,
                                            floorIndex = r.floorIndex,
                                            startSlot = r.slotIndex,
                                            slotWidth = r.type.widthSlots,
                                            isIncomeBearing = r.type.baseIncomePerMin > 0.0 || r.type.category != RoomCategory.DECOR,
                                            isDecor = r.type.category == RoomCategory.DECOR,
                                        )
                                    }
                                    BuffCalculator.calculateAffectedRooms(
                                        candidateSlot = CandidateSlot(preview.floorIndex, preview.startSlot, preview.widthSlots),
                                        decorDef = decorDef,
                                        towerRooms = placed,
                                    ).size
                                }
                            }
                            PlacementConfirmCard(
                                roomType = roomType,
                                preview = preview,
                                coins = state.coins,
                                freeBuilders = state.freeBuilders,
                                onConfirmBuild = viewModel::confirmPreviewBuild,
                                onCancel = viewModel::cancelPlacement,
                                affectedBuffCount = affectedCount,
                                buffPercent = decorDef?.buffPercent ?: 0,
                            )
                        }
                    }
                    state.placementTypeId != null -> {
                        val roomType = viewModel.config.roomTypeOrNull(state.placementTypeId!!)
                        if (roomType != null) {
                            PlacementFallbackBanner(
                                roomName = roomType.name,
                                widthSlots = roomType.widthSlots,
                                onCancel = viewModel::cancelPlacement,
                            )
                        }
                    }
                    state.foremanTip != null -> {
                        ForemanTipBanner(
                            message = state.foremanTip!!,
                            onDismiss = viewModel::dismissForemanTip,
                        )
                    }
                }

                BottomNavBar(
                    activeTab = activeFooterTab,
                    alertCount = state.alertCount,
                    claimableGoalsCount = state.claimableDailyGoalsCount,
                    incomeBoostRemainingSec = state.incomeBoostRemainingSec,
                    onBuildClick = {
                        if (state.showBuildSheet) viewModel.closeBuildMenu() else viewModel.openBuildMenu()
                    },
                    onRoomsClick = {
                        if (state.showMyRooms) viewModel.closeMyRooms() else viewModel.openMyRooms()
                    },
                    onIncomeBoostClick = viewModel::activateIncomeBoost,
                    onGoalsClick = {
                        if (state.showDailyGoals) viewModel.closeDailyGoals() else viewModel.openDailyGoals()
                    },
                    onFloorsClick = {
                        if (state.showFloorJump) viewModel.closeFloorJump() else viewModel.openFloorJump()
                    },
                    hqUnlocked = hqState.hqUnlocked,
                    hqBadgeCount = if (hqState.hasHqNotificationBadge || hqState.hasBetterReserveManager) 1 else 0,
                    onHqClick = {
                        viewModel.hqViewModel.onHqTabOpened()
                        showHqScreen = true
                    },
                )
            }
        }

        // Modal Dialogs
        if (state.showMyRooms) {
            MyRoomsDialog(
                state = state,
                onFixRoom = viewModel::fixRoomIssue,
                onUpgradeRoom = viewModel::upgradeRoom,
                onUpgradeAll = viewModel::upgradeAllRooms,
                onSpeedUpRoom = viewModel::speedUpRoom,
                onDismiss = viewModel::closeMyRooms,
            )
        }
        if (state.showDailyGoals) {
            DailyGoalsDialog(
                goals = state.dailyGoals,
                onClaim = viewModel::claimDailyGoal,
                onDismiss = viewModel::closeDailyGoals,
            )
        }
        if (state.showFloorJump) {
            FloorNavigatorDialog(
                state = state,
                onJumpToFloor = { floorIdx -> viewModel.jumpToFloor(floorIdx) },
                onAddFloor = viewModel::buildNextFloor,
                onDigBasement = viewModel::digNextBasement,
                onDismiss = viewModel::closeFloorJump,
            )
        }
        if (state.showIncomeInfoDialog) {
            IncomeInfoDialog(
                state = state,
                onActivateBoost = viewModel::activateIncomeBoost,
                onDismiss = viewModel::closeIncomeInfoDialog,
            )
        }
        if (state.showMenuDialog) {
            TowerMenuDialog(
                state = state,
                onOpenDailyGoals = viewModel::openDailyGoals,
                onOpenFloors = viewModel::openFloorJump,
                onOpenConstructionStudio = { showConstructionStudio = true },
                onOpenVipShowcase = { showVipShowcase = true },
                onOpenDecorPreview = { showDecorPreview = true },
                onOpenHqAndBriefcases = {
                    if (!hqState.hqUnlocked) {
                        viewModel.triggerStage1HqUnlock()
                    } else {
                        viewModel.hqViewModel.onHqTabOpened()
                        showHqScreen = true
                    }
                },
                onOpenCelebrationDemo = viewModel::triggerCelebrationDemo,
                onPreviewOfflineIncome = viewModel::triggerOfflinePreview,
                onBackToSplash = onBackToSplash,
                onDismiss = viewModel::closeMenuDialog,
            )
        }
        if (state.showQuestDialog && state.quest != null) {
            QuestDetailDialog(
                questState = state.quest!!,
                onClaim = { viewModel.claimMission(state.quest!!.quest.id) },
                onDismiss = viewModel::closeQuestDialog,
            )
        }
        state.offlineDialog?.let { offline ->
            OfflineEarningsDialog(
                data = offline,
                onCollectNormal = { viewModel.collectOfflineEarnings(doubled = false) },
                onCollectDoubled = { viewModel.collectOfflineEarnings(doubled = true) },
            )
        }
        // Interactive Guided Build Tutorial spotlight above Build modal
        if (state.showBuildSheet && tutorialState.isSpotlightActive) {
            TutorialSpotlightOverlay(
                tutorialState = tutorialState,
                onDismiss = viewModel.tutorialManager::dismiss,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Floating Foreman Max pick-spot guide while placing on tower
        if (!state.showBuildSheet && tutorialState.isPickSpotActive) {
            PickSpotTutorialBanner(
                tutorialState = tutorialState,
                onDismiss = viewModel.tutorialManager::dismiss,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 128.dp),
            )
        }

        if (showConstructionStudio) {
            FloorConstructionOverlay(
                initialCompletedFloors = state.floors.count { !it.isBasement }.coerceAtLeast(3),
                defaultBuildDurationSec = 45f,
                autoStartBuild = true,
                showDebugControls = true,
                onBack = { showConstructionStudio = false },
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (showVipShowcase) {
            VipLimousineOverlay(
                towerLevel = state.level,
                towerIncomePerMin = state.incomePerMin.coerceAtLeast(1200.0),
                onRewardGranted = viewModel::grantVipLimousineReward,
                onBack = { showVipShowcase = false },
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (showDecorPreview) {
            DecorPlacementOverlay(
                onBack = { showDecorPreview = false },
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (showHqScreen) {
            HqScreen(
                hqState = hqState,
                playerGems = state.gems,
                onSelectFilter = viewModel.hqViewModel::selectFilter,
                onTapManagerCard = { mgr -> viewModel.hqViewModel.openManagerDetail(mgr.instanceId) },
                onAssignManager = viewModel.hqViewModel::assignManager,
                onRemoveAssigned = viewModel.hqViewModel::removeAssignedManager,
                onUpgradeManager = { id -> viewModel.hqViewModel.upgradeManagerUsingSpares(id) },
                onAssignTheBest = viewModel.hqViewModel::assignTheBest,
                onOpenBriefcase = { tier ->
                    viewModel.hqViewModel.openBriefcase(
                        tier = tier,
                        availableGems = state.gems,
                        onSpendGems = viewModel::spendGemsForBriefcase,
                    )
                },
                onDismissBriefcaseReveal = viewModel.hqViewModel::dismissBriefcaseReveal,
                onCloseManagerDetail = viewModel.hqViewModel::closeManagerDetail,
                onDismissTutorial = viewModel.hqViewModel::dismissTutorial,
                onBack = { showHqScreen = false },
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Stage 1 Complete Reward Modal unlocking HQ + Starter Managers
        if (hqState.showStage1RewardDialog) {
            StageRewardDialog(
                starterManagers = hqState.stage1StarterDefinitions,
                onCollect = {
                    viewModel.hqViewModel.collectStage1Reward()
                    showHqScreen = true
                },
            )
        }

        // Sequential Celebration Queue (Level-Up & Population Milestones never overlap)
        when (val ev = activeCelebration) {
            is CelebrationEvent.LevelUp -> {
                LevelUpDialog(
                    config = ev.config,
                    onCollect = viewModel::claimLevelUpGems,
                    onCollectDoubled = viewModel::claimLevelUpGems,
                )
            }
            is CelebrationEvent.PopulationMilestone -> {
                PopulationMilestoneDialog(
                    config = ev.config,
                    currentPeople = ev.currentPeople,
                    onDismiss = viewModel.celebrationQueue::dismissCurrent,
                )
            }
            null -> Unit
        }
    }
}

@Composable
private fun PlacementFallbackBanner(
    roomName: String,
    widthSlots: Int,
    onCancel: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(TowerColors.GreenDark.copy(alpha = 0.96f))
            .border(1.5.dp, TowerColors.Green, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = "Đang chọn $roomName ($widthSlots ô) — chạm các ô xanh để đặt",
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.height(1.dp))
        Button(
            onClick = onCancel,
            colors = ButtonDefaults.buttonColors(containerColor = TowerColors.NavyDeep, contentColor = Color.White),
            shape = RoundedCornerShape(8.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            modifier = Modifier.height(48.dp),
        ) {
            Text("CANCEL", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}
