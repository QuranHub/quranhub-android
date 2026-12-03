package app.quranhub.core.data.util

import app.quranhub.core.data.Constants.Recitation.HAFS_ID
import app.quranhub.core.data.Constants.Recitation.WARSH_ID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/** Every supported reciter maps to its own GitHub repo in the download URL. */
@RunWith(Parameterized::class)
class QuranAudioDownloadUtilsSupportedReciterTest(
    private val recitationId: Int,
    private val sheikhId: String,
    private val expectedRepo: String
) {

    @Test
    fun `download url path points at the reciter's repo and the aya file`() {
        assertEquals(
            "/$expectedRepo/verses/002255.mp3",
            QuranAudioDownloadUtils.getDownloadUrlPath(recitationId, sheikhId, sura = 2, aya = 255)
        )
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "recitation {0}, sheikh {1} -> {2}")
        fun reciters(): List<Array<Any>> = listOf(
            arrayOf(HAFS_ID, "husary", "quran-audio-hafs-husary"),
            arrayOf(HAFS_ID, "sudais", "quran-audio-hafs-sudais"),
            arrayOf(HAFS_ID, "alafasy", "quran-audio-hafs-alafasy"),
            arrayOf(HAFS_ID, "almuaiqly", "quran-audio-hafs-almuaiqly"),
            arrayOf(WARSH_ID, "yassin_aljazaery", "quran-audio-warsh-aljazaery"),
            arrayOf(WARSH_ID, "ibrahim_aldosary", "quran-audio-warsh-ibrahim-aldosary")
        )
    }
}

class QuranAudioDownloadUtilsTest {

    @Test
    fun `download url path is null when the sura has more than three digits`() {
        assertNull(QuranAudioDownloadUtils.getDownloadUrlPath(HAFS_ID, "husary", 1000, 1))
    }

    @Test
    fun `download url path is null when the aya has more than three digits`() {
        assertNull(QuranAudioDownloadUtils.getDownloadUrlPath(HAFS_ID, "husary", 1, 1000))
    }

    @Test
    fun `download url path is null for invalid aya even when the sheikh is unknown`() {
        assertNull(QuranAudioDownloadUtils.getDownloadUrlPath(HAFS_ID, "nobody", 1, 1000))
    }

    /*
     * KNOWN ISSUE (#406): the three tests below are characterization tests, not desired behavior.
     * `getDownloadUrlPath` documents `null` for incorrect args, but for an unknown sheikh, an
     * unknown recitation id, or a sheikh paired with the wrong recitation it returns a path with
     * an EMPTY repo segment ("//verses/001001.mp3"), which would build a malformed download URL.
     * When #406 is fixed, flip all three to `assertNull`.
     */

    @Test
    fun `KNOWN ISSUE a sheikh paired with the wrong recitation yields an empty repo segment`() {
        assertEquals(
            "//verses/001001.mp3",
            QuranAudioDownloadUtils.getDownloadUrlPath(HAFS_ID, "ibrahim_aldosary", 1, 1)
        )
    }

    @Test
    fun `KNOWN ISSUE unknown sheikh yields a path with an empty repo segment instead of null`() {
        assertEquals(
            "//verses/001001.mp3",
            QuranAudioDownloadUtils.getDownloadUrlPath(HAFS_ID, "nobody", 1, 1)
        )
    }

    @Test
    fun `KNOWN ISSUE unknown recitation id yields a path with an empty repo segment instead of null`() {
        assertEquals(
            "//verses/001001.mp3",
            QuranAudioDownloadUtils.getDownloadUrlPath(99, "husary", 1, 1)
        )
    }
}
