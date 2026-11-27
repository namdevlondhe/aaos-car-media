package dev.namdev.carmedia.ui

import android.net.Uri
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.session.MediaConstants
import dev.namdev.carmedia.core.ContentStyle
import dev.namdev.carmedia.library.contentStyleOf
import kotlinx.coroutines.flow.StateFlow

/** One entry on screen, read from a [MediaItem] the same way the car's media center reads it. */
data class BrowseItem(
    val id: String,
    val title: String,
    val subtitle: String?,
    val artworkUri: Uri?,
    val browsable: Boolean,
    val playable: Boolean,
    /** Layout of this folder's browsable children, if the item says. */
    val browsableStyle: ContentStyle?,
    /** Layout of this folder's playable children, if the item says. */
    val playableStyle: ContentStyle?,
    val group: String?,
    val explicit: Boolean,
)

fun MediaItem.toBrowseItem(): BrowseItem {
    val extras = mediaMetadata.extras
    fun style(key: String) = extras?.takeIf { it.containsKey(key) }?.getInt(key)?.let(::contentStyleOf)
    return BrowseItem(
        id = mediaId,
        title = mediaMetadata.title?.toString().orEmpty(),
        subtitle = mediaMetadata.subtitle?.toString(),
        artworkUri = mediaMetadata.artworkUri,
        browsable = mediaMetadata.isBrowsable == true,
        playable = mediaMetadata.isPlayable == true,
        browsableStyle = style(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_BROWSABLE),
        playableStyle = style(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE),
        group = extras?.getString(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_GROUP_TITLE),
        explicit = extras?.getLong(MediaConstants.EXTRAS_KEY_IS_EXPLICIT) ==
            MediaConstants.EXTRAS_VALUE_ATTRIBUTE_PRESENT,
    )
}

enum class RepeatMode { Off, All, One }

data class NowPlaying(
    val mediaId: String,
    val title: String,
    val artist: String,
    val artworkUri: Uri?,
    val isPlaying: Boolean,
    val positionMs: Long,
    val durationMs: Long,
    val shuffle: Boolean,
    val repeat: RepeatMode,
) {
    /** Played fraction, 0 to 1. */
    val progress: Float get() = if (durationMs > 0) positionMs.toFloat() / durationMs else 0f
}

/**
 * What the screen needs from the media library. In the app it is a Media3 `MediaBrowser` connected to
 * [dev.namdev.carmedia.playback.CarMediaService], exactly like the car's media center; tests use the library
 * directly.
 */
interface LibraryClient {
    /** Null until something is loaded. */
    val nowPlaying: StateFlow<NowPlaying?>

    /** The tabs (children of the root) and whether the library supports search. */
    suspend fun tabs(): Pair<List<BrowseItem>, Boolean>

    suspend fun children(parentId: String): List<BrowseItem>

    suspend fun search(query: String): List<BrowseItem>

    fun play(mediaId: String)

    /**
     * A voice-style request: the library picks what to play. [extras] are the assistant's hints
     * (`MediaStore.EXTRA_MEDIA_FOCUS`, `EXTRA_MEDIA_ARTIST`, ...).
     */
    fun playFromSearch(query: String, extras: Bundle? = null)

    fun playPause()

    fun next()

    fun previous()

    fun toggleShuffle()

    fun cycleRepeat()
}
