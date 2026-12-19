package com.skytower.tycoon.engine

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import kotlin.math.sin
import kotlin.random.Random

/**
 * Dynamic Day / Dusk / Night parallax city backdrop behind the tower:
 *  1. Stepped pixel sky bands blending smoothly from sunlit blue -> coral dusk -> starry midnight.
 *  2. Twinkling pixel stars & crescent moon at night, soft drifting clouds by day.
 *  3. Far and near city skylines whose windows warm up and glow as night falls.
 *  4. Elevated viaduct with crisp light-green Sky-Train PNG loaded with `inScaled = false`.
 */
class ParallaxBackground(
    seed: Int = 7,
    private val transitSprites: TransitSprites? = null,
) {

    private class Block(val x: Float, val w: Float, val h: Float, val color: Int, val windows: List<FloatArray>)
    private class Cloud(var x: Float, val y: Float, val w: Float, val speed: Float)
    private class Star(val nx: Float, val ny: Float, val phase: Float, val big: Boolean)

    private val paint = pixelPaint()
    private val bitmapPaint = pixelPaint()
    private val skyTrainDst = RectF()

    private val daySkyBands = intArrayOf(
        0xFF3B6FD1.toInt(), 0xFF4A7FDA.toInt(), 0xFF5B90E2.toInt(), 0xFF6EA2E9.toInt(),
        0xFF84B4EF.toInt(), 0xFF9CC5F3.toInt(), 0xFFB6D6F6.toInt(), 0xFFCFE4F8.toInt(),
    )
    private val duskSkyBands = intArrayOf(
        0xFF33265A.toInt(), 0xFF4A316E.toInt(), 0xFF663F7A.toInt(), 0xFF88507D.toInt(),
        0xFFA8657E.toInt(), 0xFFC87D7B.toInt(), 0xFFE09A7C.toInt(), 0xFFF2BC8B.toInt(),
    )
    private val nightSkyBands = intArrayOf(
        0xFF0A1026.toInt(), 0xFF101936.toInt(), 0xFF162247.toInt(), 0xFF1D2C59.toInt(),
        0xFF25376A.toInt(), 0xFF2D4178.toInt(), 0xFF354A82.toInt(), 0xFF3F548C.toInt(),
    )

    private val far: List<Block>
    private val near: List<Block>
    private val clouds: MutableList<Cloud>
    private val stars: List<Star>
    private var time = 0f
    private var viaductTrainX = -900f

    init {
        val rnd = Random(seed)
        far = buildSkyline(rnd, 70f, 260f, intArrayOf(0xFF7F93BF.toInt(), 0xFF8A9DC6.toInt(), 0xFF7488B5.toInt()), 0.15f)
        near = buildSkyline(rnd, 50f, 190f, intArrayOf(0xFF566A99.toInt(), 0xFF4D5F8C.toInt(), 0xFF5F729F.toInt()), 0.42f)
        clouds = MutableList(9) {
            Cloud(rnd.nextFloat() * 3200f - 1500f, -420f + rnd.nextFloat() * 260f, 40f + rnd.nextFloat() * 70f, 4f + rnd.nextFloat() * 8f)
        }
        stars = List(42) {
            Star(rnd.nextFloat(), rnd.nextFloat() * 0.55f, rnd.nextFloat() * 6.28f, rnd.nextFloat() < 0.25f)
        }
    }

    private fun buildSkyline(rnd: Random, minH: Float, maxH: Float, colors: IntArray, windowChance: Float): List<Block> {
        val list = mutableListOf<Block>()
        var x = -1700f
        while (x < 2100f) {
            val w = 36f + rnd.nextInt(6) * 10f
            val h = minH + rnd.nextFloat() * (maxH - minH)
            val windows = mutableListOf<FloatArray>()
            if (windowChance > 0f) {
                var wy = -h + 8f
                while (wy < -10f) {
                    var wx = x + 6f
                    while (wx < x + w - 10f) {
                        if (rnd.nextFloat() < windowChance) windows += floatArrayOf(wx, wy)
                        wx += 10f
                    }
                    wy += 14f
                }
            }
            list += Block(x, w, h, colors[rnd.nextInt(colors.size)], windows)
            x += w + rnd.nextInt(3) * 6f
        }
        return list
    }

    fun update(dt: Float) {
        time += dt
        for (c in clouds) {
            c.x += c.speed * dt
            if (c.x > 2000f) c.x = -1800f
        }
        viaductTrainX += 78f * dt
        if (viaductTrainX > 1800f) viaductTrainX = -1500f
    }

    /**
     * @param nightFactor 0f = bright daytime, 0.5f = dusk, 1f = deep night.
     */
    fun draw(canvas: Canvas, camera: Camera2D, anchorX: Float, nightFactor: Float = 0f) {
        val nf = nightFactor.coerceIn(0f, 1f)
        val h = camera.viewportH.toFloat()
        val w = camera.viewportW.toFloat()
        val bandH = h / daySkyBands.size
        val shift = ((-camera.y / 40f).toInt()).coerceIn(-2, 2)

        for (i in daySkyBands.indices) {
            val idx = (i + shift).coerceIn(0, daySkyBands.size - 1)
            paint.color = if (nf <= 0.5f) {
                lerpColor(daySkyBands[idx], duskSkyBands[idx], nf * 2f)
            } else {
                lerpColor(duskSkyBands[idx], nightSkyBands[idx], (nf - 0.5f) * 2f)
            }
            canvas.drawRect(0f, i * bandH, w, (i + 1) * bandH + 1f, paint)
        }

        // Twinkling pixel stars & crescent moon at dusk/night
        if (nf > 0.35f) {
            val starAlpha = ((nf - 0.35f) / 0.65f).coerceIn(0f, 1f)
            for (s in stars) {
                val twinkle = 0.55f + 0.45f * sin(time * 2.8f + s.phase)
                paint.color = withAlpha(0xFFFFF8D6.toInt(), (starAlpha * twinkle * 240f).toInt())
                val sz = if (s.big) 4f else 2.5f
                val sx = s.nx * w
                val sy = s.ny * h
                canvas.drawRect(sx, sy, sx + sz, sy + sz, paint)
            }
            // Crescent moon in upper center-left sky (matching reference night sky!)
            val mx = w * 0.42f
            val my = h * 0.08f
            paint.color = withAlpha(0xFFFFF8DC.toInt(), (starAlpha * 240f).toInt())
            canvas.drawCircle(mx, my, 14f, paint)
            val skyCut = lerpColor(duskSkyBands[0], nightSkyBands[0], ((nf - 0.5f) * 2f).coerceIn(0f, 1f))
            paint.color = withAlpha(skyCut, (starAlpha * 255f).toInt())
            canvas.drawCircle(mx + 6f, my - 3f, 12f, paint)
        }

        // Clouds (warm dusk pink -> subtle dark night clouds)
        canvas.save()
        camera.applyParallax(canvas, 0.12f, anchorX, 0f)
        val cloudBase = if (nf <= 0.5f) {
            lerpColor(0xFFFFFFFF.toInt(), 0xFFF3B7A8.toInt(), nf * 2f)
        } else {
            lerpColor(0xFFF3B7A8.toInt(), 0xFF38476E.toInt(), (nf - 0.5f) * 2f)
        }
        paint.color = withAlpha(cloudBase, (235 - nf * 100).toInt().coerceIn(80, 240))
        for (c in clouds) {
            canvas.drawRect(c.x, c.y, c.x + c.w, c.y + 12f, paint)
            canvas.drawRect(c.x + c.w * 0.2f, c.y - 8f, c.x + c.w * 0.7f, c.y, paint)
            canvas.drawRect(c.x + c.w * 0.35f, c.y - 14f, c.x + c.w * 0.55f, c.y - 8f, paint)
        }
        canvas.restore()

        // Skylines darken gracefully at night while their windows light up warm amber
        drawSkyline(canvas, camera, far, 0.30f, anchorX, nf, if (nf > 0.45f) 0xAAFFE08A.toInt() else 0)
        // Elevated city train viaduct crossing behind the foreground city (matches UI_and_entrance_from_train.jpg!)
        drawElevatedViaduct(canvas, camera, anchorX, nf)
        drawSkyline(canvas, camera, near, 0.55f, anchorX, nf, if (nf > 0.25f) 0xFFFFE08A.toInt() else 0x55FFF3C4)
    }

    private fun drawElevatedViaduct(canvas: Canvas, camera: Camera2D, anchorX: Float, nightFactor: Float) {
        canvas.save()
        camera.applyParallax(canvas, 0.48f, anchorX, 0f)
        val deckY = -148f
        val beamCol = lerpColor(0xFF6B7DA8.toInt(), 0xFF283254.toInt(), nightFactor)
        val deckCol = lerpColor(0xFF8395BD.toInt(), 0xFF36426B.toInt(), nightFactor)
        val trussCol = lerpColor(0xFF566894.toInt(), 0xFF1F2745.toInt(), nightFactor)

        // Concrete support piers going down behind the near buildings
        paint.color = trussCol
        var px = -1500f
        while (px < 1900f) {
            canvas.drawRect(px, deckY + 12f, px + 10f, 120f, paint)
            px += 160f
        }

        // Steel viaduct girder & zig-zag truss silhouette
        paint.color = deckCol
        canvas.drawRect(-1600f, deckY, 2000f, deckY + 4f, paint)
        paint.color = beamCol
        canvas.drawRect(-1600f, deckY + 4f, 2000f, deckY + 14f, paint)
        paint.color = trussCol
        var tx = -1600f
        while (tx < 2000f) {
            canvas.drawRect(tx, deckY + 4f, tx + 2.5f, deckY + 14f, paint)
            canvas.drawRect(tx + 6f, deckY + 6f, tx + 10f, deckY + 12f, paint)
            tx += 18f
        }

        // Elevated Light-Green Sky-Train (36x8 PNG loaded with inScaled = false) gliding along viaduct!
        val skySprite = if (transitSprites != null) {
            if (nightFactor > 0.30f) transitSprites.skyTrainNight else transitSprites.skyTrainDay
        } else {
            null
        }
        val trainScale = 3.0f
        if (skySprite != null) {
            val drawW = skySprite.width * trainScale
            val drawH = skySprite.height * trainScale
            val left = viaductTrainX - drawW
            val top = deckY - drawH + 1f
            if (nightFactor > 0.30f) {
                // Soft warm-yellow window glow halo at dusk/night
                paint.color = withAlpha(0xFFFEF08A.toInt(), (nightFactor * 72f).toInt().coerceIn(18, 82))
                canvas.drawRect(left + 4f, top + 6f, left + drawW - 4f, deckY - 3f, paint)
                paint.color = withAlpha(0xFFFFF59D.toInt(), (nightFactor * 110f).toInt().coerceIn(30, 120))
                canvas.drawRect(left + drawW, deckY - 12f, left + drawW + 22f, deckY - 3f, paint)
            }
            skyTrainDst.set(left, top, left + drawW, top + drawH)
            canvas.drawBitmap(skySprite, null, skyTrainDst, bitmapPaint)
        } else {
            // Fallback light-green vector approximation if assets are unavailable
            val drawW = 36f * trainScale
            val drawH = 8f * trainScale
            val left = viaductTrainX - drawW
            val top = deckY - drawH
            paint.color = 0xFF86EFAC.toInt()
            canvas.drawRect(left + 3f, top + 2f, left + drawW - 3f, top + 5f, paint)
            paint.color = 0xFF4ADE80.toInt()
            canvas.drawRect(left, top + 5f, left + drawW, deckY - 3f, paint)
            paint.color = 0xFF22C55E.toInt()
            canvas.drawRect(left, deckY - 3f, left + drawW, deckY, paint)
            paint.color = if (nightFactor > 0.3f) 0xFFFEF08A.toInt() else 0xFFD9F99D.toInt()
            var wx = left + 8f
            while (wx < left + drawW - 10f) {
                canvas.drawRect(wx, top + 8f, wx + 6f, top + 14f, paint)
                wx += 11f
            }
        }
        canvas.restore()
    }

    private fun drawSkyline(
        canvas: Canvas,
        camera: Camera2D,
        blocks: List<Block>,
        factor: Float,
        anchorX: Float,
        nightFactor: Float,
        windowColor: Int,
    ) {
        canvas.save()
        camera.applyParallax(canvas, factor, anchorX, 0f)
        val dimAmount = nightFactor * 0.55f
        for (b in blocks) {
            val col = darken(b.color, dimAmount)
            paint.color = col
            canvas.drawRect(b.x, -b.h, b.x + b.w, 900f, paint)
            paint.color = lighten(col, 0.12f)
            canvas.drawRect(b.x, -b.h, b.x + b.w, -b.h + 4f, paint)
            if (windowColor != 0) {
                paint.color = windowColor
                for (win in b.windows) canvas.drawRect(win[0], win[1], win[0] + 4f, win[1] + 6f, paint)
            }
        }
        canvas.restore()
    }
}

/** Paint configured for crisp pixel art: no anti-aliasing, no bitmap filtering, no dithering. */
fun pixelPaint(): Paint = Paint().apply {
    isAntiAlias = false
    isFilterBitmap = false
    isDither = false
    style = Paint.Style.FILL
}

fun lighten(color: Int, amount: Float): Int {
    val a = color ushr 24 and 0xFF
    val r = color shr 16 and 0xFF
    val g = color shr 8 and 0xFF
    val b = color and 0xFF
    fun ch(c: Int) = (c + (255 - c) * amount).toInt().coerceIn(0, 255)
    return (a shl 24) or (ch(r) shl 16) or (ch(g) shl 8) or ch(b)
}

fun darken(color: Int, amount: Float): Int {
    val a = color ushr 24 and 0xFF
    val r = color shr 16 and 0xFF
    val g = color shr 8 and 0xFF
    val b = color and 0xFF
    fun ch(c: Int) = (c * (1f - amount)).toInt().coerceIn(0, 255)
    return (a shl 24) or (ch(r) shl 16) or (ch(g) shl 8) or ch(b)
}

fun lerpColor(from: Int, to: Int, t: Float): Int {
    val f = t.coerceIn(0f, 1f)
    val a = (Color.alpha(from) + (Color.alpha(to) - Color.alpha(from)) * f).toInt()
    val r = (Color.red(from) + (Color.red(to) - Color.red(from)) * f).toInt()
    val g = (Color.green(from) + (Color.green(to) - Color.green(from)) * f).toInt()
    val b = (Color.blue(from) + (Color.blue(to) - Color.blue(from)) * f).toInt()
    return Color.argb(a.coerceIn(0, 255), r.coerceIn(0, 255), g.coerceIn(0, 255), b.coerceIn(0, 255))
}

fun withAlpha(color: Int, alpha: Int): Int = (alpha.coerceIn(0, 255) shl 24) or (color and 0x00FFFFFF)
