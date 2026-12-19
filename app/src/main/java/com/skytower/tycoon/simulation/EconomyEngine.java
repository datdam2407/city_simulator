package com.skytower.tycoon.simulation;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Pure resource/economy math for the tower.
 * Supports multi-block rooms, 2x income boost, elevator floor bonus (+10% on floor),
 * and high-floor height bonus (+2% per floor from F4).
 *
 * Callers must hold {@code world.getLock()}.
 */
public final class EconomyEngine {

    /** Notified every {@code income_popup_interval_sec} per room with the coins it produced. */
    public interface IncomeListener {
        void onIncome(Room room, double amount);
    }

    private final GameConfig config;
    private final WorldState world;
    private final EconomyConstants constants;

    public EconomyEngine(GameConfig config, WorldState world) {
        this.config = config;
        this.world = world;
        this.constants = config.getEconomy();
    }

    // ------------------------------------------------------------------ formulas

    public static double levelMultiplier(double multiplier, int level) {
        return Math.pow(multiplier, Math.max(0, level - 1));
    }

    public double incomePerMinute(RoomType type, int level) {
        return type.getBaseIncomePerMin() * levelMultiplier(type.getUpgradeIncomeMultiplier(), level);
    }

    public double incomePerMinute(Room room) {
        RoomType type = config.roomType(room.getTypeId());
        double base = incomePerMinute(type, room.getLevel());
        if (base <= 0) return 0;

        double bonusMult = 1.0;
        // +2% income per floor from floor 4 (floorIndex >= 3) for HOME rooms
        if (type.getCategory() == RoomCategory.HOME && room.getFloorIndex() >= 3) {
            bonusMult += 0.02 * (room.getFloorIndex() - 2);
        }
        // +10% income if this floor has an active elevator stop
        if (hasActiveElevatorOnFloor(room.getFloorIndex())) {
            bonusMult += 0.10;
        }
        return base * bonusMult;
    }

    private boolean hasActiveElevatorOnFloor(int floorIndex) {
        Floor floor = world.floor(floorIndex);
        if (floor == null) return false;
        for (Room r : floor.getSlots()) {
            if (r != null
                    && TowerQueries.ELEVATOR_ID.equals(r.getTypeId())
                    && r.getStatus() == RoomStatus.ACTIVE) {
                return true;
            }
        }
        return false;
    }

    public int supplyOutput(int baseDelta, RoomType type, int level) {
        return (int) Math.floor(baseDelta * levelMultiplier(type.getUpgradeIncomeMultiplier(), level) + 1e-9);
    }

    private int adjacentUtilityNookCount(Room room) {
        Floor floor = world.floor(room.getFloorIndex());
        if (floor == null) return 0;
        int count = 0;
        int leftCell = room.getSlotIndex() - 1;
        int rightCell = room.getSlotIndex() + Math.max(1, room.getWidthSlots());
        Room left = floor.roomCovering(leftCell);
        if (left != null && !left.isConstructing() && "utility_nook".equals(left.getTypeId())) count++;
        Room right = floor.roomCovering(rightCell);
        if (right != null && !right.isConstructing() && "utility_nook".equals(right.getTypeId())) count++;
        return count;
    }

    /** Effective signed power delta for a placed room (includes basement bonus & Utility Nook neighbors). */
    public int effectivePowerDelta(Room room) {
        RoomType t = config.roomType(room.getTypeId());
        boolean inBasement = room.getFloorIndex() < 0;
        if (t.getPowerDelta() > 0) {
            int out = supplyOutput(t.getPowerDelta(), t, room.getLevel());
            if (inBasement) out += t.getBasementPowerBonus();
            return out;
        }
        if (t.getPowerDelta() < 0) {
            int need = -t.getPowerDelta();
            if (inBasement) need = Math.max(0, need - t.getBasementPowerBonus());
            need = Math.max(0, need - adjacentUtilityNookCount(room));
            return -need;
        }
        return 0;
    }

    /** Effective signed water delta for a placed room (includes basement bonus & Utility Nook neighbors). */
    public int effectiveWaterDelta(Room room) {
        RoomType t = config.roomType(room.getTypeId());
        boolean inBasement = room.getFloorIndex() < 0;
        if (t.getWaterDelta() > 0) {
            int out = supplyOutput(t.getWaterDelta(), t, room.getLevel());
            if (inBasement) out += t.getBasementWaterBonus();
            return out;
        }
        if (t.getWaterDelta() < 0) {
            int need = -t.getWaterDelta();
            if (inBasement) need = Math.max(0, need - t.getBasementWaterBonus());
            need = Math.max(0, need - adjacentUtilityNookCount(room));
            return -need;
        }
        return 0;
    }

    public double upgradeCost(RoomType type, int currentLevel) {
        return Math.round(type.getBuildCost() * Math.pow(type.getUpgradeCostMultiplier(), currentLevel));
    }

    public double upgradeTimeSec(RoomType type, int currentLevel) {
        return type.getBuildTimeSec() * Math.pow(constants.getUpgradeTimeMultiplier(), currentLevel);
    }

    public double nextFloorCost() {
        int extra = Math.max(0, world.getFloorsAbove() - constants.getStartingFloorsAbove());
        return Math.round(constants.getFloorBaseCost() * Math.pow(constants.getFloorCostMultiplier(), extra));
    }

    public double nextBasementCost() {
        int extra = Math.max(0, world.getBasements() - constants.getStartingBasements());
        return Math.round(constants.getBasementBaseCost() * Math.pow(constants.getBasementCostMultiplier(), extra));
    }

    // ------------------------------------------------------------------ resources

    public void recomputeResources() {
        List<Room> rooms = new ArrayList<>(world.allRooms());
        rooms.sort(Comparator.comparingLong(Room::getBuildOrder));

        int population = 0;
        int maxBuilders = constants.getStartingBuilders();
        int busyBuilders = 0;
        int totalPower = constants.getStartingBasePower();
        int powerDemand = 0;

        for (Room r : rooms) {
            if (r.isBusy()) busyBuilders++;
            if (r.isConstructing()) continue;
            RoomType t = config.roomType(r.getTypeId());
            population += t.getPopulationDelta();
            maxBuilders += t.getBuilderDelta() * r.getLevel();
            int pDelta = effectivePowerDelta(r);
            if (pDelta > 0) totalPower += pDelta;
            else powerDemand += -pDelta;
        }

        // Pass 2: power allocation, oldest first.
        boolean[] powered = new boolean[rooms.size()];
        int powerLeft = totalPower;
        for (int i = 0; i < rooms.size(); i++) {
            Room r = rooms.get(i);
            if (r.isConstructing()) continue;
            int need = Math.max(0, -effectivePowerDelta(r));
            if (need <= powerLeft) {
                powerLeft -= need;
                powered[i] = true;
            }
        }

        // Pass 3: water supply comes only from powered producers.
        int totalWater = constants.getStartingBaseWater();
        int waterDemand = 0;
        for (int i = 0; i < rooms.size(); i++) {
            Room r = rooms.get(i);
            if (r.isConstructing()) continue;
            int wDelta = effectiveWaterDelta(r);
            if (wDelta > 0) {
                if (powered[i]) totalWater += wDelta;
            } else {
                waterDemand += -wDelta;
            }
        }

        // Pass 4: water allocation among powered rooms, oldest first, and final status.
        int waterLeft = totalWater;
        for (int i = 0; i < rooms.size(); i++) {
            Room r = rooms.get(i);
            if (r.isConstructing()) continue;
            if (!powered[i]) {
                r.setStatus(RoomStatus.NO_POWER);
                continue;
            }
            int need = Math.max(0, -effectiveWaterDelta(r));
            if (need <= waterLeft) {
                waterLeft -= need;
                r.setStatus(RoomStatus.ACTIVE);
            } else {
                r.setStatus(RoomStatus.NO_WATER);
            }
        }

        world.setPopulation(population);
        world.setMaxBuilders(maxBuilders);
        world.setBusyBuilders(busyBuilders);
        world.setTotalPower(totalPower);
        world.setUsedPower(powerDemand);
        world.setTotalWater(totalWater);
        world.setUsedWater(waterDemand);
    }

    // ------------------------------------------------------------------ income

    public double totalIncomePerSecond() {
        return totalIncomePerSecond(System.currentTimeMillis());
    }

    public double totalIncomePerSecond(long now) {
        double mult = world.incomeMultiplier(now);
        double total = 0;
        for (Room r : world.allRooms()) {
            if (r.getStatus() == RoomStatus.ACTIVE) total += (incomePerMinute(r) / 60.0) * mult;
        }
        return total;
    }

    /** Adds income for {@code dtSec} seconds (called once per second). Returns coins added. */
    public double tick(double dtSec, IncomeListener listener) {
        return tick(dtSec, System.currentTimeMillis(), listener);
    }

    public double tick(double dtSec, long now, IncomeListener listener) {
        double interval = constants.getIncomePopupIntervalSec();
        double mult = world.incomeMultiplier(now);
        double total = 0;
        for (Room r : world.allRooms()) {
            if (r.getStatus() != RoomStatus.ACTIVE) continue;
            double perSec = (incomePerMinute(r) / 60.0) * mult;
            if (perSec <= 0) continue;
            double earned = perSec * dtSec;
            total += earned;
            r.setLifetimeEarned(r.getLifetimeEarned() + earned);
            r.setPendingPopupIncome(r.getPendingPopupIncome() + earned);
            r.setPopupTimer(r.getPopupTimer() + dtSec);
            if (r.getPopupTimer() >= interval) {
                r.setPopupTimer(r.getPopupTimer() - interval);
                if (listener != null && r.getPendingPopupIncome() >= 1) {
                    listener.onIncome(r, r.getPendingPopupIncome());
                }
                r.setPendingPopupIncome(0);
            }
        }
        world.setCoins(world.getCoins() + total);
        world.setTotalCoinsEarned(world.getTotalCoinsEarned() + total);
        return total;
    }

    public double calculateOfflineEarnings(long lastSavedTimestamp) {
        return calculateOfflineEarnings(lastSavedTimestamp, System.currentTimeMillis());
    }

    public double calculateOfflineEarnings(long lastSavedTimestamp, long now) {
        long elapsedMs = now - lastSavedTimestamp;
        if (lastSavedTimestamp <= 0 || elapsedMs <= 0) return 0;
        double seconds = Math.min(elapsedMs / 1000.0, constants.getOfflineMaxHours() * 3600.0);
        // Offline earnings use base rate (without temporary boost)
        double basePerSec = 0;
        for (Room r : world.allRooms()) {
            if (r.getStatus() == RoomStatus.ACTIVE) basePerSec += incomePerMinute(r) / 60.0;
        }
        return Math.floor(basePerSec * seconds * constants.getOfflineEarningsRate());
    }
}
