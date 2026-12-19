package com.skytower.tycoon.ui.celebration

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Zero-allocation primitive-array physics pool for pixel-art confetti:
 * colorful squares, zig-zag ribbons, and pixel stars falling with gentle sway & rotation.
 */
private class PixelConfettiPool(val count: Int = 56) {
    val xNorm = FloatArray(count)
    val yNorm = FloatArray(count)
    val fallSpeed = FloatArray(count)
    val swayAmp = FloatArray(count)
    val swayFreq = FloatArray(count)
    val swayPhase = FloatArray(count)
    val angleDeg = FloatArray(count)
    val spinSpeed = FloatArray(count)
    val sizePx = FloatArray(count)
    val colorIndex = IntArray(count)
    /** 0 = pixel square, 1 = zig-zag ribbon, 2 = pixel star */
    val shapeKind = IntArray(count)

    init {
        var seed = 0x51A7_C0FF_EE11L
        fun nextFloat(): Float {
            seed = seed * 6364136223846793005L + 1442695040888963407L
            return (((seed ushr 40) and 0xFFFFFFL).toInt()) / 16777216f
        }
        for (i in 0 until count) {
            xNorm[i] = nextFloat()
            yNorm[i] = nextFloat() * 1.2f - 0.2f
            fallSpeed[i] = 0.085f + nextFloat() * 0.145f
            swayAmp[i] = 0.012f + nextFloat() * 0.024f
            swayFreq[i] = 1.4f + nextFloat() * 2.4f
            swayPhase[i] = nextFloat() * (PI.toFloat() * 2f)
            angleDeg[i] = nextFloat() * 360f
            spinSpeed[i] = (if (i % 2 == 0) 1f else -1f) * (45f + nextFloat() * 120f)
            sizePx[i] = 6f + (i % 4) * 2.5f
            colorIndex[i] = i % PALETTE.size
            shapeKind[i] = i % 3
        }
    }

    fun update(dt: Float) {
        for (i in 0 until count) {
            yNorm[i] += fallSpeed[i] * dt
            swayPhase[i] += swayFreq[i] * dt
            angleDeg[i] = (angleDeg[i] + spinSpeed[i] * dt) % 360f
            if (yNorm[i] > 1.08f) {
                yNorm[i] = -0.06f
            }
        }
    }

    companion object {
        val PALETTE = arrayOf(
            Color(0xFFFACC15), // Gold
            Color(0xFF38BDF8), // Sky cyan
            Color(0xFF4ADE80), // Emerald
            Color(0xFFF472B6), // Pink
            Color(0xFFA855F7), // Purple
            Color(0xFFFB923C), // Orange
            Color(0xFFFEF08A), // Bright cream
        )
    }
}

/**
 * Shared full-screen **Celebration Backdrop**:
 * - Deep midnight-navy radial backdrop (`#0B1026` -> `#1B254B`).
 * - Slowly rotating 12-ray translucent sunburst beams centered behind the main emblem.
 * - Crisp physics-based pixel-art confetti (squares, zig-zag ribbons, pixel stars) with zero per-frame allocations.
 */
@Composable
fun CelebrationBackdrop(
    modifier: Modifier = Modifier,
    sunburstColor: Color = Color(0xFFFACC15),
    sunburstCenterYFraction: Float = 0.27f,
    content: @Composable BoxScope.() -> Unit,
) {
    val confetti = remember { PixelConfettiPool(56) }
    val rayPath = remember { Path() }
    var elapsedSec by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(confetti) {
        var lastNanos = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.08f)
            lastNanos = now
            elapsedSec += dt
            confetti.update(dt)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF1B254B), Color(0xFF0B1026)),
                    radius = 1200f,
                ),
            ),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Read elapsedSec to drive 60 FPS frame invalidation without allocations
            val time = elapsedSec
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * sunburstCenterYFraction
            val maxR = hypot(w, h) * 0.95f

            // 1. Slowly rotating 12-ray translucent sunburst beams
            val rayCount = 12
            val baseAngleRad = time * 0.24f
            val stepRad = (PI * 2.0 / rayCount).toFloat()
            val halfWedge = stepRad * 0.24f

            val beamColor = sunburstColor.copy(alpha = 0.14f)
            for (r in 0 until rayCount) {
                val a0 = baseAngleRad + r * stepRad - halfWedge
                val a1 = baseAngleRad + r * stepRad + halfWedge
                rayPath.reset()
                rayPath.moveTo(cx, cy)
                rayPath.lineTo(cx + cos(a0) * maxR, cy + sin(a0) * maxR)
                rayPath.lineTo(cx + cos(a1) * maxR, cy + sin(a1) * maxR)
                rayPath.close()
                drawPath(path = rayPath, color = beamColor)
            }

            // Soft glowing core behind the emblem
            drawCircle(
                color = sunburstColor.copy(alpha = 0.20f),
                radius = w * 0.28f,
                center = Offset(cx, cy),
            )

            // 2. Zero-allocation physics-based pixel-art confetti
            for (i in 0 until confetti.count) {
                val px = (confetti.xNorm[i] + sin(confetti.swayPhase[i]) * confetti.swayAmp[i]) * w
                val py = confetti.yNorm[i] * h
                val s = confetti.sizePx[i]
                val color = PixelConfettiPool.PALETTE[confetti.colorIndex[i]]

                rotate(degrees = confetti.angleDeg[i], pivot = Offset(px, py)) {
                    when (confetti.shapeKind[i]) {
                        0 -> {
                            // Crisp pixel square
                            drawRect(color, Offset(px - s * 0.5f, py - s * 0.5f), Size(s, s))
                        }
                        1 -> {
                            // Pixel zig-zag ribbon (3 staggered blocks)
                            val b = s * 0.45f
                            drawRect(color, Offset(px - b * 1.5f, py - b), Size(b, b))
                            drawRect(color, Offset(px - b * 0.5f, py), Size(b, b))
                            drawRect(color, Offset(px + b * 0.5f, py - b), Size(b, b))
                        }
                        else -> {
                            // Crisp pixel star (plus cross)
                            val t = s * 0.36f
                            drawRect(color, Offset(px - s * 0.65f, py - t * 0.5f), Size(s * 1.3f, t))
                            drawRect(color, Offset(px - t * 0.5f, py - s * 0.65f), Size(t, s * 1.3f))
                        }
                    }
                }
            }
        }

        content()
    }
}
