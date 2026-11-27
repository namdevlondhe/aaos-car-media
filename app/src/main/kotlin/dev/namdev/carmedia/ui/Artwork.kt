package dev.namdev.carmedia.ui

import android.content.ContentResolver
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import dev.namdev.hmi.theme.HmiTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Loads artwork through the same content URIs the media center uses, so the in-app browser also proves that the
 * provider works. Decoded images are cached; [preload] fills the cache up front (used by the screenshot tests).
 */
class ArtworkLoader(private val resolver: ContentResolver) {
    private val cache = LruCache<Uri, ImageBitmap>(CACHE_SIZE)

    fun cached(uri: Uri): ImageBitmap? = cache.get(uri)

    suspend fun load(uri: Uri): ImageBitmap? = cached(uri) ?: withContext(Dispatchers.IO) { decode(uri) }

    fun preload(uris: Collection<Uri>) = uris.forEach { decode(it) }

    private fun decode(uri: Uri): ImageBitmap? = runCatching {
        resolver.openInputStream(uri)?.use(BitmapFactory::decodeStream)?.asImageBitmap()
    }.getOrNull()?.also { cache.put(uri, it) }

    private companion object {
        const val CACHE_SIZE = 32
    }
}

/** Tags each image with its URI, so tests can check which artwork is on screen. */
internal const val ARTWORK_TAG_PREFIX = "artwork:"

val LocalArtworkLoader = staticCompositionLocalOf<ArtworkLoader?> { null }

@Composable
fun Artwork(uri: Uri?, modifier: Modifier = Modifier) {
    val loader = LocalArtworkLoader.current
    val cached = remember(uri, loader) { uri?.let { loader?.cached(it) } }
    // produceState keeps its last value when the keys change, so remember which URI the image belongs to:
    // otherwise a new song would briefly (or, if loading fails, permanently) show the previous artwork.
    val loaded by produceState<Pair<Uri?, ImageBitmap?>>(uri to cached, uri, loader) {
        value = uri to (cached ?: uri?.let { loader?.load(it) })
    }
    val shape = RoundedCornerShape(12.dp)
    val current = if (loaded.first == uri) loaded.second ?: cached else cached
    if (current == null) {
        Box(modifier.clip(shape).background(HmiTheme.colors.surfaceRaised))
    } else {
        Image(
            current,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier.clip(shape).testTag(ARTWORK_TAG_PREFIX + uri),
        )
    }
}
