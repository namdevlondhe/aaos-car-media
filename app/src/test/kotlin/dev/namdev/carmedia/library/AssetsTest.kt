package dev.namdev.carmedia.library

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import dev.namdev.carmedia.ARTWORK_AUTHORITY
import dev.namdev.carmedia.core.BrowseTree
import dev.namdev.carmedia.core.Folder
import dev.namdev.carmedia.core.MediaNode
import dev.namdev.carmedia.core.SampleCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.FileNotFoundException
import java.nio.ByteBuffer

/** The catalog and the generated media files (scripts/make_media.py) must agree. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AssetsTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val catalog = SampleCatalog.catalog

    @Test
    fun `every song has an audio file as long as the catalog says`() {
        catalog.tracks.forEach { track ->
            val bytes = context.assets.open(track.audio).use { it.readBytes() }
            val seconds = mp4DurationSeconds(bytes)
            assertEquals("${track.id} duration", track.durationMs / 1_000.0, seconds, 0.25)
        }
    }

    @Test
    fun `every artwork key resolves to a PNG through the content provider`() {
        val tree = BrowseTree(catalog)
        fun walk(node: MediaNode): List<MediaNode> =
            listOf(node) + (if (node is Folder) tree.children(node.id).orEmpty().flatMap(::walk) else emptyList())
        val keys = walk(tree.root).mapNotNull { it.artwork }.toSet()
        assertTrue(keys.size >= 10)
        keys.forEach { key ->
            val uri = Uri.parse("content://$ARTWORK_AUTHORITY/$key")
            val header = context.contentResolver.openInputStream(uri)!!.use { it.readNBytes(8) }
            val signature = header.take(4).map { it.toInt() and 0xFF }
            assertEquals("$key is a PNG", listOf(0x89, 'P'.code, 'N'.code, 'G'.code), signature)
        }
    }

    @Test(expected = FileNotFoundException::class)
    fun `the provider serves nothing outside the artwork folder`() {
        context.contentResolver.openInputStream(Uri.parse("content://$ARTWORK_AUTHORITY/../audio/sea-wall"))
    }

    /** Reads the movie duration from the MP4 `mvhd` box. */
    private fun mp4DurationSeconds(bytes: ByteArray): Double {
        val at = String(bytes, Charsets.ISO_8859_1).indexOf("mvhd")
        check(at > 0) { "no mvhd box" }
        val box = ByteBuffer.wrap(bytes, at + 4, bytes.size - at - 4)
        val version = box.get().toInt()
        box.position(box.position() + 3) // flags
        return if (version == 1) {
            box.position(box.position() + 16)
            val timescale = box.int
            box.long.toDouble() / timescale
        } else {
            box.position(box.position() + 8)
            val timescale = box.int
            (box.int.toLong() and 0xFFFFFFFFL).toDouble() / timescale
        }
    }
}
