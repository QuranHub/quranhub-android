package app.quranhub.feature.downloads

import app.quranhub.feature.downloads.DownloadsNavState.Companion.TAB_AUDIO
import app.quranhub.feature.downloads.DownloadsNavState.Companion.TAB_QURAN_IMAGES
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadsNavStateTest {

    private val audio = DownloadsNavState().selectTab(TAB_AUDIO)

    @Test
    fun `opening reciters keeps the edit mode`() {
        val state = audio.toggleEdit().open(AudioScreen.Reciters(0))

        assertTrue(state.editable)
    }

    @Test
    fun `opening suras leaves edit mode and going back restores it`() {
        val reciters = audio.toggleEdit().open(AudioScreen.Reciters(0))

        val suras = reciters.open(AudioScreen.Suras(0, "r"))

        assertFalse(suras.editable)
        assertTrue(suras.back().editable)
    }

    @Test
    fun `selecting the audio tab again starts over at a fresh recitations list`() {
        val deep = audio.toggleEdit().open(AudioScreen.Reciters(0))

        val state = deep.selectTab(TAB_QURAN_IMAGES).selectTab(TAB_AUDIO)

        assertEquals(listOf<AudioScreen>(AudioScreen.Recitations), state.audioStack.map { it.screen })
        assertFalse(state.editable)
        assertNotEquals(audio.currentAudio.id, state.currentAudio.id)
    }

    @Test
    fun `reselecting the current tab changes nothing`() {
        val deep = audio.open(AudioScreen.Reciters(0))

        assertEquals(deep, deep.selectTab(TAB_AUDIO))
    }

    @Test
    fun `the images tab is never in edit mode and has no back stack`() {
        val state = audio.toggleEdit().open(AudioScreen.Reciters(0)).selectTab(TAB_QURAN_IMAGES)

        assertFalse(state.editable)
        assertFalse(state.canGoBack)
    }

    @Test
    fun `every visit gets its own id`() {
        val state = audio.open(AudioScreen.Reciters(0)).back().open(AudioScreen.Reciters(0))

        assertEquals(2, state.audioStack.map { it.id }.distinct().size)
        assertNotEquals(audio.open(AudioScreen.Reciters(0)).currentAudio.id, state.currentAudio.id)
    }
}
