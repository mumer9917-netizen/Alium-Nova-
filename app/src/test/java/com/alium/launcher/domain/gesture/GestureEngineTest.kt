package com.alium.launcher.domain.gesture

import com.alium.launcher.data.settings.AliumSettings
import com.alium.launcher.data.settings.GestureAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GestureEngineTest {

    private val engine = GestureEngine()
    private val defaultSettings = AliumSettings(
        swipeUpAction = GestureAction.OPEN_DRAWER,
        swipeDownAction = GestureAction.OPEN_SEARCH,
        doubleTapAction = GestureAction.TOGGLE_HOME_LOCK,
        pinchInAction = GestureAction.OPEN_SETTINGS,
        twoFingerSwipeUpAction = GestureAction.OPEN_SETTINGS,
        twoFingerSwipeDownAction = GestureAction.EXPAND_NOTIFICATIONS,
        gestureSensitivity = 1.0f
    )

    @Test
    fun `active drag suppresses all home gestures with priority 1`() {
        val result = engine.resolve(
            GestureInput(
                type = RawGestureType.SWIPE_UP,
                deltaY = -200f,
                isDragging = true
            ),
            defaultSettings
        )
        assertFalse(result.consumed)
        assertEquals(GestureAction.NONE, result.action)
        assertEquals(1, result.priorityRank)
    }

    @Test
    fun `horizontal paging suppresses vertical swipe with priority 2`() {
        val result = engine.resolve(
            GestureInput(
                type = RawGestureType.SWIPE_UP,
                deltaY = -150f,
                isHorizontalPaging = true
            ),
            defaultSettings
        )
        assertFalse(result.consumed)
        assertEquals(2, result.priorityRank)
    }

    @Test
    fun `two finger pinch in resolves before single finger gestures`() {
        val result = engine.resolve(
            GestureInput(
                type = RawGestureType.PINCH_IN,
                pointerCount = 2,
                scaleDelta = 0.78f
            ),
            defaultSettings
        )
        assertTrue(result.consumed)
        assertEquals(GestureAction.OPEN_SETTINGS, result.action)
        assertEquals(3, result.priorityRank)
    }

    @Test
    fun `per icon swipe up triggers icon custom action`() {
        val result = engine.resolve(
            GestureInput(
                type = RawGestureType.ICON_SWIPE_UP,
                iconSwipeAction = GestureAction.OPEN_SEARCH
            ),
            defaultSettings
        )
        assertTrue(result.consumed)
        assertEquals(GestureAction.OPEN_SEARCH, result.action)
        assertEquals(4, result.priorityRank)
    }

    @Test
    fun `sensitivity scales single finger swipe threshold`() {
        val lowSens = defaultSettings.copy(gestureSensitivity = 0.5f)
        val highSens = defaultSettings.copy(gestureSensitivity = 1.6f)

        val smallSwipeLow = engine.resolve(
            GestureInput(type = RawGestureType.SWIPE_UP, deltaY = -90f),
            lowSens
        )
        val smallSwipeHigh = engine.resolve(
            GestureInput(type = RawGestureType.SWIPE_UP, deltaY = -90f),
            highSens
        )
        assertFalse(smallSwipeLow.consumed)
        assertTrue(smallSwipeHigh.consumed)
        assertEquals(GestureAction.OPEN_DRAWER, smallSwipeHigh.action)
    }
}
