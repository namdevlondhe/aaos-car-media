package dev.namdev.carmedia.ui

import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaBrowser
import androidx.media3.session.SessionToken
import dev.namdev.carmedia.library.CarLibrary
import dev.namdev.carmedia.playback.CarMediaService
import dev.namdev.carmedia.playback.PlaybackButtons
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** [LibraryClient] over a Media3 [MediaBrowser]: the same API the AAOS media center and Android Auto use. */
class Media3LibraryClient private constructor(
    private val browser: MediaBrowser,
    private val scope: CoroutineScope,
) : LibraryClient {

    private val state = MutableStateFlow<NowPlaying?>(null)
    override val nowPlaying: StateFlow<NowPlaying?> = state
    private var ticker: Job? = null

    init {
        browser.addListener(object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) = publish()
        })
        publish()
    }

    override suspend fun tabs(): Pair<List<BrowseItem>, Boolean> {
        val root = browser.getLibraryRoot(null).await()
        val rootId = root.value?.mediaId ?: return emptyList<BrowseItem>() to false
        val searchSupported = root.params?.extras?.getBoolean(CarLibrary.EXTRA_SEARCH_SUPPORTED) == true
        return children(rootId) to searchSupported
    }

    override suspend fun children(parentId: String): List<BrowseItem> =
        browser.getChildren(parentId, 0, Int.MAX_VALUE, null).await().value.orEmpty().map { it.toBrowseItem() }

    override suspend fun search(query: String): List<BrowseItem> {
        browser.search(query, null).await()
        return browser.getSearchResult(query, 0, Int.MAX_VALUE, null).await().value.orEmpty().map { it.toBrowseItem() }
    }

    override fun play(mediaId: String) = start(MediaItem.Builder().setMediaId(mediaId).build())

    override fun playFromSearch(query: String, extras: Bundle?) = start(
        MediaItem.Builder()
            .setRequestMetadata(MediaItem.RequestMetadata.Builder().setSearchQuery(query).setExtras(extras).build())
            .build(),
    )

    override fun playPause() = if (browser.isPlaying) browser.pause() else browser.play()

    override fun next() = browser.seekToNextMediaItem()

    override fun previous() = browser.seekToPrevious()

    override fun toggleShuffle() {
        browser.sendCustomCommand(PlaybackButtons.SHUFFLE, Bundle.EMPTY)
    }

    override fun cycleRepeat() {
        browser.sendCustomCommand(PlaybackButtons.REPEAT, Bundle.EMPTY)
    }

    fun release() {
        ticker?.cancel()
        browser.release()
    }

    private fun start(item: MediaItem) {
        browser.setMediaItem(item)
        browser.prepare()
        browser.play()
    }

    private fun publish() {
        val item = browser.currentMediaItem
        state.value = item?.let {
            NowPlaying(
                mediaId = it.mediaId,
                title = it.mediaMetadata.title?.toString().orEmpty(),
                artist = it.mediaMetadata.artist?.toString().orEmpty(),
                artworkUri = it.mediaMetadata.artworkUri,
                isPlaying = browser.isPlaying,
                positionMs = browser.currentPosition,
                durationMs = browser.duration.coerceAtLeast(0),
                shuffle = browser.shuffleModeEnabled,
                repeat = when (browser.repeatMode) {
                    Player.REPEAT_MODE_ALL -> RepeatMode.All
                    Player.REPEAT_MODE_ONE -> RepeatMode.One
                    else -> RepeatMode.Off
                },
            )
        }
        // The position only changes through events when seeking; poll it while playing.
        if (browser.isPlaying && ticker?.isActive != true) {
            ticker = scope.launch {
                while (isActive && browser.isPlaying) {
                    delay(POSITION_POLL_MS)
                    publish()
                }
            }
        }
    }

    companion object {
        private const val POSITION_POLL_MS = 500L

        suspend fun connect(context: Context, scope: CoroutineScope): Media3LibraryClient {
            val token = SessionToken(context, ComponentName(context, CarMediaService::class.java))
            return Media3LibraryClient(MediaBrowser.Builder(context, token).buildAsync().await(), scope)
        }
    }
}
