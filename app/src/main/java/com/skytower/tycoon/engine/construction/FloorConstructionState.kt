package com.skytower.tycoon.engine.construction

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

/** Lifecycle states for constructing or upgrading the top floor of the skyscraper. */
enum class FloorConstructionPhase {
    IDLE,
    BUILDING,
    COMPLETING,
    DONE,
}

/**
 * Decoupled, allocation-free (GC-friendly) Floor Construction & Upgrade state machine.
 *
 * All per-frame simulation state (worker patrol kinematics, celebration dust/sparkle particles,
 * 2px completion screen-shake, and finished-slab reveal interpolation) uses pre-allocated
 * primitive arrays and scalar fields so `update(dt)` performs zero heap allocations.
 */
class FloorConstructionController(
    initialFloors: Int = 3,
    val defaultBuildDurationSec: Float = 45f,
    seed: Int = 4096,
) {
    companion object {
        const val WORKER_COUNT = 3
        const val MAX_PARTICLES = 56
        const val PARTICLE_DUST = 0
        const val PARTICLE_SPARKLE = 1
        const val MAX_SHAKE_PX = 2f
    }

    // Core state machine fields
    var phase: FloorConstructionPhase = FloorConstructionPhase.IDLE
        private set

    var completedFloors: Int = initialFloors.coerceAtLeast(1)
        private set

    /** Floor currently under construction (or just completed). */
    var activeFloorNumber: Int = completedFloors + 1
        private set

    var totalDurationSec: Float = defaultBuildDurationSec.coerceAtLeast(1f)
        private set

    var remainingSec: Float = 0f
        private set

    /** Normalized build progress `[0f, 1f]`. */
    var progress: Float = 0f
        private set

    /** Continuous clock used by workers, pulsing indicators, and crane sway. */
    var elapsedSec: Float = 0f
        private set

    // Completion celebration & slab reveal fields
    private var completingTimerSec: Float = 0f
    val completingDurationSec: Float = 1.35f
    private var doneTimerSec: Float = 0f
    private val doneHoldSec: Float = 1.8f

    /** Smoothly eases `[0f -> 1f]` during COMPLETING to drive the finished room slab slide-in + fade. */
    var slabRevealProgress: Float = 1f
        private set

    /** Subtle damped screen-shake capped strictly at +/- 2px during the completion burst. */
    var shakeOffsetX: Float = 0f
        private set
    var shakeOffsetY: Float = 0f
        private set
    private var shakeTimerSec: Float = 0f
    private val shakeDurationSec: Float = 0.38f

    // Cached countdown display string (updated ONLY when whole seconds change — zero per-frame String allocations)
    private var cachedWholeSeconds: Int = -1
    var formattedCountdown: String = "00:00"
        private set

    // Pre-allocated hard-hat construction worker patrol arrays (normalized X in [0.08f, 0.92f] along floor width)
    val workerNormX = FloatArray(WORKER_COUNT)
    val workerDir = FloatArray(WORKER_COUNT)
    val workerSpeed = FloatArray(WORKER_COUNT)
    val workerWalkPhase = FloatArray(WORKER_COUNT)
    val workerPauseTimer = FloatArray(WORKER_COUNT)

    // Pre-allocated celebration particle pool (positions in normalized floor coordinates: x in [0..1], y offset in floor-heights)
    val particleActive = BooleanArray(MAX_PARTICLES)
    val particleType = IntArray(MAX_PARTICLES)
    val particleNormX = FloatArray(MAX_PARTICLES)
    val particleOffsetY = FloatArray(MAX_PARTICLES) // 0 = floor base, negative = upward in pixel-units
    val particleVelX = FloatArray(MAX_PARTICLES)
    val particleVelY = FloatArray(MAX_PARTICLES)
    val particleLife = FloatArray(MAX_PARTICLES)
    val particleMaxLife = FloatArray(MAX_PARTICLES)
    val particleSize = FloatArray(MAX_PARTICLES)
    val particleColorVariant = IntArray(MAX_PARTICLES)

    var activeParticleCount: Int = 0
        private set

    // Deterministic LCG PRNG for zero-allocation randomness
    private var rngState: Int = if (seed == 0) 1337 else seed

    init {
        resetWorkers()
        refreshCountdownCache()
    }

    private fun nextRand01(): Float {
        rngState = rngState * 1664525 + 1013904223
        val bits = (rngState ushr 8) and 0x00FFFFFF
        return bits / 16777216f
    }

    private fun resetWorkers() {
        workerNormX[0] = 0.18f
        workerDir[0] = 1f
        workerSpeed[0] = 0.13f
        workerWalkPhase[0] = 0f
        workerPauseTimer[0] = 0f

        workerNormX[1] = 0.54f
        workerDir[1] = -1f
        workerSpeed[1] = 0.11f
        workerWalkPhase[1] = 1.7f
        workerPauseTimer[1] = 0.4f

        workerNormX[2] = 0.82f
        workerDir[2] = -1f
        workerSpeed[2] = 0.145f
        workerWalkPhase[2] = 3.1f
        workerPauseTimer[2] = 0f
    }

    /**
     * Begins constructing / upgrading the next floor above [completedFloors].
     * Allowed when in [FloorConstructionPhase.IDLE] or [FloorConstructionPhase.DONE].
     */
    fun startUpgradeNextFloor(durationSec: Float = defaultBuildDurationSec): Boolean {
        if (phase == FloorConstructionPhase.BUILDING || phase == FloorConstructionPhase.COMPLETING) {
            return false
        }
        val safeDuration = durationSec.coerceAtLeast(1f)
        activeFloorNumber = completedFloors + 1
        totalDurationSec = safeDuration
        remainingSec = safeDuration
        progress = 0f
        slabRevealProgress = 0f
        completingTimerSec = 0f
        doneTimerSec = 0f
        phase = FloorConstructionPhase.BUILDING
        resetWorkers()
        refreshCountdownCache()
        return true
    }

    /** Trims [reduceSeconds] off the active construction timer, triggering completion if done. */
    fun speedUp(reduceSeconds: Float = 15f): Boolean {
        if (phase != FloorConstructionPhase.BUILDING) return false
        remainingSec = (remainingSec - reduceSeconds.coerceAtLeast(0f)).coerceAtLeast(0f)
        progress = (1f - (remainingSec / totalDurationSec)).coerceIn(0f, 1f)
        refreshCountdownCache()
        if (remainingSec <= 0f) {
            beginCompletionCelebration()
        }
        return true
    }

    /** Instantly finishes the active construction site and fires the celebration burst. */
    fun instantFinish(): Boolean {
        if (phase != FloorConstructionPhase.BUILDING) return false
        remainingSec = 0f
        progress = 1f
        refreshCountdownCache()
        beginCompletionCelebration()
        return true
    }

    /** Returns to IDLE from DONE without waiting for the brief celebration hold to expire. */
    fun resetToIdle() {
        if (phase == FloorConstructionPhase.DONE) {
            phase = FloorConstructionPhase.IDLE
        }
    }

    /** Advances simulation by [dt] seconds with zero heap allocations. */
    fun update(dt: Float) {
        val safeDt = dt.coerceIn(0f, 0.05f)
        elapsedSec += safeDt

        when (phase) {
            FloorConstructionPhase.IDLE -> {
                slabRevealProgress = 1f
            }

            FloorConstructionPhase.BUILDING -> {
                remainingSec = (remainingSec - safeDt).coerceAtLeast(0f)
                progress = (1f - (remainingSec / totalDurationSec)).coerceIn(0f, 1f)
                refreshCountdownCache()
                updateWorkers(safeDt)
                if (remainingSec <= 0f) {
                    beginCompletionCelebration()
                }
            }

            FloorConstructionPhase.COMPLETING -> {
                completingTimerSec += safeDt
                val rawT = (completingTimerSec / completingDurationSec).coerceIn(0f, 1f)
                // Smooth cubic ease-out for slab slide-in & alpha fade
                val inv = 1f - rawT
                slabRevealProgress = 1f - inv * inv * inv
                if (completingTimerSec >= completingDurationSec) {
                    slabRevealProgress = 1f
                    phase = FloorConstructionPhase.DONE
                    doneTimerSec = 0f
                }
            }

            FloorConstructionPhase.DONE -> {
                slabRevealProgress = 1f
                doneTimerSec += safeDt
                if (doneTimerSec >= doneHoldSec) {
                    phase = FloorConstructionPhase.IDLE
                }
            }
        }

        updateShake(safeDt)
        updateParticles(safeDt)
    }

    private fun updateWorkers(dt: Float) {
        for (i in 0 until WORKER_COUNT) {
            if (workerPauseTimer[i] > 0f) {
                workerPauseTimer[i] -= dt
                continue
            }
            workerNormX[i] += workerDir[i] * workerSpeed[i] * dt
            workerWalkPhase[i] += dt * 11f

            if (workerNormX[i] < 0.08f) {
                workerNormX[i] = 0.08f
                workerDir[i] = 1f
                workerPauseTimer[i] = 0.25f + nextRand01() * 0.55f
            } else if (workerNormX[i] > 0.92f) {
                workerNormX[i] = 0.92f
                workerDir[i] = -1f
                workerPauseTimer[i] = 0.25f + nextRand01() * 0.55f
            }
        }
    }

    private fun beginCompletionCelebration() {
        phase = FloorConstructionPhase.COMPLETING
        completedFloors = activeFloorNumber
        completingTimerSec = 0f
        slabRevealProgress = 0f
        shakeTimerSec = shakeDurationSec
        spawnCelebrationBurst()
    }

    private fun spawnCelebrationBurst() {
        var count = 0
        // 1. Rising pixel dust puffs distributed across the entire new floor slab (slots 0..27)
        val dustCount = 28
        for (i in 0 until dustCount) {
            particleActive[i] = true
            particleType[i] = PARTICLE_DUST
            val baseNormX = (i + 0.5f) / dustCount.toFloat()
            particleNormX[i] = (baseNormX + (nextRand01() - 0.5f) * 0.04f).coerceIn(0.02f, 0.98f)
            particleOffsetY[i] = -2f - nextRand01() * 10f
            particleVelX[i] = (nextRand01() - 0.5f) * 0.06f
            particleVelY[i] = -(14f + nextRand01() * 24f)
            val maxL = 0.55f + nextRand01() * 0.55f
            particleLife[i] = maxL
            particleMaxLife[i] = maxL
            particleSize[i] = 1.6f + nextRand01() * 1.9f
            particleColorVariant[i] = i % 3
            count++
        }

        // 2. Celebratory golden & sky-white pixel sparkle burst (slots 28..55)
        for (i in dustCount until MAX_PARTICLES) {
            particleActive[i] = true
            particleType[i] = PARTICLE_SPARKLE
            val normX = 0.06f + nextRand01() * 0.88f
            particleNormX[i] = normX
            particleOffsetY[i] = -(4f + nextRand01() * 18f)
            val angle = nextRand01() * (2f * PI.toFloat())
            val radialSpeed = 0.04f + nextRand01() * 0.14f
            particleVelX[i] = cos(angle) * radialSpeed
            particleVelY[i] = -(22f + abs(sin(angle)) * 34f)
            val maxL = 0.65f + nextRand01() * 0.65f
            particleLife[i] = maxL
            particleMaxLife[i] = maxL
            particleSize[i] = 1.0f + nextRand01() * 1.1f
            particleColorVariant[i] = i % 3
            count++
        }
        activeParticleCount = count
    }

    private fun updateShake(dt: Float) {
        if (shakeTimerSec <= 0f) {
            shakeOffsetX = 0f
            shakeOffsetY = 0f
            return
        }
        shakeTimerSec = (shakeTimerSec - dt).coerceAtLeast(0f)
        val decay = shakeTimerSec / shakeDurationSec
        val phaseAngle = (shakeDurationSec - shakeTimerSec) * 62f
        val amp = MAX_SHAKE_PX * decay
        shakeOffsetX = (sin(phaseAngle) * amp).coerceIn(-MAX_SHAKE_PX, MAX_SHAKE_PX)
        shakeOffsetY = (cos(phaseAngle * 1.3f) * amp * 0.85f).coerceIn(-MAX_SHAKE_PX, MAX_SHAKE_PX)
    }

    private fun updateParticles(dt: Float) {
        var alive = 0
        for (i in 0 until MAX_PARTICLES) {
            if (!particleActive[i]) continue
            particleLife[i] -= dt
            if (particleLife[i] <= 0f) {
                particleActive[i] = false
                continue
            }
            particleNormX[i] += particleVelX[i] * dt
            particleOffsetY[i] += particleVelY[i] * dt
            if (particleType[i] == PARTICLE_DUST) {
                // Soft aerodynamic drag as dust puffs float upward
                particleVelY[i] *= (1f - 1.8f * dt).coerceAtLeast(0.5f)
            } else {
                // Sparkles arc softly under gentle gravity
                particleVelY[i] += 36f * dt
            }
            alive++
        }
        activeParticleCount = alive
    }

    private fun refreshCountdownCache() {
        val whole = ceil(remainingSec.toDouble()).toInt().coerceAtLeast(0)
        if (whole != cachedWholeSeconds) {
            cachedWholeSeconds = whole
            val m = whole / 60
            val s = whole % 60
            val mTens = '0' + (m / 10).coerceIn(0, 9)
            val mOnes = '0' + (m % 10)
            val sTens = '0' + (s / 10)
            val sOnes = '0' + (s % 10)
            formattedCountdown = "$mTens$mOnes:$sTens$sOnes"
        }
    }
}
