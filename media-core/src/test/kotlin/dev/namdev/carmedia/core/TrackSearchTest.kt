package dev.namdev.carmedia.core

import org.junit.Assert.assertEquals
import org.junit.Test

class TrackSearchTest {

    private fun track(
        id: String,
        title: String,
        artist: String = "Someone",
        album: String = "Record",
        genre: String = "Pop",
    ) =
        Track(id, title, artist, album, genre, durationMs = 1_000, audio = "a", artwork = "b")

    @Test
    fun `case, accents and punctuation are ignored`() {
        val search = TrackSearch(listOf(track("1", "Café del Mar"), track("2", "Other")))
        assertEquals(listOf("1"), search.search("CAFE").map { it.id })
        assertEquals(listOf("1"), search.search("del-mar!").map { it.id })
    }

    @Test
    fun `every word has to match somewhere`() {
        val search = TrackSearch(listOf(track("1", "Night Drive", artist = "Kestrel"), track("2", "Night Bus")))
        assertEquals(listOf("1"), search.search("night kestrel").map { it.id })
        assertEquals(emptyList<Track>(), search.search("night tram"))
    }

    @Test
    fun `title beats artist beats album beats genre`() {
        val search = TrackSearch(
            listOf(
                track("genre", "A", genre = "Wave"),
                track("album", "B", album = "Wave"),
                track("artist", "C", artist = "Wave"),
                track("title", "Wave"),
            ),
        )
        assertEquals(listOf("title", "artist", "album", "genre"), search.search("wave").map { it.id })
    }

    @Test
    fun `a whole word beats the start of a word`() {
        val search = TrackSearch(listOf(track("prefix", "Waves"), track("word", "Wave")))
        assertEquals(listOf("word", "prefix"), search.search("wave").map { it.id })
    }

    @Test
    fun `an empty query finds nothing`() {
        assertEquals(emptyList<Track>(), TrackSearch(listOf(track("1", "Song"))).search("  ?! "))
    }

    @Test
    fun `search results play within their album`() {
        val hits = BrowseTree(SampleCatalog.catalog).search("tunnel")
        assertEquals(listOf("albums/night-lanes#tunnel-echo"), hits.map { it.id })
        assertEquals("soundscapes#ocean-swell", BrowseTree(SampleCatalog.catalog).search("ocean").single().id)
    }
}
