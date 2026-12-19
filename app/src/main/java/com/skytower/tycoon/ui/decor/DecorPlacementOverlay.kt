package com.skytower.tycoon.ui.decor

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Engineering
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skytower.tycoon.engine.decor.BuffCalculator
import com.skytower.tycoon.engine.decor.CandidateSlot
import com.skytower.tycoon.engine.decor.DecorBuffDef
import com.skytower.tycoon.engine.decor.DecorCatalog
import com.skytower.tycoon.engine.decor.PlacedRoom
import com.skytower.tycoon.ui.PixelFontFamily
import com.skytower.tycoon.ui.TowerColors
import com.skytower.tycoon.ui.formatCompactNumber
import com.skytower.tycoon.ui.formatDuration

/**
 * Reusable Bottom Placement Confirmation Bar matching the crisp dark-navy pixel style:
 * - Room name + slot width badge + build duration (`10s`, `2m`, etc.)
 * - Live buff aura count summary (`Buffs 3 neighbors · +10% income`)
 * - `"All builders are busy"` warning in amber when `availableBuilders == 0`
 * - Purple/green beveled `BUILD $ 17.0K` button (disabled/muted if busy or insufficient coins)
 * - Crisp white/slate `X` cancel button (`48.dp` touch target)
 */
@Composable
fun DecorPlacementConfirmationBar(
    decor: DecorBuffDef,
    affectedRoomsCount: Int,
    coins: Double,
    availableBuilders: Int,
    floorLabel: String,
    onConfirmBuild: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val canAfford = coins >= decor.buildCost
    val hasBuilder = availableBuilders > 0
    val enabled = canAfford && hasBuilder

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF0F172A).copy(alpha = 0.96f))
            .border(2.dp, Color(0xFF334155), RoundedCornerShape(14.dp))
            .padding(12.dp)
            .testTag("decor_placement_confirm_bar"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Row 1: Room Name + Slot Badge + Duration
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = decor.name,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black,
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color(0xFF1E293B))
                        .border(1.dp, Color(0xFF64748B), RoundedCornerShape(5.dp))
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                ) {
                    Text(
                        text = "${decor.slotWidth} slot${if (decor.slotWidth > 1) "s" else ""}",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color(0xFF064E3B))
                        .border(1.dp, Color(0xFF4ADE80), RoundedCornerShape(5.dp))
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                ) {
                    Text(
                        text = decor.badgeLabel,
                        color = Color(0xFF86EFAC),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = Color(0xFF94A3B8),
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = formatDuration(decor.buildDurationSec.toDouble()),
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        // Row 2: Status notice ("All builders are busy" in amber, insufficient coins, or buff summary)
        val statusColor = when {
            !hasBuilder -> Color(0xFFF59E0B) // Crisp amber
            !canAfford -> Color(0xFFF87171)
            affectedRoomsCount > 0 -> Color(0xFF4ADE80)
            else -> Color(0xFF94A3B8)
        }
        val statusText = when {
            !hasBuilder -> "All builders are busy"
            !canAfford -> "Need ${formatCompactNumber(decor.buildCost - coins)} more coins · $floorLabel"
            affectedRoomsCount > 0 ->
                "Buffs $affectedRoomsCount neighboring room${if (affectedRoomsCount > 1) "s" else ""} (${decor.badgeLabel}) · $floorLabel"
            else -> "Move near rooms to apply ${decor.badgeLabel} · $floorLabel"
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (!hasBuilder) {
                Icon(
                    imageVector = Icons.Rounded.Engineering,
                    contentDescription = null,
                    tint = Color(0xFFF59E0B),
                    modifier = Modifier.size(14.dp),
                )
            } else if (affectedRoomsCount > 0) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = Color(0xFF4ADE80),
                    modifier = Modifier.size(14.dp),
                )
            }
            Text(
                text = statusText,
                color = statusColor,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.testTag("decor_placement_status_text"),
            )
        }

        // Row 3: Beveled BUILD $ 17.0K button + crisp white/slate X cancel button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val btnTop = if (enabled) Color(0xFF22C55E) else Color(0xFF4C1D95).copy(alpha = 0.45f)
            val btnBottom = if (enabled) Color(0xFF15803D) else Color(0xFF312E81).copy(alpha = 0.55f)
            val btnBorder = if (enabled) Color(0xFF86EFAC) else Color(0xFF475569)

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Brush.verticalGradient(listOf(btnTop, btnBottom)))
                    .border(2.dp, btnBorder, RoundedCornerShape(10.dp))
                    .clickable(enabled = enabled, onClick = onConfirmBuild)
                    .testTag("decor_confirm_build_button"),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = "BUILD  ",
                        fontFamily = PixelFontFamily,
                        color = if (enabled) Color.White else Color(0xFF94A3B8),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Icon(
                        imageVector = Icons.Rounded.MonetizationOn,
                        contentDescription = null,
                        tint = if (enabled) Color(0xFFFACC15) else Color(0xFF94A3B8),
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = formatCompactNumber(decor.buildCost),
                        color = if (enabled) Color.White else Color(0xFF94A3B8),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Black,
                    )
                }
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
                    .border(2.dp, Color(0xFF94A3B8), RoundedCornerShape(10.dp))
                    .testTag("decor_cancel_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Cancel Decor Placement",
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

/**
 * Interactive **Decor Placement & Buff Aura Preview** Compose Canvas overlay.
 *
 * Lets the player switch between Decor rooms (`Green Corner`, `Lounge`, `Atrium Garden`,
 * `Fountain Plaza`, `Art Gallery`, `Sky Garden`, `City Museum`), tap any valid emerald-highlighted
 * empty slot, see all affected neighboring rooms glow (`#4ADE80` 25% + `2px` `#86EFAC` border)
 * with centered floating `+10% income` / `+20% income` pills, and toggle builder availability.
 */
@Composable
fun DecorPlacementOverlay(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val slotsPerFloor = 8
    val floorCount = 4
    val floorIndices = remember { IntArray(floorCount) { it } }

    var rooms by remember {
        mutableStateOf(
            listOf(
                PlacedRoom(1L, "apartment", "Apartment", floorIndex = 0, startSlot = 0, slotWidth = 2),
                PlacedRoom(2L, "coffee_shop", "Coffee Shop", floorIndex = 0, startSlot = 3, slotWidth = 2),
                PlacedRoom(3L, "office", "Office", floorIndex = 0, startSlot = 6, slotWidth = 2),
                PlacedRoom(4L, "studio", "Studio", floorIndex = 1, startSlot = 0, slotWidth = 2),
                PlacedRoom(5L, "burger_bar", "Burger Bar", floorIndex = 1, startSlot = 3, slotWidth = 2),
                PlacedRoom(6L, "boutique", "Boutique", floorIndex = 2, startSlot = 1, slotWidth = 2),
                PlacedRoom(7L, "tech_lab", "Tech Lab", floorIndex = 2, startSlot = 4, slotWidth = 3),
                PlacedRoom(8L, "penthouse", "Penthouse", floorIndex = 3, startSlot = 0, slotWidth = 3),
            ),
        )
    }
    var selectedDecor by remember { mutableStateOf(DecorCatalog.GREEN_CORNER) }
    var availableBuilders by remember { mutableIntStateOf(1) }
    var coins by remember { mutableStateOf(35_000.0) }

    val validSlots = remember(selectedDecor, rooms) {
        BuffCalculator.findValidSlots(floorIndices, slotsPerFloor, selectedDecor.slotWidth, rooms)
    }
    var candidateSlot by remember(selectedDecor, rooms) {
        mutableStateOf(
            validSlots.firstOrNull { it.floorIndex == 1 && it.startSlot == 2 }
                ?: validSlots.firstOrNull(),
        )
    }
    val affectedRooms = remember(candidateSlot, selectedDecor, rooms) {
        val cand = candidateSlot ?: return@remember emptyList()
        BuffCalculator.calculateAffectedRooms(cand, selectedDecor, rooms)
    }

    // Pre-allocated native Paint objects for zero-allocation text pills inside Canvas
    val pillTextPaint = remember {
        android.graphics.Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.WHITE
            textAlign = android.graphics.Paint.Align.CENTER
            isFakeBoldText = true
        }
    }
    val roomLabelPaint = remember {
        android.graphics.Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.WHITE
            textAlign = android.graphics.Paint.Align.CENTER
            isFakeBoldText = true
        }
    }

    val pulse by rememberInfiniteTransition(label = "decor_buff_pulse").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "decor_aura_alpha",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0F172A))
            .testTag("decor_placement_overlay"),
    ) {
        // Tower Grid + Valid Slot Emerald Highlights + Buff Radius Aura Canvas
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(validSlots, selectedDecor) {
                    detectTapGestures { tap ->
                        val gridLeft = size.width * 0.06f
                        val gridW = size.width * 0.88f
                        val slotW = gridW / slotsPerFloor
                        val floorH = (size.height * 0.115f).coerceIn(78f, 130f)
                        val groundY = size.height * 0.68f

                        val tappedFloor = ((groundY - tap.y) / floorH).toInt()
                        val tappedSlot = ((tap.x - gridLeft) / slotW).toInt()
                        if (tappedFloor in 0 until floorCount && tappedSlot in 0 until slotsPerFloor) {
                            // Snap to closest valid slot covering or near tappedSlot on tappedFloor
                            val best = validSlots
                                .filter { it.floorIndex == tappedFloor }
                                .minByOrNull { slot ->
                                    val center = slot.startSlot + (slot.slotWidth - 1) * 0.5f
                                    kotlin.math.abs(center - tappedSlot)
                                }
                            if (best != null) {
                                candidateSlot = best
                            }
                        }
                    }
                },
        ) {
            val gridLeft = size.width * 0.06f
            val gridW = size.width * 0.88f
            val slotW = gridW / slotsPerFloor
            val floorH = (size.height * 0.115f).coerceIn(78f, 130f)
            val groundY = size.height * 0.68f
            val towerTop = groundY - floorCount * floorH

            // Tower outer shell
            drawRect(
                color = Color(0xFF1E293B),
                topLeft = Offset(gridLeft - 8f, towerTop - 10f),
                size = Size(gridW + 16f, floorCount * floorH + 14f),
            )

            // Draw floor slabs & empty bay guides
            for (f in 0 until floorCount) {
                val fTop = groundY - (f + 1) * floorH
                drawRect(
                    color = Color(0xFF273449),
                    topLeft = Offset(gridLeft, fTop + 4f),
                    size = Size(gridW, floorH - 8f),
                )
                drawRect(
                    color = Color(0xFF5E6D7E),
                    topLeft = Offset(gridLeft - 8f, fTop + floorH - 4f),
                    size = Size(gridW + 16f, 5f),
                )
                for (s in 1 until slotsPerFloor) {
                    val x = gridLeft + s * slotW
                    drawLine(
                        color = Color(0x4464748B),
                        start = Offset(x, fTop + 6f),
                        end = Offset(x, fTop + floorH - 5f),
                        strokeWidth = 1.5f,
                    )
                }
            }

            // 1. Highlight all valid empty slots: #22C55E at 30% alpha + crisp #4ADE80 border
            val validFill = Color(0xFF22C55E).copy(alpha = 0.30f)
            val validBorder = Color(0xFF4ADE80)
            for (i in validSlots.indices) {
                val slot = validSlots[i]
                val left = gridLeft + slot.startSlot * slotW + 2f
                val top = groundY - (slot.floorIndex + 1) * floorH + 6f
                val w = slot.slotWidth * slotW - 4f
                val h = floorH - 12f
                drawRect(validFill, Offset(left, top), Size(w, h))
                drawRect(validBorder, Offset(left, top), Size(w, h), style = Stroke(width = 2f))
            }

            // 2. Draw existing placed rooms
            roomLabelPaint.textSize = (floorH * 0.16f).coerceIn(18f, 28f)
            for (i in rooms.indices) {
                val r = rooms[i]
                val left = gridLeft + r.startSlot * slotW + 2f
                val top = groundY - (r.floorIndex + 1) * floorH + 6f
                val w = r.slotWidth * slotW - 4f
                val h = floorH - 12f
                val roomBg = if (r.isDecor) Color(0xFF14532D) else Color(0xFF334155)
                drawRect(roomBg, Offset(left, top), Size(w, h))
                drawRect(Color(0xFF64748B), Offset(left, top), Size(w, h), style = Stroke(width = 1.5f))
                drawContext.canvas.nativeCanvas.drawText(
                    r.name,
                    left + w * 0.5f,
                    top + h * 0.32f,
                    roomLabelPaint,
                )
            }

            // 3. Draw active candidate Decor slot with bright glowing outline
            candidateSlot?.let { cand ->
                val left = gridLeft + cand.startSlot * slotW + 2f
                val top = groundY - (cand.floorIndex + 1) * floorH + 6f
                val w = selectedDecor.slotWidth * slotW - 4f
                val h = floorH - 12f
                drawRect(
                    color = Color(0xFF22C55E).copy(alpha = 0.45f + 0.12f * pulse),
                    topLeft = Offset(left, top),
                    size = Size(w, h),
                )
                drawRect(
                    color = Color(0xFF86EFAC),
                    topLeft = Offset(left, top),
                    size = Size(w, h),
                    style = Stroke(width = 4f),
                )
                drawContext.canvas.nativeCanvas.drawText(
                    selectedDecor.name,
                    left + w * 0.5f,
                    top + h * 0.56f,
                    roomLabelPaint,
                )
            }

            // 4. Overlay EVERY affected neighbor room with #4ADE80 @ 25% + crisp 2px #86EFAC border + floating pill
            val auraFill = Color(0xFF4ADE80).copy(alpha = 0.25f + 0.06f * pulse)
            val auraBorder = Color(0xFF86EFAC)
            val pillBg = Color(0xFF064E3B)
            val pillStroke = Color(0xFF4ADE80)
            val badgeText = selectedDecor.badgeLabel
            pillTextPaint.textSize = (floorH * 0.175f).coerceIn(19f, 28f)
            val textW = pillTextPaint.measureText(badgeText)

            for (i in affectedRooms.indices) {
                val r = affectedRooms[i]
                val left = gridLeft + r.startSlot * slotW + 2f
                val top = groundY - (r.floorIndex + 1) * floorH + 6f
                val w = r.slotWidth * slotW - 4f
                val h = floorH - 12f

                drawRect(auraFill, Offset(left, top), Size(w, h))
                drawRect(auraBorder, Offset(left, top), Size(w, h), style = Stroke(width = 2f))

                // Centered floating dark-green pill reading "+10% income" or "+20% income"
                val pillW = (textW + 22f).coerceAtMost(w - 6f).coerceAtLeast(56f)
                val pillH = (pillTextPaint.textSize + 12f).coerceAtMost(h * 0.52f)
                val pillX = left + (w - pillW) * 0.5f
                val pillY = top + h * 0.58f - pillH * 0.5f
                drawRoundRect(
                    color = pillBg,
                    topLeft = Offset(pillX, pillY),
                    size = Size(pillW, pillH),
                    cornerRadius = CornerRadius(pillH * 0.45f, pillH * 0.45f),
                )
                drawRoundRect(
                    color = pillStroke,
                    topLeft = Offset(pillX, pillY),
                    size = Size(pillW, pillH),
                    cornerRadius = CornerRadius(pillH * 0.45f, pillH * 0.45f),
                    style = Stroke(width = 2f),
                )
                val baseline = pillY + pillH * 0.5f - (pillTextPaint.descent() + pillTextPaint.ascent()) * 0.5f
                drawContext.canvas.nativeCanvas.drawText(
                    badgeText,
                    pillX + pillW * 0.5f,
                    baseline,
                    pillTextPaint,
                )
            }
        }

        // Top Bar + Decor Selector Strip
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .align(Alignment.TopCenter),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("decor_overlay_back_button"),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(TowerColors.NavyElevated)
                                .border(1.5.dp, TowerColors.NavyBorder, RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back to Tower",
                                tint = Color.White,
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "DECOR BUFF PREVIEW",
                            fontFamily = PixelFontFamily,
                            color = Color(0xFF4ADE80),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Tap any green slot to preview neighbor aura",
                            color = Color(0xFFCBD5E1),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                // Builder availability toggle for quick UX testing ("All builders are busy")
                Button(
                    onClick = { availableBuilders = if (availableBuilders > 0) 0 else 1 },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (availableBuilders > 0) Color(0xFF1E293B) else Color(0xFF78350F),
                        contentColor = Color.White,
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("decor_toggle_builder_button"),
                ) {
                    Text(
                        text = if (availableBuilders > 0) "Builders: 1" else "Builders: 0",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }

            // Horizontal selector for all Decor rooms (Green Corner -> City Museum)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                DecorCatalog.all.forEach { decor ->
                    val isSelected = decor.id == selectedDecor.id
                    Box(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSelected) Color(0xFF064E3B) else Color(0xFF1E293B))
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) Color(0xFF4ADE80) else Color(0xFF334155),
                                shape = RoundedCornerShape(10.dp),
                            )
                            .clickable { selectedDecor = decor }
                            .padding(horizontal = 12.dp)
                            .testTag("decor_chip_${decor.id}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "${decor.name} (+${decor.buffPercent}%)",
                            color = if (isSelected) Color(0xFF86EFAC) else Color(0xFFE2E8F0),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        // Bottom Floating Placement Confirmation Bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 12.dp),
        ) {
            val cand = candidateSlot
            DecorPlacementConfirmationBar(
                decor = selectedDecor,
                affectedRoomsCount = affectedRooms.size,
                coins = coins,
                availableBuilders = availableBuilders,
                floorLabel = cand?.let { "Floor ${it.floorIndex + 1} · Slot ${it.startSlot + 1}" } ?: "No valid slot",
                onConfirmBuild = {
                    val slot = candidateSlot ?: return@DecorPlacementConfirmationBar
                    if (availableBuilders > 0 && coins >= selectedDecor.buildCost) {
                        coins -= selectedDecor.buildCost
                        val nextId = (rooms.maxOfOrNull { it.id } ?: 0L) + 1L
                        rooms = rooms + PlacedRoom(
                            id = nextId,
                            typeId = selectedDecor.id,
                            name = selectedDecor.name,
                            floorIndex = slot.floorIndex,
                            startSlot = slot.startSlot,
                            slotWidth = selectedDecor.slotWidth,
                            isIncomeBearing = false,
                            isDecor = true,
                        )
                    }
                },
                onCancel = onBack,
            )
        }
    }
}
