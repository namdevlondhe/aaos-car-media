package dev.namdev.carmedia.core

/**
 * Search for the media center's search screen. Every word of the query must match a word of the title, artist,
 * album or genre, ignoring case and accents ("cafe" finds "Café"). A hit in the title ranks above one in the
 * artist, then the album, then the genre; a whole word ranks above the start of a word.
 */
class TrackSearch(private val tracks: List<Track>) {

    private val indexed = tracks.map { track ->
        track to listOf(
            Field(words(track.title), TITLE_WEIGHT),
            Field(words(track.artist), ARTIST_WEIGHT),
            Field(words(track.album), ALBUM_WEIGHT),
            Field(words(track.genre), GENRE_WEIGHT),
        )
    }

    fun search(query: String): List<Track> {
        val terms = words(query)
        if (terms.isEmpty()) return emptyList()
        return indexed
            .mapNotNull { (track, fields) -> score(fields, terms)?.let { track to it } }
            .sortedByDescending { it.second } // stable: equal scores keep catalog order
            .map { it.first }
    }

    private fun score(fields: List<Field>, terms: List<String>): Int? {
        var total = 0
        for (term in terms) {
            val best = fields.maxOf { it.score(term) }
            if (best == 0) return null
            total += best
        }
        return total
    }

    private class Field(val words: List<String>, val weight: Int) {
        fun score(term: String): Int = when {
            words.any { it == term } -> WHOLE_WORD * weight
            words.any { it.startsWith(term) } -> PREFIX * weight
            else -> 0
        }
    }

    private companion object {
        const val TITLE_WEIGHT = 4
        const val ARTIST_WEIGHT = 3
        const val ALBUM_WEIGHT = 2
        const val GENRE_WEIGHT = 1
        const val WHOLE_WORD = 2
        const val PREFIX = 1

        fun words(text: String): List<String> = normalize(text).split(' ').filter { it.isNotEmpty() }
    }
}
