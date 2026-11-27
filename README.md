# AAOS Car Media: a Media3 audio app for Android Automotive OS and Android Auto

![CI](https://github.com/namdevlondhe/aaos-car-media/actions/workflows/ci.yml/badge.svg)
![AAOS](https://img.shields.io/badge/Android%20Automotive-OS-3DDC84?logo=android&logoColor=white)
![Android Auto](https://img.shields.io/badge/Android%20Auto-media%20app-3DDC84?logo=android&logoColor=white)
![Media3](https://img.shields.io/badge/Media3-1.5-4285F4)
![Kotlin](https://img.shields.io/badge/Kotlin-2.0-7F52FF?logo=kotlin&logoColor=white)
![License](https://img.shields.io/badge/license-MIT-blue)

A car media app the way Android Automotive OS expects one: **no screens of its own in the car**. The app is a
Media3 `MediaLibraryService`. The car's **system media center** connects to it, browses the library, shows the
tabs, grids and lists the app asks for, and drives playback. **Android Auto** connects to the same service from the phone.

![Demo: browsing, playing, custom actions, search and a voice-style request](docs/demo.gif)

*The in-app browser, rendered by the tests on the JVM. It lays pages out only from what the media items say
(browsable/playable, content style, group, explicit), the same contract the car's media center follows.*

- **Browse tree with car layout hints.** Four tabs (the most Android Auto shows), grid or list per folder via
  content-style extras, group headings ("Coastal Drive", "Morning Commute" on an artist page), explicit badges.
  Albums, artists and playlists are browsable *and* playable, so the car shows a play button for them.
- **Picked song → sensible queue.** The car sends back only the picked item's ID. IDs carry the folder they were
  listed in (`albums/coastal-drive#sea-wall`), so picking track 2 plays the album from track 2 and picking it in a
  playlist plays the playlist.
- **Voice: "play Night Lanes".** Play-from-search requests, with the assistant's `MediaStore.EXTRA_MEDIA_*` hints
  (artist, album, genre, playlist, title), always resolve to something playable, never to a list. "Play music"
  resumes the last song.
- **Search** across titles, artists, albums and genres, ignoring case and accents.
- **Custom actions.** Shuffle and repeat as session commands with icons that follow the state; the car shows them
  next to the transport controls.
- **Resumption.** The position is saved while playing and restored after a restart (`onPlaybackResumption`).
- **Artwork through a content provider**, because the media center runs in another process and cannot read app
  assets. Audio focus is left to ExoPlayer, so navigation prompts and calls duck or pause the music.
- **No licensed content.** The music and soundscapes are synthesised and the artwork is drawn by
  [`scripts/make_media.py`](scripts/make_media.py); the artists and albums are invented.

## Architecture

```mermaid
flowchart LR
    subgraph Car["In the car (system UI)"]
        MC["AAOS media center<br/>Android Auto"]
    end
    subgraph Phone["On a phone / tablet / emulator"]
        UI["In-app browser<br/>MediaCenterScreen"]
    end
    subgraph App["app"]
        Svc["CarMediaService<br/>MediaLibraryService + ExoPlayer"]
        Cb["LibraryCallback<br/>root · children · search ·<br/>setMediaItems · resumption · commands"]
        Lib["CarLibrary + MediaItemFactory<br/>layout hints → MediaItem extras"]
        Art["ArtworkProvider<br/>content:// artwork"]
    end
    subgraph Core["media-core (pure Kotlin)"]
        Tree["BrowseTree<br/>tabs · folders · queues"]
        Voice["PlayRequestResolver<br/>voice requests"]
        Search["TrackSearch"]
    end
    MC -- "MediaBrowserService<br/>(legacy binder)" --> Svc
    UI -- "Media3 MediaBrowser" --> Svc
    Svc --> Cb --> Lib --> Tree
    Lib --> Voice --> Tree
    Tree --> Search
    MC -. artwork URIs .-> Art
    UI -. artwork URIs .-> Art
```

### What the car reads from each item

| The app sets | The media center shows |
|---|---|
| `isBrowsable` / `isPlayable` | a folder, a song, or a folder with a play button |
| `CONTENT_STYLE_BROWSABLE` / `_PLAYABLE` on a folder | its children as a grid or a list (Albums: grid, Artists: list) |
| `CONTENT_STYLE_GROUP_TITLE` on items | headings between groups of items |
| `IS_EXPLICIT` | the explicit badge |
| `SEARCH_SUPPORTED` in the root hints | the search button |
| `artworkUri` as `content://` | artwork, loaded across processes |
| custom layout of `CommandButton`s | shuffle and repeat next to the transport controls |

### Browse tree

```text
root
├── Albums        grid  → album (list, play all) → songs
├── Artists       list  → artist (songs grouped by album, play all)
├── Playlists     list  → playlist (list, play all) → songs
└── Soundscapes   grid of playable items
```

## Run it

Requires JDK 17 and the Android SDK (platform 35). Optionally regenerate the media with
`python3 scripts/make_media.py` (needs ffmpeg and Pillow); the generated files are committed.

```bash
./gradlew :app:installDebug
```

- **Android Automotive OS emulator:** open the system **Media** app and pick
  *Car Media* as the source. The car's own UI browses and plays the library.
- **Phone or tablet:** open *Car Media* for the in-app browser. For **Android Auto**, run the
  [Desktop Head Unit](https://developer.android.com/training/cars/testing/dhu) with the phone connected.
- **Voice requests from adb.** The activity forwards the query and the hints to the session as a play-from-search
  request, which ends in the same `onSetMediaItems` code as a voice request from the car:

```bash
adb shell am start -a android.media.action.MEDIA_PLAY_FROM_SEARCH --es query "night lanes"
adb shell am start -a android.media.action.MEDIA_PLAY_FROM_SEARCH --es query "luma park" \
    --es android.intent.extra.focus vnd.android.cursor.item/artist
adb shell am start -a android.media.action.MEDIA_PLAY_FROM_SEARCH --es query ""   # "play music": resume
```

## Tests

```bash
./gradlew detekt :media-core:test testDebugUnitTest
./gradlew :app:recordRoborazziDebug && python3 scripts/make_demo_gif.py   # re-render docs/demo.gif
```

46 tests, all on the JVM:

- **media-core (20):** tabs, IDs that carry their folder, queues from a picked song or a whole folder, group
  order, resumption near the end of a song, paging (including Media3's "page 0 of `Int.MAX_VALUE`"), search
  ranking, voice requests with and without the assistant's hints
- **CarLibrary (9):** the extras the car reads (content styles, group titles, explicit, root hints), artwork
  URIs, browse items without audio URIs and queue items with them, `MediaStore` extras → request
- **SessionTest (5):** a real `MediaLibrarySession` and `MediaBrowser` connected in-process: browsing, search
  notifications, a picked song loading its album into ExoPlayer, a voice request, shuffle/repeat commands
- **AssetsTest (3):** every song's audio exists with the duration the catalog states (read from the MP4
  header), every artwork key loads through the content provider, and the provider refuses paths outside it
- **UI (9):** tabs from the root, album → queue, group headings, explicit badge, search and play-from-search,
  transport and custom buttons, list limits while driving, artwork following the song, the scripted demo

## Project layout

```text
media-core/   BrowseTree, MediaIds, TrackSearch, PlayRequestResolver, Resumption, SampleCatalog
app/          playback/  CarMediaService, LibraryCallback, PlaybackButtons, PrefsResumptionStore
              library/   CarLibrary, MediaItemFactory, ArtworkProvider
              ui/        MediaCenterScreen, NowPlayingBar, Media3LibraryClient, Artwork
              assets/    generated audio (AAC) and artwork (PNG)
scripts/      make_media.py, make_demo_gif.py
```

The in-app browser uses [aaos-hmi-components](https://github.com/namdevlondhe/aaos-hmi-components) for its theme,
focus rings and driving restrictions.

## License

[MIT](LICENSE) © Namdev Londhe
