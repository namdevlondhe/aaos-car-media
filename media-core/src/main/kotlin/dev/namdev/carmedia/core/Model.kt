package dev.namdev.carmedia.core

/** A playable audio file. [audio] and [artwork] are keys that the app turns into URIs. */
data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val genre: String,
    val durationMs: Long,
    val audio: String,
    val artwork: String,
    val explicit: Boolean = false,
)

data class Album(
    val id: String,
    val title: String,
    val artist: String,
    val year: Int,
    val artwork: String,
    val tracks: List<Track>,
)

data class Playlist(
    val id: String,
    val title: String,
    val description: String,
    val artwork: String,
    val trackIds: List<String>,
)

/** Everything the app can play. Checked on creation, so the browse tree never meets a dangling reference. */
class Catalog(
    val albums: List<Album>,
    val playlists: List<Playlist>,
    val soundscapes: List<Track>,
) {
    val tracks: List<Track> = albums.flatMap { it.tracks } + soundscapes
    val artists: List<String> = albums.map { it.artist }.distinct()

    private val trackById = tracks.associateBy { it.id }
    private val albumByTrackId = albums.flatMap { album -> album.tracks.map { it.id to album } }.toMap()

    init {
        require(trackById.size == tracks.size) { "Track IDs must be unique" }
        require(albums.map { slug(it.id) }.distinct().size == albums.size) { "Album IDs must be unique" }
        playlists.forEach { playlist ->
            playlist.trackIds.forEach {
                require(it in trackById) { "Playlist ${playlist.id} refers to unknown track $it" }
            }
        }
    }

    fun track(id: String): Track? = trackById[id]

    /** The album a track belongs to, or null for a soundscape. */
    fun albumOf(trackId: String): Album? = albumByTrackId[trackId]

    fun tracksOf(playlist: Playlist): List<Track> = playlist.trackIds.map(trackById::getValue)

    fun tracksBy(artist: String): List<Track> = albums.filter { it.artist == artist }.flatMap { it.tracks }
}

/**
 * How the media center lays out a folder's children: the content-style hints of Android Automotive OS and
 * Android Auto. The category styles show small icons instead of artwork.
 */
enum class ContentStyle { List, Grid, CategoryList, CategoryGrid }

enum class FolderKind { Root, Tab, Album, Artist, Playlist }

/** One entry of the browse tree, as the media center shows it. */
sealed interface MediaNode {
    val id: String
    val title: String
    val subtitle: String?
    val artwork: String?

    /** Heading the media center groups this item under. Items of one group must be next to each other. */
    val group: String?
}

data class Folder(
    override val id: String,
    override val title: String,
    val kind: FolderKind,
    override val subtitle: String? = null,
    override val artwork: String? = null,
    override val group: String? = null,
    /** Layout for the browsable children of this folder. */
    val browsableStyle: ContentStyle = ContentStyle.Grid,
    /** Layout for the playable children of this folder. */
    val playableStyle: ContentStyle = ContentStyle.List,
) : MediaNode

data class Playable(
    override val id: String,
    val track: Track,
    override val group: String? = null,
) : MediaNode {
    override val title: String get() = track.title
    override val subtitle: String get() = track.artist
    override val artwork: String get() = track.artwork
}

/** What the player should load: the items, where to start, and from which position. */
data class Queue(
    val items: List<Playable>,
    val startIndex: Int = 0,
    val startPositionMs: Long = 0,
) {
    init {
        require(items.isNotEmpty()) { "A queue needs at least one item" }
        require(startIndex in items.indices) { "startIndex $startIndex is outside the queue" }
        require(startPositionMs >= 0) { "startPositionMs must not be negative" }
    }

    val current: Playable get() = items[startIndex]
}
