package com.clearvoice.app

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Drives the real [MainActivity] on the JVM via Robolectric (no emulator needed)
 * to prove the app launches and its core cleaning action runs end to end.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class MainActivityTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `activity launches and shows idle status`() {
        composeRule.onNodeWithTag("statusText").assertExists()
        composeRule.onNodeWithTag("brandTitle").assertExists()
        composeRule.onNodeWithTag("shareButton").assertIsNotEnabled()
    }

    @Test
    fun `tapping clean runs the pipeline and reduces the noise level`() {
        composeRule.onNodeWithTag("shareButton").assertIsNotEnabled()
        composeRule.onNodeWithTag("cleanButton").performClick()

        val activity = composeRule.activity
        assertTrue(
            "cleaning should reduce noise: before=${activity.lastNoiseBefore} after=${activity.lastNoiseAfter}",
            activity.lastNoiseAfter < activity.lastNoiseBefore,
        )
        assertTrue("a cleaned WAV file should be produced", activity.lastCleanedFile?.exists() == true)
        composeRule.onNodeWithTag("shareButton").assertIsEnabled()
        composeRule.onNodeWithTag("noiseMeter").assertExists()
    }

    @Test
    fun `runDemoClean API reduces noise for headless checks`() {
        val activity = composeRule.activity
        activity.runDemoClean()
        assertTrue(activity.lastNoiseAfter < activity.lastNoiseBefore)
        assertTrue(activity.lastCleanedFile?.exists() == true)
    }
}
