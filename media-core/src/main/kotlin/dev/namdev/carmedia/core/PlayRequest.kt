package dev.namdev.carmedia.core

/**
 * A voice request such as "play Night Lanes": the spoken query plus the structured hints the assistant extracted,
 * which Android delivers as `MediaStore.EXTRA_MEDIA_FOCUS`, `EXTRA_MEDIA_ARTIST`, `EXTRA_MEDIA_ALBUM` and so on.
 */
data class PlayRequest(
    val query: String,
    val focus: Focus = Focus.Unstructured,
    val artist: String? = null,
    val album: String? = null,
    val genre: String? = null,
    val playlist: String? = null,
    val title: String? = null,
) {
    enum class Focus { Unstructured, Artist, Album, Genre, Playlist, Title }
}

/**
 * Turns a [PlayRequest] into a queue. Driving apps must answer voice requests with something playable rather than
 * a list to choose from, so this always picks the most likely match:
 *
 * - "play music" (empty query): resume the last item, or the first playlist
 * - a focused request ("play the album Night Lanes"): that album, artist, playlist, genre or song
 * - a free request ("play kestrel"): an exact playlist, album or artist name, otherwise the best song in its album
 */
class PlayRequestResolver(private val tree: BrowseTree) {

    private val catalog = tree.catalog

    fun resolve(request: PlayRequest, lastPlayed: Resumption? = null): Queue? {
        val query = request.query.trim()
        return when (request.focus) {
            PlayRequest.Focus.Unstructured ->
                if (query.isEmpty()) playSomething(lastPlayed) else unstructured(query)
            PlayRequest.Focus.Artist -> artist(request.artist ?: query)
            PlayRequest.Focus.Album -> album(request.album ?: query)
            PlayRequest.Focus.Playlist -> playlist(request.playlist ?: query)
            PlayRequest.Focus.Genre -> genre(request.genre ?: query)
            PlayRequest.Focus.Title -> song(request.title ?: query)
        }
    }

    private fun playSomething(lastPlayed: Resumption?): Queue? =
        lastPlayed?.let(tree::resume)
            ?: catalog.playlists.firstOrNull()?.let { tree.queueFor(MediaIds.folder(MediaIds.PLAYLISTS, it.id)) }

    private fun unstructured(query: String): Queue? {
        val name = normalize(query)
        return catalog.playlists.firstOrNull { normalize(it.title) == name }?.let(::playlistQueue)
            ?: catalog.albums.firstOrNull { normalize(it.title) == name }?.let(::albumQueue)
            ?: catalog.artists.firstOrNull { normalize(it) == name }?.let(::artistQueue)
            ?: song(query)
    }

    private fun artist(name: String) = catalog.artists.bestMatch(name) { it }?.let(::artistQueue)

    private fun album(name: String) = catalog.albums.bestMatch(name) { it.title }?.let(::albumQueue)

    private fun playlist(name: String) = catalog.playlists.bestMatch(name) { it.title }?.let(::playlistQueue)

    private fun genre(name: String): Queue? {
        val wanted = normalize(name)
        val tracks = catalog.tracks.filter { normalize(it.genre) == wanted }
        if (tracks.isEmpty()) return null
        return Queue(tracks.map { Playable(MediaIds.playable(tree.contextOf(it), it.id), it) })
    }

    private fun song(query: String): Queue? = tree.search(query, limit = 1).firstOrNull()?.let { tree.queueFor(it.id) }

    private fun artistQueue(artist: String) = tree.queueFor(MediaIds.folder(MediaIds.ARTISTS, artist))

    private fun albumQueue(album: Album) = tree.queueFor(MediaIds.folder(MediaIds.ALBUMS, album.id))

    private fun playlistQueue(playlist: Playlist) = tree.queueFor(MediaIds.folder(MediaIds.PLAYLISTS, playlist.id))
}

/** Exact name first, then a name that starts with [name], then one that contains it. */
private fun <T> List<T>.bestMatch(name: String, nameOf: (T) -> String): T? {
    val wanted = normalize(name)
    if (wanted.isEmpty()) return null
    return firstOrNull { normalize(nameOf(it)) == wanted }
        ?: firstOrNull { normalize(nameOf(it)).startsWith(wanted) }
        ?: firstOrNull { wanted in normalize(nameOf(it)) }
}

/** Where playback was: saved while playing, used to resume after a restart and for "play music". */
data class Resumption(val mediaId: String, val positionMs: Long)

interface ResumptionStore {
    fun load(): Resumption?
    fun save(resumption: Resumption)
}

class InMemoryResumptionStore(private var saved: Resumption? = null) : ResumptionStore {
    override fun load(): Resumption? = saved
    override fun save(resumption: Resumption) {
        saved = resumption
    }
}
