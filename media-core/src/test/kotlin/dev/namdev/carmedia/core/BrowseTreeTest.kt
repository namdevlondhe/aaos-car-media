package dev.namdev.carmedia.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowseTreeTest {

    private val tree = BrowseTree(SampleCatalog.catalog)

    @Test
    fun `the root has the four tabs Android Auto can show`() {
        val tabs = tree.children(MediaIds.ROOT)!!
        assertEquals(listOf("Albums", "Artists", "Playlists", "Soundscapes"), tabs.map { it.title })
        assertTrue(tabs.all { it is Folder && it.kind == FolderKind.Tab })
    }

    @Test
    fun `songs carry the folder they were listed in`() {
        val songs = tree.children("albums/coastal-drive")!!
        assertEquals(
            listOf("harbour-lights", "sea-wall", "last-ferry").map { "albums/coastal-drive#$it" },
            songs.map { it.id },
        )
        assertEquals("Luma Park", songs.first().subtitle)
    }

    @Test
    fun `an artist lists songs grouped by album, each group in one block`() {
        val songs = tree.children("artists/luma-park")!!
        assertEquals(
            listOf("Coastal Drive", "Coastal Drive", "Coastal Drive", "Morning Commute", "Morning Commute"),
            songs.map { it.group },
        )
        val artist = tree.node("artists/luma-park") as Folder
        assertEquals("2 albums", artist.subtitle)
    }

    @Test
    fun `nodes are found by ID, unknown IDs give null`() {
        assertEquals("Night Lanes", tree.node("albums/night-lanes")?.title)
        assertEquals("Overpass", tree.node("playlists/road-trip#overpass")?.title)
        assertEquals(tree.root, tree.node(MediaIds.ROOT))
        assertNull(tree.node("albums/unknown"))
        assertNull(tree.node("albums/night-lanes#sea-wall")) // a real song, but not on that album
        assertNull(tree.children("nowhere"))
    }

    @Test
    fun `picking a song plays its folder from that song`() {
        val fromAlbum = tree.queueFor("albums/coastal-drive#sea-wall")!!
        assertEquals(3, fromAlbum.items.size)
        assertEquals(1, fromAlbum.startIndex)

        val fromPlaylist = tree.queueFor("playlists/road-trip#switchbacks")!!
        assertEquals(
            listOf("Harbour Lights", "Overpass", "Switchbacks", "Green Wave", "Amber Signals"),
            fromPlaylist.items.map { it.title },
        )
        assertEquals(2, fromPlaylist.startIndex)
    }

    @Test
    fun `picking a folder plays all of it`() {
        val queue = tree.queueFor("artists/kestrel")!!
        assertEquals(listOf("Overpass", "Amber Signals", "Tunnel Echo"), queue.items.map { it.title })
        assertEquals(0, queue.startIndex)
        assertNull(tree.queueFor(MediaIds.ALBUMS)) // a tab of albums has no songs of its own
        assertNull(tree.queueFor("albums/coastal-drive#unknown"))
    }

    @Test
    fun `resuming keeps the position unless the song had nearly finished`() {
        val resumed = tree.resume(Resumption("albums/night-lanes#amber-signals", 12_000))!!
        assertEquals("Amber Signals", resumed.current.title)
        assertEquals(12_000, resumed.startPositionMs)

        assertEquals(0, tree.resume(Resumption("albums/night-lanes#amber-signals", 29_000))!!.startPositionMs)
        assertNull(tree.resume(Resumption("albums/removed-album#gone", 1_000)))
    }

    @Test
    fun `pages split a list, including Media3's request for everything`() {
        val items = (1..5).toList()
        assertEquals(listOf(3, 4), items.page(page = 1, pageSize = 2))
        assertEquals(listOf(5), items.page(page = 2, pageSize = 2))
        assertEquals(emptyList<Int>(), items.page(page = 3, pageSize = 2))
        assertEquals(items, items.page(page = 0, pageSize = Int.MAX_VALUE))
        assertEquals(emptyList<Int>(), items.page(page = 2, pageSize = Int.MAX_VALUE))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `a playlist that names an unknown song is rejected`() {
        val playlist = Playlist("p", "P", "", "art", listOf("missing"))
        Catalog(albums = emptyList(), playlists = listOf(playlist), soundscapes = emptyList())
    }
}
