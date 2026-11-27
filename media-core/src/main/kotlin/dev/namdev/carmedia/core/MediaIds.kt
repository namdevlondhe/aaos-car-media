package dev.namdev.carmedia.core

import java.text.Normalizer

/**
 * Media IDs are paths: `albums`, `albums/coastal-drive`, and for a playable item `albums/coastal-drive#sea-wall`.
 *
 * When the driver picks a song, the media center sends back only that item's ID. A playable ID therefore carries
 * the folder it was picked from, and that folder becomes the queue: picking track 2 of an album plays the album
 * from track 2, picking it from a playlist plays the playlist.
 */
object MediaIds {
    const val ROOT = "root"
    const val ALBUMS = "albums"
    const val ARTISTS = "artists"
    const val PLAYLISTS = "playlists"
    const val SOUNDSCAPES = "soundscapes"

    private const val TRACK_SEPARATOR = '#'
    private const val PATH_SEPARATOR = '/'

    fun folder(tab: String, name: String): String = "$tab$PATH_SEPARATOR${slug(name)}"

    fun playable(contextId: String, trackId: String): String = "$contextId$TRACK_SEPARATOR$trackId"

    /** The folder and the track of a playable ID, or null if [mediaId] is a folder. */
    fun splitPlayable(mediaId: String): Pair<String, String>? {
        val at = mediaId.lastIndexOf(TRACK_SEPARATOR)
        if (at <= 0 || at == mediaId.lastIndex) return null
        return mediaId.substring(0, at) to mediaId.substring(at + 1)
    }

    /** The folder that lists [mediaId], or null for the root. */
    fun parentOf(mediaId: String): String? = when {
        mediaId == ROOT -> null
        splitPlayable(mediaId) != null -> splitPlayable(mediaId)?.first
        PATH_SEPARATOR in mediaId -> mediaId.substringBeforeLast(PATH_SEPARATOR)
        else -> ROOT
    }
}

/** URL-safe lower-case form of a name: "Oro & Vance" becomes "oro-vance". */
fun slug(name: String): String = normalize(name).replace(' ', '-')

/** Lower case, accents and punctuation removed, single spaces: the form used to compare names and queries. */
internal fun normalize(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD)
        .replace(COMBINING_MARKS, "")
        .lowercase()
        .replace(NON_ALPHANUMERIC, " ")
        .trim()

private val COMBINING_MARKS = Regex("\\p{M}+")
private val NON_ALPHANUMERIC = Regex("[^a-z0-9]+")
