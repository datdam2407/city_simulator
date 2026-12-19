package com.skytower.tycoon.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skytower.tycoon.GameUiState
import com.skytower.tycoon.simulation.RoomType
import com.skytower.tycoon.ui.catalog.BuildRoomCard
import com.skytower.tycoon.ui.catalog.CatalogCategory
import com.skytower.tycoon.ui.catalog.CatalogCategoryTopBar
import com.skytower.tycoon.ui.catalog.PixelRoomIconBaker
import com.skytower.tycoon.ui.catalog.RoomCatalog
import com.skytower.tycoon.ui.catalog.RoomCatalogItem
import com.skytower.tycoon.ui.catalog.rememberCatalogCardAmbient
import com.skytower.tycoon.ui.tutorial.TutorialUiState

/**
 * Live game adapter connecting [GameUiState] and [GameConfig.roomTypes] to the upgraded
 * [BuildRoomCollectionModal].
 */
@Composable
fun BuildCatalogSheet(
    state: GameUiState,
    roomTypes: List<RoomType>,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    tutorialState: TutorialUiState? = null,
    onTutorialTargetCardBounds: ((Rect) -> Unit)? = null,
    onTutorialTargetButtonBounds: ((Rect) -> Unit)? = null,
) {
    val targetFloor = state.pendingSlot?.first
    val defaultCategory = when {
        tutorialState?.isSpotlightActive == true -> tutorialState.targetCategory
        targetFloor != null && targetFloor < 0 -> CatalogCategory.SUPPLY
        else -> CatalogCategory.HOME
    }
    val catalogItems = remember(roomTypes) { RoomCatalog.mergedWithConfig(roomTypes) }
    val builtMaxLevels = remember(state.rooms) {
        buildMap<String, Int> {
            for (r in state.rooms) {
                val prev = this[r.type.id] ?: 0
                if (r.level > prev) put(r.type.id, r.level)
            }
        }
    }
    val subtitle = state.pendingSlot?.let { (f, s) ->
        val fLabel = if (f < 0) "B${-f}" else "F${f + 1}"
        "Slot $fLabel · Cell ${s + 1}/13  ·  Builders: ${state.freeBuilders}/${state.maxBuilders}"
    } ?: "13 slots/floor  ·  Builders: ${state.freeBuilders}/${state.maxBuilders}  ·  ${catalogItems.size} rooms"

    BuildRoomCollectionModal(
        rooms = catalogItems,
        coins = state.coins,
        playerLevel = state.level,
        totalPeople = state.population,
        ownedCounts = state.ownedCountsByType,
        builtRoomMaxLevels = builtMaxLevels,
        initialCategory = defaultCategory,
        subtitle = subtitle,
        tutorialTargetRoomId = if (tutorialState?.isSpotlightActive == true) tutorialState.targetRoomId else null,
        onTutorialTargetCardBounds = onTutorialTargetCardBounds,
        onTutorialTargetButtonBounds = onTutorialTargetButtonBounds,
        onBuildRoom = onSelect,
        onDismiss = onDismiss,
        modifier = modifier,
    )
}

/**
 * Drop-in **Build & Room Collection Modal** with:
 * - Pixel-art top navigation bar (`ALL`, `SUPPLY`, `HOME`, `OFFICE`, `FOOD`, `DECOR`)
 * - Smooth directional tab-switching transitions & guided tutorial auto-centering scroll
 * - 2-column room card grid with `FilterQuality.None` icons, idle bobbing & shimmer on unlocked cards
 * - Press-scaled emerald CTA buttons and slate-tinted padlock cards for Level/People/Dependency locks
 */
@Composable
fun BuildRoomCollectionModal(
    rooms: List<RoomCatalogItem> = RoomCatalog.allRooms,
    coins: Double,
    playerLevel: Int,
    totalPeople: Int,
    ownedCounts: Map<String, Int> = emptyMap(),
    builtRoomMaxLevels: Map<String, Int> = emptyMap(),
    initialCategory: CatalogCategory = CatalogCategory.ALL,
    subtitle: String = "${rooms.size} pixel rooms available",
    tutorialTargetRoomId: String? = null,
    onTutorialTargetCardBounds: ((Rect) -> Unit)? = null,
    onTutorialTargetButtonBounds: ((Rect) -> Unit)? = null,
    onBuildRoom: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedCategory by remember(initialCategory) { mutableStateOf(initialCategory) }
    val (bobOffsetDp, shimmerProgress) = rememberCatalogCardAmbient()

    Surface(
        color = Color(0xFA0F172A),
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = 2.dp,
                brush = Brush.verticalGradient(listOf(Color(0xFF475569), Color(0xFF1E293B))),
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
            )
            .testTag("build_catalog_sheet"),
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            // Header: Pixel Title + Subtitle + Tactile Red Square Close Button (48.dp touch target)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "BUILD & ROOMS",
                        fontFamily = PixelFontFamily,
                        color = TowerColors.TextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = subtitle,
                        color = TowerColors.TextMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("build_catalog_close"),
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(Color(0xFF991B1B))
                            .padding(bottom = 3.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(TowerColors.RedAlert)
                                .border(1.5.dp, Color(0xFFFCA5A5), RoundedCornerShape(8.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close Build Modal",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // Top Navigation Bar: ALL | SUPPLY | HOME | OFFICE | FOOD | DECOR
            CatalogCategoryTopBar(
                selectedCategory = selectedCategory,
                onSelectCategory = { selectedCategory = it },
            )

            Spacer(Modifier.height(10.dp))

            // Smooth Directional Tab-Switching Animation + 2-Column Room Card Grid
            AnimatedContent(
                targetState = selectedCategory,
                transitionSpec = {
                    val forward = targetState.ordinal >= initialState.ordinal
                    val slideIn = slideInHorizontally(tween(210)) { width ->
                        if (forward) width / 5 else -width / 5
                    } + fadeIn(tween(180))
                    val slideOut = slideOutHorizontally(tween(170)) { width ->
                        if (forward) -width / 6 else width / 6
                    } + fadeOut(tween(140))
                    slideIn togetherWith slideOut
                },
                label = "catalog_tab_grid_transition",
            ) { category ->
                val filteredRooms = remember(rooms, category) {
                    if (category == CatalogCategory.ALL) rooms
                    else rooms.filter { it.category == category }
                }
                val gridState = rememberLazyGridState()

                // Auto-scroll so the guided tutorial target room card is centered in the 2-column grid
                LaunchedEffect(tutorialTargetRoomId, category, filteredRooms) {
                    if (tutorialTargetRoomId != null) {
                        val idx = filteredRooms.indexOfFirst { it.id == tutorialTargetRoomId }
                        if (idx >= 0) {
                            // Center the row vertically inside the 430.dp grid viewport
                            gridState.animateScrollToItem(index = idx, scrollOffset = -110)
                        }
                    }
                }

                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Fixed(2),
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp),
                    contentPadding = PaddingValues(bottom = 10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(430.dp),
                ) {
                    items(filteredRooms, key = { it.id }) { room ->
                        val lockReason = room.lockReason(
                            playerLevel = playerLevel,
                            totalPeople = totalPeople,
                            builtRoomMaxLevels = builtRoomMaxLevels,
                        )
                        val owned = ownedCounts[room.id] ?: 0
                        val affordable = coins >= room.buildCost
                        val isTutorialTarget = tutorialTargetRoomId == room.id

                        BuildRoomCard(
                            room = room,
                            ownedCount = owned,
                            lockReason = lockReason,
                            affordable = affordable,
                            bobOffsetDp = bobOffsetDp,
                            shimmerProgress = shimmerProgress,
                            onBuildClick = { onBuildRoom(room.id) },
                            onCardBoundsChanged = if (isTutorialTarget) onTutorialTargetCardBounds else null,
                            onCtaBoundsChanged = if (isTutorialTarget) onTutorialTargetButtonBounds else null,
                        )
                    }
                }
            }
        }
    }
}

/** Crisp pixel-art room icon helper shared with [MyRoomsDialog]. */
@Composable
internal fun PixelRoomBadgeArt(
    typeId: String,
    accentHex: String,
    modifier: Modifier = Modifier,
) {
    val bmp = remember(typeId, accentHex) { PixelRoomIconBaker.roomIcon(typeId, accentHex) }
    Image(
        bitmap = bmp,
        contentDescription = null,
        filterQuality = FilterQuality.None,
        contentScale = ContentScale.Fit,
        modifier = modifier,
    )
}
