package com.skytower.tycoon.simulation

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Room grouping matching the Build Catalog tabs: SUPPLY, HOME, OFFICE, FOOD, DECOR. */
@Serializable
enum class RoomCategory { SUPPLY, HOME, OFFICE, FOOD, DECOR, INFRA }

@Serializable
data class EconomyConstants(
    @SerialName("starting_coins") val startingCoins: Double = 4500.0,
    @SerialName("starting_gems") val startingGems: Int = 30,
    @SerialName("starting_builders") val startingBuilders: Int = 2,
    @SerialName("starting_base_power") val startingBasePower: Int = 20,
    @SerialName("starting_base_water") val startingBaseWater: Int = 24,
    @SerialName("slots_per_floor") val slotsPerFloor: Int = 13,
    @SerialName("starting_floors_above") val startingFloorsAbove: Int = 2,
    @SerialName("starting_basements") val startingBasements: Int = 1,
    @SerialName("max_floors_above") val maxFloorsAbove: Int = 30,
    @SerialName("max_basements") val maxBasements: Int = 5,
    @SerialName("floor_base_cost") val floorBaseCost: Double = 4200.0,
    @SerialName("floor_cost_multiplier") val floorCostMultiplier: Double = 1.75,
    @SerialName("basement_base_cost") val basementBaseCost: Double = 4800.0,
    @SerialName("basement_cost_multiplier") val basementCostMultiplier: Double = 1.85,
    @SerialName("upgrade_time_multiplier") val upgradeTimeMultiplier: Double = 1.5,
    @SerialName("demolish_refund_rate") val demolishRefundRate: Double = 0.25,
    @SerialName("offline_earnings_rate") val offlineEarningsRate: Double = 0.25,
    @SerialName("offline_max_hours") val offlineMaxHours: Double = 3.0,
    @SerialName("gem_speedup_seconds_per_gem") val gemSpeedupSecondsPerGem: Int = 30,
    @SerialName("xp_per_coin_spent") val xpPerCoinSpent: Double = 0.05,
    @SerialName("xp_base_per_level") val xpBasePerLevel: Double = 180.0,
    @SerialName("xp_level_multiplier") val xpLevelMultiplier: Double = 1.45,
    @SerialName("income_popup_interval_sec") val incomePopupIntervalSec: Double = 5.0,
    @SerialName("autosave_interval_sec") val autosaveIntervalSec: Double = 30.0,
)

@Serializable
data class RoomType(
    val id: String,
    val name: String,
    val category: RoomCategory,
    @SerialName("width_slots") val widthSlots: Int = 1,
    @SerialName("build_cost") val buildCost: Double,
    @SerialName("build_time_sec") val buildTimeSec: Double,
    @SerialName("base_income_per_min") val baseIncomePerMin: Double,
    @SerialName("power_delta") val powerDelta: Int,
    @SerialName("water_delta") val waterDelta: Int,
    @SerialName("population_delta") val populationDelta: Int,
    @SerialName("builder_delta") val builderDelta: Int = 0,
    @SerialName("is_basement_only") val isBasementOnly: Boolean,
    @SerialName("allow_any_floor") val allowAnyFloor: Boolean = false,
    @SerialName("max_level") val maxLevel: Int = 10,
    @SerialName("unlock_level") val unlockLevel: Int = 1,
    @SerialName("max_count") val maxCount: Int = 0,
    @SerialName("serves_label") val servesLabel: String = "",
    @SerialName("size_badge") val sizeBadge: String = "",
    @SerialName("basement_power_bonus") val basementPowerBonus: Int = 0,
    @SerialName("basement_water_bonus") val basementWaterBonus: Int = 0,
    @SerialName("prefer_basement_tint") val preferBasementTint: Boolean = false,
    @SerialName("upgrade_cost_multiplier") val upgradeCostMultiplier: Double = 1.6,
    @SerialName("upgrade_income_multiplier") val upgradeIncomeMultiplier: Double = 1.4,
    @SerialName("color_hex") val colorHex: String = "#888888",
    @SerialName("bonus_tip") val bonusTip: String = "",
) {
    /** Display badge in top-right of build card (e.g. "2", "3", "13", or "5x2"). */
    val displaySizeBadge: String get() = sizeBadge.ifEmpty { widthSlots.toString() }

    /** Rooms with allowAnyFloor (or INFRA) may be placed on any floor; others follow [isBasementOnly]. */
    fun allowedOn(floorIndex: Int): Boolean = when {
        allowAnyFloor || category == RoomCategory.INFRA -> true
        isBasementOnly -> floorIndex < 0
        else -> floorIndex >= 0
    }
}

@Serializable
enum class QuestTargetType {
    BUILD_ROOM,
    REACH_POPULATION,
    REACH_COINS,
    BUILD_FLOOR,
    BUILD_ELEVATOR_HEIGHT,
    UPGRADE_ROOM,
}

@Serializable
data class QuestDef(
    val id: String,
    val title: String,
    @SerialName("target_type") val targetType: QuestTargetType,
    @SerialName("target_id") val targetId: String? = null,
    @SerialName("target_value") val targetValue: Int,
    @SerialName("reward_coins") val rewardCoins: Int,
    @SerialName("reward_gems") val rewardGems: Int,
    @SerialName("reward_xp") val rewardXp: Int,
    @SerialName("foreman_dialogue") val foremanDialogue: String,
)

@Serializable
data class GameConfig(
    val version: Int = 3,
    @SerialName("economy_constants") val economy: EconomyConstants = EconomyConstants(),
    @SerialName("room_types") val roomTypes: List<RoomType> = emptyList(),
    @SerialName("initial_quests") val quests: List<QuestDef> = emptyList(),
) {
    private val roomsById: Map<String, RoomType> by lazy { roomTypes.associateBy { it.id } }

    fun roomType(id: String): RoomType =
        roomTypeOrNull(id) ?: throw IllegalArgumentException("Unknown room type: $id")

    fun roomTypeOrNull(id: String): RoomType? =
        if (id == LOBBY_ID) LOBBY_TYPE
        else roomsById[id] ?: com.skytower.tycoon.ui.catalog.RoomCatalog.findById(id)?.toSimulationRoomType()

    companion object {
        const val LOBBY_ID = "lobby"

        val LOBBY_TYPE = RoomType(
            id = LOBBY_ID,
            name = "Lobby",
            category = RoomCategory.INFRA,
            widthSlots = 2,
            buildCost = 0.0,
            buildTimeSec = 0.0,
            baseIncomePerMin = 0.0,
            powerDelta = 0,
            waterDelta = 0,
            populationDelta = 0,
            builderDelta = 0,
            isBasementOnly = false,
            allowAnyFloor = false,
            maxLevel = 1,
            unlockLevel = 1,
            maxCount = 1,
            colorHex = "#F3E4C8",
            bonusTip = "Main entrance. Cannot be demolished.",
        )

        val json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

        fun parse(rawJson: String): GameConfig = json.decodeFromString(rawJson)
    }
}
