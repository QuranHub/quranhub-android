package app.quranhub.core.data

import app.quranhub.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ConstantsTest {

    @Test
    fun `language names list has the same size as the language codes list`() {
        assertEquals(Constants.Language.CODES.size, Constants.Language.NAMES_STR_IDS.size)
    }

    @Test
    fun `language flags list has the same size as the language codes list`() {
        assertEquals(Constants.Language.CODES.size, Constants.Language.FLAGS_DRAWABLE_IDS.size)
    }

    @Test
    fun `english is at the same index in codes, names and flags`() {
        val i = Constants.Language.CODES.indexOf(Constants.Language.ENGLISH_CODE)

        assertEquals(R.string.english_language, Constants.Language.NAMES_STR_IDS[i])
        assertEquals(R.drawable.flag_en, Constants.Language.FLAGS_DRAWABLE_IDS[i])
    }

    @Test
    fun `arabic is at the same index in codes, names and flags`() {
        val i = Constants.Language.CODES.indexOf(Constants.Language.ARABIC_CODE)

        assertEquals(R.string.arabic_language, Constants.Language.NAMES_STR_IDS[i])
        assertEquals(R.drawable.flag_ar, Constants.Language.FLAGS_DRAWABLE_IDS[i])
    }

    @Test
    fun `urdu is at the same index in codes, names and flags`() {
        val i = Constants.Language.CODES.indexOf(Constants.Language.URDU_CODE)

        assertEquals(R.string.urdu_language, Constants.Language.NAMES_STR_IDS[i])
        assertEquals(R.drawable.flag_ur, Constants.Language.FLAGS_DRAWABLE_IDS[i])
    }

    @Test
    fun `default app language is one of the supported language codes`() {
        assertTrue(Constants.Language.DEFAULT_APP_LANGUAGE in Constants.Language.CODES)
    }

    @Test
    fun `recitation names are indexed by recitation id`() {
        // Each recitation ID is used as an index into NAMES_STR_IDS, so the highest ID must fit.
        assertEquals(
            maxOf(Constants.Recitation.HAFS_ID, Constants.Recitation.WARSH_ID) + 1,
            Constants.Recitation.NAMES_STR_IDS.size
        )
    }

    @Test
    fun `keyForRecitation maps hafs id to the hafs key`() {
        assertEquals("hafs", Constants.Recitation.keyForRecitation(Constants.Recitation.HAFS_ID))
    }

    @Test
    fun `keyForRecitation maps warsh id to the warsh key`() {
        assertEquals("warsh", Constants.Recitation.keyForRecitation(Constants.Recitation.WARSH_ID))
    }

    @Test
    fun `keyForRecitation throws for an unknown recitation id`() {
        assertThrows(IllegalStateException::class.java) {
            Constants.Recitation.keyForRecitation(99)
        }
    }
}
