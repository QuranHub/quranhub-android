package app.quranhub.core.data.download

import androidx.work.WorkInfo
import androidx.work.workDataOf
import app.cash.turbine.test
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.UUID

class TranslationDownloadTest {

    private fun work(state: WorkInfo.State, percent: Int? = null) = WorkInfo(
        UUID.randomUUID(), state, setOf("worker class", workName("en.sahih")),
        progress = workDataOf("percent" to percent),
    )

    @Test
    fun `running work names its book and percentage`() {
        assertEquals(
            TranslationDownload("en.sahih", percent = 40, failed = false),
            work(WorkInfo.State.RUNNING, percent = 40).toTranslationDownload(online = true),
        )
    }

    @Test
    fun `work about to start is a download of unknown progress`() {
        assertEquals(
            TranslationDownload("en.sahih", TranslationDownload.UNKNOWN_PERCENT, failed = false),
            work(WorkInfo.State.ENQUEUED).toTranslationDownload(online = true),
        )
    }

    @Test
    fun `work that waits without a connection says so`() {
        assertEquals(true, work(WorkInfo.State.ENQUEUED).toTranslationDownload(online = false)?.waiting)
    }

    @Test
    fun `running work isn't waiting when the connection was just lost`() {
        assertEquals(false, work(WorkInfo.State.RUNNING).toTranslationDownload(online = false)?.waiting)
    }

    @Test
    fun `a download follows the connection while its work stays the same`() = runTest {
        val online = MutableStateFlow(true)

        translationDownloads(flowOf(listOf(work(WorkInfo.State.ENQUEUED))), online).test {
            assertEquals(false, awaitItem().single().waiting)
            online.value = false
            assertEquals(true, awaitItem().single().waiting)
            online.value = true
            assertEquals(false, awaitItem().single().waiting)
            cancel()
        }
    }

    @Test
    fun `failed work is a failed download`() {
        assertEquals(true, work(WorkInfo.State.FAILED).toTranslationDownload(online = true)?.failed)
    }

    @Test
    fun `stored and cancelled books are no downloads`() {
        assertNull(work(WorkInfo.State.SUCCEEDED).toTranslationDownload(online = true))
        assertNull(work(WorkInfo.State.CANCELLED).toTranslationDownload(online = true))
    }
}
