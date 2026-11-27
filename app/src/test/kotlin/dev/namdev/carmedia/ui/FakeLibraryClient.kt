package dev.namdev.carmedia.ui

import android.os.Bundle
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import dev.namdev.carmedia.library.CarLibrary
import dev.namdev.carmedia.playback.PlaybackButtons
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * The real [CarLibrary] and media-item mapping without the binder and the player: browse pages and queues are
 * exactly what the service returns, playback is simulated so tests control time.
 */
class FakeLibraryClient(private val library: CarLibrary) : LibraryClient {

    private val state = MutableStateFlow<NowPlaying?>(null)
    override val nowPlaying: StateFlow<NowPlaying?> = state
    private var queue: List<MediaItem> = emptyList()
    private var index = 0

    override suspend fun tabs(): Pair<List<BrowseItem>, Boolean> =
        children(library.root().mediaId) to library.rootExtras().getBoolean(CarLibrary.EXTRA_SEARCH_SUPPORTED)

    override suspend fun children(parentId: String): List<BrowseItem> =
        library.children(parentId, 0, Int.MAX_VALUE).orEmpty().map { it.toBrowseItem() }

    override suspend fun search(query: String): List<BrowseItem> =
        library.search(query, 0, Int.MAX_VALUE).map { it.toBrowseItem() }

    override fun play(mediaId: String) = load(MediaItem.Builder().setMediaId(mediaId).build())

    override fun playFromSearch(query: String, extras: Bundle?) = load(
        MediaItem.Builder()
            .setRequestMetadata(MediaItem.RequestMetadata.Builder().setSearchQuery(query).setExtras(extras).build())
            .build(),
    )

    override fun playPause() = update { it.copy(isPlaying = !it.isPlaying) }

    override fun next() {
        if (index < queue.lastIndex) show(index + 1, 0)
    }

    override fun previous() = show((index - 1).coerceAtLeast(0), 0)

    override fun toggleShuffle() = update { it.copy(shuffle = !it.shuffle) }

    override fun cycleRepeat() = update {
        val mode = when (it.repeat) {
            RepeatMode.Off -> Player.REPEAT_MODE_OFF
            RepeatMode.All -> Player.REPEAT_MODE_ALL
            RepeatMode.One -> Player.REPEAT_MODE_ONE
        }
        it.copy(
            repeat = when (PlaybackButtons.nextRepeatMode(mode)) {
                Player.REPEAT_MODE_ALL -> RepeatMode.All
                Player.REPEAT_MODE_ONE -> RepeatMode.One
                else -> RepeatMode.Off
            },
        )
    }

    /** Moves playback forward by [ms]. */
    fun advance(ms: Long) = update { it.copy(positionMs = (it.positionMs + ms).coerceAtMost(it.durationMs)) }

    val queueTitles: List<String> get() = queue.map { it.mediaMetadata.title.toString() }

    private fun load(request: MediaItem) {
        val resolved = library.resolve(listOf(request), 0, C.TIME_UNSET) ?: return
        queue = resolved.mediaItems
        show(resolved.startIndex, resolved.startPositionMs)
    }

    private fun show(newIndex: Int, positionMs: Long) {
        index = newIndex
        val item = queue[index]
        val previous = state.value
        state.value = NowPlaying(
            mediaId = item.mediaId,
            title = item.mediaMetadata.title.toString(),
            artist = item.mediaMetadata.artist.toString(),
            artworkUri = item.mediaMetadata.artworkUri,
            isPlaying = true,
            positionMs = positionMs,
            durationMs = item.mediaMetadata.durationMs ?: 0,
            shuffle = previous?.shuffle ?: false,
            repeat = previous?.repeat ?: RepeatMode.Off,
        )
    }

    private fun update(change: (NowPlaying) -> NowPlaying) {
        state.value = state.value?.let(change)
    }
}
