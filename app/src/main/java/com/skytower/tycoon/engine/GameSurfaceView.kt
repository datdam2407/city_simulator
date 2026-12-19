package com.skytower.tycoon.engine

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.util.Log
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.SurfaceHolder
import android.view.SurfaceView
import com.skytower.tycoon.simulation.GameEvent
import kotlin.math.cos

/**
 * Full-screen 60 FPS 2D game world hosted inside Jetpack Compose via AndroidView.
 * Supports smooth inertial panning across all 13 horizontal grid cells, pinch-to-zoom (0.45x..2.0x),
 * Day/Night resident sleep cycle, in-room quick upgrade taps, and multi-block room placement.
 */
@SuppressLint("ViewConstructor")
class GameSurfaceView(
    context: Context,
    private val bridge: WorldBridge,
) : SurfaceView(context), SurfaceHolder.Callback, GameLoopThread.Game {

    val camera = Camera2D()

    private val transitSprites = TransitSpriteLoader.loadOrNull(context)
    private val background = ParallaxBackground(transitSprites = transitSprites)
    private val towerRenderer = TowerRenderer(transitSprites = transitSprites)
    private val citizenAI = CitizenAI(context)
    private val particles = ParticleSystem()

    private var loopThread: GameLoopThread? = null
    private var cameraInitialized = false
    private var isScaling = false

    /** Cycles 0..CYCLE_SEC smoothly in AUTO mode so rooms turn lights ON/OFF organically. */
    private var cycleClockSec = 6f
    private var currentNightFactor = 0f

    private val scaleDetector = ScaleGestureDetector(
        context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
                isScaling = true
                camera.stopInertia()
                return true
            }

            override fun onScale(detector: ScaleGestureDetector): Boolean {
                camera.zoomAt(detector.scaleFactor, detector.focusX, detector.focusY)
                return true
            }

            override fun onScaleEnd(detector: ScaleGestureDetector) {
                isScaling = false
            }
        },
    )

    private val gestureDetector = GestureDetector(
        context,
        object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent): Boolean {
                camera.stopInertia()
                return true
            }

            override fun onScroll(
                e1: MotionEvent?,
                e2: MotionEvent,
                distanceX: Float,
                distanceY: Float,
            ): Boolean {
                if (!isScaling) {
                    camera.panByScreen(-distanceX, -distanceY)
                }
                return true
            }

            override fun onFling(
                e1: MotionEvent?,
                e2: MotionEvent,
                velocityX: Float,
                velocityY: Float,
            ): Boolean {
                if (!isScaling) {
                    camera.fling(velocityX, velocityY)
                }
                return true
            }

            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                handleTap(e.x, e.y)
                return true
            }
        },
    )

    init {
        holder.addCallback(this)
        isFocusable = true
    }

    /** Re-centers camera on a specific floor and optional cell. */
    fun focusOnFloor(floorIndex: Int, slotIndex: Int = 2) {
        val wx = TowerLayout.slotCenterX(slotIndex, 2)
        val wy = TowerLayout.floorTop(floorIndex) + TowerLayout.FLOOR_H / 2f
        camera.lookAt(wx, wy)
    }

    private fun handleTap(screenX: Float, screenY: Float) {
        val wx = camera.screenToWorldX(screenX)
        val wy = camera.screenToWorldY(screenY)

        // Check live limousine VIP tap-to-claim first (expanded mobile touch target!)
        val liveVipReward = towerRenderer.hitTestAndClaimVip(
            worldX = wx,
            worldY = wy,
            slotsPerFloor = bridge.world.slotsPerFloor,
            towerIncomePerMin = (bridge as? com.skytower.tycoon.GameViewModel)?.uiState?.value?.incomePerMin ?: 1200.0,
        )
        if (liveVipReward != null) {
            (bridge as? com.skytower.tycoon.GameViewModel)?.grantVipLimousineReward(liveVipReward)
            return
        }

        // Check legacy citizen VIP Guest tap as fallback
        val vipHit = citizenAI.hitTestVip(wx, wy)
        if (vipHit != null && citizenAI.collectVip()) {
            Log.d(TAG, "Collected VIP Guest on floor=${vipHit.first}")
            bridge.onVipGuestTapped(vipHit.first, vipHit.second)
            return
        }

        val hit: TowerLayout.Hit?
        val existingRoomId: Long?
        synchronized(bridge.world.lock) {
            hit = TowerLayout.hitTest(bridge.world, bridge.config, wx, wy)
            existingRoomId = if (hit is TowerLayout.Hit.Slot) {
                bridge.world.roomAt(hit.floorIndex, hit.slotIndex)?.id
            } else {
                null
            }
        }
        when (hit) {
            is TowerLayout.Hit.RoomUpgrade -> {
                Log.d(TAG, "Quick upgrade tapped for room id=${hit.roomId}")
                bridge.onRoomQuickUpgradeTapped(hit.roomId)
            }
            is TowerLayout.Hit.LiftExtend -> {
                Log.d(TAG, "Extend Lift tapped for floor=${hit.floorIndex}")
                bridge.onLiftExtendTapped(hit.floorIndex)
            }
            is TowerLayout.Hit.ConstructingFloor -> {
                Log.d(TAG, "Constructing floor tapped floor=${hit.floorIndex}")
                bridge.onConstructingFloorTapped(hit.floorIndex)
            }
            is TowerLayout.Hit.Slot -> {
                if (existingRoomId != null) {
                    Log.d(TAG, "Tapped room id=$existingRoomId at (${hit.floorIndex}, ${hit.slotIndex})")
                    bridge.onRoomTapped(existingRoomId)
                } else {
                    Log.d(TAG, "Tapped empty cell (${hit.floorIndex}, ${hit.slotIndex})")
                    bridge.onEmptySlotTapped(hit.floorIndex, hit.slotIndex)
                }
            }
            TowerLayout.Hit.Crane -> bridge.onCraneTapped()
            TowerLayout.Hit.Dig -> bridge.onDigTapped()
            null -> Unit
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        scaleDetector.onTouchEvent(event)
        gestureDetector.onTouchEvent(event)
        return true
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        startLoopIfNeeded()
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        camera.setViewport(width, height, TowerLayout.DEFAULT_VIEWPORT_WORLD_W)
        updateCameraBounds()
        if (!cameraInitialized) {
            cameraInitialized = true
            camera.lookAt(TowerLayout.slotsLeft() + 1.4f * TowerLayout.SLOT_W, -TowerLayout.FLOOR_H * 0.55f)
        }
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        stopLoop()
    }

    private fun startLoopIfNeeded() {
        if (loopThread != null) return
        loopThread = GameLoopThread(holder, this).also { it.startLoop() }
    }

    fun stopLoop() {
        loopThread?.stopLoop()
        loopThread = null
    }

    private fun updateCameraBounds() {
        val b = synchronized(bridge.world.lock) {
            TowerLayout.worldBounds(bridge.world, bridge.world.slotsPerFloor)
        }
        camera.setBounds(b[0], b[1], b[2], b[3])
    }

    override fun update(dt: Float) {
        updateCameraBounds()
        camera.update(dt)
        background.update(dt)
        towerRenderer.update(dt)
        citizenAI.update(dt, bridge.world, bridge.config)

        // Smoothly interpolate nightFactor toward AUTO wave, DAY (0.05), or NIGHT (0.95)
        cycleClockSec = (cycleClockSec + dt) % CYCLE_SEC
        val targetNight = when (bridge.lightingMode) {
            TowerLightingMode.DAY -> 0.05f
            TowerLightingMode.NIGHT -> 0.96f
            TowerLightingMode.AUTO -> {
                val rad = (cycleClockSec / CYCLE_SEC) * (Math.PI.toFloat() * 2f)
                ((1f - cos(rad)) * 0.5f).coerceIn(0f, 1f)
            }
        }
        currentNightFactor += (targetNight - currentNightFactor) * (dt * 2.5f).coerceAtMost(1f)

        drainEvents()
        particles.update(dt)
    }

    private fun drainEvents() {
        while (true) {
            val ev = bridge.pollRenderEvent() ?: break
            when (ev) {
                is GameEvent.IncomePopup -> {
                    val wx = TowerLayout.slotCenterX(ev.slotIndex, ev.widthSlots)
                    val wy = TowerLayout.floorTop(ev.floorIndex) + 14f
                    particles.spawnFloatingText(wx, wy, "+${Math.round(ev.amount)}", 0xFFFFE066.toInt())
                }
                is GameEvent.Spent -> {
                    val wx = TowerLayout.slotCenterX(ev.slotIndex)
                    val wy = TowerLayout.floorTop(ev.floorIndex) + 16f
                    particles.spawnFloatingText(wx, wy, "-${Math.round(ev.amount)}", 0xFFFF7B7B.toInt())
                }
                is GameEvent.RoomCompleted -> {
                    val wx = TowerLayout.slotCenterX(ev.slotIndex)
                    val wy = TowerLayout.floorTop(ev.floorIndex) + TowerLayout.FLOOR_H * 0.5f
                    particles.spawnBuildBurst(wx, wy)
                    particles.spawnFloatingText(wx, wy - 10f, if (ev.upgraded) "LV UP!" else "DONE!", 0xFF66E28F.toInt())
                }
                is GameEvent.FloorCompleted -> {
                    val wx = TowerLayout.slotsLeft() + 2.5f * TowerLayout.SLOT_W
                    val wy = TowerLayout.floorTop(ev.floorIndex) + TowerLayout.FLOOR_H * 0.5f
                    particles.spawnBuildBurst(wx, wy)
                    particles.spawnFloatingText(wx, wy - 10f, if (ev.isBasement) "B-FLOOR READY!" else "FLOOR READY!", 0xFF66E28F.toInt())
                }
                is GameEvent.VipCollected -> {
                    val wy = TowerLayout.floorTop(ev.floorIndex) + 18f
                    particles.spawnBuildBurst(ev.worldX, wy)
                    particles.spawnFloatingText(ev.worldX, wy - 12f, "+${Math.round(ev.amount)} VIP!", 0xFFFFE066.toInt())
                }
                is GameEvent.QuestRewarded -> {
                    particles.spawnQuestCelebration(camera.viewportW.toFloat(), camera.viewportH.toFloat(), 7, 6)
                }
                is GameEvent.LevelUp -> {
                    particles.spawnQuestCelebration(camera.viewportW.toFloat(), camera.viewportH.toFloat(), 10, 4)
                }
            }
        }
    }

    private fun computeLobbyClockText(): String {
        // Maps the live Day/Night cycle smoothly onto a 24-hour digital clock (`07:55 AM` .. `10:51 PM` .. `03:36 AM`)
        val totalMinutes = when (bridge.lightingMode) {
            TowerLightingMode.DAY -> 9 * 60 + 15
            TowerLightingMode.NIGHT -> 23 * 60 + 20
            TowerLightingMode.AUTO -> {
                // cycleClockSec = 0 -> 12:00 PM (bright noon), CYCLE_SEC/2 -> 12:00 AM (midnight)
                val fraction = ((cycleClockSec / CYCLE_SEC) + 0.5f) % 1f
                ((fraction * 24f * 60f).toInt()) % (24 * 60)
            }
        }
        val hour24 = totalMinutes / 60
        val minute = totalMinutes % 60
        val amPm = if (hour24 < 12) "AM" else "PM"
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        return String.format("%02d:%02d %s", hour12, minute, amPm)
    }

    override fun draw(canvas: Canvas) {
        val now = System.currentTimeMillis()
        val nf = currentNightFactor
        val clockText = computeLobbyClockText()
        synchronized(bridge.world.lock) {
            val slots = bridge.world.slotsPerFloor
            background.draw(canvas, camera, TowerLayout.buildingCenterX(slots), nf)

            canvas.save()
            camera.applyTo(canvas)
            towerRenderer.draw(
                canvas = canvas,
                world = bridge.world,
                config = bridge.config,
                placementTypeId = bridge.placementTypeId,
                placementPreview = bridge.placementPreview,
                inspectedRoomId = bridge.inspectedRoomId,
                nightFactor = nf,
                clockText = clockText,
                now = now,
                elevatorCabinY = citizenAI.elevatorCabinY(),
                elevatorDoorsOpen = citizenAI.elevatorDoorsOpen(),
            )
            citizenAI.draw(canvas, nf)
            particles.drawWorld(canvas)
            canvas.restore()
        }

        particles.drawScreen(canvas)
    }

    companion object {
        private const val TAG = "GameSurfaceView"
        private const val CYCLE_SEC = 56f
    }
}
