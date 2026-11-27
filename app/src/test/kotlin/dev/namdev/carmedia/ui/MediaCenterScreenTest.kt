package dev.namdev.carmedia.ui

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import dev.namdev.hmi.ux.UxRestrictions
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = CAR_QUALIFIERS)
class MediaCenterScreenTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `the tabs come from the root and the first one opens`() {
        compose.showMediaCenter()
        listOf("Albums", "Artists", "Playlists", "Soundscapes").forEach {
            compose.onNodeWithText(it).assertIsDisplayed()
        }
        compose.onNodeWithText("Night Lanes").assertIsDisplayed()
        compose.onNodeWithContentDescription("Search").assertIsDisplayed() // the root said search is supported
    }

    @Test
    fun `opening an album and picking a song queues the album`() {
        val client = compose.showMediaCenter()
        compose.onNodeWithText("Coastal Drive").performClick()
        compose.onNodeWithText("Play all").assertIsDisplayed() // the album is playable as a whole
        compose.onNodeWithText("Sea Wall").performClick()
        compose.waitForIdle()
        assertEquals("Sea Wall", client.nowPlaying.value!!.title)
        assertEquals(listOf("Harbour Lights", "Sea Wall", "Last Ferry"), client.queueTitles)
        compose.onNodeWithContentDescription("Pause").assertIsDisplayed()
    }

    @Test
    fun `an artist page shows a heading per album and back returns to the list`() {
        compose.showMediaCenter()
        compose.onNodeWithText("Artists").performClick()
        compose.onNodeWithText("Luma Park").performClick()
        compose.onNodeWithText("Morning Commute").assertIsDisplayed() // group title
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("Kestrel").assertIsDisplayed()
    }

    @Test
    fun `explicit songs get a badge`() {
        compose.showMediaCenter()
        compose.onNodeWithText("Altitude").performClick()
        compose.onAllNodesWithText("E").assertCountEquals(1)
    }

    @Test
    fun `search lists matches, play hands the query to the library`() {
        val client = compose.showMediaCenter()
        compose.onNodeWithContentDescription("Search").performClick()
        compose.onNodeWithText("Song, artist or album").performTextInput("night")
        compose.onNodeWithText("Search").performClick()
        compose.onNodeWithText("Night Wind").assertIsDisplayed()

        compose.onNodeWithText("Song, artist or album").performTextInput(" lanes")
        compose.onNodeWithText("Play").performClick()
        compose.waitForIdle()
        assertEquals("Overpass", client.nowPlaying.value!!.title)
    }

    @Test
    fun `transport and custom buttons update the bar`() {
        val client = compose.showMediaCenter()
        compose.onNodeWithText("Soundscapes").performClick()
        compose.onNodeWithText("Ocean Swell").performClick()
        compose.onNodeWithContentDescription("Shuffle off").performClick()
        compose.onNodeWithContentDescription("Repeat off").performClick()
        compose.onNodeWithContentDescription("Shuffle on").assertIsDisplayed()
        compose.onNodeWithContentDescription("Repeat all").assertIsDisplayed()
        compose.onNodeWithContentDescription("Next").performClick()
        assertEquals("Night Wind", client.nowPlaying.value!!.title)
    }

    @Test
    fun `while driving lists are cut to the allowed length`() {
        compose.showMediaCenter(restrictions = UxRestrictions.Driving.copy(maxContentItems = 2))
        compose.onNodeWithText("Playlists").performClick()
        compose.onNodeWithText("Artists").performClick()
        compose.onNodeWithText("Kestrel").assertIsDisplayed()
        compose.onNodeWithText("Oro & Vance").assertDoesNotExist()
        compose.onNodeWithText("More items are available when parked").assertIsDisplayed()
    }

    @Test
    fun `the bar shows the artwork of the song that is playing now`() {
        val client = compose.showMediaCenter()
        compose.onNodeWithText("Coastal Drive").performClick()
        compose.onNodeWithText("Sea Wall").performClick()
        compose.onNodeWithText("Soundscapes").performClick()
        compose.onNodeWithText("Ocean Swell").performClick()
        compose.onNodeWithText("Playlists").performClick() // now only the bar can show the soundscape's artwork
        compose.waitForIdle()
        val art = "content://dev.namdev.carmedia.artwork/soundscape/ocean-swell"
        assertEquals(art, client.nowPlaying.value!!.artworkUri.toString())
        compose.onNodeWithTag(ARTWORK_TAG_PREFIX + art, useUnmergedTree = true)
            .assertExists()
    }
}
