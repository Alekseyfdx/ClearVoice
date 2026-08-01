package com.clearvoice.app

import android.os.Looper
import android.widget.Button
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Drives the real [MainActivity] on the JVM via Robolectric (no emulator needed)
 * to prove the app launches and its core cleaning action runs end to end.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class MainActivityTest {

    @Test
    fun `activity launches and shows idle status`() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val status = activity.findViewById<TextView>(R.id.statusText)
                assertTrue(status.text.isNotBlank())
            }
        }
    }

    @Test
    fun `tapping demo clean runs the pipeline and reduces the noise level`() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val demoButton = activity.findViewById<Button>(R.id.demoButton)
                val shareButton = activity.findViewById<Button>(R.id.shareButton)
                val status = activity.findViewById<TextView>(R.id.statusText)

                assertFalse("share disabled before cleaning", shareButton.isEnabled)

                demoButton.performClick()

                val deadline = System.currentTimeMillis() + 5_000
                while (System.currentTimeMillis() < deadline) {
                    shadowOf(Looper.getMainLooper()).idle()
                    if (shareButton.isEnabled) break
                    Thread.sleep(25)
                }

                assertTrue(
                    "cleaning should reduce noise: before=${activity.lastNoiseBefore} after=${activity.lastNoiseAfter}",
                    activity.lastNoiseAfter < activity.lastNoiseBefore,
                )
                assertTrue("a cleaned WAV file should be produced", activity.lastCleanedFile?.exists() == true)
                assertTrue("share enabled after cleaning", shareButton.isEnabled)
                assertTrue("status mentions the result", status.text.contains("→"))
            }
        }
    }
}
