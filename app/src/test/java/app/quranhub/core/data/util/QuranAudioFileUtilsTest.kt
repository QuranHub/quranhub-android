package app.quranhub.core.data.util

import android.content.Context
import app.quranhub.core.data.Constants
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File

/*
 * The audio root is the hidden directory ".quran_audio". Its relative path is persisted in the
 * `quran_audio` table, so these tests pin the literal value on purpose: renaming it would orphan
 * every downloaded file.
 */
class QuranAudioFileUtilsTest {

    // region getFileName

    @Test
    fun `getFileName zero pads sura and aya to three digits`() {
        assertEquals("001001.mp3", QuranAudioFileUtils.getFileName(sura = 1, aya = 1))
    }

    @Test
    fun `getFileName pads only the missing digits`() {
        assertEquals("114006.mp3", QuranAudioFileUtils.getFileName(sura = 114, aya = 6))
    }

    @Test
    fun `getFileName keeps a three digit aya as is`() {
        assertEquals("002286.mp3", QuranAudioFileUtils.getFileName(sura = 2, aya = 286))
    }

    @Test
    fun `getFileName keeps three digit sura and aya as is`() {
        assertEquals("999999.mp3", QuranAudioFileUtils.getFileName(sura = 999, aya = 999))
    }

    /**
     * KNOWN ISSUE (characterization test, not desired behavior): a negative number is not
     * rejected. Its minus sign counts as a digit, so `-1` is "padded" to `0-1` and the result is
     * a malformed file name instead of `null`. Callers pass one-based numbers, so this is not
     * reachable from the UI today. If input validation is added, flip this to `assertNull`.
     */
    @Test
    fun `KNOWN ISSUE getFileName does not reject a negative sura`() {
        assertEquals("0-1001.mp3", QuranAudioFileUtils.getFileName(sura = -1, aya = 1))
    }

    @Test
    fun `getFileName returns null when sura has more than three digits`() {
        assertNull(QuranAudioFileUtils.getFileName(sura = 1000, aya = 1))
    }

    @Test
    fun `getFileName returns null when aya has more than three digits`() {
        assertNull(QuranAudioFileUtils.getFileName(sura = 1, aya = 1000))
    }

    // endregion

    // region getLocalRelativeDirPath

    @Test
    fun `relative dir path for hafs is the hafs audio directory`() {
        assertEquals(
            "/.quran_audio/hafs/",
            QuranAudioFileUtils.getLocalRelativeDirPath(Constants.Recitation.HAFS_ID)
        )
    }

    @Test
    fun `relative dir path for warsh is the warsh audio directory`() {
        assertEquals(
            "/.quran_audio/warsh/",
            QuranAudioFileUtils.getLocalRelativeDirPath(Constants.Recitation.WARSH_ID)
        )
    }

    @Test
    fun `relative dir path for an unknown recitation id is null`() {
        assertNull(QuranAudioFileUtils.getLocalRelativeDirPath(UNKNOWN_RECITATION_ID))
    }

    @Test
    fun `relative dir path with sheikh appends the sheikh directory to hafs with a trailing separator`() {
        assertEquals(
            "/.quran_audio/hafs/husary/",
            QuranAudioFileUtils.getLocalRelativeDirPath(Constants.Recitation.HAFS_ID, "husary")
        )
    }

    @Test
    fun `relative dir path with sheikh appends the sheikh directory to warsh with a trailing separator`() {
        assertEquals(
            "/.quran_audio/warsh/ibrahim_aldosary/",
            QuranAudioFileUtils.getLocalRelativeDirPath(
                Constants.Recitation.WARSH_ID,
                "ibrahim_aldosary"
            )
        )
    }

    @Test
    fun `relative dir path with sheikh is null for a null sheikh id`() {
        assertNull(QuranAudioFileUtils.getLocalRelativeDirPath(Constants.Recitation.HAFS_ID, null))
    }

    @Test
    fun `relative dir path with sheikh is null for an empty sheikh id`() {
        assertNull(QuranAudioFileUtils.getLocalRelativeDirPath(Constants.Recitation.HAFS_ID, ""))
    }

    @Test
    fun `relative dir path with sheikh is null for an unknown recitation id`() {
        assertNull(QuranAudioFileUtils.getLocalRelativeDirPath(UNKNOWN_RECITATION_ID, "husary"))
    }

    // endregion

    // region resolve

    @Test
    fun resolve_returnsNull_whenExternalStorageUnavailable() {
        assertNull(QuranAudioFileUtils.resolve(null, "/.quran_audio/hafs/x/001001.mp3"))
    }

    @Test
    fun resolve_returnsNull_whenRelativePathNull() {
        assertNull(QuranAudioFileUtils.resolve(File("/base"), null))
    }

    @Test
    fun resolve_joinsBaseAndRelativePath() {
        assertEquals(
            "/base/.quran_audio/hafs/",
            QuranAudioFileUtils.resolve(File("/base"), "/.quran_audio/hafs/")
        )
    }

    // endregion

    // region getAbsolutePath / getLocalDirPath

    @Test
    fun `absolute path is the external files dir followed by the relative path`() {
        val context = contextWithExternalFilesDir(File("/storage/emulated/0/files"))

        assertEquals(
            "/storage/emulated/0/files/.quran_audio/hafs/",
            QuranAudioFileUtils.getAbsolutePath(context, "/.quran_audio/hafs/")
        )
    }

    @Test
    fun `absolute path is null when external storage is not mounted`() {
        val context = contextWithExternalFilesDir(null)

        assertNull(QuranAudioFileUtils.getAbsolutePath(context, "/.quran_audio/hafs/"))
    }

    @Test
    fun `local dir path for a sheikh is the external files dir plus the sheikh directory`() {
        val context = contextWithExternalFilesDir(File("/storage/emulated/0/files"))

        assertEquals(
            "/storage/emulated/0/files/.quran_audio/hafs/alafasy/",
            QuranAudioFileUtils.getLocalDirPath(context, Constants.Recitation.HAFS_ID, "alafasy")
        )
    }

    @Test
    fun `local dir path for a recitation is the external files dir plus the recitation directory`() {
        val context = contextWithExternalFilesDir(File("/storage/emulated/0/files"))

        assertEquals(
            "/storage/emulated/0/files/.quran_audio/warsh/",
            QuranAudioFileUtils.getLocalDirPath(context, Constants.Recitation.WARSH_ID)
        )
    }

    @Test
    fun `local dir path for a sheikh is null for an unknown recitation even when storage is available`() {
        val context = contextWithExternalFilesDir(File("/storage/emulated/0/files"))

        assertNull(QuranAudioFileUtils.getLocalDirPath(context, UNKNOWN_RECITATION_ID, "husary"))
    }

    @Test
    fun `local dir path for a recitation is null for an unknown recitation even when storage is available`() {
        val context = contextWithExternalFilesDir(File("/storage/emulated/0/files"))

        assertNull(QuranAudioFileUtils.getLocalDirPath(context, UNKNOWN_RECITATION_ID))
    }

    @Test
    fun `local dir path for a recitation is null when external storage is not mounted`() {
        val context = contextWithExternalFilesDir(null)

        assertNull(QuranAudioFileUtils.getLocalDirPath(context, Constants.Recitation.HAFS_ID))
    }

    @Test
    fun `local dir path for a sheikh is null when external storage is not mounted`() {
        val context = contextWithExternalFilesDir(null)

        assertNull(
            QuranAudioFileUtils.getLocalDirPath(context, Constants.Recitation.HAFS_ID, "husary")
        )
    }

    // endregion

    private fun contextWithExternalFilesDir(dir: File?): Context =
        mockk { every { getExternalFilesDir(null) } returns dir }

    private companion object {
        const val UNKNOWN_RECITATION_ID = 99
    }
}
