package com.skytower.tycoon.engine.resident

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt
import kotlin.math.sin

private val ShadowColor = Color(0x55000000)
private val EmoteBgColor = Color(0xFFFDFBF7)
private val EmoteBorderColor = Color(0xFF1E293B)
private val EmoteHeartColor = Color(0xFFEF4444)
private val EmoteMusicColor = Color(0xFF3B82F6)
private val EmoteAlertColor = Color(0xFFF59E0B)

/**
 * Allocation-free Jetpack Compose [DrawScope] extension that renders a single resident
 * from their pre-baked 64x48px [spriteSheet] (16x16px frames).
 *
 * Performance notes for 100+ active residents at 60 FPS:
 * - [Offset], [Size], [IntOffset], [IntSize], and [Color] are inline value classes (zero heap allocation).
 * - Uses [FilterQuality.None] for crisp nearest-neighbor pixel art at any zoom/scale factor.
 * - Uses [scale] with `scaleX = -1f` around the sprite center when [facingLeft] is true.
 * - Handles optional bottom-clipping ([bottomClipPx], e.g. 5px in `SKY_POOL`) purely via
 *   source/destination height math—avoiding `saveLayer` or `Path` allocations.
 *
 * @param spriteSheet Baked 64x48px [ImageBitmap].
 * @param footCenterX Horizontal world/canvas position of the resident's feet center.
 * @param footY Vertical world/canvas position of the resident's feet baseline.
 * @param animRow Sprite sheet row index (`0 = idle`, `1 = walk`, `2 = swim`).
 * @param animFrame Sprite sheet column index (`0..3`).
 * @param facingLeft Mirrors sprite horizontally when true.
 * @param pixelScale Art-pixel to screen-pixel multiplier (e.g., `2f` draws 16px sprite as 32px).
 * @param bottomClipPx Number of lower source pixels hidden (e.g., `5` when swimming in Sky Pool).
 * @param emote Optional pixel emote bubble drawn above the head.
 * @param animTimeSec Monotonic clock seconds used for subtle emote bobbing.
 * @param frameWidth Source frame width in pixels (default 16).
 * @param frameHeight Source frame height in pixels (default 16).
 */
fun DrawScope.drawResident(
    spriteSheet: ImageBitmap,
    footCenterX: Float,
    footY: Float,
    animRow: Int,
    animFrame: Int,
    facingLeft: Boolean,
    pixelScale: Float = 1.4f,
    bottomClipPx: Int = 0,
    emote: EmoteType = EmoteType.NONE,
    animTimeSec: Float = 0f,
    frameWidth: Int = 16,
    frameHeight: Int = 16,
) {
    val clippedPx = bottomClipPx.coerceIn(0, frameHeight - 1)
    val visibleSrcH = frameHeight - clippedPx

    val drawW = frameWidth * pixelScale
    val drawH = visibleSrcH * pixelScale
    val left = footCenterX - drawW * 0.5f
    // When swimming (bottom-clipped), sink sprite slightly into the water line rather than floating.
    val top = footY - drawH - (if (clippedPx > 0) 1f * pixelScale else 0f)

    // Subtle ground contact shadow (skipped when submerged in water).
    if (clippedPx == 0) {
        drawRect(
            color = ShadowColor,
            topLeft = Offset(footCenterX - 4f * pixelScale, footY - 1.2f * pixelScale),
            size = Size(8f * pixelScale, 1.8f * pixelScale),
        )
    }

    val srcOffset = IntOffset(animFrame * frameWidth, animRow * frameHeight)
    val srcSize = IntSize(frameWidth, visibleSrcH)
    val dstOffset = IntOffset(left.roundToInt(), top.roundToInt())
    val dstSize = IntSize(drawW.roundToInt(), drawH.roundToInt())

    if (facingLeft) {
        val pivotX = left + drawW * 0.5f
        val pivotY = top + drawH * 0.5f
        scale(scaleX = -1f, scaleY = 1f, pivot = Offset(pivotX, pivotY)) {
            drawImage(
                image = spriteSheet,
                srcOffset = srcOffset,
                srcSize = srcSize,
                dstOffset = dstOffset,
                dstSize = dstSize,
                filterQuality = FilterQuality.None,
            )
        }
    } else {
        drawImage(
            image = spriteSheet,
            srcOffset = srcOffset,
            srcSize = srcSize,
            dstOffset = dstOffset,
            dstSize = dstSize,
            filterQuality = FilterQuality.None,
        )
    }

    if (emote != EmoteType.NONE) {
        drawResidentEmote(
            centerX = footCenterX,
            headTopY = top - 2f * pixelScale,
            pixelScale = pixelScale,
            emote = emote,
            animTimeSec = animTimeSec,
        )
    }
}

/** Convenience overload rendering directly from a [ResidentEntity]. */
fun DrawScope.drawResident(
    resident: ResidentEntity,
    pixelScale: Float = 1.4f,
    animTimeSec: Float = 0f,
    frameWidth: Int = 16,
    frameHeight: Int = 16,
) {
    val sheet = resident.composeSprite ?: return
    drawResident(
        spriteSheet = sheet,
        footCenterX = resident.x,
        footY = resident.y,
        animRow = resident.animRow,
        animFrame = resident.animFrame,
        facingLeft = resident.facingLeft,
        pixelScale = pixelScale,
        bottomClipPx = resident.bottomClipPx,
        emote = resident.emote,
        animTimeSec = animTimeSec,
        frameWidth = frameWidth,
        frameHeight = frameHeight,
    )
}

private fun DrawScope.drawResidentEmote(
    centerX: Float,
    headTopY: Float,
    pixelScale: Float,
    emote: EmoteType,
    animTimeSec: Float,
) {
    val u = pixelScale
    val bob = sin(animTimeSec * 6f) * 1.2f * u
    val bubW = 9f * u
    val bubH = 8f * u
    val bx = centerX - bubW * 0.5f
    val by = headTopY - bubH + bob

    // Crisp pixel speech bubble border + cream fill + downward pointer.
    drawRect(EmoteBorderColor, Offset(bx - u, by - u), Size(bubW + 2f * u, bubH + 2f * u))
    drawRect(EmoteBgColor, Offset(bx, by), Size(bubW, bubH))
    drawRect(EmoteBgColor, Offset(centerX - u, by + bubH), Size(2f * u, 1.5f * u))

    // Pixel glyph inside bubble.
    when (emote) {
        EmoteType.HEART -> {
            drawRect(EmoteHeartColor, Offset(bx + 2f * u, by + 2f * u), Size(2f * u, 2f * u))
            drawRect(EmoteHeartColor, Offset(bx + 5f * u, by + 2f * u), Size(2f * u, 2f * u))
            drawRect(EmoteHeartColor, Offset(bx + 2f * u, by + 3.5f * u), Size(5f * u, 1.5f * u))
            drawRect(EmoteHeartColor, Offset(bx + 3.5f * u, by + 5f * u), Size(2f * u, 1.5f * u))
        }
        EmoteType.MUSIC_NOTE -> {
            drawRect(EmoteMusicColor, Offset(bx + 3f * u, by + 1.5f * u), Size(4f * u, 1.2f * u))
            drawRect(EmoteMusicColor, Offset(bx + 3f * u, by + 2.5f * u), Size(1.2f * u, 3.5f * u))
            drawRect(EmoteMusicColor, Offset(bx + 5.8f * u, by + 2.5f * u), Size(1.2f * u, 3.0f * u))
            drawRect(EmoteMusicColor, Offset(bx + 2f * u, by + 5f * u), Size(2.2f * u, 1.5f * u))
            drawRect(EmoteMusicColor, Offset(bx + 4.8f * u, by + 4.5f * u), Size(2.2f * u, 1.5f * u))
        }
        EmoteType.EXCLAMATION -> {
            drawRect(EmoteAlertColor, Offset(bx + 3.8f * u, by + 1.5f * u), Size(1.5f * u, 3.2f * u))
            drawRect(EmoteAlertColor, Offset(bx + 3.8f * u, by + 5.3f * u), Size(1.5f * u, 1.4f * u))
        }
        EmoteType.NONE -> Unit
    }
}

/**
 * Self-contained Jetpack Compose 60 FPS simulation & rendering surface using [LaunchedEffect]
 * + [withFrameNanos].
 *
 * Notice that [frameTick] is read ONLY inside the [Canvas] draw lambda, so Compose skips
 * recomposition of the Composable tree and exclusively re-runs `onDraw` at display refresh rate.
 */
@Composable
fun ResidentSimulationCanvas(
    aiController: ResidentAiController,
    residents: List<ResidentEntity>,
    destinationPicker: ResidentDestinationPicker,
    modifier: Modifier = Modifier,
    pixelScale: Float = 2f,
    onDrawBackground: (DrawScope.(elevatorCabinY: Float) -> Unit)? = null,
) {
    val frameTick = remember { mutableLongStateOf(0L) }
    val elapsedClock = remember { FloatArray(1) }

    LaunchedEffect(aiController, residents, destinationPicker) {
        var lastNanos = withFrameNanos { it }
        while (true) {
            withFrameNanos { nowNanos ->
                val dt = ((nowNanos - lastNanos) * 1e-9f).coerceIn(0f, 0.05f)
                lastNanos = nowNanos
                elapsedClock[0] += dt
                aiController.update(
                    dt = dt,
                    residents = residents,
                    count = residents.size,
                    destinationPicker = destinationPicker,
                )
                // Triggers Canvas draw invalidation without recomposing parent hierarchy.
                frameTick.longValue = nowNanos
            }
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        // Subscribe this draw phase to frameTick.
        val tick = frameTick.longValue
        if (tick < 0L) return@Canvas

        onDrawBackground?.invoke(this, aiController.elevator.cabinY)

        val t = elapsedClock[0]
        val count = residents.size
        for (i in 0 until count) {
            drawResident(
                resident = residents[i],
                pixelScale = pixelScale,
                animTimeSec = t,
            )
        }
    }
}
