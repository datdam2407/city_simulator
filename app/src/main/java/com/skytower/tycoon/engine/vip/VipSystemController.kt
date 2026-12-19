package com.skytower.tycoon.engine.vip

import androidx.compose.ui.geometry.Offset
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Delta-time driven, GC-friendly (zero allocations inside [update]) controller for the
 * **Interactive Tap-to-Claim VIP Guest & Limousine Arrival System**.
 *
 * Lifecycle loop:
 * 1. [VipState.WAITING_COOLDOWN] (120s) -> off-screen cooldown
 * 2. [VipState.CAR_ARRIVING] (3.2s) -> Black Limousine eases in from right edge & parks by entrance
 * 3. [VipState.VIP_EXITING_CAR] -> door opens, newly generated VIP walks left into tower lobby
 * 4. [VipState.VIP_STAYING] (up to 120s) -> VIP wanders floors with a floating animated golden gift/coin
 *    badge & radial progress ring.
 *    - **Tapped during `VIP_STAYING`**: sets `rewardClaimed = true` (prevents double-claim), grants scaled
 *      reward (`5x` tower income/min in Cash OR `+2` Gems + temporary `x1.5` VIP Tip burst), triggers
 *      zero-allocation pixel coin/sparkle burst (`+$XX.XK!` / `+2 GEMS!`), and transitions immediately
 *      to [VipState.VIP_RETURNING_TO_CAR].
 *    - **120s timeout without tapping**: hides gift badge and transitions automatically to
 *      [VipState.VIP_RETURNING_TO_CAR].
 * 5. [VipState.VIP_RETURNING_TO_CAR] -> VIP walks back out to parked limousine and boards
 * 6. [VipState.CAR_DEPARTING] (2.6s) -> limousine eases out off right edge -> resets to WAITING_COOLDOWN (120s)
 */
class VipSystemController(
    val cooldownDurationSec: Float = DEFAULT_COOLDOWN_SEC,
    val stayDurationSec: Float = DEFAULT_STAY_SEC,
    private val generator: VipAppearanceGenerator = VipAppearanceGenerator(),
    startInCooldown: Boolean = true,
) {
    var state: VipState = if (startInCooldown) VipState.WAITING_COOLDOWN else VipState.CAR_ARRIVING
        private set

    /** Remaining timer for WAITING_COOLDOWN or VIP_STAYING (in seconds). */
    var stateTimerSec: Float = if (startInCooldown) cooldownDurationSec else 0f
        private set

    /** Elapsed time in current animation transition state (CAR_ARRIVING / DEPARTING / etc.). */
    var animElapsedSec: Float = 0f
        private set

    var activeProfile: VipGuestProfile? = null
        private set

    /** Strict single-claim guard per VIP visit. */
    var rewardClaimed: Boolean = false
        private set

    /** Current tower income/min used to scale Cash VIP rewards (`5x` income/min). */
    var towerIncomePerMin: Double = 2400.0

    // ── Normalized world geometry (0f..1f horizontal street, discrete floor index) ──
    var towerLeftNorm: Float = 0.08f
    var towerRightNorm: Float = 0.66f
    var lobbyDoorNorm: Float = 0.60f
    var carParkNorm: Float = 0.78f
    var carOffscreenRightNorm: Float = 1.26f

    /** Number of above-ground floors available for VIP to visit. */
    var availableFloorCount: Int = 4

    /** Current tower level used for fallback tip floor. */
    var towerLevel: Int = 1

    // ── Live limousine kinematics (primitive fields — zero allocation) ──
    var carXNorm: Float = carOffscreenRightNorm
        private set
    var carSpeedNormPerSec: Float = 0f
        private set
    var wheelRotationRad: Float = 0f
        private set
    var doorOpenProgress: Float = 0f
        private set
    var headlightIntensity: Float = 0f
        private set

    // ── Live VIP character kinematics (primitive fields — zero allocation) ──
    var vipXNorm: Float = carParkNorm
        private set
    var vipFloorIndex: Int = 0
        private set
    var vipFacingRight: Boolean = false
        private set
    var vipWalkPhase: Float = 0f
        private set
    var vipBobOffset: Float = 0f
        private set
    var isVipWalking: Boolean = false
        private set

    private var vipTargetXNorm: Float = 0.35f
    private var vipPauseSec: Float = 0f
    private var emoteEmitCooldownSec: Float = 2.4f
    private var wanderRngState: Long = 0x1357_9BDF_2468_ACE0L
    private var exitingSubPhase: Int = 0
    private var returningSubPhase: Int = 0

    // ── Active temporary x1.5 VIP Tip burst & totals ──
    var activeBoostRemainingSec: Float = 0f
        private set
    var activeTipMultiplier: Float = 1.0f
        private set
    var activeBoostPercent: Int = 0
        private set
    var totalTipsEarned: Double = 0.0
        private set
    var totalGemsEarned: Int = 0
        private set
    var visitsCompleted: Int = 0
        private set

    // ── Zero-allocation floating emote & coin/sparkle burst pool ──
    val emoteActive = BooleanArray(MAX_EMOTES)
    val emoteXNorm = FloatArray(MAX_EMOTES)
    val emoteFloorIndex = IntArray(MAX_EMOTES)
    val emoteOffsetXPx = FloatArray(MAX_EMOTES)
    val emoteOffsetYPx = FloatArray(MAX_EMOTES)
    val emoteVxPx = FloatArray(MAX_EMOTES)
    val emoteVyPx = FloatArray(MAX_EMOTES)
    val emoteLifeSec = FloatArray(MAX_EMOTES)
    val emoteMaxLifeSec = FloatArray(MAX_EMOTES)
    /** 0 = Gold Coin, 1 = Red Heart, 2 = Sparkle Star, 3 = Emerald Gem */
    val emoteKind = IntArray(MAX_EMOTES)

    // ── Zero-allocation floating reward text burst ("+$12.0K!" or "+2 GEMS!") ──
    var burstTextActive: Boolean = false
        private set
    var burstTextLabel: String = ""
        private set
    var burstTextXNorm: Float = 0.5f
        private set
    var burstTextFloorIndex: Int = 0
        private set
    var burstTextRisePx: Float = 0f
        private set
    var burstTextLifeSec: Float = 0f
        private set
    var burstTextMaxLifeSec: Float = 1.65f
        private set
    var burstTextIsGems: Boolean = false
        private set

    init {
        if (!startInCooldown) {
            beginCarArrival()
        }
    }

    val isCarVisible: Boolean
        get() = state != VipState.WAITING_COOLDOWN

    val isVipVisible: Boolean
        get() = state == VipState.VIP_EXITING_CAR ||
            state == VipState.VIP_STAYING ||
            state == VipState.VIP_RETURNING_TO_CAR

    /** True only while VIP is actively staying and hasn't been tapped/claimed yet. */
    val isVipTappable: Boolean
        get() = state == VipState.VIP_STAYING && !rewardClaimed && activeProfile != null

    /** Remaining fraction (1f -> 0f) of the 120s VIP stay window for circular radial indicator. */
    val stayProgress: Float
        get() = if (state == VipState.VIP_STAYING && stayDurationSec > 0f) {
            (stateTimerSec / stayDurationSec).coerceIn(0f, 1f)
        } else {
            0f
        }

    /**
     * Advances simulation by [dtSeconds]. Strictly zero object allocations on every frame.
     */
    fun update(dtSeconds: Float) {
        val dt = dtSeconds.coerceIn(0f, 0.25f)
        if (dt <= 0f) return

        // Update active temporary x1.5 VIP Tip burst timer
        if (activeBoostRemainingSec > 0f) {
            activeBoostRemainingSec = (activeBoostRemainingSec - dt).coerceAtLeast(0f)
            if (activeBoostRemainingSec <= 0f) {
                activeBoostPercent = 0
                activeTipMultiplier = 1.0f
            }
        }

        // Advance floating coin/sparkle particle pool & floating reward text
        updateEmotes(dt)
        if (burstTextActive) {
            burstTextLifeSec += dt
            burstTextRisePx += 34f * dt
            if (burstTextLifeSec >= burstTextMaxLifeSec) {
                burstTextActive = false
            }
        }

        when (state) {
            VipState.WAITING_COOLDOWN -> {
                carXNorm = carOffscreenRightNorm
                carSpeedNormPerSec = 0f
                doorOpenProgress = 0f
                headlightIntensity = 0f
                stateTimerSec -= dt
                if (stateTimerSec <= 0f) {
                    beginCarArrival()
                }
            }

            VipState.CAR_ARRIVING -> {
                animElapsedSec += dt
                val t = (animElapsedSec / CAR_ARRIVE_DURATION_SEC).coerceIn(0f, 1f)
                val inv = 1f - t
                val eased = 1f - inv * inv * inv
                val prevX = carXNorm
                carXNorm = carOffscreenRightNorm + (carParkNorm - carOffscreenRightNorm) * eased
                carSpeedNormPerSec = (carXNorm - prevX) / dt
                wheelRotationRad += abs(carXNorm - prevX) * 44f
                headlightIntensity = 1f - 0.35f * t
                doorOpenProgress = 0f

                if (t >= 1f) {
                    carXNorm = carParkNorm
                    carSpeedNormPerSec = 0f
                    enterVipExitingCar()
                }
            }

            VipState.VIP_EXITING_CAR -> {
                animElapsedSec += dt
                headlightIntensity = 0.45f
                if (exitingSubPhase == 0) {
                    doorOpenProgress = (animElapsedSec / DOOR_ANIM_SEC).coerceIn(0f, 1f)
                    isVipWalking = false
                    vipXNorm = carParkNorm - 0.01f
                    vipFloorIndex = 0
                    vipFacingRight = false
                    if (doorOpenProgress >= 1f) {
                        exitingSubPhase = 1
                        animElapsedSec = 0f
                        spawnEmote(vipXNorm, 0, EMOTE_STAR, 0f, -24f)
                    }
                } else {
                    doorOpenProgress = (doorOpenProgress - dt / DOOR_ANIM_SEC).coerceAtLeast(0f)
                    isVipWalking = true
                    vipFacingRight = false
                    vipWalkPhase += dt * 9.5f
                    vipBobOffset = abs(sin(vipWalkPhase)) * 1.4f
                    vipXNorm -= VIP_WALK_SPEED_NORM * dt
                    if (vipXNorm <= lobbyDoorNorm) {
                        vipXNorm = lobbyDoorNorm
                        enterVipStaying()
                    }
                }
            }

            VipState.VIP_STAYING -> {
                doorOpenProgress = 0f
                headlightIntensity = 0.25f
                stateTimerSec -= dt
                updateVipTowerWander(dt)

                // Ambient coin / heart twinkle while awaiting tap
                if (!rewardClaimed) {
                    emoteEmitCooldownSec -= dt
                    if (emoteEmitCooldownSec <= 0f) {
                        emoteEmitCooldownSec = 3.8f + nextWanderFloat() * 2.0f
                        val kind = if (nextWanderFloat() < 0.65f) EMOTE_COIN else EMOTE_HEART
                        spawnEmote(vipXNorm, vipFloorIndex, kind, (nextWanderFloat() - 0.5f) * 14f, -26f)
                    }
                }

                // 2-minute timeout without tap -> auto-hide gift badge & depart
                if (stateTimerSec <= 0f) {
                    enterVipReturningToCar()
                }
            }

            VipState.VIP_RETURNING_TO_CAR -> {
                headlightIntensity = 0.65f
                when (returningSubPhase) {
                    0 -> {
                        vipFloorIndex = 0
                        val dx = lobbyDoorNorm - vipXNorm
                        val step = VIP_WALK_SPEED_NORM * 1.15f * dt
                        if (abs(dx) <= step) {
                            vipXNorm = lobbyDoorNorm
                            returningSubPhase = 1
                            animElapsedSec = 0f
                        } else {
                            vipFacingRight = dx > 0f
                            vipXNorm += if (dx > 0f) step else -step
                            isVipWalking = true
                            vipWalkPhase += dt * 10f
                            vipBobOffset = abs(sin(vipWalkPhase)) * 1.4f
                        }
                    }

                    1 -> {
                        doorOpenProgress = (doorOpenProgress + dt / DOOR_ANIM_SEC).coerceAtMost(1f)
                        val doorX = carParkNorm - 0.01f
                        val dx = doorX - vipXNorm
                        val step = VIP_WALK_SPEED_NORM * dt
                        if (abs(dx) <= step) {
                            vipXNorm = doorX
                            isVipWalking = false
                            returningSubPhase = 2
                            animElapsedSec = 0f
                        } else {
                            vipFacingRight = true
                            vipXNorm += step
                            isVipWalking = true
                            vipWalkPhase += dt * 9.5f
                            vipBobOffset = abs(sin(vipWalkPhase)) * 1.4f
                        }
                    }

                    else -> {
                        animElapsedSec += dt
                        doorOpenProgress = (1f - animElapsedSec / DOOR_ANIM_SEC).coerceIn(0f, 1f)
                        isVipWalking = false
                        if (doorOpenProgress <= 0f) {
                            enterCarDeparting()
                        }
                    }
                }
            }

            VipState.CAR_DEPARTING -> {
                animElapsedSec += dt
                val t = (animElapsedSec / CAR_DEPART_DURATION_SEC).coerceIn(0f, 1f)
                val eased = t * t * t
                val prevX = carXNorm
                carXNorm = carParkNorm + (carOffscreenRightNorm - carParkNorm) * eased
                carSpeedNormPerSec = (carXNorm - prevX) / dt
                wheelRotationRad += abs(carXNorm - prevX) * 48f
                headlightIntensity = 0.85f + 0.15f * t
                doorOpenProgress = 0f

                if (t >= 1f) {
                    carXNorm = carOffscreenRightNorm
                    carSpeedNormPerSec = 0f
                    visitsCompleted++
                    enterWaitingCooldown()
                }
            }
        }
    }

    /**
     * Exact Jetpack Compose Canvas touch hit-testing checking the VIP's expanded touch bounding box
     * (enforcing at least [minTouchTargetPx], e.g. `48.dp` / `>= 44.dp` on mobile for effortless tapping).
     *
     * When tapped during [VipState.VIP_STAYING] (and `!rewardClaimed`):
     * 1. Marks `rewardClaimed = true` (strictly prevents double-claiming).
     * 2. Grants scaled `5x` tower income/min Cash OR `+2` Gems + temporary `x1.5` VIP Tip burst.
     * 3. Fires pixel coin/sparkle burst & rising `+$XX.XK!` / `+2 GEMS!` floating text.
     * 4. Transitions cleanly to [VipState.VIP_RETURNING_TO_CAR].
     */
    fun onCanvasTap(
        tapOffset: Offset,
        canvasWidth: Float,
        streetY: Float,
        floorHeight: Float,
        pixelScale: Float,
        minTouchTargetPx: Float,
    ): VipRewardEvent? {
        if (!isVipTappable) return null
        val vipW = VipPixelRenderer.VIP_W * pixelScale
        val vipH = VipPixelRenderer.VIP_H * pixelScale
        val floorBaseY = streetY - vipFloorIndex * floorHeight
        val cx = vipXNorm * canvasWidth
        // Center hit box slightly upward to include both the VIP sprite and floating gift/coin badge
        val cy = floorBaseY - vipH * 0.65f - vipBobOffset * pixelScale

        val halfW = maxOf(vipW * 0.9f, minTouchTargetPx * 0.5f)
        val halfH = maxOf(vipH * 0.95f, minTouchTargetPx * 0.5f)

        val hit = abs(tapOffset.x - cx) <= halfW && abs(tapOffset.y - cy) <= halfH
        return if (hit) claimStayReward(source = "VIP Tap") else null
    }

    /**
     * World-coordinate hit-testing used by the live Android `GameSurfaceView` / `TowerRenderer`.
     */
    fun onWorldTap(
        worldX: Float,
        worldY: Float,
        towerLeftPx: Float,
        towerWidthPx: Float,
        streetYPx: Float,
        floorHeightPx: Float,
        minHitRadiusWorldPx: Float = 26f,
    ): VipRewardEvent? {
        if (!isVipTappable) return null
        val px = (floorHeightPx / 34f).coerceIn(1.8f, 6f)
        val worldSpan = towerWidthPx * 1.48f
        val worldOriginX = towerLeftPx - towerWidthPx * 0.08f
        val vipH = VipPixelRenderer.VIP_H * px
        val cx = worldOriginX + vipXNorm * worldSpan
        val cy = (streetYPx - vipFloorIndex * floorHeightPx) - vipH * 0.65f

        val hit = abs(worldX - cx) <= minHitRadiusWorldPx && abs(worldY - cy) <= minHitRadiusWorldPx
        return if (hit) claimStayReward(source = "VIP Guest") else null
    }

    /**
     * Direct programmatic claim helper (e.g., from HUD CTA button or unit tests).
     * Strictly enforces `VIP_STAYING` + `!rewardClaimed` so double-claiming is impossible.
     */
    fun tapActiveVipOrLimo(): VipRewardEvent? {
        if (!isVipTappable) return null
        return claimStayReward(source = "VIP Guest")
    }

    private fun claimStayReward(source: String): VipRewardEvent? {
        if (state != VipState.VIP_STAYING || rewardClaimed) return null
        val profile = activeProfile ?: return null

        // 1. Immediately lock against double-claiming
        rewardClaimed = true

        // 2. Compute scaled reward: 5x tower income/min in Cash OR +2 Gems, plus x1.5 VIP Tip burst
        val isGemReward = profile.rewardKind == VipRewardKind.GEMS_PLUS_2
        val bonusCash = if (isGemReward) {
            0.0
        } else {
            maxOf(towerIncomePerMin * CASH_REWARD_INCOME_MULTIPLIER, profile.cashTipAmount, 500.0)
        }
        val bonusGems = if (isGemReward) GEM_REWARD_AMOUNT else 0

        if (bonusCash > 0.0) totalTipsEarned += bonusCash
        if (bonusGems > 0) totalGemsEarned += bonusGems

        // Apply temporary x1.5 VIP Tip multiplier burst
        activeTipMultiplier = VIP_TIP_BURST_MULTIPLIER
        activeBoostPercent = 50
        activeBoostRemainingSec = VIP_TIP_BURST_DURATION_SEC

        val burstLabel = if (isGemReward) {
            "+$bonusGems GEMS!"
        } else {
            "+$${formatShortCash(bonusCash)}!"
        }

        // 3. Spawn crisp zero-allocation pixel coin/sparkle burst + rising floating label
        triggerRewardParticleBurst(
            xNorm = vipXNorm,
            floorIdx = vipFloorIndex,
            label = burstLabel,
            isGems = isGemReward,
        )

        // 4. Transition cleanly to VIP_RETURNING_TO_CAR so VIP walks back to limo and drives away
        enterVipReturningToCar()

        return VipRewardEvent(
            profile = profile,
            rewardKind = profile.rewardKind,
            bonusCash = bonusCash,
            bonusGems = bonusGems,
            tipMultiplier = VIP_TIP_BURST_MULTIPLIER,
            incomeBoostPercent = 50,
            boostDurationSec = VIP_TIP_BURST_DURATION_SEC,
            formattedBurstLabel = burstLabel,
            source = source,
        )
    }

    private fun triggerRewardParticleBurst(
        xNorm: Float,
        floorIdx: Int,
        label: String,
        isGems: Boolean,
    ) {
        burstTextActive = true
        burstTextLabel = label
        burstTextXNorm = xNorm
        burstTextFloorIndex = floorIdx
        burstTextRisePx = 0f
        burstTextLifeSec = 0f
        burstTextMaxLifeSec = 1.65f
        burstTextIsGems = isGems

        val primaryKind = if (isGems) EMOTE_GEM else EMOTE_COIN
        for (k in 0 until 12) {
            val angle = -PI.toFloat() * 0.15f - (PI.toFloat() * 0.70f) * (k / 11f)
            val speed = 34f + (k % 3) * 18f
            val vx = cos(angle) * speed
            val vy = sin(angle) * speed - 18f
            val kind = if (k % 3 == 0) EMOTE_STAR else primaryKind
            spawnEmote(xNorm, floorIdx, kind, vx, vy, maxLife = 1.15f + (k % 3) * 0.18f)
        }
    }

    /** Debug control: immediately dispatches a freshly randomized VIP limousine from the right edge. */
    fun triggerVipNow() = summonVipNow()

    /** Alias for [triggerVipNow]. */
    fun summonVipNow() {
        beginCarArrival()
    }

    /**
     * Debug control: fast-forwards the active cooldown or stay timer by [seconds] (default 60s).
     */
    fun fastForwardTimer(seconds: Float = 60f) {
        when (state) {
            VipState.WAITING_COOLDOWN -> {
                stateTimerSec = (stateTimerSec - seconds).coerceAtLeast(0f)
                if (stateTimerSec <= 0f) beginCarArrival()
            }
            VipState.VIP_STAYING -> {
                stateTimerSec = (stateTimerSec - seconds).coerceAtLeast(0f)
                if (stateTimerSec <= 0f) enterVipReturningToCar()
            }
            VipState.CAR_ARRIVING -> {
                carXNorm = carParkNorm
                enterVipExitingCar()
            }
            VipState.VIP_EXITING_CAR -> {
                vipXNorm = lobbyDoorNorm
                enterVipStaying()
            }
            VipState.VIP_RETURNING_TO_CAR -> {
                enterCarDeparting()
            }
            VipState.CAR_DEPARTING -> {
                carXNorm = carOffscreenRightNorm
                visitsCompleted++
                enterWaitingCooldown()
            }
        }
    }

    fun snapshot(): VipUiSnapshot {
        val remaining = when (state) {
            VipState.WAITING_COOLDOWN, VipState.VIP_STAYING -> stateTimerSec.coerceAtLeast(0f)
            else -> 0f
        }
        return VipUiSnapshot(
            state = state,
            stateRemainingSec = remaining,
            stayProgress = stayProgress,
            cooldownDurationSec = cooldownDurationSec,
            stayDurationSec = stayDurationSec,
            activeProfile = activeProfile,
            isCarVisible = isCarVisible,
            isVipVisible = isVipVisible,
            rewardClaimed = rewardClaimed,
            isBonusTapReady = isVipTappable,
            activeBoostRemainingSec = activeBoostRemainingSec,
            activeTipMultiplier = activeTipMultiplier,
            activeBoostPercent = activeBoostPercent,
            totalTipsEarned = totalTipsEarned,
            totalGemsEarned = totalGemsEarned,
            visitsCompleted = visitsCompleted,
        )
    }

    // ── State transitions ──

    private fun beginCarArrival() {
        val baseProfile = generator.nextProfile(towerLevel)
        // ~35% chance for +2 Gems VIP, ~65% chance for 5x Income Cash VIP
        val rewardKind = if ((abs(baseProfile.seed) % 10L) < 3L) {
            VipRewardKind.GEMS_PLUS_2
        } else {
            VipRewardKind.CASH_5X_INCOME
        }
        activeProfile = baseProfile.copy(rewardKind = rewardKind)
        state = VipState.CAR_ARRIVING
        stateTimerSec = 0f
        animElapsedSec = 0f
        carXNorm = carOffscreenRightNorm
        carSpeedNormPerSec = 0f
        doorOpenProgress = 0f
        isVipWalking = false
        rewardClaimed = false
    }

    private fun enterVipExitingCar() {
        state = VipState.VIP_EXITING_CAR
        animElapsedSec = 0f
        exitingSubPhase = 0
        doorOpenProgress = 0f
        vipXNorm = carParkNorm - 0.01f
        vipFloorIndex = 0
        vipFacingRight = false
        vipWalkPhase = 0f
        vipBobOffset = 0f
        isVipWalking = false
    }

    private fun enterVipStaying() {
        state = VipState.VIP_STAYING
        stateTimerSec = stayDurationSec
        animElapsedSec = 0f
        doorOpenProgress = 0f
        vipFloorIndex = 0
        vipPauseSec = 0.5f
        emoteEmitCooldownSec = 2.0f
        pickNextWanderWaypoint()
    }

    private fun enterVipReturningToCar() {
        state = VipState.VIP_RETURNING_TO_CAR
        animElapsedSec = 0f
        returningSubPhase = 0
        vipFloorIndex = 0
        vipBobOffset = 0f
    }

    private fun enterCarDeparting() {
        state = VipState.CAR_DEPARTING
        animElapsedSec = 0f
        doorOpenProgress = 0f
        isVipWalking = false
    }

    private fun enterWaitingCooldown() {
        state = VipState.WAITING_COOLDOWN
        stateTimerSec = cooldownDurationSec
        animElapsedSec = 0f
        activeProfile = null
        rewardClaimed = false
        carXNorm = carOffscreenRightNorm
        doorOpenProgress = 0f
    }

    private fun updateVipTowerWander(dt: Float) {
        if (vipPauseSec > 0f) {
            vipPauseSec -= dt
            isVipWalking = false
            vipBobOffset = 0f
            if (vipPauseSec <= 0f) {
                val maxFloors = availableFloorCount.coerceAtLeast(1)
                if (maxFloors > 1 && nextWanderFloat() < 0.42f) {
                    vipFloorIndex = (nextWanderFloat() * maxFloors).toInt().coerceIn(0, maxFloors - 1)
                }
                pickNextWanderWaypoint()
            }
            return
        }

        val dx = vipTargetXNorm - vipXNorm
        val step = VIP_WANDER_SPEED_NORM * dt
        if (abs(dx) <= step) {
            vipXNorm = vipTargetXNorm
            isVipWalking = false
            vipBobOffset = 0f
            vipPauseSec = 1.6f + nextWanderFloat() * 2.2f
        } else {
            vipFacingRight = dx > 0f
            vipXNorm += if (dx > 0f) step else -step
            isVipWalking = true
            vipWalkPhase += dt * 8.5f
            vipBobOffset = abs(sin(vipWalkPhase)) * 1.3f
        }
    }

    private fun pickNextWanderWaypoint() {
        val minX = towerLeftNorm + 0.04f
        val maxX = (towerRightNorm - 0.04f).coerceAtLeast(minX + 0.05f)
        vipTargetXNorm = minX + nextWanderFloat() * (maxX - minX)
    }

    // ── Zero-allocation particle pool ──

    private fun spawnEmote(
        xNorm: Float,
        floorIdx: Int,
        kind: Int,
        vxPx: Float,
        vyPx: Float,
        maxLife: Float = 1.45f,
    ) {
        // Find free slot or overwrite oldest slot
        var slot = -1
        var maxAge = -1f
        var oldestIdx = 0
        for (i in 0 until MAX_EMOTES) {
            if (!emoteActive[i]) {
                slot = i
                break
            }
            if (emoteLifeSec[i] > maxAge) {
                maxAge = emoteLifeSec[i]
                oldestIdx = i
            }
        }
        val idx = if (slot >= 0) slot else oldestIdx
        emoteActive[idx] = true
        emoteXNorm[idx] = xNorm
        emoteFloorIndex[idx] = floorIdx
        emoteOffsetXPx[idx] = 0f
        emoteOffsetYPx[idx] = 0f
        emoteVxPx[idx] = vxPx
        emoteVyPx[idx] = vyPx
        emoteLifeSec[idx] = 0f
        emoteMaxLifeSec[idx] = maxLife
        emoteKind[idx] = kind
    }

    private fun updateEmotes(dt: Float) {
        for (i in 0 until MAX_EMOTES) {
            if (!emoteActive[i]) continue
            emoteLifeSec[i] += dt
            emoteOffsetXPx[i] += emoteVxPx[i] * dt
            emoteOffsetYPx[i] += emoteVyPx[i] * dt
            // Soft pixel gravity on burst particles
            emoteVyPx[i] += 52f * dt
            if (emoteLifeSec[i] >= emoteMaxLifeSec[i]) {
                emoteActive[i] = false
            }
        }
    }

    private fun nextWanderFloat(): Float {
        wanderRngState = wanderRngState * 6364136223846793005L + 1442695040888963407L
        val bits = ((wanderRngState ushr 40) and 0xFFFFFFL).toInt()
        return bits / 16777216f
    }

    companion object {
        const val DEFAULT_COOLDOWN_SEC = 120f
        const val DEFAULT_STAY_SEC = 120f
        const val CAR_ARRIVE_DURATION_SEC = 3.2f
        const val CAR_DEPART_DURATION_SEC = 2.6f
        const val DOOR_ANIM_SEC = 0.45f
        const val VIP_WALK_SPEED_NORM = 0.14f
        const val VIP_WANDER_SPEED_NORM = 0.105f
        const val CASH_REWARD_INCOME_MULTIPLIER = 5.0
        const val GEM_REWARD_AMOUNT = 2
        const val VIP_TIP_BURST_MULTIPLIER = 1.5f
        const val VIP_TIP_BURST_DURATION_SEC = 45f
        const val MAX_EMOTES = 24

        const val EMOTE_COIN = 0
        const val EMOTE_HEART = 1
        const val EMOTE_STAR = 2
        const val EMOTE_GEM = 3

        fun formatShortCash(amount: Double): String = when {
            amount >= 1_000_000.0 -> String.format(java.util.Locale.US, "%.1fM", amount / 1_000_000.0)
            amount >= 1_000.0 -> String.format(java.util.Locale.US, "%.1fK", amount / 1_000.0)
            else -> amount.toInt().toString()
        }
    }
}
