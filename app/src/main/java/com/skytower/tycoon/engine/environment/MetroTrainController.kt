package com.skytower.tycoon.engine.environment

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/** Metro train finite state machine phases. */
enum class MetroState {
    OFFSCREEN_WAIT,
    APPROACHING,
    BRAKING_SPARKS,
    DOORS_OPEN,
    DEPARTING,
}

/** Trackside metro signal light aspect. */
enum class TrackSignalState {
    GREEN,
    RED,
}

/**
 * Container for pre-loaded (or procedurally baked) pixel-art metro sprite sheets.
 * Dimensions match the Subway & Stylized Metro Pixel Forge export specification:
 * - `trainHead`: `96x16` (2 frames of `48x16`: closed / open)
 * - `trainMid`: `96x16` (2 frames of `48x16`: closed / open)
 * - `headlightCone`: `48x16`
 * - `brakeSparks`: `24x8` (3 frames of `8x8`)
 * - `signalLight`: `16x16` (2 frames of `8x16`: green / red)
 */
class MetroSpriteSet(
    val trainHead: ImageBitmap,
    val trainMid: ImageBitmap,
    val headlightCone: ImageBitmap,
    val brakeSparks: ImageBitmap,
    val signalLight: ImageBitmap,
)

/**
 * Allocation-free 4-Car Express Metro Train & Signal Light controller.
 *
 * State machine:
 * `OFFSCREEN_WAIT` -> `APPROACHING` (ease-out deceleration, Signal GREEN) ->
 * `BRAKING_SPARKS` (final braking + wheel sparks) -> `DOORS_OPEN` (wait 3.0s) ->
 * `DEPARTING` (ease-in acceleration, Signal switches RED after departure).
 */
class MetroTrainController(
    private val approachDurationSec: Float = 3.2f,
    private val doorsOpenDurationSec: Float = 3.0f,
    private val departDurationSec: Float = 2.6f,
    private val offscreenWaitSec: Float = 4.5f,
) {
    var state: MetroState = MetroState.OFFSCREEN_WAIT
        private set

    var signalState: TrackSignalState = TrackSignalState.GREEN
        private set

    /** Left edge of the 4-car train in canvas pixels. */
    var trainLeftX: Float = -800f
        private set

    var doorsOpen: Boolean = false
        private set

    var brakeSparkFrame: Int = 0
        private set

    private var phaseTimeSec: Float = 0f
    private var sparkAccumSec: Float = 0f
    private var startX: Float = -800f
    private var stationStopX: Float = 0f
    private var exitTargetX: Float = 1200f
    private var lastViewportW: Float = 0f
    private var lastPixelScale: Float = 3f

    /** Immediately summons a fresh 4-car express train from offscreen left. */
    fun summonTrain(viewportWidth: Float = lastViewportW, pixelScale: Float = lastPixelScale) {
        val w = if (viewportWidth > 0f) viewportWidth else 400f
        val s = if (pixelScale > 0f) pixelScale else 3f
        recomputeStationMetrics(w, s)

        state = MetroState.APPROACHING
        signalState = TrackSignalState.GREEN
        doorsOpen = false
        phaseTimeSec = 0f
        sparkAccumSec = 0f
        trainLeftX = startX
    }

    /** Advances train kinematics, braking sparks, boarding timer, and signal light with zero allocations. */
    fun update(dt: Float, viewportWidth: Float, pixelScale: Float) {
        if (dt <= 0f || viewportWidth <= 0f || pixelScale <= 0f) return
        val clampedDt = if (dt > 0.05f) 0.05f else dt
        recomputeStationMetrics(viewportWidth, pixelScale)

        when (state) {
            MetroState.OFFSCREEN_WAIT -> {
                trainLeftX = startX
                doorsOpen = false
                phaseTimeSec += clampedDt
                if (phaseTimeSec >= offscreenWaitSec) {
                    summonTrain(viewportWidth, pixelScale)
                }
            }

            MetroState.APPROACHING, MetroState.BRAKING_SPARKS -> {
                signalState = TrackSignalState.GREEN
                doorsOpen = false
                phaseTimeSec += clampedDt
                val t = (phaseTimeSec / approachDurationSec).coerceIn(0f, 1f)
                // Cubic ease-out deceleration into the station center
                val inv = 1f - t
                val eased = 1f - inv * inv * inv
                trainLeftX = startX + (stationStopX - startX) * eased

                if (t >= BRAKING_THRESHOLD && t < 1f) {
                    state = MetroState.BRAKING_SPARKS
                    sparkAccumSec += clampedDt
                    while (sparkAccumSec >= SPARK_FRAME_SEC) {
                        sparkAccumSec -= SPARK_FRAME_SEC
                        brakeSparkFrame = (brakeSparkFrame + 1) % 3
                    }
                }

                if (t >= 1f) {
                    trainLeftX = stationStopX
                    state = MetroState.DOORS_OPEN
                    doorsOpen = true
                    phaseTimeSec = 0f
                }
            }

            MetroState.DOORS_OPEN -> {
                trainLeftX = stationStopX
                doorsOpen = true
                phaseTimeSec += clampedDt
                if (phaseTimeSec >= doorsOpenDurationSec) {
                    doorsOpen = false
                    state = MetroState.DEPARTING
                    phaseTimeSec = 0f
                }
            }

            MetroState.DEPARTING -> {
                doorsOpen = false
                phaseTimeSec += clampedDt
                val t = (phaseTimeSec / departDurationSec).coerceIn(0f, 1f)
                // Smooth cubic ease-in acceleration out of the station
                val eased = t * t * t
                trainLeftX = stationStopX + (exitTargetX - stationStopX) * eased

                // Flip signal light to RED as the departing train passes the exit signal block
                if (t >= 0.18f) {
                    signalState = TrackSignalState.RED
                }

                if (t >= 1f) {
                    state = MetroState.OFFSCREEN_WAIT
                    signalState = TrackSignalState.RED
                    phaseTimeSec = 0f
                    trainLeftX = startX
                }
            }
        }
    }

    /**
     * Renders the track signals, 4-car Express Metro (`mirrored train_head`, 2× `train_mid`, `train_head`),
     * `BlendMode.Screen` headlight cone (brighter at Dusk/Night/Rain), and braking sparks with
     * `FilterQuality.None` and zero heap allocations.
     */
    fun draw(
        scope: DrawScope,
        sprites: MetroSpriteSet,
        trackTopY: Float,
        pixelScale: Float,
        nightFactor: Float,
        rainIntensity: Float,
    ) {
        val carW = (CAR_ART_W * pixelScale).roundToInt()
        val carH = (CAR_ART_H * pixelScale).roundToInt()
        val trainY = (trackTopY + 3f * pixelScale).roundToInt()

        // 1. Track Signal Lights flanking station platform
        val sigSrcX = if (signalState == TrackSignalState.GREEN) 0 else SIGNAL_ART_W
        val sigW = (SIGNAL_ART_W * pixelScale).roundToInt()
        val sigH = (SIGNAL_ART_H * pixelScale).roundToInt()
        val sigY = (trackTopY + 2f * pixelScale).roundToInt()
        val leftSigX = (10f * pixelScale).roundToInt()
        val rightSigX = (scope.size.width - 18f * pixelScale).roundToInt()

        scope.drawImage(
            image = sprites.signalLight,
            srcOffset = IntOffset(sigSrcX, 0),
            srcSize = IntSize(SIGNAL_ART_W, SIGNAL_ART_H),
            dstOffset = IntOffset(leftSigX, sigY),
            dstSize = IntSize(sigW, sigH),
            filterQuality = FilterQuality.None,
        )
        scope.drawImage(
            image = sprites.signalLight,
            srcOffset = IntOffset(sigSrcX, 0),
            srcSize = IntSize(SIGNAL_ART_W, SIGNAL_ART_H),
            dstOffset = IntOffset(rightSigX, sigY),
            dstSize = IntSize(sigW, sigH),
            filterQuality = FilterQuality.None,
        )

        if (state == MetroState.OFFSCREEN_WAIT) return

        val tx = trainLeftX.roundToInt()
        val doorSrcX = if (doorsOpen) CAR_ART_W else 0
        val carSrcSize = IntSize(CAR_ART_W, CAR_ART_H)
        val carDstSize = IntSize(carW, carH)

        // 2. Headlight Cone using BlendMode.Screen (brighter during Dusk, Night, and Rain)
        val coneAlpha = (0.38f + nightFactor * 0.45f + rainIntensity * 0.25f).coerceIn(0.35f, 1f)
        val coneX = tx + carW * 4 - (2f * pixelScale).roundToInt()
        val coneY = trainY + (2f * pixelScale).roundToInt()
        scope.drawImage(
            image = sprites.headlightCone,
            dstOffset = IntOffset(coneX, coneY),
            dstSize = IntSize((CONE_ART_W * pixelScale).roundToInt(), (CONE_ART_H * pixelScale).roundToInt()),
            alpha = coneAlpha,
            blendMode = BlendMode.Screen,
            filterQuality = FilterQuality.None,
        )

        // 3. Car 0: Tail car (horizontally mirrored train_head)
        val tailPivotX = tx + carW * 0.5f
        val tailPivotY = trainY + carH * 0.5f
        scope.scale(scaleX = -1f, scaleY = 1f, pivot = Offset(tailPivotX, tailPivotY)) {
            drawImage(
                image = sprites.trainHead,
                srcOffset = IntOffset(doorSrcX, 0),
                srcSize = carSrcSize,
                dstOffset = IntOffset(tx, trainY),
                dstSize = carDstSize,
                filterQuality = FilterQuality.None,
            )
        }

        // 4. Car 1 & Car 2: Middle cars
        scope.drawImage(
            image = sprites.trainMid,
            srcOffset = IntOffset(doorSrcX, 0),
            srcSize = carSrcSize,
            dstOffset = IntOffset(tx + carW, trainY),
            dstSize = carDstSize,
            filterQuality = FilterQuality.None,
        )
        scope.drawImage(
            image = sprites.trainMid,
            srcOffset = IntOffset(doorSrcX, 0),
            srcSize = carSrcSize,
            dstOffset = IntOffset(tx + carW * 2, trainY),
            dstSize = carDstSize,
            filterQuality = FilterQuality.None,
        )

        // 5. Car 3: Lead car (nose facing right)
        scope.drawImage(
            image = sprites.trainHead,
            srcOffset = IntOffset(doorSrcX, 0),
            srcSize = carSrcSize,
            dstOffset = IntOffset(tx + carW * 3, trainY),
            dstSize = carDstSize,
            filterQuality = FilterQuality.None,
        )

        // 6. Animated wheel braking sparks during BRAKING_SPARKS phase
        if (state == MetroState.BRAKING_SPARKS) {
            val sparkSrcOffset = IntOffset(brakeSparkFrame * SPARK_ART_W, 0)
            val sparkSrcSize = IntSize(SPARK_ART_W, SPARK_ART_H)
            val sparkDstSize = IntSize((SPARK_ART_W * pixelScale).roundToInt(), (SPARK_ART_H * pixelScale).roundToInt())
            val sparkY = trainY + (10f * pixelScale).roundToInt()

            for (i in 0 until BOGIE_OFFSETS_ART.size) {
                val sx = tx + (BOGIE_OFFSETS_ART[i] * pixelScale).roundToInt()
                scope.drawImage(
                    image = sprites.brakeSparks,
                    srcOffset = sparkSrcOffset,
                    srcSize = sparkSrcSize,
                    dstOffset = IntOffset(sx, sparkY),
                    dstSize = sparkDstSize,
                    blendMode = BlendMode.Screen,
                    filterQuality = FilterQuality.None,
                )
            }
        }
    }

    private fun recomputeStationMetrics(viewportWidth: Float, pixelScale: Float) {
        lastViewportW = viewportWidth
        lastPixelScale = pixelScale
        val totalTrainW = CAR_ART_W * 4f * pixelScale
        startX = -totalTrainW - 28f * pixelScale
        stationStopX = (viewportWidth - totalTrainW) * 0.5f
        exitTargetX = viewportWidth + 32f * pixelScale
    }

    companion object {
        const val CAR_ART_W = 48
        const val CAR_ART_H = 16
        const val CONE_ART_W = 48
        const val CONE_ART_H = 16
        const val SPARK_ART_W = 8
        const val SPARK_ART_H = 8
        const val SIGNAL_ART_W = 8
        const val SIGNAL_ART_H = 16

        private const val BRAKING_THRESHOLD = 0.58f
        private const val SPARK_FRAME_SEC = 1f / 14f
        private val BOGIE_OFFSETS_ART = intArrayOf(10, 56, 104, 152, 178)
    }
}

/**
 * One-time procedural sprite baker for [MetroSpriteSet] so [TowerEnvironmentScene] runs
 * immediately without requiring external PNGs—or swap in decoded PNG `ImageBitmap`s directly.
 */
object MetroSpriteBaker {

    fun bakeDefault(stripeColor: Int = 0xFF2563EB.toInt()): MetroSpriteSet = MetroSpriteSet(
        trainHead = bakeTrainCar(isHead = true, stripeColor = stripeColor).asImageBitmap(),
        trainMid = bakeTrainCar(isHead = false, stripeColor = stripeColor).asImageBitmap(),
        headlightCone = bakeHeadlightCone().asImageBitmap(),
        brakeSparks = bakeBrakeSparks().asImageBitmap(),
        signalLight = bakeSignalLight().asImageBitmap(),
    )

    private fun bakeTrainCar(isHead: Boolean, stripeColor: Int): Bitmap {
        val bmp = Bitmap.createBitmap(96, 16, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint().apply { isAntiAlias = false; style = Paint.Style.FILL }
        val stripeShade = darken(stripeColor, 0.72f)

        for (frame in 0..1) {
            val ox = frame * 48f
            val open = frame == 1

            // Left rubber connector gangway
            p.color = 0xFF1E293B.toInt()
            c.drawRect(ox, 3f, ox + 2f, 13f, p)
            if (!isHead) {
                c.drawRect(ox + 46f, 3f, ox + 48f, 13f, p)
            }

            // Roof & silver-alloy body
            p.color = 0xFF94A3B8.toInt()
            c.drawRect(ox + 2f, 1f, ox + (if (isHead) 42f else 46f), 3f, p)
            p.color = 0xFFE2E8F0.toInt()
            c.drawRect(ox + 2f, 3f, ox + (if (isHead) 44f else 46f), 13f, p)
            p.color = 0xFFF8FAFC.toInt()
            c.drawRect(ox + 2f, 3f, ox + (if (isHead) 43f else 46f), 4f, p)

            if (isHead) {
                p.color = 0xFFE2E8F0.toInt()
                c.drawRect(ox + 44f, 4f, ox + 46f, 13f, p)
                p.color = 0xFFCBD5E1.toInt()
                c.drawRect(ox + 46f, 6f, ox + 47f, 13f, p)
                p.color = 0xFF94A3B8.toInt()
                c.drawRect(ox + 47f, 8f, ox + 48f, 12f, p)
            }

            // Express horizontal stripe
            p.color = stripeColor
            c.drawRect(ox + 2f, 9f, ox + 46f, 11f, p)
            p.color = stripeShade
            c.drawRect(ox + 2f, 10f, ox + 46f, 11f, p)

            // Windows + passenger silhouettes
            drawWindow(c, p, ox + 4f, 7f, true)
            drawDoor(c, p, ox + 12f, open, stripeColor, stripeShade)
            if (isHead) {
                drawWindow(c, p, ox + 20f, 8f, true)
                drawWindow(c, p, ox + 30f, 7f, false)
                // Driver windshield
                p.color = 0xFF1E293B.toInt()
                c.drawRect(ox + 40f, 4f, ox + 45f, 8f, p)
                p.color = 0xFF38BDF8.toInt()
                c.drawRect(ox + 41f, 4f, ox + 44f, 7f, p)
                // Headlights + rear tail light
                p.color = 0xFFFFFFFF.toInt()
                c.drawRect(ox + 45f, 9f, ox + 47f, 10f, p)
                c.drawRect(ox + 45f, 11f, ox + 47f, 12f, p)
                p.color = 0xFFFF3B30.toInt()
                c.drawRect(ox + 2f, 11f, ox + 4f, 12f, p)
            } else {
                drawWindow(c, p, ox + 19f, 10f, true)
                drawDoor(c, p, ox + 30f, open, stripeColor, stripeShade)
                drawWindow(c, p, ox + 37f, 7f, false)
            }

            // Undercarriage & twin wheel bogies
            p.color = 0xFF334155.toInt()
            c.drawRect(ox + 3f, 13f, ox + 44f, 15f, p)
            for (bx in intArrayOf(6, 31)) {
                p.color = 0xFF1E293B.toInt()
                c.drawRect(ox + bx, 13f, ox + bx + 10f, 15f, p)
                p.color = 0xFF0F172A.toInt()
                c.drawRect(ox + bx + 1f, 14f, ox + bx + 3f, 16f, p)
                c.drawRect(ox + bx + 7f, 14f, ox + bx + 9f, 16f, p)
            }
        }
        return bmp
    }

    private fun drawWindow(c: Canvas, p: Paint, x: Float, w: Float, passenger: Boolean) {
        p.color = 0xFF334155.toInt()
        c.drawRect(x, 4f, x + w, 8f, p)
        p.color = 0xFFFDE68A.toInt()
        c.drawRect(x + 1f, 5f, x + w - 1f, 7f, p)
        if (passenger) {
            p.color = 0xFF475569.toInt()
            c.drawRect(x + 2f, 5f, x + 3f, 6f, p)
            c.drawRect(x + 1f, 6f, x + 4f, 7f, p)
        }
    }

    private fun drawDoor(c: Canvas, p: Paint, x: Float, open: Boolean, stripe: Int, shade: Int) {
        if (open) {
            p.color = 0xFFFEF08A.toInt()
            c.drawRect(x, 4f, x + 6f, 13f, p)
            p.color = 0xFF475569.toInt()
            c.drawRect(x + 2f, 6f, x + 4f, 13f, p)
            p.color = 0xFF94A3B8.toInt()
            c.drawRect(x, 4f, x + 1f, 13f, p)
            c.drawRect(x + 5f, 4f, x + 6f, 13f, p)
        } else {
            p.color = 0xFFCBD5E1.toInt()
            c.drawRect(x, 4f, x + 6f, 13f, p)
            p.color = 0xFFFDE68A.toInt()
            c.drawRect(x + 1f, 5f, x + 2f, 8f, p)
            c.drawRect(x + 4f, 5f, x + 5f, 8f, p)
            p.color = stripe
            c.drawRect(x, 9f, x + 6f, 11f, p)
            p.color = shade
            c.drawRect(x, 10f, x + 6f, 11f, p)
            p.color = 0xFF64748B.toInt()
            c.drawRect(x + 2f, 4f, x + 3f, 13f, p)
        }
    }

    private fun bakeHeadlightCone(): Bitmap {
        val bmp = Bitmap.createBitmap(48, 16, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint().apply { isAntiAlias = false; style = Paint.Style.FILL }
        for (x in 0 until 48) {
            val t = x / 47f
            val halfH = 1.6f + t * 6.4f
            val topY = floor(8f - halfH).toInt().coerceAtLeast(0)
            val botY = ceil(8f + halfH).toInt().coerceAtMost(15)
            val stepAlpha = ((1f - t) * 9f).roundToInt().coerceAtLeast(0) / 9f * 0.45f
            if (stepAlpha <= 0.005f) continue
            for (y in topY..botY) {
                val edge = abs(y - 8f) / halfH.coerceAtLeast(1f)
                val a = (stepAlpha * (if (edge > 0.78f) 0.55f else 1f) * 255f).toInt().coerceIn(0, 255)
                p.color = (a shl 24) or 0xFFFAE0
                c.drawRect(x.toFloat(), y.toFloat(), x + 1f, y + 1f, p)
            }
        }
        return bmp
    }

    private fun bakeBrakeSparks(): Bitmap {
        val bmp = Bitmap.createBitmap(24, 8, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint().apply { isAntiAlias = false; style = Paint.Style.FILL }
        val coords = arrayOf(
            intArrayOf(4, 1, 2, 2, 5, 3, 1, 4, 4, 4, 3, 5, 6, 5, 2, 6),
            intArrayOf(2, 0, 5, 1, 1, 2, 3, 3, 6, 3, 4, 4, 1, 5, 5, 5),
            intArrayOf(5, 0, 2, 1, 4, 2, 1, 3, 6, 3, 3, 4, 2, 5, 5, 5),
        )
        val colors = intArrayOf(0xFF38BDF8.toInt(), 0xFFFDE047.toInt(), 0xFFFFFFFF.toInt())
        for (f in 0..2) {
            val ox = f * 8
            val pts = coords[f]
            var i = 0
            while (i < pts.size) {
                p.color = colors[(i / 2) % colors.size]
                c.drawRect((ox + pts[i]).toFloat(), pts[i + 1].toFloat(), (ox + pts[i] + 1).toFloat(), (pts[i + 1] + 1).toFloat(), p)
                i += 2
            }
        }
        return bmp
    }

    private fun bakeSignalLight(): Bitmap {
        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint().apply { isAntiAlias = false; style = Paint.Style.FILL }
        for (f in 0..1) {
            val ox = f * 8f
            val green = f == 0
            p.color = 0xFF475569.toInt()
            c.drawRect(ox + 3f, 8f, ox + 5f, 16f, p)
            p.color = 0xFF1E293B.toInt()
            c.drawRect(ox + 2f, 2f, ox + 6f, 9f, p)
            val litY = if (green) 6f else 3f
            p.color = if (green) 0x602ECC71 else 0x60E74C3C
            c.drawRect(ox + 1f, litY - 1f, ox + 7f, litY + 3f, p)
            p.color = if (green) 0xFF2ECC71.toInt() else 0xFFE74C3C.toInt()
            c.drawRect(ox + 3f, litY, ox + 5f, litY + 2f, p)
            p.color = if (green) 0xFFA7F3D0.toInt() else 0xFFFECACA.toInt()
            c.drawRect(ox + 3f, litY, ox + 4f, litY + 1f, p)
        }
        return bmp
    }

    private fun darken(color: Int, factor: Float): Int {
        val r = (((color shr 16) and 0xFF) * factor).toInt().coerceIn(0, 255)
        val g = (((color shr 8) and 0xFF) * factor).toInt().coerceIn(0, 255)
        val b = ((color and 0xFF) * factor).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    /**
     * Loads a crisp pixel-art [MetroSpriteSet] for the requested [livery] from
     * `app/src/main/assets/sprites/` using `inScaled = false`, falling back to [bakeDefault]
     * if assets are unavailable.
     */
    fun loadFromAssets(
        context: android.content.Context,
        livery: com.skytower.tycoon.engine.MetroLivery = com.skytower.tycoon.engine.MetroLivery.RED,
    ): MetroSpriteSet {
        val loaded = com.skytower.tycoon.engine.TransitSpriteLoader.loadOrNull(context)
        val liverySprites = loaded?.metroByLivery?.get(livery) ?: return bakeDefault()
        return MetroSpriteSet(
            trainHead = liverySprites.headSheet.asImageBitmap(),
            trainMid = liverySprites.midSheet.asImageBitmap(),
            headlightCone = loaded.headlightCone.asImageBitmap(),
            brakeSparks = loaded.brakeSparksSheet.asImageBitmap(),
            signalLight = bakeSignalLight().asImageBitmap(),
        )
    }
}
