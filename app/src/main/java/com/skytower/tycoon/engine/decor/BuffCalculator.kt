package com.skytower.tycoon.engine.decor

import kotlin.math.abs

/**
 * Decoupled, deterministic **Decor Buff Radius & Valid Slot Calculator**.
 *
 * - Accurately supports single-slot (`1`) and multi-slot (`2..5`) rooms and decor pieces.
 * - Prevents double-counting multi-slot neighbors via deduplication on `room.id`.
 * - Provides both clean pure-function API ([calculateAffectedRooms]) and a zero-allocation
 *   reusable-buffer API ([calculateAffectedRoomsInto]) for high-FPS Canvas rendering.
 */
object BuffCalculator {

    /**
     * Computes all distinct neighboring rooms in [towerRooms] that will receive an income buff
     * if [decorDef] is placed at [candidateSlot].
     *
     * Rules:
     * - Same floor (`floorDiff == 0`): room is adjacent left or right within `decorDef.horizontalReach` slots
     *   (and does not overlap the candidate slot itself).
     * - Above/below floors (`1 <= |floorDiff| <= decorDef.verticalReach`):
     *   - Standard decor (`!includeDiagonals`): room horizontally overlaps the candidate slot `[cStart..cEnd]`.
     *   - Wide-radius decor (`includeDiagonals`, e.g., City Museum): room overlaps the expanded band
     *     `[cStart - horizontalReach .. cEnd + horizontalReach]`.
     * - Excludes non-income / decor rooms unless [includeDecorRooms] is true.
     * - Deduplicates by [PlacedRoom.id] so wide rooms spanning multiple slots are returned once.
     */
    fun calculateAffectedRooms(
        candidateSlot: CandidateSlot,
        decorDef: DecorBuffDef,
        towerRooms: List<PlacedRoom>,
        includeDecorRooms: Boolean = false,
    ): List<PlacedRoom> {
        val result = ArrayList<PlacedRoom>(8)
        calculateAffectedRoomsInto(
            candidateSlot = candidateSlot,
            decorDef = decorDef,
            towerRooms = towerRooms,
            outAffected = result,
            includeDecorRooms = includeDecorRooms,
        )
        return result
    }

    /**
     * Zero-allocation variant that clears and populates [outAffected] in place.
     */
    fun calculateAffectedRoomsInto(
        candidateSlot: CandidateSlot,
        decorDef: DecorBuffDef,
        towerRooms: List<PlacedRoom>,
        outAffected: MutableList<PlacedRoom>,
        includeDecorRooms: Boolean = false,
    ) {
        outAffected.clear()
        val cFloor = candidateSlot.floorIndex
        val cStart = candidateSlot.startSlot
        val cEnd = candidateSlot.startSlot + decorDef.slotWidth - 1
        val hReach = decorDef.horizontalReach.coerceAtLeast(1)
        val vReach = decorDef.verticalReach.coerceAtLeast(1)

        for (i in towerRooms.indices) {
            val room = towerRooms[i]
            if (!room.isIncomeBearing) continue
            if (room.isDecor && !includeDecorRooms) continue

            val floorDiff = abs(room.floorIndex - cFloor)
            if (floorDiff > vReach) continue

            val rStart = room.startSlot
            val rEnd = room.startSlot + room.slotWidth - 1

            val isAffected = if (floorDiff == 0) {
                // Same floor: must NOT overlap candidate slot, and gap must be within horizontalReach
                val overlapsCandidate = rStart <= cEnd && rEnd >= cStart
                if (overlapsCandidate) {
                    false
                } else {
                    val leftGap = cStart - rEnd // > 0 when room is to the left
                    val rightGap = rStart - cEnd // > 0 when room is to the right
                    (leftGap in 1..hReach) || (rightGap in 1..hReach)
                }
            } else {
                // Upper / lower floor
                val bandStart = if (decorDef.includeDiagonals) cStart - hReach else cStart
                val bandEnd = if (decorDef.includeDiagonals) cEnd + hReach else cEnd
                rStart <= bandEnd && rEnd >= bandStart
            }

            if (isAffected && !containsRoomId(outAffected, room.id)) {
                outAffected.add(room)
            }
        }
    }

    /**
     * Finds every valid contiguous empty slot of width [requiredWidth] across [floorIndices].
     */
    fun findValidSlots(
        floorIndices: IntArray,
        slotsPerFloor: Int,
        requiredWidth: Int,
        towerRooms: List<PlacedRoom>,
    ): List<CandidateSlot> {
        val valid = ArrayList<CandidateSlot>(16)
        findValidSlotsInto(floorIndices, slotsPerFloor, requiredWidth, towerRooms, valid)
        return valid
    }

    /**
     * Zero-allocation valid-slot finder writing directly into [outValid].
     */
    fun findValidSlotsInto(
        floorIndices: IntArray,
        slotsPerFloor: Int,
        requiredWidth: Int,
        towerRooms: List<PlacedRoom>,
        outValid: MutableList<CandidateSlot>,
    ) {
        outValid.clear()
        if (requiredWidth <= 0 || requiredWidth > slotsPerFloor) return

        for (fi in floorIndices.indices) {
            val floor = floorIndices[fi]
            var start = 0
            while (start + requiredWidth <= slotsPerFloor) {
                if (isRangeEmpty(floor, start, requiredWidth, towerRooms)) {
                    outValid.add(CandidateSlot(floor, start, requiredWidth))
                }
                start++
            }
        }
    }

    fun isRangeEmpty(
        floorIndex: Int,
        startSlot: Int,
        widthSlots: Int,
        towerRooms: List<PlacedRoom>,
    ): Boolean {
        val cEnd = startSlot + widthSlots - 1
        for (i in towerRooms.indices) {
            val r = towerRooms[i]
            if (r.floorIndex != floorIndex) continue
            val rEnd = r.startSlot + r.slotWidth - 1
            if (startSlot <= rEnd && cEnd >= r.startSlot) return false
        }
        return true
    }

    private fun containsRoomId(list: List<PlacedRoom>, id: Long): Boolean {
        for (i in list.indices) {
            if (list[i].id == id) return true
        }
        return false
    }
}
