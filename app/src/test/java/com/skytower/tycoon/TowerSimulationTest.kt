package com.skytower.tycoon

import com.skytower.tycoon.engine.Camera2D
import com.skytower.tycoon.simulation.BuildResult
import com.skytower.tycoon.simulation.BuilderManager
import com.skytower.tycoon.simulation.EconomyEngine
import com.skytower.tycoon.simulation.GameConfig
import com.skytower.tycoon.simulation.QuestManager
import com.skytower.tycoon.simulation.RoomStatus
import com.skytower.tycoon.simulation.SaveRepository
import com.skytower.tycoon.simulation.WorldState
import com.skytower.tycoon.ui.formatCompactNumber
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class TowerSimulationTest {

    private fun loadConfig(): GameConfig {
        val path = File("src/main/assets/game_config.json")
        assertTrue("game_config.json must exist at ${path.absolutePath}", path.exists())
        return GameConfig.parse(path.readText())
    }

    @Test
    fun configHas13CellsPerFloor30Rooms18SupplyAnd12Quests() {
        val cfg = loadConfig()
        assertEquals(13, cfg.economy.slotsPerFloor)
        assertEquals(30, cfg.roomTypes.size)
        assertEquals(18, cfg.roomTypes.count { it.category == com.skytower.tycoon.simulation.RoomCategory.SUPPLY })
        assertEquals(12, cfg.quests.size)
        assertEquals(2, cfg.roomType("studio").widthSlots)
        assertEquals(3, cfg.roomType("apartment").widthSlots)
        assertEquals(4, cfg.roomType("family_flat").widthSlots)
        assertEquals(5, cfg.roomType("penthouse").widthSlots)
        assertEquals(1, cfg.roomType("crew_room").maxCount)
        assertEquals(13, cfg.roomType("metro_station").widthSlots)
        assertEquals("5x2", cfg.roomType("parking").displaySizeBadge)
        assertEquals(200, cfg.roomType("geothermal_plant").powerDelta)
        assertEquals(50, cfg.roomType("geothermal_plant").basementPowerBonus)
        assertTrue(cfg.roomType("excavation").isBasementOnly)
        assertFalse(cfg.roomType("diesel_generator").isBasementOnly)
        assertEquals(5, cfg.roomType("diesel_generator").basementPowerBonus)
        assertFalse(cfg.roomType("studio").isBasementOnly)
    }

    @Test
    fun multiBlockPlacementAndEdgeSnappingWorkOn13CellGrid() {
        val cfg = loadConfig()
        var now = 1_000_000L
        val world = WorldState.newGame(cfg, now)
        world.coins = 50_000.0
        val economy = EconomyEngine(cfg, world)
        val builder = BuilderManager(cfg, world, economy) { now }

        val floor0 = world.floor(0)!!
        assertEquals(13, floor0.slots.size)

        // Place Studio (2 cells) at cells 0..1
        val s1 = builder.startBuild("studio", 0, 0)
        assertTrue(s1.ok)
        assertEquals(2, (s1 as BuildResult.Success).room!!.widthSlots)
        now += 10_000L; builder.update(now)

        // Overlapping cell 1 must fail with SlotOccupied
        assertEquals(BuildResult.SlotOccupied, builder.startBuild("studio", 0, 1))
        assertNotNull(floor0.roomCovering(0))
        assertNotNull(floor0.roomCovering(1))
        assertNull(floor0.roomCovering(2))

        // Tapping last cell (index 12) for a 2-cell Studio snaps cleanly to startSlot = 11 (cells 11..12)
        assertEquals(11, builder.bestStartSlotFor("studio", 0, 12))

        // Place Apartment (3 cells) at cells 2..4
        val a1 = builder.startBuild("apartment", 0, 2)
        assertTrue(a1.ok)
        assertEquals(3, (a1 as BuildResult.Success).room!!.widthSlots)
        assertEquals(2, world.allRooms().size)
    }

    @Test
    fun economyPowerWaterShortageAndIncomeBoostWork() {
        val baseCfg = loadConfig()
        // Use tight base power/water so 2 Studios (each -2⚡, -2💧) fit and 3rd overflows
        val cfg = baseCfg.copy(
            economy = baseCfg.economy.copy(startingBasePower = 4, startingBaseWater = 4),
        )
        var now = 1_000_000L
        val world = WorldState.newGame(cfg, now)
        world.coins = 50_000.0
        val economy = EconomyEngine(cfg, world)
        val builder = BuilderManager(cfg, world, economy) { now }

        val r1 = (builder.startBuild("studio", 0, 0) as BuildResult.Success).room!!
        now += 10_000L; builder.update(now)

        val r2 = (builder.startBuild("studio", 0, 2) as BuildResult.Success).room!!
        now += 10_000L; builder.update(now)

        val r3 = (builder.startBuild("studio", 0, 4) as BuildResult.Success).room!!
        now += 10_000L; builder.update(now)

        assertEquals(4, world.totalPower)
        assertEquals(6, world.usedPower)
        assertEquals(RoomStatus.ACTIVE, r1.status)
        assertEquals(RoomStatus.ACTIVE, r2.status)
        assertEquals(RoomStatus.NO_POWER, r3.status)

        val baseIncomePerSec = economy.totalIncomePerSecond(now)
        assertEquals(2 * 350.0 / 60.0, baseIncomePerSec, 1e-6)

        // Activate 2x income boost -> doubles income/sec
        world.incomeBoostEndsAt = now + 300_000L
        assertEquals(baseIncomePerSec * 2.0, economy.totalIncomePerSecond(now), 1e-6)
        world.incomeBoostEndsAt = 0L

        // Build Diesel Generator in basement B1 (-1, 0..1) -> adds +25 power, now r3 hits NO_WATER
        assertTrue(builder.startBuild("diesel_generator", -1, 0).ok)
        now += 20_000L; builder.update(now)
        assertEquals(29, world.totalPower)
        assertEquals(RoomStatus.NO_WATER, r3.status)

        // Build Water Pump in basement B1 (-1, 2..3) -> adds +25 water, all 3 studios ACTIVE
        assertTrue(builder.startBuild("water_pump", -1, 2).ok)
        now += 20_000L; builder.update(now)
        assertEquals(RoomStatus.ACTIVE, r3.status)
        assertEquals(3 * 350.0 / 60.0, economy.totalIncomePerSecond(now), 1e-6)
    }

    @Test
    fun offlineEarningsCapsAtMaxHours() {
        val cfg = loadConfig()
        var now = 1_000_000L
        val world = WorldState.newGame(cfg, now)
        val economy = EconomyEngine(cfg, world)
        val builder = BuilderManager(cfg, world, economy) { now }

        // 1 Small Office -> 480/min = 8.0/sec.
        assertTrue(builder.startBuild("small_office", 0, 0).ok)
        now += 15_000L; builder.update(now)

        // 1 hour away -> 3600 * 8.0 * 0.25 = 7200 coins.
        assertEquals(7200.0, economy.calculateOfflineEarnings(now, now + 3_600_000L), 1e-6)
        // 24 hours away -> capped at 3 hours -> 10800 * 8.0 * 0.25 = 21600 coins.
        assertEquals(21600.0, economy.calculateOfflineEarnings(now, now + 86_400_000L), 1e-6)
    }

    @Test
    fun supplyMaxCountAndBasementBonusWork() {
        val baseCfg = loadConfig()
        val cfg = baseCfg.copy(
            economy = baseCfg.economy.copy(startingBasePower = 10, startingBaseWater = 10),
        )
        var now = 1_000_000L
        val world = WorldState.newGame(cfg, now)
        world.coins = 500_000.0
        val economy = EconomyEngine(cfg, world)
        val builder = BuilderManager(cfg, world, economy) { now }

        // Crew Room has maxCount = 1
        assertTrue(builder.startBuild("crew_room", 0, 0).ok)
        now += 35_000L; builder.update(now)
        assertEquals(BuildResult.MaxCountReached, builder.startBuild("crew_room", 0, 3))

        // Diesel Generator on Floor 0 gives +20 power (10 + 20 = 30)
        assertTrue(builder.startBuild("diesel_generator", 0, 4).ok)
        now += 25_000L; builder.update(now)
        assertEquals(30, world.totalPower)

        // Diesel Generator in Basement B1 gives +25 power (30 + 25 = 55)
        assertTrue(builder.startBuild("diesel_generator", -1, 0).ok)
        now += 25_000L; builder.update(now)
        assertEquals(55, world.totalPower)
    }

    @Test
    fun builderLimitSpeedUpAndConcurrentMissionsWork() {
        val cfg = loadConfig()
        var now = 2_000_000L
        val world = WorldState.newGame(cfg, now)
        world.coins = 20_000.0
        val economy = EconomyEngine(cfg, world)
        val builder = BuilderManager(cfg, world, economy) { now }
        val quests = QuestManager(cfg, world)

        // 3 concurrent active missions are shown
        assertEquals(3, quests.activeMissions(3).size)
        assertEquals("q_01", quests.current()?.id)

        // Starting builders = 2 -> two simultaneous builds succeed, third hits NoFreeBuilder
        val s1 = (builder.startBuild("studio", 0, 0) as BuildResult.Success).room!!
        assertTrue(builder.startBuild("small_office", 0, 2).ok)
        assertEquals(BuildResult.NoFreeBuilder, builder.startBuild("cafe", 0, 4))

        // Speed up studio with gems
        val gemsBefore = world.gems
        assertTrue(builder.speedUpWithGems(s1.id).ok)
        assertTrue(world.gems < gemsBefore)
        builder.update(now)

        assertTrue(quests.isComplete())
        val claimed = quests.claim("q_01")
        assertTrue(claimed.isNotEmpty())
        assertTrue("q_01" in world.claimedQuestIds)
    }

    @Test
    fun saveRepositoryRoundTripsMultiBlockWorldState() {
        val cfg = loadConfig()
        val now = 5_000_000L
        val world = WorldState.newGame(cfg, now)
        val economy = EconomyEngine(cfg, world)
        val builder = BuilderManager(cfg, world, economy) { now }
        assertTrue(builder.startBuild("studio", 0, 0).ok)

        val tmpDir = Files.createTempDirectory("skytower_save_test").toFile()
        try {
            val repo = SaveRepository(tmpDir)
            repo.save(world, now)
            val restored = repo.load(cfg)
            assertNotNull(restored)
            assertEquals(13, restored!!.slotsPerFloor)
            assertEquals(world.coins, restored.coins, 1e-6)
            assertEquals(1, restored.allRooms().size)
            assertEquals("studio", restored.roomAt(0, 0)?.typeId)
            assertEquals(2, restored.roomAt(0, 0)?.widthSlots)
            assertEquals("studio", restored.floor(0)?.roomCovering(1)?.typeId)
        } finally {
            tmpDir.deleteRecursively()
        }
    }

    @Test
    fun camera2DScreenWorldConversionAndZoomClamp() {
        val cam = Camera2D()
        cam.setViewport(1080, 1920, 340f)
        cam.setBounds(-500f, -1000f, 1000f, 1000f)
        cam.lookAt(200f, -60f)

        // Clamp bounds MIN_ZOOM .. MAX_ZOOM
        cam.zoomAt(5.0f, 540f, 960f)
        assertEquals(Camera2D.MAX_ZOOM, cam.zoom, 1e-4f)
        cam.zoomAt(0.1f, 540f, 960f)
        assertEquals(Camera2D.MIN_ZOOM, cam.zoom, 1e-4f)

        // Round-trip screen -> world -> screen
        val sx = 320f
        val sy = 710f
        val wx = cam.screenToWorldX(sx)
        val wy = cam.screenToWorldY(sy)
        assertEquals(sx, cam.worldToScreenX(wx), 1e-3f)
        assertEquals(sy, cam.worldToScreenY(wy), 1e-3f)
    }

    @Test
    fun compactNumberFormatting() {
        assertEquals("500", formatCompactNumber(500.0))
        assertEquals("4.17K", formatCompactNumber(4170.0))
        assertEquals("1.2M", formatCompactNumber(1_200_000.0))
    }

    @Test
    fun lobbyFloorConstructionAndLiftExtensionWork() {
        val cfg = loadConfig()
        var now = 3_000_000L
        val world = WorldState.newGame(cfg, now)
        world.coins = 50_000.0
        world.seedLobbyIfNeeded(now)
        val economy = EconomyEngine(cfg, world)
        val builder = BuilderManager(cfg, world, economy) { now }

        // Lobby occupies cells 0..1 on Floor 0 and cannot be demolished
        val lobby = world.roomAt(0, 0)
        assertNotNull(lobby)
        assertEquals(GameConfig.LOBBY_ID, lobby!!.typeId)
        assertEquals(2, lobby.widthSlots)
        assertEquals(0.0, builder.demolish(lobby.id), 1e-6)
        assertNotNull(world.roomAt(0, 0))

        // Digging Basement B2 creates a constructing floor without lift yet
        assertTrue(builder.digBasement().ok)
        val b2 = world.floor(-2)
        assertNotNull(b2)
        assertTrue(b2!!.isConstructing)
        assertFalse(b2.hasLift)
        // Cannot build rooms on a constructing floor
        assertEquals(BuildResult.Busy, builder.startBuild("diesel_generator", -2, 0))

        // Speeding up B2 with gems completes it immediately
        assertTrue(builder.speedUpFloorWithGems(-2).ok)
        builder.update(now)
        assertFalse(b2.isConstructing)
        assertFalse(b2.hasLift)

        // Tapping green '+' extends the Lift Core to B2
        assertTrue(builder.extendLiftToFloor(-2).ok)
        assertTrue(b2.hasLift)
    }
}
