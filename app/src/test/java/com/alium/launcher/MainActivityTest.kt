package com.alium.launcher

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-420dpi")
class MainActivityTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun mainActivity_rendersHomeScreen_cyclesTheme_andTogglesAllAppsSheet() {
        composeRule.onNodeWithText("ALIUM").assertIsDisplayed()
        composeRule.onNodeWithText("Auto").assertIsDisplayed().performClick()
        composeRule.waitUntilAtLeastOneExists(hasText("Dark"), timeoutMillis = 5_000L)
        composeRule.onNodeWithText("Dark").assertIsDisplayed()

        composeRule.onNodeWithText("All Apps").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Close").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("All Apps").assertIsDisplayed()
    }
}
