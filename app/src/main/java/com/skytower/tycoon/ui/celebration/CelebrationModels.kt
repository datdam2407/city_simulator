package com.skytower.tycoon.ui.celebration

/**
 * Represents a single square pixel card displayed in the `UNLOCKED` grid of a celebration modal.
 */
data class UnlockCardItem(
    val id: String,
    val title: String,
    val iconKey: String,
    val subtitle: String = "",
    val isFloorCap: Boolean = false,
    val isDecorBuff: Boolean = false,
)

/**
 * Configuration for a **Level-Up Celebration** (`LEVEL {level}!`).
 */
data class LevelUnlockConfig(
    val level: Int,
    val gemReward: Int,
    val unlockedItems: List<UnlockCardItem>,
    val maxFloorsUnlocked: Int,
)

/**
 * Configuration for a **Population Milestone Celebration** (`{milestone} PEOPLE!`).
 */
data class PopulationMilestoneConfig(
    val milestone: Int,
    val nextMilestone: Int,
    val unlockedDecorItems: List<UnlockCardItem>,
)

/**
 * Queued celebratory modal events so simultaneous level-ups and population milestones
 * display one after another without ever overlapping.
 */
sealed class CelebrationEvent {
    data class LevelUp(
        val config: LevelUnlockConfig,
    ) : CelebrationEvent()

    data class PopulationMilestone(
        val config: PopulationMilestoneConfig,
        val currentPeople: Int,
    ) : CelebrationEvent()
}

/**
 * Default registries matching Sky Tower Tycoon's room & population progression.
 */
object CelebrationRegistry {

    val populationMilestones: List<PopulationMilestoneConfig> = listOf(
        PopulationMilestoneConfig(
            milestone = 20,
            nextMilestone = 50,
            unlockedDecorItems = listOf(
                UnlockCardItem("lounge", "Lounge", "lounge", "+10% income", isDecorBuff = true),
                UnlockCardItem("quiet_room", "Quiet Room", "green_corner", "+10% income", isDecorBuff = true),
            ),
        ),
        PopulationMilestoneConfig(
            milestone = 50,
            nextMilestone = 65,
            unlockedDecorItems = listOf(
                UnlockCardItem("green_corner", "Green Corner", "green_corner", "+10% income", isDecorBuff = true),
            ),
        ),
        PopulationMilestoneConfig(
            milestone = 65,
            nextMilestone = 100,
            unlockedDecorItems = listOf(
                UnlockCardItem("atrium_garden", "Atrium Garden", "atrium_garden", "+12% income", isDecorBuff = true),
            ),
        ),
        PopulationMilestoneConfig(
            milestone = 100,
            nextMilestone = 115,
            unlockedDecorItems = listOf(
                UnlockCardItem("fountain_plaza", "Fountain Plaza", "fountain_plaza", "+15% income", isDecorBuff = true),
            ),
        ),
        PopulationMilestoneConfig(
            milestone = 115,
            nextMilestone = 150,
            unlockedDecorItems = listOf(
                UnlockCardItem("art_gallery", "Art Gallery", "art_gallery", "+15% income", isDecorBuff = true),
            ),
        ),
        PopulationMilestoneConfig(
            milestone = 150,
            nextMilestone = 200,
            unlockedDecorItems = listOf(
                UnlockCardItem("sky_garden", "Sky Garden", "sky_garden", "+18% income", isDecorBuff = true),
                UnlockCardItem("city_museum", "City Museum", "city_museum", "+20% income", isDecorBuff = true),
            ),
        ),
    )

    fun forLevel(level: Int): LevelUnlockConfig {
        val maxFloor = 3 + level * 2
        val gemReward = when {
            level <= 2 -> 5
            level <= 4 -> 10
            level <= 7 -> 15
            else -> 20
        }
        val items = when (level) {
            2 -> listOf(
                UnlockCardItem("apartment", "Apartment", "apartment"),
                UnlockCardItem("small_office", "Small Office", "small_office"),
                UnlockCardItem("cafe", "Cafe", "cafe"),
                UnlockCardItem("floor_cap_2", "Up to floor $maxFloor", "floor_cap", isFloorCap = true),
            )
            3 -> listOf(
                UnlockCardItem("loft", "Loft", "loft"),
                UnlockCardItem("bistro", "Bistro", "bistro"),
                UnlockCardItem("security_room", "Security", "security_room"),
                UnlockCardItem("floor_cap_3", "Up to floor $maxFloor", "floor_cap", isFloorCap = true),
            )
            4 -> listOf(
                UnlockCardItem("family_flat", "Family Flat", "family_flat"),
                UnlockCardItem("open_space", "Open Space", "small_office"),
                UnlockCardItem("restaurant", "Restaurant", "bistro"),
                UnlockCardItem("floor_cap_4", "Up to floor 11", "floor_cap", isFloorCap = true),
            )
            5 -> listOf(
                UnlockCardItem("tech_startup", "Tech Startup", "tech_startup"),
                UnlockCardItem("hotel_room", "Hotel Room", "hotel_room"),
                UnlockCardItem("server_room", "Server Room", "server_room"),
                UnlockCardItem("floor_cap_5", "Up to floor $maxFloor", "floor_cap", isFloorCap = true),
            )
            else -> listOf(
                UnlockCardItem("penthouse", "Penthouse", "penthouse"),
                UnlockCardItem("data_center", "Data Center", "data_center"),
                UnlockCardItem("medical_center", "Medical Hub", "medical_center"),
                UnlockCardItem("floor_cap_$level", "Up to floor $maxFloor", "floor_cap", isFloorCap = true),
            )
        }
        return LevelUnlockConfig(
            level = level,
            gemReward = gemReward,
            unlockedItems = items,
            maxFloorsUnlocked = if (level == 4) 11 else maxFloor,
        )
    }

    fun milestoneForThreshold(threshold: Int): PopulationMilestoneConfig? =
        populationMilestones.firstOrNull { it.milestone == threshold }
}
