package com.skytower.tycoon.ui.catalog

import com.skytower.tycoon.simulation.RoomCategory
import com.skytower.tycoon.simulation.RoomType

/** Top-bar filter categories for the Build & Room Collection Modal. */
enum class CatalogCategory(val label: String) {
    ALL("ALL"),
    SUPPLY("SUPPLY"),
    HOME("HOME"),
    OFFICE("OFFICE"),
    FOOD("FOOD"),
    DECOR("DECOR"),
}

/**
 * Typed unlock conditions displayed on locked room cards with a padlock badge.
 */
sealed interface UnlockRequirement {
    data object None : UnlockRequirement
    data class Level(val requiredLevel: Int) : UnlockRequirement
    data class People(val requiredPeople: Int) : UnlockRequirement
    data class RoomDependency(
        val roomId: String,
        val roomName: String,
        val requiredLevel: Int = 1,
    ) : UnlockRequirement

    /** Returns null when unlocked, or a crisp short label when locked (e.g. "Level 4", "50 people", "Needs Server Room Lv 1"). */
    fun lockReason(
        playerLevel: Int,
        totalPeople: Int,
        builtRoomMaxLevels: Map<String, Int>,
    ): String? = when (this) {
        None -> null
        is Level -> if (playerLevel < requiredLevel) "Level $requiredLevel" else null
        is People -> if (totalPeople < requiredPeople) "$requiredPeople people" else null
        is RoomDependency -> {
            val currentLv = builtRoomMaxLevels[roomId] ?: 0
            if (currentLv < requiredLevel) "Needs $roomName Lv $requiredLevel" else null
        }
    }
}

/**
 * Immutable catalog definition for every constructible room in Sky Tower Tycoon.
 */
data class RoomCatalogItem(
    val id: String,
    val name: String,
    val category: CatalogCategory,
    val widthSlots: Int,
    val heightFloors: Int = 1,
    val buildDurationSec: Int,
    val buildCost: Double,
    val capacityPeople: Int,
    val incomePerMin: Double,
    val powerDelta: Int,
    val waterDelta: Int,
    val bonusText: String,
    val unlockRequirement: UnlockRequirement = UnlockRequirement.None,
    val accentHex: String,
    val servesLabel: String = "",
    val isBasementPreferred: Boolean = false,
    val maxCount: Int = 0,
) {
    /** Compact top-right badge text: "1".."5", or "5x2" for double-height Cinema. */
    val slotBadge: String
        get() = if (heightFloors > 1) "${widthSlots}x$heightFloors" else widthSlots.toString()

    fun lockReason(
        playerLevel: Int,
        totalPeople: Int,
        builtRoomMaxLevels: Map<String, Int>,
    ): String? = unlockRequirement.lockReason(playerLevel, totalPeople, builtRoomMaxLevels)

    /** Converts this catalog definition into a simulation [RoomType] so every room is buildable in-world. */
    fun toSimulationRoomType(): RoomType = RoomType(
        id = id,
        name = name,
        category = when (category) {
            CatalogCategory.SUPPLY -> RoomCategory.SUPPLY
            CatalogCategory.HOME -> RoomCategory.HOME
            CatalogCategory.OFFICE -> RoomCategory.OFFICE
            CatalogCategory.FOOD -> RoomCategory.FOOD
            CatalogCategory.DECOR -> RoomCategory.DECOR
            CatalogCategory.ALL -> RoomCategory.DECOR
        },
        widthSlots = widthSlots,
        buildCost = buildCost,
        buildTimeSec = buildDurationSec.toDouble(),
        baseIncomePerMin = incomePerMin,
        powerDelta = powerDelta,
        waterDelta = waterDelta,
        populationDelta = capacityPeople,
        builderDelta = 0,
        isBasementOnly = false,
        allowAnyFloor = category == CatalogCategory.SUPPLY,
        maxLevel = 10,
        unlockLevel = (unlockRequirement as? UnlockRequirement.Level)?.requiredLevel ?: 1,
        maxCount = maxCount,
        servesLabel = servesLabel,
        sizeBadge = if (heightFloors > 1) slotBadge else "",
        preferBasementTint = isBasementPreferred,
        colorHex = accentHex,
        bonusTip = bonusText,
    )
}

/**
 * Full 35-room typed collection across HOME, OFFICE, FOOD, DECOR, and SUPPLY.
 */
object RoomCatalog {

    val supplyRooms: List<RoomCatalogItem> = listOf(
        RoomCatalogItem(
            id = "diesel_generator",
            name = "Generator",
            category = CatalogCategory.SUPPLY,
            widthSlots = 2,
            buildDurationSec = 15,
            buildCost = 2_400.0,
            capacityPeople = 0,
            incomePerMin = 0.0,
            powerDelta = 20,
            waterDelta = 0,
            bonusText = "+5 power in the basement",
            unlockRequirement = UnlockRequirement.None,
            accentHex = "#F59E0B",
            isBasementPreferred = true,
        ),
        RoomCatalogItem(
            id = "water_pump",
            name = "Water Pump",
            category = CatalogCategory.SUPPLY,
            widthSlots = 2,
            buildDurationSec = 15,
            buildCost = 3_000.0,
            capacityPeople = 0,
            incomePerMin = 0.0,
            powerDelta = 0,
            waterDelta = 20,
            bonusText = "+5 water in the basement",
            unlockRequirement = UnlockRequirement.None,
            accentHex = "#38BDF8",
            isBasementPreferred = true,
        ),
        RoomCatalogItem(
            id = "recycling_point",
            name = "Recycling Point",
            category = CatalogCategory.SUPPLY,
            widthSlots = 3,
            buildDurationSec = 90,
            buildCost = 4_000.0,
            capacityPeople = 1,
            incomePerMin = 420.0,
            powerDelta = -4,
            waterDelta = -4,
            bonusText = "-2 power, -2 water in the basement",
            unlockRequirement = UnlockRequirement.None,
            accentHex = "#22C55E",
            servesLabel = "Homes",
            isBasementPreferred = true,
        ),
        RoomCatalogItem(
            id = "server_room",
            name = "Server Room",
            category = CatalogCategory.SUPPLY,
            widthSlots = 3,
            buildDurationSec = 60,
            buildCost = 15_000.0,
            capacityPeople = 1,
            incomePerMin = 1_400.0,
            powerDelta = -5,
            waterDelta = 0,
            bonusText = "-3 power in the basement",
            unlockRequirement = UnlockRequirement.None,
            accentHex = "#64748B",
            servesLabel = "Offices",
            isBasementPreferred = true,
        ),
        RoomCatalogItem(
            id = "security_room",
            name = "Security Room",
            category = CatalogCategory.SUPPLY,
            widthSlots = 3,
            buildDurationSec = 30,
            buildCost = 7_500.0,
            capacityPeople = 2,
            incomePerMin = 960.0,
            powerDelta = -2,
            waterDelta = 0,
            bonusText = "-1 power in the basement",
            unlockRequirement = UnlockRequirement.None,
            accentHex = "#2563EB",
            servesLabel = "Cafes · Shops",
            isBasementPreferred = true,
        ),
        RoomCatalogItem(
            id = "parking",
            name = "Parking",
            category = CatalogCategory.SUPPLY,
            widthSlots = 4,
            buildDurationSec = 300,
            buildCost = 70_000.0,
            capacityPeople = 4,
            incomePerMin = 8_500.0,
            powerDelta = -5,
            waterDelta = 0,
            bonusText = "+10% to rooms nearby",
            unlockRequirement = UnlockRequirement.Level(6),
            accentHex = "#3B82F6",
            servesLabel = "Homes · Offices",
            isBasementPreferred = true,
        ),
    )

    val homeRooms: List<RoomCatalogItem> = listOf(
        RoomCatalogItem(
            id = "studio",
            name = "Studio",
            category = CatalogCategory.HOME,
            widthSlots = 2,
            buildDurationSec = 10,
            buildCost = 1_200.0,
            capacityPeople = 2,
            incomePerMin = 350.0,
            powerDelta = -2,
            waterDelta = -2,
            bonusText = "+2% income per floor from 4",
            unlockRequirement = UnlockRequirement.None,
            accentHex = "#F59E0B",
        ),
        RoomCatalogItem(
            id = "apartment",
            name = "Apartment",
            category = CatalogCategory.HOME,
            widthSlots = 3,
            buildDurationSec = 25,
            buildCost = 8_500.0,
            capacityPeople = 3,
            incomePerMin = 1_800.0,
            powerDelta = -3,
            waterDelta = -3,
            bonusText = "+5% income per neighbor: Decor",
            unlockRequirement = UnlockRequirement.None,
            accentHex = "#8B5CF6",
        ),
        RoomCatalogItem(
            id = "family_flat",
            name = "Family Flat",
            category = CatalogCategory.HOME,
            widthSlots = 4,
            buildDurationSec = 90,
            buildCost = 28_000.0,
            capacityPeople = 5,
            incomePerMin = 6_400.0,
            powerDelta = -5,
            waterDelta = -5,
            bonusText = "+5% income per neighbor: Parks",
            unlockRequirement = UnlockRequirement.Level(4),
            accentHex = "#EC4899",
        ),
        RoomCatalogItem(
            id = "loft",
            name = "Loft",
            category = CatalogCategory.HOME,
            widthSlots = 3,
            buildDurationSec = 120,
            buildCost = 48_000.0,
            capacityPeople = 3,
            incomePerMin = 12_500.0,
            powerDelta = -3,
            waterDelta = -3,
            bonusText = "+8% income on upper floors",
            unlockRequirement = UnlockRequirement.People(50),
            accentHex = "#38BDF8",
        ),
        RoomCatalogItem(
            id = "penthouse",
            name = "Penthouse",
            category = CatalogCategory.HOME,
            widthSlots = 5,
            buildDurationSec = 240,
            buildCost = 120_000.0,
            capacityPeople = 6,
            incomePerMin = 36_000.0,
            powerDelta = -6,
            waterDelta = -5,
            bonusText = "+12% income on top 3 floors",
            unlockRequirement = UnlockRequirement.Level(6),
            accentHex = "#FACC15",
        ),
        RoomCatalogItem(
            id = "hotel_room",
            name = "Hotel Room",
            category = CatalogCategory.HOME,
            widthSlots = 3,
            buildDurationSec = 300,
            buildCost = 220_000.0,
            capacityPeople = 3,
            incomePerMin = 72_000.0,
            powerDelta = -4,
            waterDelta = -5,
            bonusText = "+10% income per neighbor: Food",
            unlockRequirement = UnlockRequirement.RoomDependency("security_room", "Security Room", 1),
            accentHex = "#F97316",
        ),
    )

    val officeRooms: List<RoomCatalogItem> = listOf(
        RoomCatalogItem(
            id = "small_office",
            name = "Small Office",
            category = CatalogCategory.OFFICE,
            widthSlots = 2,
            buildDurationSec = 10,
            buildCost = 1_600.0,
            capacityPeople = 2,
            incomePerMin = 480.0,
            powerDelta = -2,
            waterDelta = -1,
            bonusText = "+5% income per neighbor: Cafe",
            unlockRequirement = UnlockRequirement.None,
            accentHex = "#60A5FA",
        ),
        RoomCatalogItem(
            id = "office",
            name = "Office",
            category = CatalogCategory.OFFICE,
            widthSlots = 3,
            buildDurationSec = 45,
            buildCost = 11_000.0,
            capacityPeople = 4,
            incomePerMin = 2_900.0,
            powerDelta = -3,
            waterDelta = -2,
            bonusText = "+5% income per neighbor: Offices",
            unlockRequirement = UnlockRequirement.None,
            accentHex = "#3B82F6",
        ),
        RoomCatalogItem(
            id = "open_space",
            name = "Open Space",
            category = CatalogCategory.OFFICE,
            widthSlots = 4,
            buildDurationSec = 120,
            buildCost = 34_000.0,
            capacityPeople = 6,
            incomePerMin = 8_200.0,
            powerDelta = -5,
            waterDelta = -2,
            bonusText = "+6% income per neighbor: Offices",
            unlockRequirement = UnlockRequirement.RoomDependency("server_room", "Server Room", 1),
            accentHex = "#0EA5E9",
        ),
        RoomCatalogItem(
            id = "coworking",
            name = "Coworking",
            category = CatalogCategory.OFFICE,
            widthSlots = 4,
            buildDurationSec = 180,
            buildCost = 62_000.0,
            capacityPeople = 7,
            incomePerMin = 16_500.0,
            powerDelta = -6,
            waterDelta = -3,
            bonusText = "+8% income per neighbor: Cafe",
            unlockRequirement = UnlockRequirement.People(50),
            accentHex = "#818CF8",
        ),
        RoomCatalogItem(
            id = "corporate_hq",
            name = "Corporate HQ",
            category = CatalogCategory.OFFICE,
            widthSlots = 5,
            buildDurationSec = 600,
            buildCost = 185_000.0,
            capacityPeople = 10,
            incomePerMin = 54_000.0,
            powerDelta = -10,
            waterDelta = -4,
            bonusText = "+10% to rooms nearby",
            unlockRequirement = UnlockRequirement.RoomDependency("server_room", "Server Room", 2),
            accentHex = "#6366F1",
        ),
        RoomCatalogItem(
            id = "conference_hall",
            name = "Conference Hall",
            category = CatalogCategory.OFFICE,
            widthSlots = 4,
            buildDurationSec = 900,
            buildCost = 260_000.0,
            capacityPeople = 8,
            incomePerMin = 78_000.0,
            powerDelta = -8,
            waterDelta = -4,
            bonusText = "+12% income to Offices on floor",
            unlockRequirement = UnlockRequirement.Level(8),
            accentHex = "#0284C7",
        ),
    )

    val foodRooms: List<RoomCatalogItem> = listOf(
        RoomCatalogItem(
            id = "cafe",
            name = "Cafe",
            category = CatalogCategory.FOOD,
            widthSlots = 2,
            buildDurationSec = 15,
            buildCost = 2_200.0,
            capacityPeople = 2,
            incomePerMin = 680.0,
            powerDelta = -2,
            waterDelta = -2,
            bonusText = "+5% income per neighbor: Offices",
            unlockRequirement = UnlockRequirement.None,
            accentHex = "#EF4444",
        ),
        RoomCatalogItem(
            id = "fast_food",
            name = "Fast Food",
            category = CatalogCategory.FOOD,
            widthSlots = 3,
            buildDurationSec = 45,
            buildCost = 12_500.0,
            capacityPeople = 4,
            incomePerMin = 3_400.0,
            powerDelta = -3,
            waterDelta = -3,
            bonusText = "+5% income per neighbor: Homes",
            unlockRequirement = UnlockRequirement.None,
            accentHex = "#F97316",
        ),
        RoomCatalogItem(
            id = "restaurant",
            name = "Restaurant",
            category = CatalogCategory.FOOD,
            widthSlots = 3,
            buildDurationSec = 120,
            buildCost = 42_000.0,
            capacityPeople = 5,
            incomePerMin = 11_200.0,
            powerDelta = -4,
            waterDelta = -4,
            bonusText = "+8% income per neighbor: Decor",
            unlockRequirement = UnlockRequirement.Level(4),
            accentHex = "#FB7185",
        ),
        RoomCatalogItem(
            id = "bar",
            name = "Bar",
            category = CatalogCategory.FOOD,
            widthSlots = 3,
            buildDurationSec = 240,
            buildCost = 88_000.0,
            capacityPeople = 5,
            incomePerMin = 24_000.0,
            powerDelta = -5,
            waterDelta = -4,
            bonusText = "+15% night income bonus",
            unlockRequirement = UnlockRequirement.People(80),
            accentHex = "#A855F7",
        ),
        RoomCatalogItem(
            id = "panoramic_restaurant",
            name = "Panoramic Restaurant",
            category = CatalogCategory.FOOD,
            widthSlots = 4,
            buildDurationSec = 1_500,
            buildCost = 310_000.0,
            capacityPeople = 8,
            incomePerMin = 92_000.0,
            powerDelta = -7,
            waterDelta = -6,
            bonusText = "+15% income on upper floors",
            unlockRequirement = UnlockRequirement.Level(9),
            accentHex = "#F59E0B",
        ),
    )

    val decorRooms: List<RoomCatalogItem> = listOf(
        RoomCatalogItem(
            id = "green_corner",
            name = "Green Corner",
            category = CatalogCategory.DECOR,
            widthSlots = 1,
            buildDurationSec = 10,
            buildCost = 900.0,
            capacityPeople = 1,
            incomePerMin = 180.0,
            powerDelta = -1,
            waterDelta = -1,
            bonusText = "+10% to rooms nearby",
            unlockRequirement = UnlockRequirement.None,
            accentHex = "#4ADE80",
        ),
        RoomCatalogItem(
            id = "lounge",
            name = "Lounge",
            category = CatalogCategory.DECOR,
            widthSlots = 2,
            buildDurationSec = 20,
            buildCost = 3_600.0,
            capacityPeople = 2,
            incomePerMin = 760.0,
            powerDelta = -1,
            waterDelta = -1,
            bonusText = "+10% to rooms nearby",
            unlockRequirement = UnlockRequirement.None,
            accentHex = "#2DD4BF",
        ),
        RoomCatalogItem(
            id = "quiet_room",
            name = "Quiet Room",
            category = CatalogCategory.DECOR,
            widthSlots = 2,
            buildDurationSec = 40,
            buildCost = 9_200.0,
            capacityPeople = 2,
            incomePerMin = 1_900.0,
            powerDelta = -1,
            waterDelta = -1,
            bonusText = "+8% to Homes nearby",
            unlockRequirement = UnlockRequirement.None,
            accentHex = "#93C5FD",
        ),
        RoomCatalogItem(
            id = "fitness_center",
            name = "Fitness Center",
            category = CatalogCategory.DECOR,
            widthSlots = 3,
            buildDurationSec = 120,
            buildCost = 24_000.0,
            capacityPeople = 4,
            incomePerMin = 5_800.0,
            powerDelta = -4,
            waterDelta = -3,
            bonusText = "+10% to Homes & Offices nearby",
            unlockRequirement = UnlockRequirement.Level(4),
            accentHex = "#FB923C",
        ),
        RoomCatalogItem(
            id = "atrium_garden",
            name = "Atrium Garden",
            category = CatalogCategory.DECOR,
            widthSlots = 3,
            buildDurationSec = 180,
            buildCost = 38_000.0,
            capacityPeople = 3,
            incomePerMin = 9_200.0,
            powerDelta = -2,
            waterDelta = -4,
            bonusText = "+12% to rooms nearby",
            unlockRequirement = UnlockRequirement.People(40),
            accentHex = "#22C55E",
        ),
        RoomCatalogItem(
            id = "fountain_plaza",
            name = "Fountain Plaza",
            category = CatalogCategory.DECOR,
            widthSlots = 3,
            buildDurationSec = 240,
            buildCost = 58_000.0,
            capacityPeople = 4,
            incomePerMin = 14_500.0,
            powerDelta = -2,
            waterDelta = -5,
            bonusText = "+12% to rooms on this floor",
            unlockRequirement = UnlockRequirement.Level(5),
            accentHex = "#38BDF8",
        ),
        RoomCatalogItem(
            id = "art_gallery",
            name = "Art Gallery",
            category = CatalogCategory.DECOR,
            widthSlots = 4,
            buildDurationSec = 360,
            buildCost = 96_000.0,
            capacityPeople = 5,
            incomePerMin = 26_000.0,
            powerDelta = -4,
            waterDelta = -2,
            bonusText = "+15% to rooms nearby",
            unlockRequirement = UnlockRequirement.People(75),
            accentHex = "#F472B6",
        ),
        RoomCatalogItem(
            id = "night_club",
            name = "Night Club",
            category = CatalogCategory.DECOR,
            widthSlots = 4,
            buildDurationSec = 600,
            buildCost = 145_000.0,
            capacityPeople = 7,
            incomePerMin = 42_000.0,
            powerDelta = -7,
            waterDelta = -3,
            bonusText = "+20% night income boost",
            unlockRequirement = UnlockRequirement.RoomDependency("security_room", "Security Room", 1),
            accentHex = "#C084FC",
        ),
        RoomCatalogItem(
            id = "sky_garden",
            name = "Sky Garden",
            category = CatalogCategory.DECOR,
            widthSlots = 5,
            buildDurationSec = 900,
            buildCost = 210_000.0,
            capacityPeople = 6,
            incomePerMin = 62_000.0,
            powerDelta = -3,
            waterDelta = -6,
            bonusText = "+18% to rooms on floor",
            unlockRequirement = UnlockRequirement.Level(8),
            accentHex = "#10B981",
        ),
        RoomCatalogItem(
            id = "spa",
            name = "Spa",
            category = CatalogCategory.DECOR,
            widthSlots = 4,
            buildDurationSec = 1_200,
            buildCost = 275_000.0,
            capacityPeople = 6,
            incomePerMin = 84_000.0,
            powerDelta = -5,
            waterDelta = -8,
            bonusText = "+15% to Homes & Hotels nearby",
            unlockRequirement = UnlockRequirement.People(120),
            accentHex = "#22D3EE",
        ),
        RoomCatalogItem(
            id = "cinema",
            name = "Cinema",
            category = CatalogCategory.DECOR,
            widthSlots = 5,
            heightFloors = 2,
            buildDurationSec = 1_500,
            buildCost = 390_000.0,
            capacityPeople = 12,
            incomePerMin = 128_000.0,
            powerDelta = -10,
            waterDelta = -4,
            bonusText = "+20% to rooms nearby (2 floors)",
            unlockRequirement = UnlockRequirement.Level(10),
            accentHex = "#EF4444",
        ),
        RoomCatalogItem(
            id = "city_museum",
            name = "City Museum",
            category = CatalogCategory.DECOR,
            widthSlots = 4,
            buildDurationSec = 1_500,
            buildCost = 460_000.0,
            capacityPeople = 9,
            incomePerMin = 152_000.0,
            powerDelta = -6,
            waterDelta = -3,
            bonusText = "+25% prestige bonus on floor",
            unlockRequirement = UnlockRequirement.People(160),
            accentHex = "#EAB308",
        ),
    )

    /** Complete ordered list of all 35 catalog rooms. */
    val allRooms: List<RoomCatalogItem> = buildList {
        addAll(supplyRooms)
        addAll(homeRooms)
        addAll(officeRooms)
        addAll(foodRooms)
        addAll(decorRooms)
    }

    private val byId: Map<String, RoomCatalogItem> = allRooms.associateBy { it.id }

    fun findById(id: String): RoomCatalogItem? = byId[id]

    fun byCategory(category: CatalogCategory): List<RoomCatalogItem> = when (category) {
        CatalogCategory.ALL -> allRooms
        CatalogCategory.SUPPLY -> supplyRooms
        CatalogCategory.HOME -> homeRooms
        CatalogCategory.OFFICE -> officeRooms
        CatalogCategory.FOOD -> foodRooms
        CatalogCategory.DECOR -> decorRooms
    }

    /**
     * Merges any live [GameConfig] room overrides (e.g., Crew Room, Elevator Shaft, extra Supply)
     * with the full 35-item [allRooms] collection without duplicating IDs.
     */
    fun mergedWithConfig(configRooms: List<RoomType>): List<RoomCatalogItem> {
        val configById = configRooms.associateBy { it.id }
        val result = ArrayList<RoomCatalogItem>(allRooms.size + 12)
        val seen = HashSet<String>(allRooms.size + 12)

        for (item in allRooms) {
            seen.add(item.id)
            val cfg = configById[item.id]
            if (cfg != null) {
                // Keep rich unlock/slot/bonus metadata while aligning live economy cost & capacity
                result.add(
                    item.copy(
                        buildCost = cfg.buildCost,
                        buildDurationSec = cfg.buildTimeSec.toInt().coerceAtLeast(1),
                        capacityPeople = cfg.populationDelta,
                        incomePerMin = cfg.baseIncomePerMin,
                        powerDelta = cfg.powerDelta,
                        waterDelta = cfg.waterDelta,
                        maxCount = cfg.maxCount,
                    ),
                )
            } else {
                result.add(item)
            }
        }

        // Preserve any extra simulation-only rooms from game_config.json (e.g. Crew Room, Elevator Shaft)
        for (cfg in configRooms) {
            if (seen.add(cfg.id)) {
                val cat = when (cfg.category) {
                    RoomCategory.SUPPLY, RoomCategory.INFRA -> CatalogCategory.SUPPLY
                    RoomCategory.HOME -> CatalogCategory.HOME
                    RoomCategory.OFFICE -> CatalogCategory.OFFICE
                    RoomCategory.FOOD -> CatalogCategory.FOOD
                    RoomCategory.DECOR -> CatalogCategory.DECOR
                }
                result.add(
                    RoomCatalogItem(
                        id = cfg.id,
                        name = cfg.name,
                        category = cat,
                        widthSlots = cfg.widthSlots,
                        heightFloors = if (cfg.sizeBadge.endsWith("x2")) 2 else 1,
                        buildDurationSec = cfg.buildTimeSec.toInt().coerceAtLeast(1),
                        buildCost = cfg.buildCost,
                        capacityPeople = cfg.populationDelta,
                        incomePerMin = cfg.baseIncomePerMin,
                        powerDelta = cfg.powerDelta,
                        waterDelta = cfg.waterDelta,
                        bonusText = cfg.bonusTip.ifEmpty { "+5% tower efficiency" },
                        unlockRequirement = if (cfg.unlockLevel > 1) UnlockRequirement.Level(cfg.unlockLevel) else UnlockRequirement.None,
                        accentHex = cfg.colorHex,
                        servesLabel = cfg.servesLabel,
                        isBasementPreferred = cfg.preferBasementTint,
                        maxCount = cfg.maxCount,
                    ),
                )
            }
        }
        return result
    }
}
