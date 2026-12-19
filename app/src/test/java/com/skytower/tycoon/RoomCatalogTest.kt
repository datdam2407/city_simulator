package com.skytower.tycoon

import com.skytower.tycoon.ui.catalog.CatalogCategory
import com.skytower.tycoon.ui.catalog.RoomCatalog
import com.skytower.tycoon.ui.catalog.UnlockRequirement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomCatalogTest {

    @Test
    fun catalogContainsAllRequiredRoomsAndExactCounts() {
        assertEquals(6, RoomCatalog.homeRooms.size)
        assertEquals(6, RoomCatalog.officeRooms.size)
        assertEquals(5, RoomCatalog.foodRooms.size)
        assertEquals(12, RoomCatalog.decorRooms.size)
        assertEquals(6, RoomCatalog.supplyRooms.size)
        assertEquals(35, RoomCatalog.allRooms.size)
        assertEquals(35, RoomCatalog.allRooms.map { it.id }.toSet().size)
    }

    @Test
    fun cinemaUses5x2SlotBadgeAndWidthsMatchSpec() {
        val cinema = RoomCatalog.findById("cinema")
        assertNotNull(cinema)
        assertEquals(5, cinema!!.widthSlots)
        assertEquals(2, cinema.heightFloors)
        assertEquals("5x2", cinema.slotBadge)

        assertEquals("2", RoomCatalog.findById("studio")?.slotBadge)
        assertEquals("3", RoomCatalog.findById("apartment")?.slotBadge)
        assertEquals("4", RoomCatalog.findById("family_flat")?.slotBadge)
        assertEquals("5", RoomCatalog.findById("penthouse")?.slotBadge)
        assertEquals("1", RoomCatalog.findById("green_corner")?.slotBadge)
        assertEquals("5", RoomCatalog.findById("corporate_hq")?.slotBadge)
        assertEquals("4", RoomCatalog.findById("panoramic_restaurant")?.slotBadge)
        assertEquals("4", RoomCatalog.findById("city_museum")?.slotBadge)
    }

    @Test
    fun unlockRequirementsEvaluateLevelPeopleAndDependencyLocks() {
        val familyFlat = RoomCatalog.findById("family_flat")!!
        assertEquals("Level 4", familyFlat.lockReason(playerLevel = 2, totalPeople = 100, builtRoomMaxLevels = emptyMap()))
        assertNull(familyFlat.lockReason(playerLevel = 4, totalPeople = 0, builtRoomMaxLevels = emptyMap()))

        val coworking = RoomCatalog.findById("coworking")!!
        assertEquals("50 people", coworking.lockReason(playerLevel = 10, totalPeople = 20, builtRoomMaxLevels = emptyMap()))
        assertNull(coworking.lockReason(playerLevel = 1, totalPeople = 50, builtRoomMaxLevels = emptyMap()))

        val openSpace = RoomCatalog.findById("open_space")!!
        assertEquals("Needs Server Room Lv 1", openSpace.lockReason(playerLevel = 10, totalPeople = 100, builtRoomMaxLevels = emptyMap()))
        assertNull(openSpace.lockReason(playerLevel = 1, totalPeople = 0, builtRoomMaxLevels = mapOf("server_room" to 1)))

        val byDecor = RoomCatalog.byCategory(CatalogCategory.DECOR)
        assertTrue(byDecor.any { it.unlockRequirement is UnlockRequirement.Level })
        assertTrue(byDecor.any { it.unlockRequirement is UnlockRequirement.People })
        assertTrue(byDecor.any { it.unlockRequirement is UnlockRequirement.RoomDependency })
    }
}
