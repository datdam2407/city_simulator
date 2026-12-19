package com.skytower.tycoon.engine.vip

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Crisp pixel-art sprite baker & zero-allocation renderer for the **Black Limousine** (`64x18`),
 * procedurally styled **VIP Guests** (`12x16`), floating animated **golden gift/coin badge** with
 * circular radial countdown ring during `VIP_STAYING`, and rising `+$XX.XK!` reward particle bursts.
 */
class VipPixelRenderer {

    private val limoBitmaps = arrayOf(
        bakeLimousineBitmap(wheelFrame = 0, doorOpen = false),
        bakeLimousineBitmap(wheelFrame = 1, doorOpen = false),
        bakeLimousineBitmap(wheelFrame = 0, doorOpen = true),
        bakeLimousineBitmap(wheelFrame = 1, doorOpen = true),
    )
    private val limoComposeBitmaps: Array<ImageBitmap> = Array(4) { limoBitmaps[it].asImageBitmap() }

    private var cachedVipSeed: Long = Long.MIN_VALUE
    private var vipFrame0Bmp: Bitmap? = null
    private var vipFrame1Bmp: Bitmap? = null
    private var vipFrame0Img: ImageBitmap? = null
    private var vipFrame1Img: ImageBitmap? = null

    // Pre-allocated Android / nativeCanvas helper objects (zero allocation inside onDraw!)
    private val srcRect = Rect()
    private val dstRect = RectF()
    private val ringRect = RectF()
    private val spritePaint = Paint().apply {
        isAntiAlias = false
        isFilterBitmap = false
    }
    private val glowPaint = Paint().apply {
        isAntiAlias = false
        style = Paint.Style.FILL
    }
    private val emotePaint = Paint().apply {
        isAntiAlias = false
        style = Paint.Style.FILL
    }
    private val ringStrokePaint = Paint().apply {
        isAntiAlias = true
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val burstTextStrokePaint = Paint().apply {
        isAntiAlias = true
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
        style = Paint.Style.STROKE
        strokeWidth = 5f
        color = 0xFF0B1026.toInt()
    }
    private val burstTextFillPaint = Paint().apply {
        isAntiAlias = true
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
        style = Paint.Style.FILL
    }

    private fun ensureVipCached(profile: VipGuestProfile) {
        if (cachedVipSeed == profile.seed && vipFrame0Bmp != null && vipFrame1Bmp != null) return
        cachedVipSeed = profile.seed
        val f0 = bakeVipBitmap(profile, walkFrame = 0)
        val f1 = bakeVipBitmap(profile, walkFrame = 1)
        vipFrame0Bmp = f0
        vipFrame1Bmp = f1
        vipFrame0Img = f0.asImageBitmap()
        vipFrame1Img = f1.asImageBitmap()
    }

    /**
     * Zero-allocation Jetpack Compose [DrawScope] renderer (`FilterQuality.None`).
     */
    fun drawOnComposeCanvas(
        scope: DrawScope,
        controller: VipSystemController,
        canvasWidth: Float,
        streetY: Float,
        floorHeight: Float,
        pixelScale: Float,
        elapsedAnimSec: Float,
    ) {
        val limoW = LIMO_W * pixelScale
        val limoH = LIMO_H * pixelScale

        // 1. Sleek Black Limousine on street curb
        if (controller.isCarVisible) {
            val carCenterX = controller.carXNorm * canvasWidth
            val carLeft = carCenterX - limoW * 0.5f
            val carTop = streetY - limoH

            if (controller.headlightIntensity > 0.05f) {
                val beamLen = limoW * 0.52f
                val beamH = limoH * 0.55f
                val beamAlpha = (controller.headlightIntensity * 0.28f).coerceIn(0f, 0.32f)
                scope.drawRect(
                    color = Color(0xFFFEF08A).copy(alpha = beamAlpha),
                    topLeft = Offset(carLeft - beamLen * 0.85f, carTop + limoH * 0.36f),
                    size = Size(beamLen * 0.88f, beamH),
                )
            }

            scope.drawRect(
                color = Color(0x66020617),
                topLeft = Offset(carLeft + pixelScale * 3f, streetY - pixelScale * 1.5f),
                size = Size(limoW - pixelScale * 6f, pixelScale * 2.5f),
            )

            val wheelFrame = if (((controller.wheelRotationRad * 2f).toInt() and 1) == 1) 1 else 0
            val doorIdx = if (controller.doorOpenProgress > 0.35f) 2 else 0
            val img = limoComposeBitmaps[doorIdx + wheelFrame]

            scope.drawImage(
                image = img,
                dstOffset = IntOffset(carLeft.roundToInt(), carTop.roundToInt()),
                dstSize = IntSize(limoW.roundToInt().coerceAtLeast(1), limoH.roundToInt().coerceAtLeast(1)),
                filterQuality = FilterQuality.None,
            )
        }

        // 2. Active VIP Guest + animated golden gift/coin tappable badge + radial progress ring
        val profile = controller.activeProfile
        if (controller.isVipVisible && profile != null) {
            ensureVipCached(profile)
            val frameImg = if (controller.isVipWalking && ((controller.vipWalkPhase * 1.2f).toInt() and 1) == 1) {
                vipFrame1Img
            } else {
                vipFrame0Img
            }
            if (frameImg != null) {
                val vipW = VIP_W * pixelScale
                val vipH = VIP_H * pixelScale
                val floorBaseY = streetY - controller.vipFloorIndex * floorHeight
                val cx = controller.vipXNorm * canvasWidth
                val left = cx - vipW * 0.5f
                val top = floorBaseY - vipH - controller.vipBobOffset * pixelScale

                // Soft glowing tappable aura ring while in VIP_STAYING & unclaimed
                if (controller.isVipTappable) {
                    val pulse = 0.22f + 0.18f * sin(elapsedAnimSec * 5.2f)
                    scope.drawCircle(
                        color = Color(0xFFFACC15).copy(alpha = pulse),
                        radius = vipW * 0.78f,
                        center = Offset(cx, top + vipH * 0.52f),
                    )
                }

                scope.drawImage(
                    image = frameImg,
                    dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                    dstSize = IntSize(vipW.roundToInt().coerceAtLeast(1), vipH.roundToInt().coerceAtLeast(1)),
                    filterQuality = FilterQuality.None,
                )

                // Floating golden gift/coin badge + tiny circular radial progress ring during VIP_STAYING
                if (controller.isVipTappable) {
                    val bounce = sin(elapsedAnimSec * 5.2f) * pixelScale * 1.7f
                    drawTappableGiftBadgeCompose(
                        scope = scope,
                        cx = cx,
                        cy = top - pixelScale * 6.5f + bounce,
                        px = pixelScale,
                        stayProgress = controller.stayProgress,
                        isGemGift = profile.rewardKind == VipRewardKind.GEMS_PLUS_2,
                    )
                } else {
                    // Subtle small gold crown while walking to/from limousine
                    val crownBob = sin(elapsedAnimSec * 4.2f) * pixelScale * 1.1f
                    drawFloatingCrownCompose(
                        scope = scope,
                        cx = cx,
                        cy = top - pixelScale * 3.2f + crownBob,
                        px = pixelScale,
                        accentColor = Color(profile.badgeColorArgb),
                    )
                }
            }
        }

        // 3. Zero-allocation coin/gem/sparkle particle bursts
        for (i in 0 until VipSystemController.MAX_EMOTES) {
            if (!controller.emoteActive[i]) continue
            val progress = (controller.emoteLifeSec[i] / controller.emoteMaxLifeSec[i]).coerceIn(0f, 1f)
            val alpha = (1f - progress * progress).coerceIn(0f, 1f)
            val ex = controller.emoteXNorm[i] * canvasWidth + controller.emoteOffsetXPx[i] * (pixelScale * 0.42f)
            val ey = (streetY - controller.emoteFloorIndex[i] * floorHeight) -
                VIP_H * pixelScale * 0.85f + controller.emoteOffsetYPx[i] * (pixelScale * 0.42f)

            when (controller.emoteKind[i]) {
                VipSystemController.EMOTE_COIN -> {
                    scope.drawRect(
                        color = Color(0xFFFACC15).copy(alpha = alpha),
                        topLeft = Offset(ex - pixelScale * 2f, ey - pixelScale * 2f),
                        size = Size(pixelScale * 4f, pixelScale * 4f),
                    )
                    scope.drawRect(
                        color = Color(0xFFFEF08A).copy(alpha = alpha),
                        topLeft = Offset(ex - pixelScale, ey - pixelScale),
                        size = Size(pixelScale * 2f, pixelScale * 2f),
                    )
                }
                VipSystemController.EMOTE_GEM -> {
                    scope.drawRect(
                        color = Color(0xFF22C55E).copy(alpha = alpha),
                        topLeft = Offset(ex - pixelScale * 2f, ey - pixelScale * 1.5f),
                        size = Size(pixelScale * 4f, pixelScale * 3f),
                    )
                    scope.drawRect(
                        color = Color(0xFF86EFAC).copy(alpha = alpha),
                        topLeft = Offset(ex - pixelScale, ey - pixelScale * 2.5f),
                        size = Size(pixelScale * 2f, pixelScale * 5f),
                    )
                }
                VipSystemController.EMOTE_HEART -> {
                    val c = Color(0xFFFB7185).copy(alpha = alpha)
                    scope.drawRect(c, Offset(ex - pixelScale * 2.5f, ey - pixelScale * 1.5f), Size(pixelScale * 2f, pixelScale * 2f))
                    scope.drawRect(c, Offset(ex + pixelScale * 0.5f, ey - pixelScale * 1.5f), Size(pixelScale * 2f, pixelScale * 2f))
                    scope.drawRect(c, Offset(ex - pixelScale * 1.5f, ey), Size(pixelScale * 3f, pixelScale * 2f))
                }
                else -> {
                    val c = Color(0xFFFEF08A).copy(alpha = alpha)
                    scope.drawRect(c, Offset(ex - pixelScale * 2.2f, ey - pixelScale * 0.6f), Size(pixelScale * 4.4f, pixelScale * 1.2f))
                    scope.drawRect(c, Offset(ex - pixelScale * 0.6f, ey - pixelScale * 2.2f), Size(pixelScale * 1.2f, pixelScale * 4.4f))
                }
            }
        }

        // 4. Floating rising reward burst text ("+$12.0K!" or "+2 GEMS!")
        if (controller.burstTextActive && controller.burstTextLabel.isNotEmpty()) {
            val t = (controller.burstTextLifeSec / controller.burstTextMaxLifeSec).coerceIn(0f, 1f)
            val alphaInt = ((1f - t * t) * 255f).toInt().coerceIn(0, 255)
            val tx = controller.burstTextXNorm * canvasWidth
            val ty = (streetY - controller.burstTextFloorIndex * floorHeight) -
                VIP_H * pixelScale * 1.45f - controller.burstTextRisePx * (pixelScale * 0.5f)
            val textSizePx = (pixelScale * 6.8f).coerceIn(22f, 44f)
            burstTextStrokePaint.textSize = textSizePx
            burstTextStrokePaint.alpha = alphaInt
            burstTextFillPaint.textSize = textSizePx
            burstTextFillPaint.color = if (controller.burstTextIsGems) 0xFF4ADE80.toInt() else 0xFFFACC15.toInt()
            burstTextFillPaint.alpha = alphaInt

            val nc = scope.drawContext.canvas.nativeCanvas
            nc.drawText(controller.burstTextLabel, tx, ty, burstTextStrokePaint)
            nc.drawText(controller.burstTextLabel, tx, ty, burstTextFillPaint)
        }
    }

    /**
     * Draws the Black Limousine, VIP Guest, floating gift/coin badge with radial progress ring,
     * and reward particle bursts directly inside the live Android SurfaceView (`TowerRenderer`).
     */
    fun drawOnAndroidCanvas(
        canvas: android.graphics.Canvas,
        controller: VipSystemController,
        towerLeftPx: Float,
        towerWidthPx: Float,
        streetYPx: Float,
        floorHeightPx: Float,
        elapsedSec: Float,
    ) {
        val px = (floorHeightPx / 34f).coerceIn(1.8f, 6f)
        val worldSpan = towerWidthPx * 1.48f
        val worldOriginX = towerLeftPx - towerWidthPx * 0.08f

        if (controller.isCarVisible) {
            val limoW = LIMO_W * px
            val limoH = LIMO_H * px
            val carCenterX = worldOriginX + controller.carXNorm * worldSpan
            val carLeft = carCenterX - limoW * 0.5f
            val carTop = streetYPx - limoH

            if (controller.headlightIntensity > 0.05f) {
                glowPaint.color = android.graphics.Color.argb(
                    (controller.headlightIntensity * 72f).toInt().coerceIn(0, 90),
                    254, 240, 138,
                )
                canvas.drawRect(
                    carLeft - limoW * 0.42f,
                    carTop + limoH * 0.35f,
                    carLeft + px * 2f,
                    carTop + limoH * 0.85f,
                    glowPaint,
                )
            }

            val wheelFrame = if (((controller.wheelRotationRad * 2f).toInt() and 1) == 1) 1 else 0
            val doorIdx = if (controller.doorOpenProgress > 0.35f) 2 else 0
            val bmp = limoBitmaps[doorIdx + wheelFrame]
            srcRect.set(0, 0, bmp.width, bmp.height)
            dstRect.set(carLeft, carTop, carLeft + limoW, carTop + limoH)
            canvas.drawBitmap(bmp, srcRect, dstRect, spritePaint)
        }

        val profile = controller.activeProfile
        if (controller.isVipVisible && profile != null) {
            ensureVipCached(profile)
            val bmp = if (controller.isVipWalking && ((controller.vipWalkPhase * 1.2f).toInt() and 1) == 1) {
                vipFrame1Bmp
            } else {
                vipFrame0Bmp
            }
            if (bmp != null) {
                val vipW = VIP_W * px
                val vipH = VIP_H * px
                val floorBaseY = streetYPx - controller.vipFloorIndex * floorHeightPx
                val cx = worldOriginX + controller.vipXNorm * worldSpan
                val left = cx - vipW * 0.5f
                val top = floorBaseY - vipH - controller.vipBobOffset * px

                srcRect.set(0, 0, bmp.width, bmp.height)
                dstRect.set(left, top, left + vipW, top + vipH)
                canvas.drawBitmap(bmp, srcRect, dstRect, spritePaint)

                // Floating golden gift/coin badge + tiny radial progress ring while tappable!
                if (controller.isVipTappable) {
                    val bounce = sin(elapsedSec * 5.2f) * px * 1.5f
                    val by = top - px * 6.5f + bounce
                    val r = px * 4.5f

                    // Dark navy circular pill
                    emotePaint.color = 0xE60F172A.toInt()
                    canvas.drawCircle(cx, by, r, emotePaint)

                    // Circular radial progress ring showing remaining 120s stay time
                    ringRect.set(cx - r, by - r, cx + r, by + r)
                    ringStrokePaint.strokeWidth = px * 0.9f
                    ringStrokePaint.color = 0x44FFFFFF
                    canvas.drawOval(ringRect, ringStrokePaint)
                    ringStrokePaint.color = if (profile.rewardKind == VipRewardKind.GEMS_PLUS_2) {
                        0xFF4ADE80.toInt()
                    } else {
                        0xFFFACC15.toInt()
                    }
                    canvas.drawArc(ringRect, -90f, controller.stayProgress * 360f, false, ringStrokePaint)

                    // Inner crisp pixel coin / gift icon
                    emotePaint.color = if (profile.rewardKind == VipRewardKind.GEMS_PLUS_2) {
                        0xFF22C55E.toInt()
                    } else {
                        0xFFFACC15.toInt()
                    }
                    canvas.drawRect(cx - px * 2.2f, by - px * 2.2f, cx + px * 2.2f, by + px * 2.2f, emotePaint)
                    emotePaint.color = 0xFFFEF08A.toInt()
                    canvas.drawRect(cx - px * 0.8f, by - px * 2.2f, cx + px * 0.8f, by + px * 2.2f, emotePaint)
                }
            }
        }

        // Floating reward burst text in live SurfaceView
        if (controller.burstTextActive && controller.burstTextLabel.isNotEmpty()) {
            val t = (controller.burstTextLifeSec / controller.burstTextMaxLifeSec).coerceIn(0f, 1f)
            val alphaInt = ((1f - t * t) * 255f).toInt().coerceIn(0, 255)
            val tx = worldOriginX + controller.burstTextXNorm * worldSpan
            val ty = (streetYPx - controller.burstTextFloorIndex * floorHeightPx) -
                VIP_H * px * 1.5f - controller.burstTextRisePx * 0.45f
            burstTextStrokePaint.textSize = (px * 5.2f).coerceIn(8f, 18f)
            burstTextStrokePaint.strokeWidth = 2.4f
            burstTextStrokePaint.alpha = alphaInt
            burstTextFillPaint.textSize = burstTextStrokePaint.textSize
            burstTextFillPaint.color = if (controller.burstTextIsGems) 0xFF4ADE80.toInt() else 0xFFFACC15.toInt()
            burstTextFillPaint.alpha = alphaInt
            canvas.drawText(controller.burstTextLabel, tx, ty, burstTextStrokePaint)
            canvas.drawText(controller.burstTextLabel, tx, ty, burstTextFillPaint)
        }
    }

    private fun drawTappableGiftBadgeCompose(
        scope: DrawScope,
        cx: Float,
        cy: Float,
        px: Float,
        stayProgress: Float,
        isGemGift: Boolean,
    ) {
        val radius = px * 5.0f
        // Soft golden outer halo
        scope.drawCircle(
            color = (if (isGemGift) Color(0xFF4ADE80) else Color(0xFFFACC15)).copy(alpha = 0.25f),
            radius = radius * 1.38f,
            center = Offset(cx, cy),
        )
        // Dark badge core
        scope.drawCircle(
            color = Color(0xF00F172A),
            radius = radius,
            center = Offset(cx, cy),
        )
        // Track ring
        scope.drawCircle(
            color = Color(0x44CBD5E1),
            radius = radius,
            center = Offset(cx, cy),
            style = Stroke(width = px * 0.9f),
        )
        // Active radial progress arc showing 120s remaining time
        scope.drawArc(
            color = if (isGemGift) Color(0xFF4ADE80) else Color(0xFFFACC15),
            startAngle = -90f,
            sweepAngle = 360f * stayProgress.coerceIn(0f, 1f),
            useCenter = false,
            topLeft = Offset(cx - radius, cy - radius),
            size = Size(radius * 2f, radius * 2f),
            style = Stroke(width = px * 1.0f, cap = StrokeCap.Round),
        )
        // Pixel gift box / coin icon inside
        if (isGemGift) {
            scope.drawRect(Color(0xFF22C55E), Offset(cx - px * 2.2f, cy - px * 1.4f), Size(px * 4.4f, px * 2.8f))
            scope.drawRect(Color(0xFF86EFAC), Offset(cx - px * 1.2f, cy - px * 2.6f), Size(px * 2.4f, px * 5.2f))
            scope.drawRect(Color(0xFFFFFFFF), Offset(cx - px * 0.6f, cy - px * 1.6f), Size(px * 1.2f, px * 1.2f))
        } else {
            // Golden pixel gift box with ribbon bow
            scope.drawRect(Color(0xFFF59E0B), Offset(cx - px * 2.4f, cy - px * 1.4f), Size(px * 4.8f, px * 3.6f))
            scope.drawRect(Color(0xFFFACC15), Offset(cx - px * 2.8f, cy - px * 2.2f), Size(px * 5.6f, px * 1.3f))
            // Vertical crimson/white gift ribbon
            scope.drawRect(Color(0xFFFEF08A), Offset(cx - px * 0.6f, cy - px * 2.8f), Size(px * 1.2f, px * 5.0f))
            scope.drawRect(Color(0xFFFB7185), Offset(cx - px * 1.8f, cy - px * 3.1f), Size(px * 1.2f, px * 1.0f))
            scope.drawRect(Color(0xFFFB7185), Offset(cx + px * 0.6f, cy - px * 3.1f), Size(px * 1.2f, px * 1.0f))
        }
    }

    private fun drawFloatingCrownCompose(
        scope: DrawScope,
        cx: Float,
        cy: Float,
        px: Float,
        accentColor: Color,
    ) {
        val gold = Color(0xFFFACC15)
        val shine = Color(0xFFFEF08A)
        scope.drawRect(gold, Offset(cx - px * 2.5f, cy), Size(px * 5f, px * 2f))
        scope.drawRect(gold, Offset(cx - px * 2.5f, cy - px * 1.5f), Size(px * 1.2f, px * 1.5f))
        scope.drawRect(shine, Offset(cx - px * 0.6f, cy - px * 2.2f), Size(px * 1.2f, px * 2.2f))
        scope.drawRect(gold, Offset(cx + px * 1.3f, cy - px * 1.5f), Size(px * 1.2f, px * 1.5f))
        scope.drawRect(accentColor, Offset(cx - px * 0.5f, cy + px * 0.4f), Size(px, px))
    }

    companion object {
        const val LIMO_W = 64
        const val LIMO_H = 18
        const val VIP_W = 12
        const val VIP_H = 16

        fun bakeLimousineBitmap(wheelFrame: Int, doorOpen: Boolean): Bitmap {
            val bmp = Bitmap.createBitmap(LIMO_W, LIMO_H, Bitmap.Config.ARGB_8888)
            fun px(x: Int, y: Int, c: Int) {
                if (x in 0 until LIMO_W && y in 0 until LIMO_H) bmp.setPixel(x, y, c)
            }
            fun rect(x: Int, y: Int, w: Int, h: Int, c: Int) {
                for (yy in y until y + h) for (xx in x until x + w) px(xx, yy, c)
            }

            val outline = 0xFF090D16.toInt()
            val bodyDark = 0xFF131A2B.toInt()
            val bodyMid = 0xFF1F2A40.toInt()
            val roofHighlight = 0xFF334155.toInt()
            val whiteTrim = 0xFFF8FAFC.toInt()
            val silverTrim = 0xFFCBD5E1.toInt()
            val windowTint = 0xFF0F172A.toInt()
            val windowGlint = 0xFF38BDF8.toInt()
            val headlight = 0xFFFEF08A.toInt()
            val taillight = 0xFFEF4444.toInt()
            val goldEmblem = 0xFFFACC15.toInt()
            val tire = 0xFF0B0F19.toInt()
            val rim = 0xFFE2E8F0.toInt()
            val rimDark = 0xFF64748B.toInt()

            rect(14, 2, 41, 1, outline)
            rect(12, 3, 45, 5, bodyDark)
            rect(14, 3, 41, 1, roofHighlight)

            rect(3, 8, 58, 6, bodyDark)
            rect(2, 9, 60, 4, bodyMid)
            rect(2, 13, 60, 2, outline)
            rect(4, 7, 10, 2, bodyMid)
            rect(5, 7, 7, 1, roofHighlight)

            rect(4, 11, 56, 1, whiteTrim)
            rect(5, 12, 54, 1, silverTrim)

            rect(13, 4, 7, 4, windowTint)
            px(14, 5, windowGlint); px(15, 4, windowGlint)
            rect(22, 4, 10, 4, windowTint)
            px(24, 5, windowGlint); px(25, 4, windowGlint)
            rect(34, 4, 10, 4, windowTint)
            px(36, 5, windowGlint); px(37, 4, windowGlint)
            rect(46, 4, 9, 4, windowTint)
            px(48, 5, windowGlint); px(49, 4, windowGlint)

            px(21, 9, silverTrim); px(33, 9, silverTrim); px(45, 9, silverTrim)
            px(4, 6, goldEmblem)

            if (doorOpen) {
                rect(24, 4, 9, 9, 0xFF1E293B.toInt())
                rect(25, 5, 7, 7, 0xFFFDE68A.toInt())
                rect(25, 10, 7, 2, 0xFF991B1B.toInt())
                rect(33, 4, 2, 9, whiteTrim)
            }

            rect(1, 9, 2, 2, headlight)
            px(3, 9, 0xFFFFFFFF.toInt())
            rect(61, 9, 2, 2, taillight)
            rect(1, 12, 3, 1, silverTrim)
            rect(60, 12, 3, 1, silverTrim)

            drawWheel(bmp, cx = 12, cy = 14, frame = wheelFrame, tire = tire, rim = rim, rimDark = rimDark)
            drawWheel(bmp, cx = 51, cy = 14, frame = wheelFrame, tire = tire, rim = rim, rimDark = rimDark)
            return bmp
        }

        private fun drawWheel(
            bmp: Bitmap,
            cx: Int,
            cy: Int,
            frame: Int,
            tire: Int,
            rim: Int,
            rimDark: Int,
        ) {
            for (dy in -3..3) {
                for (dx in -3..3) {
                    val dist2 = dx * dx + dy * dy
                    val x = cx + dx
                    val y = cy + dy
                    if (x !in 0 until LIMO_W || y !in 0 until LIMO_H) continue
                    when {
                        dist2 <= 2 -> bmp.setPixel(x, y, rim)
                        dist2 <= 5 -> {
                            val spoke = if (frame == 0) (dx == 0 || dy == 0) else (dx == dy || dx == -dy)
                            bmp.setPixel(x, y, if (spoke) rim else rimDark)
                        }
                        dist2 <= 10 -> bmp.setPixel(x, y, tire)
                    }
                }
            }
        }

        fun bakeVipBitmap(profile: VipGuestProfile, walkFrame: Int): Bitmap {
            val bmp = Bitmap.createBitmap(VIP_W, VIP_H, Bitmap.Config.ARGB_8888)
            fun px(x: Int, y: Int, c: Int) {
                if (x in 0 until VIP_W && y in 0 until VIP_H) bmp.setPixel(x, y, c)
            }
            fun rect(x: Int, y: Int, w: Int, h: Int, c: Int) {
                for (yy in y until y + h) for (xx in x until x + w) px(xx, yy, c)
            }

            val outline = 0xFF0F172A.toInt()
            val skin = profile.skinToneArgb
            val hair = profile.hairColorArgb
            val suit = profile.suitStyle

            rect(3, 3, 6, 5, skin)
            px(4, 5, outline)
            px(7, 5, outline)

            when (profile.hairStyle) {
                VipHairStyle.SLICK_BACK -> {
                    rect(3, 2, 6, 2, hair)
                    px(8, 3, hair)
                }
                VipHairStyle.SIDE_PART -> {
                    rect(3, 2, 6, 2, hair)
                    px(3, 4, hair)
                    px(4, 3, hair)
                }
                VipHairStyle.POMPADOUR -> {
                    rect(2, 1, 7, 2, hair)
                    rect(3, 3, 2, 1, hair)
                }
                VipHairStyle.BOB_CUT -> {
                    rect(2, 2, 8, 2, hair)
                    rect(2, 4, 1, 4, hair)
                    rect(9, 4, 1, 4, hair)
                }
                VipHairStyle.HIGH_BUN -> {
                    rect(4, 0, 4, 2, hair)
                    rect(3, 2, 6, 2, hair)
                }
                VipHairStyle.CURLY_CROWN -> {
                    rect(2, 1, 8, 3, hair)
                    px(2, 4, hair)
                    px(9, 4, hair)
                }
            }

            when (profile.accessory) {
                VipAccessory.SUNGLASSES -> {
                    rect(3, 5, 6, 1, 0xFF090D16.toInt())
                    px(4, 5, 0xFF38BDF8.toInt())
                    px(7, 5, 0xFF38BDF8.toInt())
                }
                VipAccessory.GOLD_SHADES -> {
                    rect(3, 5, 6, 1, 0xFFB45309.toInt())
                    px(4, 5, 0xFFFACC15.toInt())
                    px(7, 5, 0xFFFACC15.toInt())
                }
                VipAccessory.SILK_SCARF -> {
                    rect(3, 8, 6, 1, 0xFFE11D48.toInt())
                    px(7, 9, 0xFFFB7185.toInt())
                }
                VipAccessory.PEARL_CHAIN -> {
                    px(4, 8, 0xFFF8FAFC.toInt())
                    px(6, 8, 0xFFF8FAFC.toInt())
                    px(7, 8, 0xFFF8FAFC.toInt())
                }
                VipAccessory.NONE -> Unit
            }

            rect(2, 8, 8, 5, suit.jacketArgb)
            rect(2, 8, 1, 4, suit.jacketHighlightArgb)
            rect(9, 8, 1, 4, suit.jacketShadowArgb)
            rect(5, 8, 2, 3, suit.accentArgb)
            px(2, 12, skin)
            px(9, 12, skin)

            if (walkFrame == 0) {
                rect(3, 13, 2, 2, suit.pantsArgb)
                rect(7, 13, 2, 2, suit.pantsArgb)
                rect(3, 15, 2, 1, outline)
                rect(7, 15, 2, 1, outline)
            } else {
                rect(2, 13, 2, 2, suit.pantsArgb)
                rect(8, 13, 2, 2, suit.pantsArgb)
                rect(2, 15, 2, 1, outline)
                rect(8, 15, 2, 1, outline)
            }

            return bmp
        }
    }
}
