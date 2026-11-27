package dev.namdev.carmedia.core

/**
 * Demo content. The artists and albums are invented; the audio files are synthesised by `scripts/make_media.py`
 * (no recordings, no licences) and the durations below match them.
 */
object SampleCatalog {

    private fun album(title: String, artist: String, year: Int, genre: String, vararg songs: Pair<String, Int>) =
        Album(
            id = slug(title),
            title = title,
            artist = artist,
            year = year,
            artwork = "album/${slug(title)}",
            tracks = songs.map { (name, seconds) ->
                Track(
                    id = slug(name),
                    title = name,
                    artist = artist,
                    album = title,
                    genre = genre,
                    durationMs = seconds * 1_000L,
                    audio = "audio/${slug(name)}.m4a",
                    artwork = "album/${slug(title)}",
                )
            },
        )

    private fun soundscape(title: String) = Track(
        id = slug(title),
        title = title,
        artist = "Soundscapes",
        album = "Soundscapes",
        genre = "Ambient",
        durationMs = 45_000L,
        audio = "audio/${slug(title)}.m4a",
        artwork = "soundscape/${slug(title)}",
    )

    private val altitude = album("Altitude", "Oro & Vance", 2026, "Indie", "Switchbacks" to 32, "Ridge Line" to 30)
        .let { it.copy(tracks = it.tracks.map { t -> if (t.id == "ridge-line") t.copy(explicit = true) else t }) }

    val catalog = Catalog(
        albums = listOf(
            album(
                "Coastal Drive", "Luma Park", 2025, "Synthwave",
                "Harbour Lights" to 30, "Sea Wall" to 34, "Last Ferry" to 28,
            ),
            album(
                "Night Lanes", "Kestrel", 2024, "Electronic",
                "Overpass" to 32, "Amber Signals" to 30, "Tunnel Echo" to 36,
            ),
            album("Morning Commute", "Luma Park", 2023, "Synthwave", "First Light" to 28, "Green Wave" to 30),
            altitude,
        ),
        playlists = listOf(
            Playlist(
                id = "road-trip",
                title = "Road Trip",
                description = "Upbeat tracks for the open road",
                artwork = "playlist/road-trip",
                trackIds = listOf("harbour-lights", "overpass", "switchbacks", "green-wave", "amber-signals"),
            ),
            Playlist(
                id = "calm-focus",
                title = "Calm Focus",
                description = "Quiet music for heavy traffic",
                artwork = "playlist/calm-focus",
                trackIds = listOf("last-ferry", "first-light", "tunnel-echo", "rain-on-the-roof"),
            ),
        ),
        soundscapes = listOf(
            soundscape("Rain on the Roof"),
            soundscape("Ocean Swell"),
            soundscape("Night Wind"),
            soundscape("Highway Hum"),
        ),
    )
}
