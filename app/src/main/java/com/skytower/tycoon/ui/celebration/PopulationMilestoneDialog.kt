package com.skytower.tycoon.ui.celebration

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.skytower.tycoon.ui.PixelFontFamily

/**
 * Full-screen celebratory **Population Milestone Modal** (`{milestone} PEOPLE!`):
 * - Shared [CelebrationBackdrop] with violet-gold sunburst rays + zero-allocation pixel confetti.
 * - Large crisp purple pixel-art people cluster icon bouncing into place.
 * - Bold gold title (`20 PEOPLE!`, `50 PEOPLE!`, `65 PEOPLE!`, `100 PEOPLE!`, `115 PEOPLE!`, `150 PEOPLE!`).
 * - `NEXT MILESTONE` pixel progress bar (`#3B82F6` fill on `#111827` track) showing `{currentPeople} / {nextMilestone}`.
 * - `UNLOCKED` green-tinted square pixel decor/buff cards.
 * - Wide beveled emerald-green **`GREAT!`** button.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PopulationMilestoneDialog(
    config: PopulationMilestoneConfig,
    currentPeople: Int,
    onDismiss: () -> Unit,
) {
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }

    val emblemScale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.25f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "pop_milestone_emblem_scale",
    )

    val progressFraction = (currentPeople.toFloat() / config.nextMilestone.coerceAtLeast(1).toFloat())
        .coerceIn(0.06f, 1f)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        CelebrationBackdrop(
            sunburstColor = Color(0xFFC084FC),
            sunburstCenterYFraction = 0.24f,
            modifier = Modifier
                .fillMaxSize()
                .testTag("population_milestone_dialog"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 16.dp)
                    .widthIn(max = 520.dp)
                    .align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Spacer(Modifier.height(16.dp))

                    // Bouncing purple pixel-art people cluster emblem
                    Image(
                        bitmap = CelebrationPixelArt.purplePeopleEmblem,
                        contentDescription = "${config.milestone} People Emblem",
                        filterQuality = FilterQuality.None,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(width = 136.dp, height = 112.dp)
                            .scale(emblemScale),
                    )

                    Spacer(Modifier.height(10.dp))

                    // Bold gold title with dark pixel outline
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "${config.milestone} PEOPLE!",
                            fontFamily = PixelFontFamily,
                            color = Color(0xFF451A03),
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.offset(x = 2.dp, y = 3.dp),
                        )
                        Text(
                            text = "${config.milestone} PEOPLE!",
                            fontFamily = PixelFontFamily,
                            color = Color(0xFFFACC15),
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }

                    Spacer(Modifier.height(8.dp))

                    Text(
                        text = "That many people live and work in your tower",
                        color = Color(0xFFF8FAFC),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                    )

                    Spacer(Modifier.height(18.dp))

                    // NEXT MILESTONE Pixel Progress Bar (#3B82F6 fill on #111827 track)
                    Text(
                        text = "NEXT MILESTONE",
                        fontFamily = PixelFontFamily,
                        color = Color(0xFF94A3B8),
                        fontSize = 10.5.sp,
                        letterSpacing = 1.4.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .height(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF111827))
                            .border(2.dp, Color(0xFF334155), RoundedCornerShape(8.dp))
                            .testTag("population_next_milestone_bar"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progressFraction)
                                .fillMaxHeight()
                                .align(Alignment.CenterStart)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFF3B82F6)),
                        )
                        Text(
                            text = "$currentPeople / ${config.nextMilestone}",
                            fontFamily = PixelFontFamily,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }

                    Spacer(Modifier.height(22.dp))

                    // UNLOCKED Decor/Buff Items (green-tinted square pixel cards)
                    if (config.unlockedDecorItems.isNotEmpty()) {
                        Text(
                            text = "UNLOCKED",
                            fontFamily = PixelFontFamily,
                            color = Color(0xFF94A3B8),
                            fontSize = 11.sp,
                            letterSpacing = 1.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(10.dp))

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            config.unlockedDecorItems.forEach { item ->
                                CelebrationUnlockSquareCard(item = item, greenTint = true)
                            }
                        }
                    }

                    Spacer(Modifier.height(18.dp))
                }

                // Wide beveled emerald-green GREAT! button
                BeveledPixelActionButton(
                    topColor = Color(0xFF22C55E),
                    bottomEdgeColor = Color(0xFF15803D),
                    borderColor = Color(0xFF86EFAC),
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("population_milestone_great_button"),
                ) {
                    Text(
                        text = "GREAT!",
                        fontFamily = PixelFontFamily,
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Black,
                    )
                }
            }
        }
    }
}
