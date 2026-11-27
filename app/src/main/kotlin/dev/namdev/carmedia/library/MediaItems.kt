package dev.namdev.carmedia.library

import android.net.Uri
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.session.MediaConstants
import dev.namdev.carmedia.core.ContentStyle
import dev.namdev.carmedia.core.Folder
import dev.namdev.carmedia.core.FolderKind
import dev.namdev.carmedia.core.MediaNode
import dev.namdev.carmedia.core.Playable

/**
 * Turns browse-tree nodes into the [MediaItem]s that Android Automotive's media center and Android Auto read.
 * Everything those UIs need to lay out a page travels in the metadata and its extras: browsable or playable,
 * the grid/list content style of a folder's children, group headings and the explicit badge.
 */
class MediaItemFactory(private val artworkAuthority: String) {

    fun browseItem(node: MediaNode): MediaItem = MediaItem.Builder()
        .setMediaId(node.id)
        .setMediaMetadata(metadata(node))
        .build()

    /** A browse item plus the audio URI, for the player's queue. */
    fun playableItem(node: Playable): MediaItem = browseItem(node).buildUpon()
        .setUri(Uri.parse("asset:///${node.track.audio}"))
        .build()

    fun artworkUri(key: String): Uri = Uri.Builder()
        .scheme("content")
        .authority(artworkAuthority)
        .path(key)
        .build()

    private fun metadata(node: MediaNode): MediaMetadata {
        val extras = Bundle()
        node.group?.let { extras.putString(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_GROUP_TITLE, it) }
        val builder = MediaMetadata.Builder()
            .setTitle(node.title)
            .setArtworkUri(node.artwork?.let(::artworkUri))
        when (node) {
            is Folder -> {
                extras.putInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_BROWSABLE, node.browsableStyle.extraValue)
                extras.putInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE, node.playableStyle.extraValue)
                builder.setSubtitle(node.subtitle)
                    .setIsBrowsable(true)
                    // Albums, artists and playlists can be played as a whole: the media center shows a play button.
                    .setIsPlayable(node.kind in PLAYABLE_FOLDERS)
                    .setMediaType(node.kind.mediaType)
            }
            is Playable -> {
                if (node.track.explicit) {
                    extras.putLong(MediaConstants.EXTRAS_KEY_IS_EXPLICIT, MediaConstants.EXTRAS_VALUE_ATTRIBUTE_PRESENT)
                }
                builder.setArtist(node.track.artist)
                    .setSubtitle(node.track.artist)
                    .setAlbumTitle(node.track.album)
                    .setGenre(node.track.genre)
                    .setDurationMs(node.track.durationMs)
                    .setIsBrowsable(false)
                    .setIsPlayable(true)
                    .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
            }
        }
        return builder.setExtras(extras).build()
    }

    private companion object {
        val PLAYABLE_FOLDERS = setOf(FolderKind.Album, FolderKind.Artist, FolderKind.Playlist)
    }
}

/** The value of the content-style extras that both AAOS and Android Auto understand. */
val ContentStyle.extraValue: Int
    get() = when (this) {
        ContentStyle.List -> MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM
        ContentStyle.Grid -> MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM
        ContentStyle.CategoryList -> MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_CATEGORY_LIST_ITEM
        ContentStyle.CategoryGrid -> MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_CATEGORY_GRID_ITEM
    }

fun contentStyleOf(extraValue: Int): ContentStyle? = ContentStyle.entries.firstOrNull { it.extraValue == extraValue }

private val FolderKind.mediaType: Int
    get() = when (this) {
        FolderKind.Root, FolderKind.Tab -> MediaMetadata.MEDIA_TYPE_FOLDER_MIXED
        FolderKind.Album -> MediaMetadata.MEDIA_TYPE_ALBUM
        FolderKind.Artist -> MediaMetadata.MEDIA_TYPE_ARTIST
        FolderKind.Playlist -> MediaMetadata.MEDIA_TYPE_PLAYLIST
    }
