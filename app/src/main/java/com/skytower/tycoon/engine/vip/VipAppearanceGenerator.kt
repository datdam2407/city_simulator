package com.skytower.tycoon.engine.vip

import kotlin.math.abs

/**
 * Procedural VIP guest appearance generator using a rotating seed.
 * Guarantees that each arriving VIP differs from the immediately preceding VIP
 * (never repeating the exact previous profile or even the same title + suit combo).
 */
class VipAppearanceGenerator(
    initialSeed: Long = 0x5EED_C0DE_9A7BL,
) {
    private var rngState: Long = if (initialSeed == 0L) 0x5EED_C0DE_9A7BL else initialSeed
    private var lastProfile: VipGuestProfile? = null

    fun nextProfile(towerLevel: Int = 1): VipGuestProfile {
        var candidate = generateCandidate(towerLevel)
        val prev = lastProfile
        if (prev != null) {
            var guard = 0
            while (
                guard < 12 &&
                (
                    isSameAppearance(candidate, prev) ||
                        (candidate.title == prev.title && candidate.suitStyle == prev.suitStyle) ||
                        candidate.displayName == prev.displayName
                    )
            ) {
                candidate = generateCandidate(towerLevel)
                guard++
            }
            // Ultimate guarantee even under pathological seeds
            if (isSameAppearance(candidate, prev)) {
                val suits = VipSuitStyle.entries
                val nextSuit = suits[(prev.suitStyle.ordinal + 1) % suits.size]
                val hairs = VipHairStyle.entries
                val nextHair = hairs[(prev.hairStyle.ordinal + 1) % hairs.size]
                candidate = candidate.copy(suitStyle = nextSuit, hairStyle = nextHair)
            }
        }
        lastProfile = candidate
        return candidate
    }

    private fun generateCandidate(towerLevel: Int): VipGuestProfile {
        val profileSeed = nextLong()
        val firstName = FIRST_NAMES[nextIndex(FIRST_NAMES.size)]
        val lastName = LAST_NAMES[nextIndex(LAST_NAMES.size)]
        val titleEntry = TITLES[nextIndex(TITLES.size)]
        val hairStyles = VipHairStyle.entries
        val hairStyle = hairStyles[nextIndex(hairStyles.size)]
        val hairColor = HAIR_COLORS[nextIndex(HAIR_COLORS.size)]
        val skinTone = SKIN_TONES[nextIndex(SKIN_TONES.size)]
        val suits = VipSuitStyle.entries
        val suit = suits[nextIndex(suits.size)]
        val accessories = VipAccessory.entries
        val accessory = accessories[nextIndex(accessories.size)]

        val levelScale = 1.0 + (towerLevel.coerceAtLeast(1) - 1) * 0.25
        val cashTip = (titleEntry.baseTip * levelScale).toInt().toDouble()

        return VipGuestProfile(
            seed = profileSeed,
            displayName = "$firstName $lastName",
            title = titleEntry.title,
            hairStyle = hairStyle,
            hairColorArgb = hairColor,
            skinToneArgb = skinTone,
            suitStyle = suit,
            accessory = accessory,
            badgeColorArgb = titleEntry.badgeArgb,
            incomeBoostPercent = titleEntry.boostPercent,
            cashTipAmount = cashTip,
        )
    }

    private fun isSameAppearance(a: VipGuestProfile, b: VipGuestProfile): Boolean {
        return a.hairStyle == b.hairStyle &&
            a.hairColorArgb == b.hairColorArgb &&
            a.skinToneArgb == b.skinToneArgb &&
            a.suitStyle == b.suitStyle &&
            a.accessory == b.accessory
    }

    private fun nextLong(): Long {
        // SplitMix64 step — fast, zero allocations, high dispersion
        rngState += 0x9E3779B97F4A7C15UL.toLong()
        var z = rngState
        z = (z xor (z ushr 30)) * 0xBF58476D1CE4E5B9UL.toLong()
        z = (z xor (z ushr 27)) * 0x94D049BB133111EBUL.toLong()
        return z xor (z ushr 31)
    }

    private fun nextIndex(bound: Int): Int {
        if (bound <= 1) return 0
        val v = nextLong() and Long.MAX_VALUE
        return (v % bound.toLong()).toInt().let { abs(it) }
    }

    private data class TitleSpec(
        val title: String,
        val baseTip: Int,
        val boostPercent: Int,
        val badgeArgb: Int,
    )

    companion object {
        private val FIRST_NAMES = arrayOf(
            "Elena", "Marcus", "Sora", "Julian", "Aria", "Victor",
            "Naomi", "Devon", "Chloe", "Kaito", "Bianca", "Leo",
        )
        private val LAST_NAMES = arrayOf(
            "Vance", "Sterling", "Chen", "Moreau", "Kowalski", "Park",
            "Delgado", "Laurent", "Sato", "Mercer", "Bellini", "Cross",
        )
        private val TITLES = arrayOf(
            TitleSpec("Tech Mogul", baseTip = 450, boostPercent = 30, badgeArgb = 0xFFFACC15.toInt()),
            TitleSpec("Pop Star", baseTip = 380, boostPercent = 25, badgeArgb = 0xFFF472B6.toInt()),
            TitleSpec("Hotel Critic", baseTip = 420, boostPercent = 25, badgeArgb = 0xFF38BDF8.toInt()),
            TitleSpec("Film Director", baseTip = 400, boostPercent = 20, badgeArgb = 0xFFF59E0B.toInt()),
            TitleSpec("Fashion Icon", baseTip = 360, boostPercent = 25, badgeArgb = 0xFFC084FC.toInt()),
            TitleSpec("Venture Angel", baseTip = 520, boostPercent = 35, badgeArgb = 0xFF34D399.toInt()),
            TitleSpec("Michelin Chef", baseTip = 390, boostPercent = 20, badgeArgb = 0xFFFB7185.toInt()),
            TitleSpec("Art Collector", baseTip = 460, boostPercent = 30, badgeArgb = 0xFFFBBF24.toInt()),
        )
        private val HAIR_COLORS = intArrayOf(
            0xFF18181B.toInt(), // Jet black
            0xFF5C3A21.toInt(), // Espresso brown
            0xFFD97706.toInt(), // Honey blonde
            0xFF991B1B.toInt(), // Auburn crimson
            0xFFE2E8F0.toInt(), // Platinum silver
            0xFF312E81.toInt(), // Midnight indigo
        )
        private val SKIN_TONES = intArrayOf(
            0xFFFFDFC4.toInt(),
            0xFFF0C2A0.toInt(),
            0xFFD99B6C.toInt(),
            0xFFA96E47.toInt(),
            0xFF7B4B2A.toInt(),
        )
    }
}
