package app.quranhub.core.common.image

import coil3.ImageLoader
import coil3.Uri
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.request.Options
import okio.Path.Companion.toOkioPath
import java.io.File
import java.security.MessageDigest

/**
 * Serves page images from the disk cache Glide filled before the app moved to Coil, so pages
 * users downloaded for offline reading still open. Uncached urls fall through to the network.
 */
class GlideCacheFetcher(private val file: File, private val options: Options) : Fetcher {

    override suspend fun fetch(): FetchResult? {
        if (!file.isFile) return null
        return SourceFetchResult(
            source = ImageSource(file.toOkioPath(), options.fileSystem),
            mimeType = null,
            dataSource = DataSource.DISK,
        )
    }

    class Factory(private val glideCacheDir: File) : Fetcher.Factory<Uri> {
        override fun create(data: Uri, options: Options, imageLoader: ImageLoader): Fetcher? {
            if (data.scheme != "http" && data.scheme != "https") return null
            return GlideCacheFetcher(File(glideCacheDir, fileName(data.toString())), options)
        }
    }

    companion object {
        const val DIRECTORY = "image_manager_disk_cache"

        // Glide keys a source image by the SHA-256 of its url; ".0" is its only DiskLruCache value.
        fun fileName(url: String): String =
            MessageDigest.getInstance("SHA-256").digest(url.toByteArray())
                .joinToString("") { "%02x".format(it) } + ".0"
    }
}
