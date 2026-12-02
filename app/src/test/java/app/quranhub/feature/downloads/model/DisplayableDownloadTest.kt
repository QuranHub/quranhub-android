package app.quranhub.feature.downloads.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DisplayableDownloadTest {

    @Test
    fun `a download created with only a name is downloadable and not deletable`() {
        val download = DisplayableDownload("Hafs")

        assertEquals("Hafs", download.name)
        assertNull(download.downloadedAmount)
        assertTrue(download.isDownloadable)
        assertFalse(download.isDeletable)
    }

    @Test
    fun `the full constructor keeps all values`() {
        val download = DisplayableDownload("Hafs", "3 suras", downloadable = false, deletable = true)

        assertEquals("3 suras", download.downloadedAmount)
        assertFalse(download.isDownloadable)
        assertTrue(download.isDeletable)
    }
}
