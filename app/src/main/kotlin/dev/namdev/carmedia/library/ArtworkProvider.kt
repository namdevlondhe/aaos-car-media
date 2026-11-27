package dev.namdev.carmedia.library

import android.content.ContentProvider
import android.content.ContentValues
import android.content.res.AssetFileDescriptor
import android.database.Cursor
import android.net.Uri
import java.io.FileNotFoundException

/**
 * Serves the artwork as `content://<package>.artwork/album/coastal-drive`.
 *
 * The media center runs in another process and cannot open this app's resources or assets, so Android Automotive
 * and Android Auto ask for artwork as content URIs. The provider is read-only and only serves the bundled PNGs.
 */
class ArtworkProvider : ContentProvider() {

    override fun onCreate(): Boolean = true

    override fun openAssetFile(uri: Uri, mode: String): AssetFileDescriptor {
        if (mode != "r") throw FileNotFoundException("Artwork is read-only")
        val key = uri.path.orEmpty().trimStart('/')
        if (!KEY.matches(key)) throw FileNotFoundException("No artwork for $uri")
        val assets = context?.assets ?: throw FileNotFoundException("Not attached")
        return assets.openFd("artwork/$key.png")
    }

    override fun getType(uri: Uri): String = "image/png"

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0

    private companion object {
        /** `folder/name` in lower case: no `..`, no absolute paths, nothing outside the artwork folder. */
        val KEY = Regex("[a-z]+/[a-z0-9-]+")
    }
}
