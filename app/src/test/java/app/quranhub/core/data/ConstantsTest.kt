package app.quranhub.core.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ConstantsTest {

    @Test
    fun `language names line up index by index with language codes`() {
        assertEquals(Constants.Language.CODES.size, Constants.Language.NAMES_STR_IDS.size)
    }

    @Test
    fun `language flags line up index by index with language codes`() {
        assertEquals(Constants.Language.CODES.size, Constants.Language.FLAGS_DRAWABLE_IDS.size)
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
