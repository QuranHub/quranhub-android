package app.quranhub.core.data.download

import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.asResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import okio.ForwardingSource
import okio.buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.TimeUnit
import kotlin.time.Duration.Companion.seconds

class OkHttpFileDownloaderTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val file by lazy { File(folder.root, "audio/001001.mp3") }
    private val content = "x".repeat(100_000)
    private val progress = mutableListOf<Int>()

    private suspend fun download(body: ResponseBody, code: Int = 200) {
        val server = Interceptor { chain ->
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(code).message("").body(body).build()
        }
        OkHttpFileDownloader(OkHttpClient.Builder().addInterceptor(server).build())
            .download("https://example.com/001001.mp3", file) { progress += it }
    }

    /** [content] whose reads call [onRead] with the number of bytes read before. */
    private fun body(size: Long = content.length.toLong(), onRead: (Long) -> Unit): ResponseBody {
        val source = object : ForwardingSource(Buffer().writeUtf8(content)) {
            var read = 0L
            override fun read(sink: Buffer, byteCount: Long): Long {
                onRead(read)
                return super.read(sink, byteCount).also { read += it }
            }
        }
        return source.buffer().asResponseBody(contentType = null, contentLength = size)
    }

    private fun filesLeft() = file.parentFile!!.list().orEmpty().toList()

    @Test
    fun `the file holds what the server sent`() = runTest {
        download(content.toResponseBody())

        assertEquals(content, file.readText())
        assertEquals(listOf(file.name), filesLeft())
    }

    @Test
    fun `progress goes up to 100 and names each percentage once`() = runTest {
        download(content.toResponseBody())

        assertEquals(progress.distinct().sorted(), progress)
        assertEquals(100, progress.last())
    }

    @Test
    fun `an unknown size reports no progress`() = runTest {
        download(body(size = -1) {})

        assertEquals(content, file.readText())
        assertEquals(emptyList<Int>(), progress)
    }

    @Test
    fun `the file isn't there until it is complete`() = runTest {
        download(body { assertFalse(file.exists()) })
    }

    @Test
    fun `an error from the server fails and leaves no file`() {
        assertThrows(IOException::class.java) { runTest { download("Not found".toResponseBody(), code = 404) } }

        assertEquals(emptyList<String>(), filesLeft())
    }

    @Test
    fun `a connection that breaks fails and leaves no file`() {
        val broken = body { read -> if (read > 50_000) throw IOException("connection reset") }

        assertThrows(IOException::class.java) { runTest { download(broken) } }

        assertEquals(emptyList<String>(), filesLeft())
    }

    @Test
    fun `cancelling ends a download that waits for the server and leaves no file`() = runTest(timeout = 5.seconds) {
        ServerSocket(0, 1, InetAddress.getLoopbackAddress()).use { server ->
            val patient = OkHttpClient.Builder().readTimeout(0, TimeUnit.SECONDS).build()
            val job = launch {
                OkHttpFileDownloader(patient).download("http://127.0.0.1:${server.localPort}/001001.mp3", file) { progress += it }
            }
            testScheduler.runCurrent()
            server.accept().use { connection ->
                connection.getOutputStream().write("HTTP/1.1 200 OK\r\nContent-Length: 100\r\n\r\n12345".toByteArray())

                job.cancelAndJoin()
            }

            assertEquals(emptyList<String>(), filesLeft())
        }
    }
}
