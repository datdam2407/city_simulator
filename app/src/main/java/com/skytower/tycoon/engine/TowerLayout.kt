package com.skytower.tycoon.engine

import com.skytower.tycoon.simulation.GameConfig
import com.skytower.tycoon.simulation.GameEvent
import com.skytower.tycoon.simulation.Room
import com.skytower.tycoon.simulation.WorldState

/** Preview of a room snapped onto [startSlot .. startSlot + widthSlots - 1] awaiting BUILD confirmation. */
data class PlacementPreview(
    val typeId: String,
    val floorIndex: Int,
    val startSlot: Int,
    val widthSlots: Int,
)

/** Controls the tower's day/night & resident sleep light cycle. */
enum class TowerLightingMode { AUTO, DAY, NIGHT }

/** What the game world (SurfaceView thread) needs from the app layer. Implemented by GameViewModel. */
interface WorldBridge {
    val world: WorldState
    val config: GameConfig

    /** Room type the player picked in the BUILD menu and is now placing, or null. */
    val placementTypeId: String?

    /** Snapped room preview awaiting confirmation in placement mode, or null. */
    val placementPreview: PlacementPreview?

    /** Currently inspected room id (highlighted with green selection frame), or null. */
    val inspectedRoomId: Long?

    /** Lighting mode (AUTO day/night cycle, forced DAY lights on, or forced NIGHT sleep mode). */
    val lightingMode: TowerLightingMode

    /** Next pending simulation event for particles, or null when drained. Thread-safe. */
    fun pollRenderEvent(): GameEvent?

    fun onEmptySlotTapped(floorIndex: Int, slotIndex: Int)
    fun onRoomTapped(roomId: Long)
    fun onRoomQuickUpgradeTapped(roomId: Long)
    fun onLiftExtendTapped(floorIndex: Int)
    fun onConstructingFloorTapped(floorIndex: Int)
    fun onVipGuestTapped(floorIndex: Int, worldX: Float)
    fun onCraneTapped()
    fun onDigTapped()
}

/**
 * World-space geometry of the 13-cell wide tower in "art pixels":
 *  - Leftmost Stairwell column (STAIR_W) with floor badges (2, 1, B1, B2)
 *  - Dedicated 2-bay Lift / Elevator Core column (LIFT_W) with moving cabin & green '+' extension
 *  - 13 square grid blocks per floor (SLOT_W = 48, FLOOR_H = 54)
 *  - Right exterior side entrance with striped awning & sidewalk lamp at Floor 1
 */
object TowerLayout {
    const val SLOT_W = 48f
    const val FLOOR_H = 54f
    const val SLAB = 5f
    const val STAIR_W = 42f
    const val LIFT_W = 66f
    const val WALL = 6f
    const val ROOF_H = 12f
    const val ADD_BTN_R = 13.5f
    const val SUBWAY_GAP = 34f
    const val SUBWAY_H = 54f
    const val MARGIN_X = 48f

    /** Default visible world width at zoom 1x (~stairwell + lift core + 4.5 cells, matching reference framing). */
    const val DEFAULT_VIEWPORT_WORLD_W = 355f

    fun buildingLeft(): Float = 0f
    fun liftLeft(): Float = STAIR_W
    fun liftCenterX(): Float = STAIR_W + 19f
    fun slotsLeft(): Float = STAIR_W + LIFT_W
    fun buildingRight(slots: Int): Float = slotsLeft() + slots * SLOT_W + WALL
    fun buildingCenterX(slots: Int): Float = buildingRight(slots) / 2f

    /** Top y of a floor (F1 index 0 -> -54, B1 index -1 -> 0). */
    fun floorTop(floorIndex: Int): Float = -(floorIndex + 1) * FLOOR_H
    fun floorBottom(floorIndex: Int): Float = floorTop(floorIndex) + FLOOR_H

    /** Walking line for citizens on a floor (top of the slab). */
    fun floorWalkY(floorIndex: Int): Float = floorBottom(floorIndex) - SLAB

    fun slotLeft(slotIndex: Int): Float = slotsLeft() + slotIndex * SLOT_W
    fun slotRight(slotIndex: Int, widthSlots: Int = 1): Float = slotLeft(slotIndex) + widthSlots.coerceAtLeast(1) * SLOT_W
    fun slotCenterX(slotIndex: Int, widthSlots: Int = 1): Float = slotLeft(slotIndex) + widthSlots.coerceAtLeast(1) * SLOT_W / 2f
    fun stairCenterX(): Float = STAIR_W / 2f

    fun roofTop(world: WorldState): Float = floorTop(world.topFloorIndex) - ROOF_H

    /** Hitbox [left, top, right, bottom] of the in-room top-left green upgrade button. */
    fun roomUpgradeBtnRect(room: Room): FloatArray {
        val sx = slotLeft(room.slotIndex)
        val top = floorTop(room.floorIndex)
        return floatArrayOf(sx + 1f, top + 3f, sx + 18f, top + 20f)
    }

    /** Green '+' circle button centered above the roof (above the visible lobby/core area). */
    fun craneSignRect(world: WorldState, slots: Int): FloatArray {
        val cx = slotsLeft() + 2.5f * SLOT_W
        val cy = roofTop(world) - 22f
        return floatArrayOf(cx - ADD_BTN_R - 6f, cy - ADD_BTN_R - 6f, cx + ADD_BTN_R + 6f, cy + ADD_BTN_R + 6f)
    }

    /** Purple '+' circle button centered below the bottom basement slab. */
    fun digSignRect(world: WorldState, slots: Int): FloatArray {
        val cx = slotsLeft() + 2.5f * SLOT_W
        val cy = floorBottom(world.bottomFloorIndex) + 17f
        return floatArrayOf(cx - ADD_BTN_R - 6f, cy - ADD_BTN_R - 6f, cx + ADD_BTN_R + 6f, cy + ADD_BTN_R + 6f)
    }

    fun subwayTop(world: WorldState): Float = floorBottom(world.bottomFloorIndex) + SUBWAY_GAP
    fun subwayBottom(world: WorldState): Float = subwayTop(world) + SUBWAY_H

    /** Camera limits covering stairwell, lift core, all 13 cells, side entrance + street, sky, and subway. */
    fun worldBounds(world: WorldState, slots: Int): FloatArray = floatArrayOf(
        -MARGIN_X - 40f,
        craneSignRect(world, slots)[1] - 260f,
        buildingRight(slots) + MARGIN_X + 110f,
        subwayBottom(world) + 110f,
    )

    sealed class Hit {
        data class Slot(val floorIndex: Int, val slotIndex: Int) : Hit()
        data class RoomUpgrade(val roomId: Long) : Hit()
        data class LiftExtend(val floorIndex: Int) : Hit()
        data class ConstructingFloor(val floorIndex: Int) : Hit()
        data object Crane : Hit()
        data object Dig : Hit()
    }

    fun hitTest(world: WorldState, config: GameConfig, wx: Float, wy: Float): Hit? {
        val slots = world.slotsPerFloor
        val crane = craneSignRect(world, slots)
        if (wx in crane[0]..crane[2] && wy in crane[1]..crane[3]) return Hit.Crane
        val dig = digSignRect(world, slots)
        if (wx in dig[0]..dig[2] && wy in dig[1]..dig[3]) return Hit.Dig

        for (f in world.floors) {
            if (wy >= floorTop(f.index) && wy < floorBottom(f.index)) {
                // Tapping anywhere on an under-construction floor opens quick Speed Up
                if (f.isConstructing && wx >= buildingLeft() && wx <= buildingRight(slots)) {
                    return Hit.ConstructingFloor(f.index)
                }
                // Tapping the green '+' inside an unextended Lift Shaft extends the lift to this floor
                if (!f.hasLift && wx >= liftLeft() && wx < slotsLeft()) {
                    return Hit.LiftExtend(f.index)
                }
                if (wx < slotsLeft() || wx >= slotsLeft() + slots * SLOT_W) return null
                val slot = ((wx - slotsLeft()) / SLOT_W).toInt().coerceIn(0, slots - 1)
                val existing = f.roomCovering(slot)
                if (existing != null && !existing.isBusy && existing.typeId != GameConfig.LOBBY_ID) {
                    val type = config.roomTypeOrNull(existing.typeId)
                    if (type != null && existing.level < type.maxLevel) {
                        val btn = roomUpgradeBtnRect(existing)
                        if (wx in btn[0]..btn[2] && wy in btn[1]..btn[3]) {
                            return Hit.RoomUpgrade(existing.id)
                        }
                    }
                }
                return Hit.Slot(f.index, slot)
            }
        }
        return null
    }
}
