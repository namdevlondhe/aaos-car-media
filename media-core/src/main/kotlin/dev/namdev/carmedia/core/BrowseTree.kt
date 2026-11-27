package dev.namdev.carmedia.core

import dev.namdev.carmedia.core.MediaIds.ALBUMS
import dev.namdev.carmedia.core.MediaIds.ARTISTS
import dev.namdev.carmedia.core.MediaIds.PLAYLISTS
import dev.namdev.carmedia.core.MediaIds.ROOT
import dev.namdev.carmedia.core.MediaIds.SOUNDSCAPES

/**
 * The browse tree the car's media center shows:
 *
 * ```
 * root
 * ├── Albums        grid of albums → tracks
 * ├── Artists       list of artists → tracks grouped by album
 * ├── Playlists     list of playlists → tracks
 * └── Soundscapes   grid of playable items
 * ```
 *
 * The root's children become the media center's tabs. Android Auto shows at most four, so there are four.
 */
class BrowseTree(val catalog: Catalog) {

    val root = Folder(ROOT, "Car Media", FolderKind.Root)

    private val tabs = listOf(
        Folder(ALBUMS, "Albums", FolderKind.Tab, browsableStyle = ContentStyle.Grid),
        Folder(ARTISTS, "Artists", FolderKind.Tab, browsableStyle = ContentStyle.List),
        Folder(PLAYLISTS, "Playlists", FolderKind.Tab, browsableStyle = ContentStyle.List),
        Folder(SOUNDSCAPES, "Soundscapes", FolderKind.Tab, playableStyle = ContentStyle.Grid),
    )

    private val search = TrackSearch(catalog.tracks)

    /** Children of [parentId] in display order, or null if no such folder exists. */
    fun children(parentId: String): List<MediaNode>? = when (parentId) {
        ROOT -> tabs
        ALBUMS -> catalog.albums.map(::albumFolder)
        ARTISTS -> catalog.artists.map(::artistFolder)
        PLAYLISTS -> catalog.playlists.map(::playlistFolder)
        SOUNDSCAPES -> catalog.soundscapes.map { Playable(MediaIds.playable(SOUNDSCAPES, it.id), it) }
        else -> tracksIn(parentId)
    }

    /** The node with [mediaId], or null if it does not exist (for example an ID saved before a catalog update). */
    fun node(mediaId: String): MediaNode? =
        if (mediaId == ROOT) {
            root
        } else {
            MediaIds.parentOf(mediaId)?.let { parent -> children(parent)?.firstOrNull { it.id == mediaId } }
        }

    /**
     * The queue for a picked item: a song plays its folder from that song on, and a folder (an album,
     * a playlist, an artist) plays all its songs.
     */
    fun queueFor(mediaId: String): Queue? {
        val (contextId, _) = MediaIds.splitPlayable(mediaId) ?: return playablesIn(mediaId)?.let(::Queue)
        val items = playablesIn(contextId).orEmpty()
        return items.indexOfFirst { it.id == mediaId }.takeIf { it >= 0 }?.let { Queue(items, it) }
    }

    /** Songs matching [query], best match first. Each result plays within its album. */
    fun search(query: String, limit: Int = DEFAULT_SEARCH_LIMIT): List<Playable> =
        search.search(query).take(limit).map { Playable(MediaIds.playable(contextOf(it), it.id), it) }

    /** Restores a saved position. Returns null if the saved item no longer exists. */
    fun resume(resumption: Resumption): Queue? {
        val queue = queueFor(resumption.mediaId) ?: return null
        val duration = queue.current.track.durationMs
        // Close to the end, starting over is more useful than playing the last second.
        val position = if (resumption.positionMs >= duration - RESTART_MARGIN_MS) 0 else resumption.positionMs
        return queue.copy(startPositionMs = position.coerceAtLeast(0))
    }

    /** The folder a song is played from when it was not picked from a folder (search results, voice requests). */
    fun contextOf(track: Track): String =
        catalog.albumOf(track.id)?.let { MediaIds.folder(ALBUMS, it.id) } ?: SOUNDSCAPES

    private fun playablesIn(folderId: String): List<Playable>? =
        children(folderId)?.filterIsInstance<Playable>()?.takeIf { it.isNotEmpty() }

    private fun tracksIn(folderId: String): List<Playable>? {
        val tab = folderId.substringBefore('/', missingDelimiterValue = "")
        val name = folderId.substringAfter('/')
        return when (tab) {
            ALBUMS -> catalog.albums.firstOrNull { slug(it.id) == name }
                ?.tracks?.map { Playable(MediaIds.playable(folderId, it.id), it) }
            ARTISTS -> catalog.artists.firstOrNull { slug(it) == name }?.let { artist ->
                catalog.tracksBy(artist).map { Playable(MediaIds.playable(folderId, it.id), it, group = it.album) }
            }
            PLAYLISTS -> catalog.playlists.firstOrNull { slug(it.id) == name }?.let { playlist ->
                catalog.tracksOf(playlist).map { Playable(MediaIds.playable(folderId, it.id), it) }
            }
            else -> null
        }
    }

    private fun albumFolder(album: Album) = Folder(
        id = MediaIds.folder(ALBUMS, album.id),
        title = album.title,
        kind = FolderKind.Album,
        subtitle = "${album.artist} · ${album.year}",
        artwork = album.artwork,
    )

    private fun artistFolder(artist: String): Folder {
        val albums = catalog.albums.filter { it.artist == artist }
        return Folder(
            id = MediaIds.folder(ARTISTS, artist),
            title = artist,
            kind = FolderKind.Artist,
            subtitle = if (albums.size == 1) "1 album" else "${albums.size} albums",
            artwork = albums.first().artwork,
        )
    }

    private fun playlistFolder(playlist: Playlist) = Folder(
        id = MediaIds.folder(PLAYLISTS, playlist.id),
        title = playlist.title,
        kind = FolderKind.Playlist,
        subtitle = playlist.description,
        artwork = playlist.artwork,
    )

    companion object {
        const val DEFAULT_SEARCH_LIMIT = 20
        const val RESTART_MARGIN_MS = 3_000L
    }
}

/** Splits a long list for controllers that load children page by page. */
fun <T> List<T>.page(page: Int, pageSize: Int): List<T> {
    require(page >= 0) { "page must not be negative" }
    require(pageSize > 0) { "pageSize must be positive" }
    // Media3 asks for "everything" as page 0 of size Int.MAX_VALUE, so compute in Long.
    val from = page.toLong() * pageSize
    if (from >= size) return emptyList()
    return subList(from.toInt(), minOf(from + pageSize, size.toLong()).toInt())
}
