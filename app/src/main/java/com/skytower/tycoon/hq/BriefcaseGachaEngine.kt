package com.skytower.tycoon.hq

import kotlin.math.abs

/**
 * 3 pixel-art Briefcase tiers with exact weighted drop rates & guaranteed rarity floors.
 */
enum class BriefcaseTier(
    val id: String,
    val title: String,
    val pullCount: Int,
    val gemCost: Int,
    val firstOpenFree: Boolean,
    val commonRatePct: Float,
    val rareRatePct: Float,
    val epicRatePct: Float,
    val legendaryRatePct: Float,
    val guaranteedMinRarity: ManagerRarity?,
    val guaranteeLabel: String,
) {
    BASIC(
        id = "basic_briefcase",
        title = "Basic Briefcase",
        pullCount = 2,
        gemCost = 50,
        firstOpenFree = true,
        commonRatePct = 75.0f,
        rareRatePct = 20.0f,
        epicRatePct = 4.5f,
        legendaryRatePct = 0.5f,
        guaranteedMinRarity = null,
        guaranteeLabel = "First open FREE · 2 managers",
    ),
    BUSINESS(
        id = "business_briefcase",
        title = "Business Briefcase",
        pullCount = 3,
        gemCost = 200,
        firstOpenFree = false,
        commonRatePct = 40.0f,
        rareRatePct = 42.0f,
        epicRatePct = 15.0f,
        legendaryRatePct = 3.0f,
        guaranteedMinRarity = ManagerRarity.RARE,
        guaranteeLabel = "Guarantees at least 1 Rare+",
    ),
    GOLDEN(
        id = "golden_briefcase",
        title = "Golden Briefcase",
        pullCount = 4,
        gemCost = 500,
        firstOpenFree = false,
        commonRatePct = 10.0f,
        rareRatePct = 40.0f,
        epicRatePct = 35.0f,
        legendaryRatePct = 15.0f,
        guaranteedMinRarity = ManagerRarity.EPIC,
        guaranteeLabel = "Guarantees at least 1 Epic+",
    ),
}

data class BriefcasePullCard(
    val definition: ManagerDefinition,
    val isNew: Boolean,
    val duplicateXpValue: Int,
)

data class BriefcaseRollResult(
    val tier: BriefcaseTier,
    val cards: List<BriefcasePullCard>,
    val highestRarity: ManagerRarity,
    val gemsSpent: Int,
    val wasFree: Boolean,
)

/**
 * Deterministic weighted-random **Briefcase Gacha Engine** pulling across all 4 departments
 * (including `IT`) with guaranteed minimum rarity floors and new vs duplicate `+XP` tagging.
 */
class BriefcaseGachaEngine(
    initialSeed: Long = 0x7A1E_59C3_B041L,
    private val roster: List<ManagerDefinition> = ManagerRoster.all,
) {
    private var rngState: Long = if (initialSeed == 0L) 0x7A1E_59C3_B041L else initialSeed

    fun roll(
        tier: BriefcaseTier,
        alreadyOwnedDefinitionIds: Set<String>,
        isFirstBasicFree: Boolean,
    ): BriefcaseRollResult {
        val seenIds = alreadyOwnedDefinitionIds.toMutableSet()
        val pulled = ArrayList<BriefcasePullCard>(tier.pullCount)
        var metGuarantee = tier.guaranteedMinRarity == null

        for (slot in 0 until tier.pullCount) {
            val isLastSlot = slot == tier.pullCount - 1
            val rarity = if (isLastSlot && !metGuarantee && tier.guaranteedMinRarity != null) {
                rollRarityAtLeast(tier, tier.guaranteedMinRarity)
            } else {
                rollRarity(tier)
            }
            if (tier.guaranteedMinRarity != null && rarity.ordinal >= tier.guaranteedMinRarity.ordinal) {
                metGuarantee = true
            }

            val pool = roster.filter { it.rarity == rarity }.ifEmpty { roster }
            val def = pool[nextIndex(pool.size)]
            val isNew = seenIds.add(def.id)
            pulled.add(
                BriefcasePullCard(
                    definition = def,
                    isNew = isNew,
                    duplicateXpValue = def.rarity.spareXpValue,
                ),
            )
        }

        val highest = pulled.maxByOrNull { it.definition.rarity.ordinal }?.definition?.rarity
            ?: ManagerRarity.COMMON
        val wasFree = tier == BriefcaseTier.BASIC && isFirstBasicFree
        val gemsSpent = if (wasFree) 0 else tier.gemCost

        return BriefcaseRollResult(
            tier = tier,
            cards = pulled,
            highestRarity = highest,
            gemsSpent = gemsSpent,
            wasFree = wasFree,
        )
    }

    private fun rollRarity(tier: BriefcaseTier): ManagerRarity {
        val roll = nextFloat() * 100f
        val cEnd = tier.commonRatePct
        val rEnd = cEnd + tier.rareRatePct
        val eEnd = rEnd + tier.epicRatePct
        return when {
            roll < cEnd -> ManagerRarity.COMMON
            roll < rEnd -> ManagerRarity.RARE
            roll < eEnd -> ManagerRarity.EPIC
            else -> ManagerRarity.LEGENDARY
        }
    }

    private fun rollRarityAtLeast(tier: BriefcaseTier, minRarity: ManagerRarity): ManagerRarity {
        val candidates = ManagerRarity.entries.filter { it.ordinal >= minRarity.ordinal }
        val weights = candidates.map { rarity ->
            when (rarity) {
                ManagerRarity.COMMON -> tier.commonRatePct
                ManagerRarity.RARE -> tier.rareRatePct
                ManagerRarity.EPIC -> tier.epicRatePct
                ManagerRarity.LEGENDARY -> tier.legendaryRatePct
            }
        }
        val sum = weights.sum().coerceAtLeast(1f)
        var cursor = nextFloat() * sum
        for (i in candidates.indices) {
            cursor -= weights[i]
            if (cursor <= 0f) return candidates[i]
        }
        return candidates.last()
    }

    private fun nextLong(): Long {
        rngState += 0x9E3779B97F4A7C15UL.toLong()
        var z = rngState
        z = (z xor (z ushr 30)) * 0xBF58476D1CE4E5B9UL.toLong()
        z = (z xor (z ushr 27)) * 0x94D049BB133111EBUL.toLong()
        return z xor (z ushr 31)
    }

    private fun nextFloat(): Float {
        val bits = ((nextLong() ushr 40) and 0xFFFFFFL).toInt()
        return bits / 16777216f
    }

    private fun nextIndex(bound: Int): Int {
        if (bound <= 1) return 0
        return abs((nextLong() and Long.MAX_VALUE) % bound.toLong()).toInt()
    }
}
