package dev.namdev.carmedia.library

import android.os.Bundle
import android.provider.MediaStore
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.session.MediaConstants
import dev.namdev.carmedia.core.PlayRequest
import dev.namdev.carmedia.core.Resumption
import dev.namdev.carmedia.testLibrary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CarLibraryTest {

    private val library = testLibrary()

    private fun children(id: String) = library.children(id, 0, Int.MAX_VALUE)!!

    private fun request(mediaId: String) = MediaItem.Builder().setMediaId(mediaId).build()

    private fun title(item: MediaItem) = item.mediaMetadata.title.toString()

    private fun voice(query: String, extras: Bundle? = null) = MediaItem.Builder()
        .setRequestMetadata(MediaItem.RequestMetadata.Builder().setSearchQuery(query).setExtras(extras).build())
        .build()

    @Test
    fun `the root turns on search and the tabs say how to lay out their content`() {
        assertTrue(library.rootExtras().getBoolean(CarLibrary.EXTRA_SEARCH_SUPPORTED))
        val tabs = children(library.root().mediaId)
        assertEquals(listOf("Albums", "Artists", "Playlists", "Soundscapes"), tabs.map(::title))
        val albums = tabs[0].mediaMetadata
        assertEquals(true, albums.isBrowsable)
        assertEquals(false, albums.isPlayable)
        assertEquals(
            MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM,
            albums.extras!!.getInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_BROWSABLE),
        )
        assertEquals(
            MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM,
            tabs[3].mediaMetadata.extras!!.getInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE),
        )
    }

    @Test
    fun `an album is browsable and playable, with artwork from the content provider`() {
        val album = children("albums").first().mediaMetadata
        assertEquals("Coastal Drive", album.title.toString())
        assertEquals(true, album.isBrowsable)
        assertEquals(true, album.isPlayable)
        assertEquals(MediaMetadata.MEDIA_TYPE_ALBUM, album.mediaType)
        assertEquals("content://dev.namdev.carmedia.artwork/album/coastal-drive", album.artworkUri.toString())
    }

    @Test
    fun `songs carry the explicit badge and group titles the media center reads`() {
        val altitude = children("albums/altitude").map { it.mediaMetadata }
        val explicit = altitude.map {
            it.extras?.getLong(MediaConstants.EXTRAS_KEY_IS_EXPLICIT) == MediaConstants.EXTRAS_VALUE_ATTRIBUTE_PRESENT
        }
        assertEquals(listOf(false, true), explicit)

        val groups = children("artists/luma-park").map {
            it.mediaMetadata.extras?.getString(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_GROUP_TITLE)
        }
        assertEquals(List(3) { "Coastal Drive" } + List(2) { "Morning Commute" }, groups)
    }

    @Test
    fun `browse items do not expose audio URIs, queue items do`() {
        assertNull(children("albums/coastal-drive").first().localConfiguration)
        val queue = library.resolve(listOf(request("albums/coastal-drive#sea-wall")), 0, C.TIME_UNSET)!!
        assertEquals(1, queue.startIndex)
        assertEquals(0, queue.startPositionMs)
        assertEquals(
            listOf("asset:///audio/harbour-lights.m4a", "asset:///audio/sea-wall.m4a", "asset:///audio/last-ferry.m4a"),
            queue.mediaItems.map { it.localConfiguration!!.uri.toString() },
        )
    }

    @Test
    fun `pages are served as requested`() {
        assertEquals(listOf("Coastal Drive", "Night Lanes"), library.children("albums", 0, 2)!!.map(::title))
        assertEquals(listOf("Morning Commute", "Altitude"), library.children("albums", 1, 2)!!.map(::title))
        assertNull(library.children("albums/unknown", 0, 10))
    }

    @Test
    fun `a voice request with an album focus plays that album`() {
        val extras = Bundle().apply {
            putString(MediaStore.EXTRA_MEDIA_FOCUS, MediaStore.Audio.Albums.ENTRY_CONTENT_TYPE)
            putString(MediaStore.EXTRA_MEDIA_ALBUM, "Night Lanes")
        }
        val queue = library.resolve(listOf(voice("night lanes", extras)), 0, C.TIME_UNSET)!!
        assertEquals(listOf("Overpass", "Amber Signals", "Tunnel Echo"), queue.mediaItems.map(::title))
    }

    @Test
    fun `the MediaStore extras map to a structured request`() {
        val extras = Bundle().apply {
            putString(MediaStore.EXTRA_MEDIA_FOCUS, MediaStore.Audio.Artists.ENTRY_CONTENT_TYPE)
            putString(MediaStore.EXTRA_MEDIA_ARTIST, "Kestrel")
        }
        assertEquals(
            PlayRequest("kestrel", PlayRequest.Focus.Artist, artist = "Kestrel"),
            CarLibrary.playRequest("kestrel", extras),
        )
        assertEquals(PlayRequest("anything"), CarLibrary.playRequest("anything", null))
    }

    @Test
    fun `nothing to play gives null, a restored queue drops songs that no longer exist`() {
        assertNull(library.resolve(listOf(voice("polka marathon")), 0, C.TIME_UNSET))
        assertNull(library.resolve(listOf(request("albums/gone#gone")), 0, C.TIME_UNSET))

        val restored = library.resolve(
            listOf("albums/night-lanes#overpass", "albums/gone#gone", "albums/night-lanes#tunnel-echo").map(::request),
            startIndex = 1,
            startPositionMs = 4_000,
        )!!
        assertEquals(listOf("Overpass", "Tunnel Echo"), restored.mediaItems.map(::title))
        assertEquals(1, restored.startIndex)
        assertEquals(4_000, restored.startPositionMs)
    }

    @Test
    fun `playback resumes from the saved song and position`() {
        assertNull(library.resumptionQueue())
        val resumed = testLibrary(Resumption("playlists/road-trip#switchbacks", 7_500)).resumptionQueue()!!
        assertEquals(5, resumed.mediaItems.size)
        assertEquals("playlists/road-trip#switchbacks", resumed.mediaItems[resumed.startIndex].mediaId)
        assertEquals(7_500, resumed.startPositionMs)
        assertFalse(resumed.mediaItems.any { it.localConfiguration == null })
    }
}
