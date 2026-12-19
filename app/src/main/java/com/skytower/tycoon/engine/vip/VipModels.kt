package com.skytower.tycoon.engine.vip

/**
 * Exact 6-state lifecycle for the looping 2-minute stay / 2-minute cooldown VIP limousine system.
 */
enum class VipState {
    /** Waiting 120 seconds off-screen before dispatching the next limousine. */
    WAITING_COOLDOWN,

    /** Black limousine enters from right edge and decelerates smoothly next to the tower entrance. */
    CAR_ARRIVING,

    /** Newly generated VIP steps out of the limousine door and walks left into the tower lobby. */
    VIP_EXITING_CAR,

    /** VIP visits floors/rooms inside the tower for up to 120s with a floating golden gift/coin badge. */
    VIP_STAYING,

    /** After tapping to claim reward OR 120s timeout, VIP walks back to the parked limousine and boards. */
    VIP_RETURNING_TO_CAR,

    /** Limousine accelerates smoothly off the right edge before returning to WAITING_COOLDOWN. */
    CAR_DEPARTING,
}

enum class VipRewardKind {
    /** 5x current tower income/min in Cash + temporary x1.5 VIP Tip burst. */
    CASH_5X_INCOME,

    /** +2 Gems + temporary x1.5 VIP Tip burst. */
    GEMS_PLUS_2,
}

enum class VipHairStyle {
    SLICK_BACK,
    SIDE_PART,
    POMPADOUR,
    BOB_CUT,
    HIGH_BUN,
    CURLY_CROWN,
}

enum class VipSuitStyle(
    val label: String,
    val jacketArgb: Int,
    val jacketHighlightArgb: Int,
    val jacketShadowArgb: Int,
    val accentArgb: Int,
    val pantsArgb: Int,
) {
    BLACK_TUXEDO(
        label = "Black Tuxedo",
        jacketArgb = 0xFF181C28.toInt(),
        jacketHighlightArgb = 0xFF2E364D.toInt(),
        jacketShadowArgb = 0xFF0C0E15.toInt(),
        accentArgb = 0xFFF8FAFC.toInt(),
        pantsArgb = 0xFF11141E.toInt(),
    ),
    BURGUNDY_BLAZER(
        label = "Burgundy Blazer",
        jacketArgb = 0xFF881337.toInt(),
        jacketHighlightArgb = 0xFFBE123C.toInt(),
        jacketShadowArgb = 0xFF4C0519.toInt(),
        accentArgb = 0xFFFDE68A.toInt(),
        pantsArgb = 0xFF1E293B.toInt(),
    ),
    NAVY_SUIT(
        label = "Navy Executive",
        jacketArgb = 0xFF1E3A8A.toInt(),
        jacketHighlightArgb = 0xFF2563EB.toInt(),
        jacketShadowArgb = 0xFF172554.toInt(),
        accentArgb = 0xFF38BDF8.toInt(),
        pantsArgb = 0xFF0F172A.toInt(),
    ),
    GOLD_JACKET(
        label = "Gold-Accented Jacket",
        jacketArgb = 0xFFB45309.toInt(),
        jacketHighlightArgb = 0xFFF59E0B.toInt(),
        jacketShadowArgb = 0xFF78350F.toInt(),
        accentArgb = 0xFFFEF08A.toInt(),
        pantsArgb = 0xFF18181B.toInt(),
    ),
    EMERALD_VELVET(
        label = "Emerald Velvet",
        jacketArgb = 0xFF065F46.toInt(),
        jacketHighlightArgb = 0xFF10B981.toInt(),
        jacketShadowArgb = 0xFF064E3B.toInt(),
        accentArgb = 0xFFFACC15.toInt(),
        pantsArgb = 0xFF111827.toInt(),
    ),
    ROYAL_PLUM(
        label = "Royal Couture",
        jacketArgb = 0xFF581C87.toInt(),
        jacketHighlightArgb = 0xFF9333EA.toInt(),
        jacketShadowArgb = 0xFF3B0764.toInt(),
        accentArgb = 0xFFF9A8D4.toInt(),
        pantsArgb = 0xFF1E1B4B.toInt(),
    ),
}

enum class VipAccessory(val label: String) {
    NONE("Classic"),
    SUNGLASSES("Designer Shades"),
    GOLD_SHADES("Gold Aviators"),
    SILK_SCARF("Crimson Scarf"),
    PEARL_CHAIN("Diamond Collar"),
}

/**
 * Procedurally generated VIP guest profile with unique randomized visual traits and rewards.
 */
data class VipGuestProfile(
    val seed: Long,
    val displayName: String,
    val title: String,
    val hairStyle: VipHairStyle,
    val hairColorArgb: Int,
    val skinToneArgb: Int,
    val suitStyle: VipSuitStyle,
    val accessory: VipAccessory,
    val badgeColorArgb: Int,
    val incomeBoostPercent: Int,
    val cashTipAmount: Double,
    val rewardKind: VipRewardKind = VipRewardKind.CASH_5X_INCOME,
)

/**
 * Event emitted when the player taps the VIP guest during [VipState.VIP_STAYING] to claim their reward.
 */
data class VipRewardEvent(
    val profile: VipGuestProfile,
    val rewardKind: VipRewardKind,
    val bonusCash: Double,
    val bonusGems: Int,
    val tipMultiplier: Float,
    val incomeBoostPercent: Int,
    val boostDurationSec: Float,
    val formattedBurstLabel: String,
    val source: String,
)

/**
 * Immutable UI snapshot read by HUD / overlays without exposing mutable controller internals.
 */
data class VipUiSnapshot(
    val state: VipState,
    val stateRemainingSec: Float,
    val stayProgress: Float,
    val cooldownDurationSec: Float,
    val stayDurationSec: Float,
    val activeProfile: VipGuestProfile?,
    val isCarVisible: Boolean,
    val isVipVisible: Boolean,
    val rewardClaimed: Boolean,
    val isBonusTapReady: Boolean,
    val activeBoostRemainingSec: Float,
    val activeTipMultiplier: Float,
    val activeBoostPercent: Int,
    val totalTipsEarned: Double,
    val totalGemsEarned: Int,
    val visitsCompleted: Int,
)
