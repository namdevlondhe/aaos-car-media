package dev.namdev.carmedia

import android.app.SearchManager
import android.content.Intent
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import dev.namdev.carmedia.ui.ArtworkLoader
import dev.namdev.carmedia.ui.LocalArtworkLoader
import dev.namdev.carmedia.ui.Media3LibraryClient
import dev.namdev.carmedia.ui.MediaCenterScreen
import dev.namdev.hmi.theme.HmiTheme
import dev.namdev.hmi.theme.HmiThemeMode
import kotlinx.coroutines.launch

/**
 * The in-app browser for phones, tablets and development. In a car the system media center is the UI; this
 * activity connects to the same service in the same way, so it is a faithful preview of what the car shows.
 *
 * It also accepts `MEDIA_PLAY_FROM_SEARCH`, which makes voice requests testable from adb.
 */
class MainActivity : ComponentActivity() {

    private var client by mutableStateOf<Media3LibraryClient?>(null)
    private var pendingRequest: Pair<String, Bundle?>? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingRequest = playRequestOf(intent)
        val artwork = ArtworkLoader(contentResolver)
        setContent {
            HmiTheme(mode = HmiThemeMode.Night) {
                CompositionLocalProvider(LocalArtworkLoader provides remember { artwork }) {
                    val connected = client
                    if (connected == null) {
                        Box(Modifier.fillMaxSize().background(HmiTheme.colors.background), Alignment.Center) {
                            Text("Connecting to the media service…", style = HmiTheme.typography.body)
                        }
                    } else {
                        LaunchedEffect(connected) { playPendingRequest() }
                        MediaCenterScreen(connected, Modifier.safeDrawingPadding())
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        lifecycleScope.launch { client = Media3LibraryClient.connect(this@MainActivity, lifecycleScope) }
    }

    override fun onStop() {
        client?.release()
        client = null
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        pendingRequest = playRequestOf(intent)
        playPendingRequest()
    }

    private fun playPendingRequest() {
        val (query, extras) = pendingRequest ?: return
        client?.let {
            it.playFromSearch(query, extras)
            pendingRequest = null
        }
    }

    /** The query and the assistant's hints (focus, artist, album …) of a play-from-search intent. */
    private fun playRequestOf(intent: Intent?): Pair<String, Bundle?>? =
        if (intent?.action == MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH) {
            intent.getStringExtra(SearchManager.QUERY).orEmpty() to intent.extras
        } else {
            null
        }
}
