package dev.namdev.carmedia.library

import android.os.Bundle
import android.provider.MediaStore
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.session.MediaConstants
import androidx.media3.session.MediaSession.MediaItemsWithStartPosition
import dev.namdev.carmedia.core.BrowseTree
import dev.namdev.carmedia.core.Playable
import dev.namdev.carmedia.core.PlayRequest
import dev.namdev.carmedia.core.PlayRequestResolver
import dev.namdev.carmedia.core.Queue
import dev.namdev.carmedia.core.ResumptionStore
import dev.namdev.carmedia.core.page

/**
 * The media library as Media3 sees it: browse pages, search results and the items the player loads. The session
 * callback only adapts this class to futures, so everything here can be tested without binding a service.
 */
class CarLibrary(
    private val tree: BrowseTree,
    private val resumption: ResumptionStore,
    private val items: MediaItemFactory,
) {
    private val requests = PlayRequestResolver(tree)

    /** The root item, plus the extras a legacy browser (the AAOS media center) reads from the root hints. */
    fun root(): MediaItem = items.browseItem(tree.root)

    fun rootExtras(): Bundle = Bundle().apply {
        putBoolean(EXTRA_SEARCH_SUPPORTED, true)
        putInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_BROWSABLE, tree.root.browsableStyle.extraValue)
        putInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE, tree.root.playableStyle.extraValue)
    }

    fun item(mediaId: String): MediaItem? = tree.node(mediaId)?.let(items::browseItem)

    fun children(parentId: String, page: Int, pageSize: Int): List<MediaItem>? =
        tree.children(parentId)?.page(page, pageSize)?.map(items::browseItem)

    fun search(query: String, page: Int, pageSize: Int): List<MediaItem> =
        tree.search(query).page(page, pageSize).map(items::browseItem)

    fun searchCount(query: String): Int = tree.search(query).size

    /**
     * What to load when a controller sets items:
     * - a voice request ("play Night Lanes") arrives as one item with a search query and is resolved to a queue
     * - one picked item expands to its folder, so the queue continues after the picked song
     * - a list of IDs (a restored queue) is loaded as it is, without the IDs that no longer exist
     *
     * Returns null when nothing matches, which the session reports to the controller as an error.
     */
    fun resolve(requested: List<MediaItem>, startIndex: Int, startPositionMs: Long): MediaItemsWithStartPosition? {
        val single = requested.singleOrNull()
        val query = single?.requestMetadata?.searchQuery
        return when {
            query != null -> requests.resolve(playRequest(query, single.requestMetadata.extras), resumption.load())
                ?.let(::toItems)
            single != null -> tree.queueFor(single.mediaId)?.let { queue ->
                toItems(queue.copy(startPositionMs = startPositionMs.orZero()))
            }
            else -> {
                val found = requested.mapNotNull { tree.node(it.mediaId) as? Playable }
                if (found.isEmpty()) {
                    null
                } else {
                    val index = startIndex.takeIf { it in found.indices } ?: 0
                    toItems(Queue(found, index, startPositionMs.orZero()))
                }
            }
        }
    }

    /** Items added to an existing queue: each one as it is, with its audio URI. */
    fun playableItems(requested: List<MediaItem>): List<MediaItem> =
        requested.mapNotNull { tree.node(it.mediaId) as? Playable }.map(items::playableItem)

    /** The queue to restore when the system resumes playback, for example the play key after a restart. */
    fun resumptionQueue(): MediaItemsWithStartPosition? = resumption.load()?.let(tree::resume)?.let(::toItems)

    private fun toItems(queue: Queue) = MediaItemsWithStartPosition(
        queue.items.map(items::playableItem),
        queue.startIndex,
        queue.startPositionMs,
    )

    private fun Long.orZero() = if (this == C.TIME_UNSET || this < 0) 0 else this

    companion object {
        /** Root hint that turns on the search button in the AAOS media center and Android Auto. */
        const val EXTRA_SEARCH_SUPPORTED = "android.media.browse.SEARCH_SUPPORTED"

        /** Maps the extras of a play-from-search request (`MediaStore.EXTRA_MEDIA_*`) to a [PlayRequest]. */
        fun playRequest(query: String, extras: Bundle?): PlayRequest {
            val focus = when (extras?.getString(MediaStore.EXTRA_MEDIA_FOCUS)) {
                MediaStore.Audio.Artists.ENTRY_CONTENT_TYPE -> PlayRequest.Focus.Artist
                MediaStore.Audio.Albums.ENTRY_CONTENT_TYPE -> PlayRequest.Focus.Album
                MediaStore.Audio.Genres.ENTRY_CONTENT_TYPE -> PlayRequest.Focus.Genre
                MediaStore.Audio.Playlists.ENTRY_CONTENT_TYPE -> PlayRequest.Focus.Playlist
                MediaStore.Audio.Media.ENTRY_CONTENT_TYPE -> PlayRequest.Focus.Title
                else -> PlayRequest.Focus.Unstructured
            }
            return PlayRequest(
                query = query,
                focus = focus,
                artist = extras?.getString(MediaStore.EXTRA_MEDIA_ARTIST),
                album = extras?.getString(MediaStore.EXTRA_MEDIA_ALBUM),
                genre = extras?.getString(MediaStore.EXTRA_MEDIA_GENRE),
                playlist = extras?.getString(MediaStore.EXTRA_MEDIA_PLAYLIST),
                title = extras?.getString(MediaStore.EXTRA_MEDIA_TITLE),
            )
        }
    }
}
