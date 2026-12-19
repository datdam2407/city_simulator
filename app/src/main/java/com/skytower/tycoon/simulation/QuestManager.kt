package com.skytower.tycoon.simulation

/**
 * Manages House Missions (3 concurrent missions shown at once like the reference HUD,
 * with Stage 1/6 progress) plus Daily Goals. Callers must hold `world.lock`.
 */
class QuestManager(
    private val config: GameConfig,
    private val world: WorldState,
) {
    val total: Int get() = config.quests.size

    /** Sync legacy questIndex with claimedQuestIds for compatibility. */
    private fun syncLegacyClaimed() {
        for (i in 0 until world.questIndex.coerceAtMost(config.quests.size)) {
            world.claimedQuestIds.add(config.quests[i].id)
        }
    }

    fun completedCount(): Int {
        syncLegacyClaimed()
        return world.claimedQuestIds.size
    }

    /** First unclaimed quest (used by Foreman briefing & legacy callers). */
    fun current(): QuestDef? {
        syncLegacyClaimed()
        return config.quests.firstOrNull { it.id !in world.claimedQuestIds }
    }

    /** Up to 3 active house missions shown simultaneously in the top Mission Strip. */
    fun activeMissions(limit: Int = 3): List<QuestDef> {
        syncLegacyClaimed()
        return config.quests.filter { it.id !in world.claimedQuestIds }.take(limit)
    }

    /** Current progress value toward [QuestDef.targetValue] (clamped). */
    fun progress(quest: QuestDef? = current()): Int {
        quest ?: return 0
        val raw = when (quest.targetType) {
            QuestTargetType.BUILD_ROOM ->
                world.allRooms().count { it.typeId == quest.targetId && it.isOperational }
            QuestTargetType.REACH_POPULATION -> world.population
            QuestTargetType.REACH_COINS -> world.coins.toInt()
            QuestTargetType.BUILD_FLOOR -> world.floors.count { it.index >= 0 && !it.isConstructing }
            QuestTargetType.BUILD_ELEVATOR_HEIGHT -> maxOf(
                TowerQueries.maxElevatorHeight(world),
                world.floors.count { !it.isConstructing && it.hasLift },
            )
            QuestTargetType.UPGRADE_ROOM ->
                world.allRooms().filter { it.isOperational }.maxOfOrNull { it.level } ?: 0
        }
        return raw.coerceIn(0, quest.targetValue)
    }

    /** Returns remaining build seconds if the player is actively constructing the target room or floor. */
    fun buildingRemainingSec(quest: QuestDef, now: Long): Double? {
        if (quest.targetType == QuestTargetType.BUILD_FLOOR) {
            val activeFloor = world.floors.firstOrNull { it.isConstructing } ?: return null
            return ((activeFloor.constructionEndsAt - now) / 1000.0).coerceAtLeast(0.0)
        }
        if (quest.targetType != QuestTargetType.BUILD_ROOM || quest.targetId == null) return null
        val activeBuild = world.allRooms()
            .firstOrNull { it.typeId == quest.targetId && it.isConstructing } ?: return null
        return ((activeBuild.constructionEndsAt - now) / 1000.0).coerceAtLeast(0.0)
    }

    fun isComplete(quest: QuestDef? = current()): Boolean =
        quest != null && progress(quest) >= quest.targetValue

    /** Claims rewards for a specific mission (or the first active one if null). */
    fun claim(questId: String? = null): List<GameEvent> {
        syncLegacyClaimed()
        val quest = if (questId != null) {
            config.quests.firstOrNull { it.id == questId && it.id !in world.claimedQuestIds }
        } else {
            current()
        } ?: return emptyList()

        if (!isComplete(quest)) return emptyList()
        world.coins += quest.rewardCoins
        world.gems += quest.rewardGems
        world.claimedQuestIds.add(quest.id)
        world.questIndex = world.claimedQuestIds.size
        val events = mutableListOf<GameEvent>(GameEvent.QuestRewarded(quest.rewardCoins, quest.rewardGems, quest.rewardXp))
        events += Progression.addXp(config, world, quest.rewardXp.toLong())
        return events
    }
}
