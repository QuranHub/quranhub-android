package app.quranhub.core.data.download

import app.quranhub.core.data.download.QuranAudioDownloader.Result
import app.quranhub.core.data.download.QuranAudioDownloader.Result.COMPLETE
import app.quranhub.core.data.download.QuranAudioDownloader.Result.GOT_NOTHING
import app.quranhub.core.data.download.QuranAudioDownloader.Result.GOT_SOME
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RetryDownloadTest {

    /** The seconds at which the attempts started. */
    private val attempts = mutableListOf<Long>()

    /** Retries until [results] run out, after which every attempt gets nothing. */
    private suspend fun TestScope.retry(vararg results: Result, isOnline: () -> Boolean = { true }) = retryDownload(isOnline) {
        attempts += currentTime / 1000
        results.getOrElse(attempts.lastIndex) { GOT_NOTHING }
    }

    @Test
    fun `a complete download isn't tried again`() = runTest {
        val ended = retry(COMPLETE)

        assertEquals(DownloadEnd.COMPLETE to listOf(0L), ended to attempts)
    }

    @Test
    fun `it goes on for as long as each attempt gets something`() = runTest {
        retry(*Array(20) { GOT_SOME }, COMPLETE)

        assertEquals(List(21) { it * 10L }, attempts)
    }

    @Test
    fun `it gives up after six attempts in a row that got nothing, waiting longer each time`() = runTest {
        val ended = retry()

        assertEquals(DownloadEnd.GAVE_UP to listOf(0L, 10L, 30L, 60L, 100L, 150L), ended to attempts)
    }

    @Test
    fun `an attempt that got something starts the count over`() = runTest {
        retry(GOT_NOTHING, GOT_NOTHING, GOT_NOTHING, GOT_NOTHING, GOT_NOTHING, GOT_SOME)

        assertEquals(6 + 6, attempts.size)
    }

    @Test
    fun `without a network it stops at once, to go on later`() = runTest {
        val ended = retry(GOT_SOME, GOT_SOME, isOnline = { attempts.size < 2 })

        assertEquals(DownloadEnd.OFFLINE to 2, ended to attempts.size)
    }

    @Test
    fun `a download that completes just before the network goes is done`() = runTest {
        assertEquals(DownloadEnd.COMPLETE, retry(COMPLETE, isOnline = { false }))
    }

    @Test
    fun `an unexpected error counts as an attempt that got nothing`() = runTest {
        var attempts = 0

        retryDownload(isOnline = { true }) { if (++attempts == 1) error("disk is full") else COMPLETE }

        assertEquals(2, attempts)
    }

    @Test
    fun `a cancelled download isn't tried again`() = runTest {
        var attempts = 0

        val end = runCatching {
            retryDownload(isOnline = { true }) {
                attempts++
                throw CancellationException()
            }
        }

        assertEquals(1 to true, attempts to (end.exceptionOrNull() is CancellationException))
    }

    @Test
    fun `a translation is tried again until its retries are used up`() {
        assertTrue(canRetry(retries = 1, maxRetries = 2, online = true))
        assertFalse(canRetry(retries = 2, maxRetries = 2, online = true))
    }

    @Test
    fun `without a network a translation is always tried again`() {
        assertTrue(canRetry(retries = 9, maxRetries = 2, online = false))
    }
}
