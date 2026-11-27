package dev.namdev.carmedia.ui

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.test.core.app.ApplicationProvider
import dev.namdev.carmedia.ARTWORK_AUTHORITY
import dev.namdev.carmedia.testLibrary
import dev.namdev.hmi.theme.HmiTheme
import dev.namdev.hmi.theme.HmiThemeMode
import dev.namdev.hmi.ux.ProvideUxRestrictions
import dev.namdev.hmi.ux.UxRestrictions
import android.net.Uri
import java.io.File

/** A landscape car display. */
const val CAR_QUALIFIERS = "w1280dp-h720dp-land-mdpi"

/** Shows the screen with all artwork decoded up front, so every frame is complete. */
fun ComposeContentTestRule.showMediaCenter(
    client: FakeLibraryClient = FakeLibraryClient(testLibrary()),
    restrictions: UxRestrictions = UxRestrictions.Unrestricted,
): FakeLibraryClient {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val loader = ArtworkLoader(context.contentResolver)
    val artwork = File("src/main/assets/artwork").walk().filter { it.isFile }.map {
        val key = it.relativeTo(File("src/main/assets/artwork")).path.removeSuffix(".png")
        Uri.parse("content://$ARTWORK_AUTHORITY/$key")
    }
    loader.preload(artwork.toList())
    setContent {
        HmiTheme(mode = HmiThemeMode.Night) {
            ProvideUxRestrictions(restrictions) {
                CompositionLocalProvider(LocalArtworkLoader provides loader) {
                    MediaCenterScreen(client)
                }
            }
        }
    }
    waitForIdle()
    return client
}
