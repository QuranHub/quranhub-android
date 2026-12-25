package app.quranhub.core.data.download

import androidx.work.WorkInfo
import androidx.work.workDataOf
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
            work(WorkInfo.State.RUNNING, percent = 40).toTranslationDownload(),
        )
    }

    @Test
    fun `waiting work is a download of unknown progress`() {
        assertEquals(
            TranslationDownload("en.sahih", TranslationDownload.UNKNOWN_PERCENT, failed = false),
            work(WorkInfo.State.ENQUEUED).toTranslationDownload(),
        )
    }

    @Test
    fun `failed work is a failed download`() {
        assertEquals(true, work(WorkInfo.State.FAILED).toTranslationDownload()?.failed)
    }

    @Test
    fun `stored and cancelled books are no downloads`() {
        assertNull(work(WorkInfo.State.SUCCEEDED).toTranslationDownload())
        assertNull(work(WorkInfo.State.CANCELLED).toTranslationDownload())
    }
}
