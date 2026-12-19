package com.skytower.tycoon.ui.tutorial

import androidx.compose.ui.geometry.Rect
import com.skytower.tycoon.ui.catalog.CatalogCategory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Progression states for the Interactive Guided Build Tutorial flow. */
enum class TutorialStep {
    IDLE,
    HIGHLIGHT_TAB_AND_CARD,
    PICK_SPOT_ON_TOWER,
    DONE,
}

/** Immutable UI snapshot observed by [TutorialSpotlightOverlay], [BuildRoomCollectionModal], and the tower screen. */
data class TutorialUiState(
    val step: TutorialStep = TutorialStep.IDLE,
    val targetRoomId: String? = null,
    val targetRoomName: String = "",
    val targetCategory: CatalogCategory = CatalogCategory.HOME,
    val title: String = "FOREMAN MAX",
    val instructionText: String = "",
    val targetCardBounds: Rect = Rect.Zero,
    val targetButtonBounds: Rect = Rect.Zero,
) {
    val isSpotlightActive: Boolean
        get() = step == TutorialStep.HIGHLIGHT_TAB_AND_CARD && targetRoomId != null

    val isPickSpotActive: Boolean
        get() = step == TutorialStep.PICK_SPOT_ON_TOWER && targetRoomId != null

    val isActive: Boolean
        get() = isSpotlightActive || isPickSpotActive
}

/**
 * Decoupled state machine managing the Interactive Guided Build Tutorial:
 * `IDLE` -> `HIGHLIGHT_TAB_AND_CARD` -> `PICK_SPOT_ON_TOWER` -> `DONE`.
 *
 * Gracefully dismissible at any time without locking UI controls.
 */
class TutorialManager {

    private val _state = MutableStateFlow(TutorialUiState())
    val state: StateFlow<TutorialUiState> = _state.asStateFlow()

    val currentState: TutorialUiState get() = _state.value

    /**
     * Triggered when the player taps an active build quest card in the top mission bar
     * (e.g. "Build an Apartment", "Build an Office", "Build a Green Corner").
     */
    fun startGuidedBuild(
        roomId: String,
        roomName: String,
        category: CatalogCategory,
        instructionText: String = "Here's the card: tap it and pick a spot",
    ) {
        _state.value = TutorialUiState(
            step = TutorialStep.HIGHLIGHT_TAB_AND_CARD,
            targetRoomId = roomId,
            targetRoomName = roomName,
            targetCategory = category,
            title = "FOREMAN MAX",
            instructionText = instructionText,
            targetCardBounds = Rect.Zero,
            targetButtonBounds = Rect.Zero,
        )
    }

    /** Updates tracked screen coordinates from Compose `onGloballyPositioned { it.boundsInRoot() }`. */
    fun updateTargetBounds(cardBounds: Rect, buttonBounds: Rect = Rect.Zero) {
        _state.update { cur ->
            if (cur.step != TutorialStep.HIGHLIGHT_TAB_AND_CARD) cur
            else if (cur.targetCardBounds == cardBounds && (buttonBounds == Rect.Zero || cur.targetButtonBounds == buttonBounds)) cur
            else cur.copy(
                targetCardBounds = cardBounds,
                targetButtonBounds = if (buttonBounds != Rect.Zero) buttonBounds else cur.targetButtonBounds,
            )
        }
    }

    /** Updates only the highlighted room card's root bounds. */
    fun updateTargetCardBounds(cardBounds: Rect) = updateTargetBounds(cardBounds)

    /** Updates only the Build CTA button's root bounds for exact pointer-hand targeting. */
    fun updateTargetButtonBounds(buttonBounds: Rect) {
        _state.update { cur ->
            if (cur.step != TutorialStep.HIGHLIGHT_TAB_AND_CARD || cur.targetButtonBounds == buttonBounds) cur
            else cur.copy(targetButtonBounds = buttonBounds)
        }
    }

    /** Convenience alias for [onTargetCardTapped]. */
    fun onRoomSelected(roomId: String) = onTargetCardTapped(roomId)

    /**
     * Advances from [TutorialStep.HIGHLIGHT_TAB_AND_CARD] to [TutorialStep.PICK_SPOT_ON_TOWER]
     * when the player taps the highlighted room card's Build button.
     */
    fun onTargetCardTapped(tappedRoomId: String) {
        val cur = _state.value
        if (cur.step != TutorialStep.HIGHLIGHT_TAB_AND_CARD) return
        if (cur.targetRoomId != null && cur.targetRoomId != tappedRoomId) {
            dismiss()
            return
        }
        _state.value = cur.copy(
            step = TutorialStep.PICK_SPOT_ON_TOWER,
            instructionText = "Tap a glowing green slot on the tower, then press BUILD!",
            targetCardBounds = Rect.Zero,
            targetButtonBounds = Rect.Zero,
        )
    }

    /** Marks the guided build flow complete once the room is placed on the tower. */
    fun onRoomPlaced() {
        val cur = _state.value
        if (cur.step == TutorialStep.PICK_SPOT_ON_TOWER || cur.step == TutorialStep.HIGHLIGHT_TAB_AND_CARD) {
            _state.value = cur.copy(
                step = TutorialStep.DONE,
                targetCardBounds = Rect.Zero,
                targetButtonBounds = Rect.Zero,
            )
        }
    }

    /** Dismisses the tutorial cleanly without blocking any gameplay input. */
    fun dismiss() {
        _state.value = TutorialUiState(step = TutorialStep.IDLE)
    }
}
