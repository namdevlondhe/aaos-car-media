package dev.namdev.carmedia.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlayRequestResolverTest {

    private val tree = BrowseTree(SampleCatalog.catalog)
    private val resolver = PlayRequestResolver(tree)

    private fun titles(queue: Queue?) = queue!!.items.map { it.title }

    @Test
    fun `play music resumes the last song, or starts the first playlist`() {
        val resumed = resolver.resolve(PlayRequest(""), Resumption("albums/altitude#ridge-line", 5_000))!!
        assertEquals("Ridge Line", resumed.current.title)
        assertEquals(5_000, resumed.startPositionMs)

        val fresh = resolver.resolve(PlayRequest(""))!!
        assertEquals("playlists/road-trip#harbour-lights", fresh.current.id)
    }

    @Test
    fun `a free request matches a playlist, an album or an artist by name`() {
        assertEquals("playlists/calm-focus#last-ferry", resolver.resolve(PlayRequest("calm focus"))!!.current.id)
        assertEquals("albums/night-lanes#overpass", resolver.resolve(PlayRequest("Night Lanes"))!!.current.id)
        assertEquals(listOf("Switchbacks", "Ridge Line"), titles(resolver.resolve(PlayRequest("Oro & Vance"))))
    }

    @Test
    fun `otherwise the best song plays, followed by the rest of its album`() {
        val queue = resolver.resolve(PlayRequest("sea wall"))!!
        assertEquals(listOf("Harbour Lights", "Sea Wall", "Last Ferry"), titles(queue))
        assertEquals(1, queue.startIndex)
    }

    @Test
    fun `focused requests use the assistant's structured hints`() {
        assertEquals(
            listOf("Harbour Lights", "Sea Wall", "Last Ferry", "First Light", "Green Wave"),
            titles(resolver.resolve(PlayRequest("luma park", PlayRequest.Focus.Artist, artist = "Luma Park"))),
        )
        // "night" alone would match the song "Night Wind"; the album focus picks the album.
        val album = resolver.resolve(PlayRequest("night", PlayRequest.Focus.Album))!!
        assertEquals("Night Lanes", album.current.track.album)
        assertEquals(4, resolver.resolve(PlayRequest("ambient", PlayRequest.Focus.Genre))!!.items.size)
        val playlist = resolver.resolve(PlayRequest("road", PlayRequest.Focus.Playlist))!!
        assertEquals("playlists/road-trip", MediaIds.parentOf(playlist.current.id))
        assertEquals("Overpass", resolver.resolve(PlayRequest("overpass", PlayRequest.Focus.Title))!!.current.title)
    }

    @Test
    fun `nothing playable gives null`() {
        assertNull(resolver.resolve(PlayRequest("polka marathon")))
        assertNull(resolver.resolve(PlayRequest("jazz", PlayRequest.Focus.Genre)))
    }
}
