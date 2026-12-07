package media.quaternion.qmetronome.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import media.quaternion.qmetronome.engine.MetronomeEngine
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 360dp x 720dp at 3x: 1080px x 2160px, the tallest frame Google Play takes at this width. The
 * user guide's [FULLSCREEN_QUALIFIERS] frame is taller than twice its width, which Play refuses,
 * and the main screen's controls overlap in a frame much shorter than this one. */
private const val PLAY_LISTING_QUALIFIERS = "w360dp-h720dp-xxhdpi"

/**
 * The phone screenshots for the Google Play store listing. Play takes a JPEG or a 24-bit PNG
 * without alpha, each side between 320px and 3840px, the longer side at most twice the shorter.
 * Each capture is rewritten without its alpha channel and read back against those limits.
 *
 * Every run captures into `app/build/play-listing/`. A run with the environment variable
 * `QMETRONOME_RECORD_LISTING=1` also copies the four into `docs/images/play-listing/`, the tracked
 * copies: the playing main screen differs from run to run, so an ordinary run leaves them alone.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = PLAY_LISTING_QUALIFIERS)
class PlayListingScreenshotTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Before
    fun setUp() {
        MetronomeEngine.resetForTesting()
        MetronomeEngine.attach(RuntimeEnvironment.getApplication())
        MetronomeEngine.markBpmHintShown()
    }

    @After
    fun tearDown() {
        MetronomeEngine.resetForTesting()
    }

    private fun capture(name: String, content: @Composable () -> Unit) {
        composeTestRule.setThemedContent(content)
        composeTestRule.waitForIdle()
        captureShown(name)
    }

    private fun captureShown(name: String) {
        val file = File("build/play-listing/$name.png")
        composeTestRule.onScreenshotRoot().captureRoboImage(file.path)

        val captured = ImageIO.read(file)
        val opaque = BufferedImage(captured.width, captured.height, BufferedImage.TYPE_INT_RGB)
        opaque.createGraphics().apply { drawImage(captured, 0, 0, null); dispose() }
        assertTrue(ImageIO.write(opaque, "png", file))

        val written = ImageIO.read(file)
        assertFalse("$name has an alpha channel", written.colorModel.hasAlpha())
        assertEquals("$name width", 1080, written.width)
        assertEquals("$name height", 2160, written.height)
        assertTrue("$name is taller than twice its width", written.height <= 2 * written.width)

        if (System.getenv("QMETRONOME_RECORD_LISTING") == "1") {
            file.copyTo(File("../docs/images/play-listing/$name.png"), overwrite = true)
        }
    }

    @Test
    fun `the main screen, playing`() {
        composeTestRule.setThemedContent { MainScreen() }
        // start() lights the bar's first beat at once, so the frame after it shows the visualizer lit.
        MetronomeEngine.toggle()
        composeTestRule.mainClock.advanceTimeByFrame()
        captureShown("phone-1-main")
    }

    @Test
    fun `the main screen with a bar queue`() {
        MetronomeEngine.resetQueueToDefault()
        composeTestRule.setThemedContent { MainScreen() }
        repeat(2) {
            composeTestRule.onNodeWithTag("queue_add_button").performClick()
            composeTestRule.waitForIdle()
        }
        assertEquals(3, MetronomeEngine.timeSignatureQueue.value.size)
        captureShown("phone-2-bar-queue")
    }

    @Test
    fun `settings`() = capture("phone-3-settings") { SettingsSheet(onDismiss = {}) }

    @Test
    fun `help`() = capture("phone-4-help") { HelpScreen(onDismiss = {}) }
}
