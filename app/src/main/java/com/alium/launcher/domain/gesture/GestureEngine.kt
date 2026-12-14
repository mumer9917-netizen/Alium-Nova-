package com.alium.launcher.domain.gesture

import com.alium.launcher.data.settings.AliumSettings
import com.alium.launcher.data.settings.GestureAction
import kotlin.math.abs

enum class RawGestureType {
    DOUBLE_TAP,
    SWIPE_UP,
    SWIPE_DOWN,
    PINCH_IN,
    PINCH_OUT,
    TWO_FINGER_SWIPE_UP,
    TWO_FINGER_SWIPE_DOWN,
    ICON_SWIPE_UP
}

data class GestureInput(
    val type: RawGestureType,
    val pointerCount: Int = 1,
    val deltaX: Float = 0f,
    val deltaY: Float = 0f,
    val scaleDelta: Float = 1f,
    val isDragging: Boolean = false,
    val isHorizontalPaging: Boolean = false,
    val iconSwipeAction: GestureAction? = null
)

data class GestureResolution(
    val action: GestureAction,
    val priorityRank: Int,
    val consumed: Boolean
)

/**
 * Single centralized Gesture Engine with explicit conflict-resolution priority:
 *
 * Priority 1: Active drag-and-drop -> suppresses home canvas gestures
 * Priority 2: Horizontal home/dock paging -> suppresses vertical/tap gestures
 * Priority 3: Multi-touch pinch & two-finger swipes (pointerCount >= 2)
 * Priority 4: Per-icon swipe-up custom action
 * Priority 5: Double-tap on home canvas
 * Priority 6: Single-finger vertical swipe up/down on home canvas
 */
class GestureEngine {

    fun resolve(input: GestureInput, settings: AliumSettings): GestureResolution {
        // Priority 1: Active drag-and-drop wins unconditionally
        if (input.isDragging) {
            return GestureResolution(GestureAction.NONE, priorityRank = 1, consumed = false)
        }

        // Priority 2: Active horizontal page or dock scrolling
        if (input.isHorizontalPaging) {
            return GestureResolution(GestureAction.NONE, priorityRank = 2, consumed = false)
        }

        val sensitivity = settings.gestureSensitivity.coerceIn(0.5f, 1.8f)
        val swipeThreshold = BASE_SWIPE_PX / sensitivity
        val pinchInThreshold = 1f - (BASE_PINCH_DELTA / sensitivity)
        val pinchOutThreshold = 1f + (BASE_PINCH_DELTA / sensitivity)

        // Priority 3: Multi-touch gestures
        if (input.pointerCount >= 2) {
            return when (input.type) {
                RawGestureType.PINCH_IN -> {
                    if (input.scaleDelta <= pinchInThreshold && settings.pinchInAction != GestureAction.NONE) {
                        GestureResolution(settings.pinchInAction, priorityRank = 3, consumed = true)
                    } else {
                        GestureResolution(GestureAction.NONE, priorityRank = 3, consumed = false)
                    }
                }
                RawGestureType.PINCH_OUT -> {
                    if (input.scaleDelta >= pinchOutThreshold && settings.pinchOutAction != GestureAction.NONE) {
                        GestureResolution(settings.pinchOutAction, priorityRank = 3, consumed = true)
                    } else {
                        GestureResolution(GestureAction.NONE, priorityRank = 3, consumed = false)
                    }
                }
                RawGestureType.TWO_FINGER_SWIPE_UP -> {
                    if (input.deltaY <= -swipeThreshold && settings.twoFingerSwipeUpAction != GestureAction.NONE) {
                        GestureResolution(settings.twoFingerSwipeUpAction, priorityRank = 3, consumed = true)
                    } else {
                        GestureResolution(GestureAction.NONE, priorityRank = 3, consumed = false)
                    }
                }
                RawGestureType.TWO_FINGER_SWIPE_DOWN -> {
                    if (input.deltaY >= swipeThreshold && settings.twoFingerSwipeDownAction != GestureAction.NONE) {
                        GestureResolution(settings.twoFingerSwipeDownAction, priorityRank = 3, consumed = true)
                    } else {
                        GestureResolution(GestureAction.NONE, priorityRank = 3, consumed = false)
                    }
                }
                else -> GestureResolution(GestureAction.NONE, priorityRank = 3, consumed = false)
            }
        }

        // Priority 4: Per-icon swipe action
        if (input.type == RawGestureType.ICON_SWIPE_UP) {
            val action = input.iconSwipeAction ?: GestureAction.NONE
            return GestureResolution(
                action = action,
                priorityRank = 4,
                consumed = action != GestureAction.NONE
            )
        }

        // Priority 5: Double tap
        if (input.type == RawGestureType.DOUBLE_TAP) {
            val action = settings.doubleTapAction
            return GestureResolution(
                action = action,
                priorityRank = 5,
                consumed = action != GestureAction.NONE
            )
        }

        // Priority 6: Single-finger vertical swipes (must be predominantly vertical)
        val predominantlyVertical = abs(input.deltaY) >= abs(input.deltaX) * 1.15f
        if (!predominantlyVertical) {
            return GestureResolution(GestureAction.NONE, priorityRank = 6, consumed = false)
        }

        return when (input.type) {
            RawGestureType.SWIPE_UP -> {
                if (input.deltaY <= -swipeThreshold && settings.swipeUpAction != GestureAction.NONE) {
                    GestureResolution(settings.swipeUpAction, priorityRank = 6, consumed = true)
                } else {
                    GestureResolution(GestureAction.NONE, priorityRank = 6, consumed = false)
                }
            }
            RawGestureType.SWIPE_DOWN -> {
                if (input.deltaY >= swipeThreshold && settings.swipeDownAction != GestureAction.NONE) {
                    GestureResolution(settings.swipeDownAction, priorityRank = 6, consumed = true)
                } else {
                    GestureResolution(GestureAction.NONE, priorityRank = 6, consumed = false)
                }
            }
            else -> GestureResolution(GestureAction.NONE, priorityRank = 6, consumed = false)
        }
    }

    companion object {
        private const val BASE_SWIPE_PX = 84f
        private const val BASE_PINCH_DELTA = 0.14f
    }
}
