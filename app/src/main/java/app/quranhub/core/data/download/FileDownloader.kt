package app.quranhub.core.data.download

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import okio.buffer
import okio.sink
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

fun interface FileDownloader {
    /**
     * Downloads [url] to [file], which exists only once it is complete.
     *
     * @param onProgress gets each new percentage, from a background thread; never when the size is unknown.
     */
    suspend fun download(url: String, file: File, onProgress: (Int) -> Unit)
}

/** Use a new one for each attempt: after a lost connection, OkHttp would first try the dead one again. */
class OkHttpFileDownloader(private val client: OkHttpClient = slowNetworkClient()) : FileDownloader {

    override suspend fun download(url: String, file: File, onProgress: (Int) -> Unit) = withContext(Dispatchers.IO) {
        val call = client.newCall(Request.Builder().url(url).build())
        suspendCancellableCoroutine { continuation ->
            // Interrupting the thread wouldn't end a read that waits for the server.
            continuation.invokeOnCancellation { call.cancel() }
            continuation.resumeWith(runCatching { save(call, file, onProgress) })
        }
    }

    private fun save(call: Call, file: File, onProgress: (Int) -> Unit) {
        file.parentFile?.mkdirs()
        val part = File("${file.path}.part")
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) throw IOException("HTTP ${response.code} for ${call.request().url}")
                val size = response.body.contentLength()
                var percent = 0
                part.sink().buffer().use { sink ->
                    val source = response.body.source()
                    var written = 0L
                    while (true) {
                        val read = source.read(sink.buffer, BUFFER_BYTES)
                        if (read == -1L) break
                        sink.emitCompleteSegments()
                        written += read
                        if (size > 0 && (written * 100 / size).toInt() != percent) {
                            percent = (written * 100 / size).toInt()
                            onProgress(percent)
                        }
                    }
                }
            }
            if (!part.renameTo(file)) throw IOException("Can't move the download to $file")
        } finally {
            part.delete()
        }
    }

    private companion object {
        const val BUFFER_BYTES = 8 * 1024L

        fun slowNetworkClient() = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }
}
