package app.quranhub.feature.mushaf.audio_manager

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import app.quranhub.core.common.flowholder.AudioPlaybackState
import app.quranhub.core.data.local.entity.Aya
import app.quranhub.core.data.model.SuraVersesNumber
import app.quranhub.feature.mushaf.model.AyaRepeatForm
import app.quranhub.feature.mushaf.viewmodel.FakeMus7fInteractor
import app.quranhub.feature.mushaf.viewmodel.FakeQuranPageInteractor
import app.quranhub.feature.mushaf.viewmodel.MushafViewModel
import app.quranhub.feature.mushaf.viewmodel.QuranPageViewModel
import app.quranhub.feature.mushaf.viewmodel.QuranPageViewModel.QuranPageEvent
import app.quranhub.testutil.InMemoryPreferencesApplication
import app.quranhub.testutil.MainDispatcherRule
import app.quranhub.testutil.fakeApplication
import io.mockk.every
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReaderAudioTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(StandardTestDispatcher())

    private val preferences = InMemoryPreferencesApplication()
    private val application = fakeApplication().also { app ->
        every { app.getSharedPreferences(any(), any()) } answers {
            preferences.getSharedPreferences(firstArg(), secondArg())
        }
    }
    private val mushafInteractor = FakeMus7fInteractor()
    private val pageInteractor = FakeQuranPageInteractor()
    private val player = FakePlayer()
    private val settings = FakeSettings()
    private val recorder = FakeRecorder()
    private val prompt = FakePrompt()

    private lateinit var mushaf: MushafViewModel
    private lateinit var pages: QuranPageViewModel

    private fun aya(id: Int, page: Int = 5) = Aya(
        id = id, sura = 1, suraAya = id, text = "text $id", pureText = "pure $id", page = page,
        amount = 0.0, juz = 1, x = 0, y = 0, xw = 0, yw = 0, tafseer = ""
    )

    @Before
    fun resetSharedRepeat() = SharedRepeatModel.reset()

    /**
     * A shown reader on page 5 holding ayas 1 to 3, with the aya at index [selected] chosen if any,
     * opened on [openingAyaId].
     */
    private fun TestScope.createAudio(
        selected: Int? = null,
        openingAyaId: Int? = null,
        fromNotification: Boolean = false,
    ): ReaderAudio {
        pageInteractor.pageAyas[5] = listOf(aya(1), aya(2), aya(3))
        mushafInteractor.suraVersesNumbers = arrayListOf(SuraVersesNumber(1, 7))
        mushaf = MushafViewModel(application, mushafInteractor, SavedStateHandle(mapOf(MushafViewModel.ARG_INIT_PAGE to 5)))
        pages = QuranPageViewModel(application, pageInteractor, SavedStateHandle())
        pages.loadPage(5)
        runCurrent()
        if (selected != null) pages.onLongPress(page = 5, index = selected, menuY = 0)
        val audio = ReaderAudio(mushaf, pages, player, settings, recorder, prompt)
        audio.start(openingAyaId, fromNotification)
        return audio
    }

    private fun QuranPageViewModel.showPage(page: Int) {
        onReaderPage(page, settled = true)
        onPageImageLoaded(page, loaded = true)
    }

    // region play and pause

    @Test
    fun `play while playing pauses the audio`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = createAudio(selected = 1)
        mushaf.setAudioPlaying(true)

        audio.playOrPause()

        assertEquals(listOf("pause"), player.commands)
    }

    @Test
    fun `play while playing marks the audio paused`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = createAudio(selected = 1)
        mushaf.setAudioPlaying(true)

        audio.playOrPause()

        assertFalse(mushaf.uiState.value.audioPopup.playing)
    }

    @Test
    fun `play with no selected aya plays the page's first aya`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = createAudio()

        pages.events.test {
            audio.playOrPause()
            pages.showPage(5)

            assertEquals(QuranPageEvent.PlayAya(aya(1)), awaitItem())
        }
    }

    @Test
    fun `play resumes the selected aya's prepared audio`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = createAudio(selected = 1)
        pages.setAudioPrepared(true)

        audio.playOrPause()

        assertEquals(listOf("resume"), player.commands)
    }

    @Test
    fun `play starts the selected aya's audio when none is prepared`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = createAudio(selected = 1)

        audio.playOrPause()

        assertEquals(listOf("play 2"), player.commands)
    }

    @Test
    fun `play marks the audio playing`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = createAudio(selected = 1)

        audio.playOrPause()

        assertTrue(mushaf.uiState.value.audioPopup.playing)
    }

    @Test
    fun `nothing reaches the service after the reader left`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = createAudio(selected = 1)
        audio.stop(changingConfigurations = false)

        audio.playOrPause()

        assertEquals(emptyList<String>(), player.commands)
    }

    // endregion

    // region skip and stop

    @Test
    fun `skipping forward plays the next aya`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = createAudio(selected = 1)

        audio.skip(forward = true)

        assertEquals(listOf("skip to 3 forward"), player.commands)
    }

    @Test
    fun `skipping back plays the previous aya`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = createAudio(selected = 1)

        audio.skip(forward = false)

        assertEquals(listOf("skip to 1 back"), player.commands)
    }

    @Test
    fun `skipping past the page's last aya turns the page`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = createAudio(selected = 2)

        audio.skip(forward = true)

        assertEquals(6, mushaf.uiState.value.page)
    }

    @Test
    fun `skipping with no selected aya does nothing`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = createAudio()

        audio.skip(forward = true)

        assertEquals(emptyList<String>(), player.commands)
    }

    @Test
    fun `stopping stops the service`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = createAudio(selected = 1)

        audio.stopAudio()

        assertEquals(listOf("stop"), player.commands)
    }

    @Test
    fun `stopping closes the audio popup`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = createAudio(selected = 1)
        audio.listen()

        audio.stopAudio()

        assertFalse(mushaf.uiState.value.audioPopup.open)
    }

    // endregion

    // region playback states

    @Test
    fun `a playing state marks the audio prepared`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = createAudio(selected = 1)

        audio.onAudioStateChanged(AudioPlaybackState.PLAYING)

        assertTrue(pages.uiState.value.audioPrepared)
    }

    @Test
    fun `a playing state marks the audio playing`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = createAudio(selected = 1)

        audio.onAudioStateChanged(AudioPlaybackState.PLAYING)

        assertTrue(mushaf.uiState.value.audioPopup.playing)
    }

    @Test
    fun `a paused state marks the audio paused without commanding the service`() =
        runTest(mainDispatcherRule.dispatcher) {
            val audio = createAudio(selected = 1)
            mushaf.setAudioPlaying(true)

            audio.onAudioStateChanged(AudioPlaybackState.PAUSED)

            assertEquals(emptyList<String>(), player.commands)
        }

    @Test
    fun `a stopped state stops the service`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = createAudio(selected = 1)

        audio.onAudioStateChanged(AudioPlaybackState.STOPPED)

        assertEquals(listOf("stop"), player.commands)
    }

    @Test
    fun `a stopped state after the reader left is ignored`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = createAudio(selected = 1)
        audio.stop(changingConfigurations = false)

        audio.onAudioStateChanged(AudioPlaybackState.STOPPED)

        assertEquals(emptyList<String>(), player.commands)
    }

    @Test
    fun `completed audio moves the recording button to the next aya`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = createAudio(selected = 0)

        audio.onAudioStateChanged(AudioPlaybackState.COMPLETED)

        assertEquals(2, mushaf.recorderAyaId)
    }

    @Test
    fun `audio stepping back moves the recording button to the previous aya`() =
        runTest(mainDispatcherRule.dispatcher) {
            val audio = createAudio(selected = 1)

            audio.onAudioStateChanged(AudioPlaybackState.PLAY_PREV)

            assertEquals(1, mushaf.recorderAyaId)
        }

    @Test
    fun `completed audio on the page's last aya turns the page`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = createAudio(selected = 2)

        audio.onAudioStateChanged(AudioPlaybackState.COMPLETED)

        assertEquals(6, mushaf.uiState.value.page)
    }

    @Test
    fun `a completed repeat group turns back to its start page`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = createAudio(selected = 0)
        mushaf.openRepeat(aya(1))
        val repeat = (mushaf.uiState.value.repeatForm!!.validate() as AyaRepeatForm.Result.Valid).repeat
        mushafInteractor.ayaPages[repeat.fromAyaId] = 9
        mushaf.confirmRepeat()
        runCurrent()

        audio.onAudioStateChanged(AudioPlaybackState.GROUP_REPEAT_COMPLETED)

        assertEquals(9, mushaf.uiState.value.page)
    }

    @Test
    fun `the playback state replayed on collection is ignored`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = createAudio(selected = 1)

        audio.followPlayback(flowOf(AudioPlaybackState.PLAYING))

        assertFalse(mushaf.uiState.value.audioPopup.playing)
    }

    @Test
    fun `playback states after the replayed one are applied`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = createAudio(selected = 1)

        audio.followPlayback(flowOf(AudioPlaybackState.PAUSED, AudioPlaybackState.PLAYING))

        assertTrue(mushaf.uiState.value.audioPopup.playing)
    }

    // endregion

    // region missing audio

    @Test
    fun `missing audio asks how much to download from the chosen reciter`() = runTest(mainDispatcherRule.dispatcher) {
        settings.reciterId = "r1"
        val audio = createAudio(selected = 1)

        audio.onAudioStateChanged(AudioPlaybackState.NOT_DOWNLOADED)

        assertEquals(listOf("amount r1 sura 1"), prompt.asked)
    }

    @Test
    fun `missing audio asks for a reciter before one was chosen`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = createAudio(selected = 1)

        audio.onAudioStateChanged(AudioPlaybackState.NOT_DOWNLOADED)

        assertEquals(listOf("reciter"), prompt.asked)
    }

    @Test
    fun `missing audio after the reader left asks nothing`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = createAudio(selected = 1)
        audio.stop(changingConfigurations = false)

        audio.onAudioStateChanged(AudioPlaybackState.NOT_DOWNLOADED)

        assertEquals(emptyList<String>(), prompt.asked)
    }

    @Test
    fun `a reciter picked for a download asks how much to download`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = createAudio(selected = 1)

        audio.onReciterSelected("r2", forDownload = true)

        assertEquals(listOf("amount r2 sura 1"), prompt.asked)
    }

    @Test
    fun `a reciter picked to listen plays the selected aya`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = createAudio(selected = 1)

        audio.onReciterSelected("r2", forDownload = false)

        assertEquals(listOf("play 2"), player.commands)
    }

    @Test
    fun `a finished download turns to the aya it started for`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = createAudio(selected = 1)
        audio.listen()
        audio.onDownloadStarted()
        mushaf.goToPage(6, animate = false)

        audio.onDownloadFinished()

        assertEquals(5, mushaf.uiState.value.page)
    }

    // endregion

    // region recording

    @Test
    fun `record opens the aya's recording when it has one`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = createAudio(selected = 1)
        mushafInteractor.recorderPaths[2] = "/records/2.3gp"
        audio.playAya(2)
        runCurrent()

        audio.record()

        assertEquals(listOf("open 2"), recorder.calls)
    }

    @Test
    fun `record asks to record an aya without a recording`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = createAudio(selected = 1)
        audio.playAya(2)
        runCurrent()

        audio.record()

        assertEquals(listOf("record 2"), recorder.calls)
    }

    @Test
    fun `record pauses playing audio`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = createAudio(selected = 1)
        mushaf.setAudioPlaying(true)

        audio.record()

        assertEquals(listOf("pause"), player.commands)
    }

    // endregion

    // region opening and leaving

    @Test
    fun `listening plays the selected aya`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = createAudio(selected = 1)

        audio.listen()

        assertEquals(listOf("play 2"), player.commands)
    }

    @Test
    fun `listening opens the audio popup`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = createAudio(selected = 1)

        audio.listen()

        assertTrue(mushaf.uiState.value.audioPopup.open)
    }

    @Test
    fun `a reader opened from the notification opens the audio popup`() = runTest(mainDispatcherRule.dispatcher) {
        createAudio(openingAyaId = 2, fromNotification = true)

        assertTrue(mushaf.uiState.value.audioPopup.open)
    }

    @Test
    fun `a reader opened from the notification shows its audio playing`() = runTest(mainDispatcherRule.dispatcher) {
        settings.audioPlaying = true

        createAudio(openingAyaId = 2, fromNotification = true)

        assertTrue(mushaf.uiState.value.audioPopup.playing)
    }

    @Test
    fun `a recreated reader does not reopen its opening aya`() = runTest(mainDispatcherRule.dispatcher) {
        createAudio(openingAyaId = 2, fromNotification = true)
        mushaf.dismissAudioPopup()

        ReaderAudio(mushaf, pages, player, settings, recorder, prompt).start(openingAyaId = 2, fromNotification = true)

        assertFalse(mushaf.uiState.value.audioPopup.open)
    }

    @Test
    fun `a reader opened on an aya highlights it`() = runTest(mainDispatcherRule.dispatcher) {
        createAudio(openingAyaId = 3)

        pages.showPage(5)

        assertEquals(aya(3), pages.selectedAyaOn(5))
    }

    @Test
    fun `leaving the reader closes the audio popup`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = createAudio(selected = 1)
        audio.listen()

        audio.stop(changingConfigurations = false)

        assertFalse(mushaf.uiState.value.audioPopup.open)
    }

    @Test
    fun `a configuration change keeps the audio popup`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = createAudio(selected = 1)
        audio.listen()

        audio.stop(changingConfigurations = true)

        assertTrue(mushaf.uiState.value.audioPopup.open)
    }

    // endregion
}

private class FakePlayer : AyaAudioPlayer {
    val commands = mutableListOf<String>()

    override fun play(ayaId: Int) {
        commands += "play $ayaId"
    }

    override fun skipTo(ayaId: Int, forward: Boolean) {
        commands += "skip to $ayaId ${if (forward) "forward" else "back"}"
    }

    override fun resume() {
        commands += "resume"
    }

    override fun pause() {
        commands += "pause"
    }

    override fun stop() {
        commands += "stop"
    }
}

private class FakeSettings : ReaderAudioSettings {
    override var audioPlaying = false
    override var reciterId: String? = null
}

private class FakeRecorder : AyaRecorder {
    val calls = mutableListOf<String>()

    override fun openPlayer(ayaId: Int) {
        calls += "open $ayaId"
    }

    override fun requestRecording(ayaId: Int) {
        calls += "record $ayaId"
    }
}

private class FakePrompt : AudioDownloadPrompt {
    val asked = mutableListOf<String>()

    override fun askReciter() {
        asked += "reciter"
    }

    override fun askAmount(reciterId: String, sura: Int?) {
        asked += "amount $reciterId sura $sura"
    }
}
