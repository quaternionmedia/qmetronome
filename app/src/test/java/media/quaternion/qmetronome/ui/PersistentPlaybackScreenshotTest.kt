package media.quaternion.qmetronome.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import media.quaternion.qmetronome.engine.MetronomeEngine
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Settings' "Playback" section with persistent playback on: the two explanations, and the button
 * that opens the system's battery-optimization list. The app asks for no exemption itself. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = FULLSCREEN_QUALIFIERS)
class PersistentPlaybackScreenshotTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Before
    fun setUp() {
        MetronomeEngine.resetForTesting()
        MetronomeEngine.attach(RuntimeEnvironment.getApplication())
    }

    @After
    fun tearDown() {
        MetronomeEngine.resetForTesting()
    }

    @Test
    fun `with persistent playback on, Playback offers the system's battery-optimization list`() {
        MetronomeEngine.setPersistentModeEnabled(true)
        composeTestRule.setThemedContent {
            SettingsSheet(onDismiss = {})
        }

        // Unmerged for the reason SettingsClockFeelScreenshotTest gives: the merged header also
        // carries the section's own Switch.
        composeTestRule.onNodeWithTag("section_header_Playback", useUnmergedTree = true).invokeOnClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Battery optimization settings").performScrollTo()
        composeTestRule.onNodeWithText("Battery optimization settings").assertIsDisplayed()

        composeTestRule.onScreenshotRoot().captureRoboImage(screenshotPath("persistent-playback"))
    }
}
