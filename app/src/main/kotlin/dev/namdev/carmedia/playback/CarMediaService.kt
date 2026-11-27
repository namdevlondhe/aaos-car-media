package dev.namdev.carmedia.playback

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.annotation.OptIn
import androidx.core.content.edit
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import dev.namdev.carmedia.MainActivity
import dev.namdev.carmedia.core.BrowseTree
import dev.namdev.carmedia.core.Resumption
import dev.namdev.carmedia.core.ResumptionStore
import dev.namdev.carmedia.core.SampleCatalog
import dev.namdev.carmedia.library.CarLibrary
import dev.namdev.carmedia.library.MediaItemFactory

/**
 * The media service the car connects to. On Android Automotive OS the system media center binds to it through the
 * `MediaBrowserService` intent filter, browses the library and drives playback; there is no app UI in the car.
 * Android Auto connects the same way from the phone.
 */
@OptIn(UnstableApi::class)
class CarMediaService : MediaLibraryService() {

    private var session: MediaLibrarySession? = null

    override fun onCreate() {
        super.onCreate()
        val player = ExoPlayer.Builder(this)
            // Media usage + automatic focus handling: the car ducks or pauses this app for navigation prompts
            // and phone calls through audio focus, not through app code.
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
        val store = PrefsResumptionStore(this)
        val library = CarLibrary(BrowseTree(SampleCatalog.catalog), store, MediaItemFactory(artworkAuthority(this)))
        val session = MediaLibrarySession.Builder(this, player, LibraryCallback(library))
            .setSessionActivity(
                PendingIntent.getActivity(
                    this,
                    0,
                    Intent(this, MainActivity::class.java),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                ),
            )
            .build()
        player.addListener(SessionListener(session, store))
        this.session = session
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? = session

    override fun onDestroy() {
        session?.let {
            savePosition(it.player, PrefsResumptionStore(this))
            it.player.release()
            it.release()
        }
        session = null
        super.onDestroy()
    }

    /** Keeps the custom buttons and the resumption point up to date. */
    private class SessionListener(
        private val session: MediaSession,
        private val store: ResumptionStore,
    ) : Player.Listener {
        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) = updateButtons()

        override fun onRepeatModeChanged(repeatMode: Int) = updateButtons()

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            mediaItem?.let { store.save(Resumption(it.mediaId, 0)) }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (!isPlaying) savePosition(session.player, store)
        }

        private fun updateButtons() = session.setMediaButtonPreferences(PlaybackButtons.forPlayer(session.player))
    }

    companion object {
        fun artworkAuthority(context: Context) = "${context.packageName}.artwork"

        private fun savePosition(player: Player, store: ResumptionStore) {
            player.currentMediaItem?.let { store.save(Resumption(it.mediaId, player.currentPosition)) }
        }
    }
}

/** Survives restarts, so "play" after the car wakes up continues where the driver stopped. */
class PrefsResumptionStore(context: Context) : ResumptionStore {
    private val prefs = context.getSharedPreferences("resumption", Context.MODE_PRIVATE)

    override fun load(): Resumption? {
        val mediaId = prefs.getString(KEY_MEDIA_ID, null) ?: return null
        return Resumption(mediaId, prefs.getLong(KEY_POSITION, 0))
    }

    override fun save(resumption: Resumption) = prefs.edit {
        putString(KEY_MEDIA_ID, resumption.mediaId)
        putLong(KEY_POSITION, resumption.positionMs)
    }

    private companion object {
        const val KEY_MEDIA_ID = "media_id"
        const val KEY_POSITION = "position_ms"
    }
}
