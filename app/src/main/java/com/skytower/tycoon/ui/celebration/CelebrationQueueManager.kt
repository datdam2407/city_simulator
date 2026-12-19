package com.skytower.tycoon.ui.celebration

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Sequential **Celebration Queue Manager**.
 *
 * Guarantees that if the player levels up AND crosses one or more population milestones
 * simultaneously, popups are cleanly queued and displayed one after another instead of overlapping.
 */
class CelebrationQueueManager {

    private val queue = ArrayDeque<CelebrationEvent>()
    private val _current = MutableStateFlow<CelebrationEvent?>(null)
    val current: StateFlow<CelebrationEvent?> = _current.asStateFlow()

    val pendingCount: Int
        get() = synchronized(this) { queue.size + if (_current.value != null) 1 else 0 }

    fun enqueue(event: CelebrationEvent) {
        synchronized(this) {
            // Avoid enqueueing exact duplicate celebration already visible or queued
            if (_current.value == event || queue.contains(event)) return
            if (_current.value == null) {
                _current.value = event
            } else {
                queue.addLast(event)
            }
        }
    }

    fun enqueueLevelUp(level: Int, customConfig: LevelUnlockConfig? = null) {
        enqueue(CelebrationEvent.LevelUp(customConfig ?: CelebrationRegistry.forLevel(level)))
    }

    fun enqueuePopulationMilestone(milestone: Int, currentPeople: Int) {
        val cfg = CelebrationRegistry.milestoneForThreshold(milestone) ?: PopulationMilestoneConfig(
            milestone = milestone,
            nextMilestone = milestone + 50,
            unlockedDecorItems = emptyList(),
        )
        enqueue(CelebrationEvent.PopulationMilestone(cfg, currentPeople = currentPeople.coerceAtLeast(milestone)))
    }

    /** Dismisses the currently displayed celebration modal and immediately promotes the next queued item. */
    fun dismissCurrent() {
        synchronized(this) {
            _current.value = if (queue.isNotEmpty()) queue.removeFirst() else null
        }
    }

    fun clear() {
        synchronized(this) {
            queue.clear()
            _current.value = null
        }
    }
}
