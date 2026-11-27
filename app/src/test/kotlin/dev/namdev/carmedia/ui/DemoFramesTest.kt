package dev.namdev.carmedia.ui

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * A scripted tour rendered one frame per step on the JVM. `./gradlew :app:recordRoborazziDebug` writes the frames;
 * `scripts/make_demo_gif.py` turns them into docs/demo.gif. A plain test run checks the tour still works.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = CAR_QUALIFIERS)
class DemoFramesTest {

    @get:Rule
    val compose = createComposeRule()
    private var frame = 0

    private fun capture() {
        compose.waitForIdle()
        frame++
        compose.onRoot().captureRoboImage("build/demo-frames/frame-%02d.png".format(frame))
    }

    private fun tap(text: String) = compose.onNode(hasText(text) and hasClickAction()).performClick()

    @Test
    fun tour() {
        val client = compose.showMediaCenter()
        capture() // Albums: a grid, as the tab's content style asks
        tap("Coastal Drive"); capture() // an album: a list, playable as a whole
        tap("Sea Wall"); client.advance(9_000); capture() // the album is queued from Sea Wall
        compose.onNodeWithContentDescription("Shuffle off").performClick(); capture() // custom command
        tap("Artists"); tap("Luma Park"); capture() // songs grouped by album
        tap("Playlists"); tap("Road Trip"); capture() // a list of playlists, then one playlist
        tap("Soundscapes"); tap("Rain on the Roof"); client.advance(21_000); capture() // a grid of playable items
        compose.onNodeWithContentDescription("Search").performClick()
        compose.onNodeWithText("Song, artist or album").performTextInput("night")
        tap("Search"); capture() // search across titles, artists, albums and genres
        compose.onNodeWithText("Song, artist or album").performTextInput(" lanes")
        tap("Play"); client.advance(4_000); capture() // "play night lanes": the library picks the album
        tap("Albums"); tap("Altitude"); capture() // the explicit badge
        compose.onRoot().captureRoboImage("../docs/screenshot.png")
    }
}
