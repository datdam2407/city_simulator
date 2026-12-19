package com.skytower.tycoon.engine.decor

import com.skytower.tycoon.simulation.RoomCategory
import com.skytower.tycoon.simulation.RoomType

/**
 * Represents a candidate empty placement range on a specific tower floor.
 */
data class CandidateSlot(
    val floorIndex: Int,
    val startSlot: Int,
    val slotWidth: Int,
) {
    val endSlotInclusive: Int get() = startSlot + slotWidth - 1
}

/**
 * Lightweight, decoupled room projection used by [BuffCalculator] so buff radius logic
 * stays completely independent of Canvas rendering or ViewModel state.
 */
data class PlacedRoom(
    val id: Long,
    val typeId: String,
    val name: String,
    val floorIndex: Int,
    val startSlot: Int,
    val slotWidth: Int,
    val isIncomeBearing: Boolean = true,
    val isDecor: Boolean = false,
) {
    val endSlotInclusive: Int get() = startSlot + slotWidth - 1
}

/**
 * Buff radius & visual specification for any Decor room.
 */
data class DecorBuffDef(
    val id: String,
    val name: String,
    val slotWidth: Int,
    val buffPercent: Int,
    /** Horizontal reach in slots on the same floor (1 = immediately adjacent left/right). */
    val horizontalReach: Int = 1,
    /** Vertical reach in floors above and below (1 = directly above & directly below). */
    val verticalReach: Int = 1,
    /** If true (e.g. City Museum), rooms diagonally within reach on upper/lower floors are also buffed. */
    val includeDiagonals: Boolean = false,
    val buildCost: Double = 500.0,
    val buildDurationSec: Int = 10,
    val accentHex: Long = 0xFF22C55E,
) {
    val badgeLabel: String get() = "+${buffPercent}% income"
}

/**
 * Built-in Decor room definitions matching the Sky Tower catalog, plus adapter for live [RoomType].
 */
object DecorCatalog {
    val GREEN_CORNER = DecorBuffDef(
        id = "green_corner",
        name = "Green Corner",
        slotWidth = 1,
        buffPercent = 10,
        horizontalReach = 1,
        verticalReach = 1,
        includeDiagonals = false,
        buildCost = 350.0,
        buildDurationSec = 10,
        accentHex = 0xFF22C55E,
    )
    val LOUNGE = DecorBuffDef(
        id = "lounge",
        name = "Lounge",
        slotWidth = 2,
        buffPercent = 10,
        horizontalReach = 1,
        verticalReach = 1,
        includeDiagonals = false,
        buildCost = 1_600.0,
        buildDurationSec = 30,
        accentHex = 0xFF38BDF8,
    )
    val ATRIUM_GARDEN = DecorBuffDef(
        id = "atrium_garden",
        name = "Atrium Garden",
        slotWidth = 2,
        buffPercent = 12,
        horizontalReach = 1,
        verticalReach = 1,
        includeDiagonals = false,
        buildCost = 3_800.0,
        buildDurationSec = 60,
        accentHex = 0xFF10B981,
    )
    val FOUNTAIN_PLAZA = DecorBuffDef(
        id = "fountain_plaza",
        name = "Fountain Plaza",
        slotWidth = 3,
        buffPercent = 15,
        horizontalReach = 1,
        verticalReach = 1,
        includeDiagonals = false,
        buildCost = 8_500.0,
        buildDurationSec = 120,
        accentHex = 0xFF0EA5E9,
    )
    val ART_GALLERY = DecorBuffDef(
        id = "art_gallery",
        name = "Art Gallery",
        slotWidth = 3,
        buffPercent = 15,
        horizontalReach = 2,
        verticalReach = 1,
        includeDiagonals = false,
        buildCost = 12_000.0,
        buildDurationSec = 180,
        accentHex = 0xFFA855F7,
    )
    val SKY_GARDEN = DecorBuffDef(
        id = "sky_garden",
        name = "Sky Garden",
        slotWidth = 4,
        buffPercent = 18,
        horizontalReach = 2,
        verticalReach = 1,
        includeDiagonals = true,
        buildCost = 17_000.0,
        buildDurationSec = 240,
        accentHex = 0xFF16A34A,
    )
    val CITY_MUSEUM = DecorBuffDef(
        id = "city_museum",
        name = "City Museum",
        slotWidth = 5,
        buffPercent = 20,
        horizontalReach = 2,
        verticalReach = 2,
        includeDiagonals = true,
        buildCost = 28_000.0,
        buildDurationSec = 360,
        accentHex = 0xFFF59E0B,
    )

    val all: List<DecorBuffDef> = listOf(
        GREEN_CORNER,
        LOUNGE,
        ATRIUM_GARDEN,
        FOUNTAIN_PLAZA,
        ART_GALLERY,
        SKY_GARDEN,
        CITY_MUSEUM,
    )

    private val byId: Map<String, DecorBuffDef> = all.associateBy { it.id }

    fun findById(id: String): DecorBuffDef? = byId[id]

    /**
     * Resolves a [DecorBuffDef] from a live game [RoomType] when it belongs to [RoomCategory.DECOR]
     * or grants an adjacency income bonus (e.g. `garden`, `green_corner`, `city_museum`, etc.).
     */
    fun fromRoomType(roomType: RoomType): DecorBuffDef? {
        byId[roomType.id]?.let { preset ->
            return preset.copy(
                name = roomType.name,
                slotWidth = roomType.widthSlots,
                buildCost = roomType.buildCost,
                buildDurationSec = roomType.buildTimeSec.toInt().coerceAtLeast(1),
            )
        }
        val isDecor = roomType.category == RoomCategory.DECOR
        if (!isDecor) return null

        val parsedPct = Regex("\\+(\\d+)%").find(roomType.bonusTip)?.groupValues?.getOrNull(1)?.toIntOrNull()
        val pct = (parsedPct ?: if (roomType.widthSlots >= 5) 20 else 10).coerceIn(5, 50)
        val isWide = roomType.widthSlots >= 4 || pct >= 20
        return DecorBuffDef(
            id = roomType.id,
            name = roomType.name,
            slotWidth = roomType.widthSlots,
            buffPercent = pct,
            horizontalReach = if (isWide) 2 else 1,
            verticalReach = if (pct >= 20) 2 else 1,
            includeDiagonals = isWide,
            buildCost = roomType.buildCost,
            buildDurationSec = roomType.buildTimeSec.toInt().coerceAtLeast(1),
        )
    }
}
