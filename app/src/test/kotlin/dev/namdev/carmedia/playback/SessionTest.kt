package dev.namdev.carmedia.playback

import android.content.Context
import android.os.Bundle
import android.os.Looper
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaBrowser
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.session.SessionResult
import androidx.test.core.app.ApplicationProvider
import com.google.common.util.concurrent.ListenableFuture
import dev.namdev.carmedia.library.CarLibrary
import dev.namdev.carmedia.testLibrary
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

/**
 * A real Media3 session and a real [MediaBrowser], the client API the car's media center goes through, connected
 * in-process. Covers what the unit tests of [CarLibrary] cannot: the callback wiring, root hints, search
 * notifications, custom commands and what the player ends up with.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SessionTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var player: ExoPlayer
    private lateinit var session: MediaLibrarySession
    private lateinit var browser: MediaBrowser

    private fun <T> ListenableFuture<T>.await(): T {
        val deadline = System.currentTimeMillis() + 10_000
        while (!isDone) {
            shadowOf(Looper.getMainLooper()).idle()
            check(System.currentTimeMillis() < deadline) { "timed out" }
            Thread.sleep(5)
        }
        return get(0, TimeUnit.MILLISECONDS)
    }

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    @Before
    fun connect() {
        player = ExoPlayer.Builder(context).build()
        session = MediaLibrarySession.Builder(context, player, LibraryCallback(testLibrary())).build()
        browser = MediaBrowser.Builder(context, session.token).buildAsync().await()
    }

    @After
    fun release() {
        browser.release()
        session.release()
        player.release()
    }

    @Test
    fun `the browser walks the tree and sees the root hints`() {
        val root = browser.getLibraryRoot(null).await()
        assertTrue(root.params!!.extras.getBoolean(CarLibrary.EXTRA_SEARCH_SUPPORTED))
        val tabs = browser.getChildren(root.value!!.mediaId, 0, 10, null).await().value!!
        assertEquals(4, tabs.size)
        val playlists = browser.getChildren("playlists", 0, 10, null).await().value!!
        assertEquals(listOf("Road Trip", "Calm Focus"), playlists.map { it.mediaMetadata.title.toString() })
        val item = browser.getItem("albums/coastal-drive#sea-wall").await().value!!
        assertEquals("Sea Wall", item.mediaMetadata.title.toString())
    }

    @Test
    fun `search results are announced, then fetched`() {
        browser.search("luma", null).await()
        val results = browser.getSearchResult("luma", 0, 50, null).await().value!!
        assertEquals(5, results.size)
    }

    @Test
    fun `picking a song loads its album into the player`() {
        browser.setMediaItem(MediaItem.Builder().setMediaId("albums/night-lanes#amber-signals").build())
        idle()
        assertEquals(3, player.mediaItemCount)
        assertEquals(1, player.currentMediaItemIndex)
        assertEquals("asset:///audio/amber-signals.m4a", player.currentMediaItem!!.localConfiguration!!.uri.toString())
    }

    @Test
    fun `a voice request is resolved by the library`() {
        browser.setMediaItem(
            MediaItem.Builder()
                .setRequestMetadata(MediaItem.RequestMetadata.Builder().setSearchQuery("road trip").build())
                .build(),
        )
        idle()
        assertEquals(5, player.mediaItemCount)
        assertEquals("playlists/road-trip#harbour-lights", player.currentMediaItem!!.mediaId)
    }

    @Test
    fun `shuffle and repeat are custom commands that change the player and the buttons`() {
        val result = browser.sendCustomCommand(PlaybackButtons.SHUFFLE, Bundle.EMPTY).await()
        assertEquals(SessionResult.RESULT_SUCCESS, result.resultCode)
        assertTrue(player.shuffleModeEnabled)
        browser.sendCustomCommand(PlaybackButtons.REPEAT, Bundle.EMPTY).await()
        browser.sendCustomCommand(PlaybackButtons.REPEAT, Bundle.EMPTY).await()
        assertEquals(Player.REPEAT_MODE_ONE, player.repeatMode)

        val buttons = PlaybackButtons.forPlayer(player).map { it.displayName.toString() }
        assertEquals(listOf("Shuffle on", "Repeat one"), buttons)
        assertTrue(browser.isSessionCommandAvailable(PlaybackButtons.SHUFFLE))
    }
}
