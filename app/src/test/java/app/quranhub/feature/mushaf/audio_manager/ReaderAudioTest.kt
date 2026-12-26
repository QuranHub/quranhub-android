package app.quranhub.feature.mushaf.audio_manager

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import app.quranhub.core.common.flowholder.AyaPlayback
import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.entity.Aya
import app.quranhub.core.data.local.entity.TranslationBook
import app.quranhub.core.data.local.prefs.AppPreferencesManager
import app.quranhub.feature.mushaf.model.RepeatModel
import app.quranhub.feature.mushaf.viewmodel.FakeMushafInteractor
import app.quranhub.feature.mushaf.viewmodel.FakeQuranPageInteractor
import app.quranhub.feature.mushaf.viewmodel.MushafViewModel
import app.quranhub.feature.mushaf.viewmodel.QuranPageViewModel
import app.quranhub.feature.mushaf.viewmodel.QuranPageViewModel.QuranPageEvent
import app.quranhub.feature.mushaf.viewmodel.RecordingPrompt
import app.quranhub.testutil.InMemoryPreferencesApplication
import app.quranhub.testutil.MainDispatcherRule
import app.quranhub.testutil.fakeApplication
import io.mockk.every
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** The reader is on page 5, which holds ayas 11 to 13; pages 4 and 6 hold the ayas around them. */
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
    private val mushafInteractor = FakeMushafInteractor()
    private val pageInteractor = FakeQuranPageInteractor()
    private val player = FakePlayer()
    private val recorder = FakeRecorder()
    private val prompt = FakePrompt()
    private var reciterId: String? = null

    private lateinit var mushaf: MushafViewModel
    private lateinit var pages: QuranPageViewModel
    private lateinit var following: Job

    private val popup get() = mushaf.uiState.value.audioPopup
    private val page get() = mushaf.uiState.value.page

    private fun aya(id: Int, page: Int = 5) = Aya(
        id = id, sura = 2, suraAya = id, text = "text $id", pureText = "pure $id", page = page,
        amount = 0.0, juz = 1, x = 0, y = 0, xw = 0, yw = 0, tafseer = ""
    )

    /** A reader with the aya [selected] chosen, if any, that follows the player. */
    private fun TestScope.reader(
        selected: Int? = null,
        openingAyaId: Int? = null,
        playingAya: Boolean = false,
    ): ReaderAudio {
        pageInteractor.pageAyas[4] = listOf(aya(9, page = 4), aya(10, page = 4))
        pageInteractor.pageAyas[5] = listOf(aya(11), aya(12), aya(13))
        pageInteractor.pageAyas[6] = listOf(aya(14, page = 6), aya(15, page = 6))
        pageInteractor.pageAyas.values.flatten().forEach { mushafInteractor.ayas[it.id] = it }
        mushafInteractor.ayas[500] = aya(500, page = 80)
        mushaf = MushafViewModel(application, SavedStateHandle(mapOf(MushafViewModel.ARG_INIT_PAGE to 5)), mushafInteractor)
        pages = QuranPageViewModel(application, SavedStateHandle(), pageInteractor)
        pages.loadPage(5)
        pages.showPage(5)
        runCurrent()
        if (selected != null) pages.highlightAyaOn(5, selected)
        val audio = newReaderAudio()
        audio.open(openingAyaId, playingAya)
        follow(audio)
        return audio
    }

    /** A reader playing aya [ayaId] of page 5 with the audio popup open; the commands so far are forgotten. */
    private fun TestScope.readerPlaying(ayaId: Int): ReaderAudio {
        val audio = reader(selected = ayaId)
        audio.listen()
        runCurrent()
        player.commands.clear()
        return audio
    }

    private fun newReaderAudio() = ReaderAudio(mushaf, pages, player, recorder, prompt) { reciterId }

    private fun TestScope.follow(audio: ReaderAudio) {
        following = backgroundScope.launch { audio.follow() }
        runCurrent()
    }

    /** The service moves on to [ayaId] by itself. */
    private fun TestScope.playOn(ayaId: Int, playing: Boolean = true) {
        player.playback.value = AyaPlayback(ayaId, playing)
        runCurrent()
    }

    /** The user swipes to [page]. */
    private fun ReaderAudio.turnTo(page: Int) {
        mushaf.onPagerDragged()
        mushaf.onPageSettled(page)
        onPageChanged(page)
        pages.showPage(page)
    }

    private fun QuranPageViewModel.showPage(page: Int) {
        onReaderPage(page, settled = true)
        onPageImageLoaded(page, loaded = true)
    }

    // region play and pause

    @Test
    fun `play while playing pauses the audio`() = runTest(mainDispatcherRule.dispatcher) {
        readerPlaying(12).playOrPause()

        assertEquals(listOf("pause"), player.commands)
    }

    @Test
    fun `play with no selected aya plays the page's first aya`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = reader()

        pages.events.test {
            audio.playOrPause()

            assertEquals(QuranPageEvent.PlayAya(aya(11)), awaitItem())
        }
    }

    @Test
    fun `play resumes the aya that was paused`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = readerPlaying(12)
        playOn(12, playing = false)

        audio.playOrPause()

        assertEquals(listOf("resume"), player.commands)
    }

    @Test
    fun `play starts a selected aya other than the paused one`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = readerPlaying(12)
        playOn(12, playing = false)
        pages.highlightAyaOn(5, 13)

        audio.playOrPause()

        assertEquals(listOf("play 13"), player.commands)
    }

    @Test
    fun `the popup shows what the player does`() = runTest(mainDispatcherRule.dispatcher) {
        readerPlaying(12)

        playOn(12, playing = false)

        assertFalse(popup.playing)
    }

    // endregion

    // region skip and stop

    @Test
    fun `skipping forward plays the next aya`() = runTest(mainDispatcherRule.dispatcher) {
        readerPlaying(12).skip(forward = true)

        assertEquals(listOf("play 13"), player.commands)
    }

    @Test
    fun `skipping back plays the previous aya`() = runTest(mainDispatcherRule.dispatcher) {
        readerPlaying(12).skip(forward = false)

        assertEquals(listOf("play 11"), player.commands)
    }

    @Test
    fun `skipping back from the page's first aya plays the last one of the page before`() =
        runTest(mainDispatcherRule.dispatcher) {
            readerPlaying(11).skip(forward = false)
            runCurrent()

            assertEquals(listOf("play 10") to 4, player.commands to page)
        }

    @Test
    fun `skipping with no selected aya does nothing`() = runTest(mainDispatcherRule.dispatcher) {
        reader().skip(forward = true)

        assertEquals(emptyList<String>(), player.commands)
    }

    @Test
    fun `skipping past the Quran's last aya does nothing`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = reader()
        pageInteractor.pageAyas[6] = listOf(aya(Constants.Quran.NUM_OF_VERSES, page = 6))
        audio.turnTo(6)
        pages.highlightAyaOn(6, Constants.Quran.NUM_OF_VERSES)
        runCurrent()

        audio.skip(forward = true)

        assertEquals(emptyList<String>(), player.commands)
    }

    @Test
    fun `stopping stops the service and closes the popup`() = runTest(mainDispatcherRule.dispatcher) {
        readerPlaying(12).stop()

        assertEquals(listOf("stop") to false, player.commands to popup.open)
    }

    @Test
    fun `the popup closes when the service stops`() = runTest(mainDispatcherRule.dispatcher) {
        readerPlaying(12)

        player.playback.value = null
        runCurrent()

        assertFalse(popup.open)
    }

    // endregion

    // region following the audio

    @Test
    fun `the highlight follows the audio on the page`() = runTest(mainDispatcherRule.dispatcher) {
        readerPlaying(12)

        playOn(13)

        assertEquals(aya(13), pages.selectedAyaOn(5))
    }

    @Test
    fun `the page follows the audio`() = runTest(mainDispatcherRule.dispatcher) {
        readerPlaying(13)

        playOn(14)

        assertEquals(6 to true, page to mushaf.uiState.value.animatePageChange)
    }

    @Test
    fun `a far page is not scrolled to`() = runTest(mainDispatcherRule.dispatcher) {
        readerPlaying(13)

        playOn(500)

        assertEquals(80 to false, page to mushaf.uiState.value.animatePageChange)
    }

    @Test
    fun `the page the audio leads to doesn't restart it`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = readerPlaying(13)
        playOn(15)

        pages.events.test {
            audio.onPageChanged(6)
            pages.showPage(6)
            runCurrent()

            expectNoEvents()
        }
    }

    @Test
    fun `a reader without the audio popup stays on its page`() = runTest(mainDispatcherRule.dispatcher) {
        reader()

        playOn(14)

        assertEquals(5, page)
    }

    @Test
    fun `a reader that comes back catches up with the audio`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = readerPlaying(13)
        following.cancel()
        playOn(500)

        follow(audio)

        assertEquals(80, page)
    }

    @Test
    fun `a reader that comes back stays on the page the user turned to`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = readerPlaying(12)
        playOn(12, playing = false)
        audio.turnTo(6)
        following.cancel()

        follow(newReaderAudio())

        assertEquals(6, page)
    }

    @Test
    fun `the highlight stays on the aya whose menu is open`() = runTest(mainDispatcherRule.dispatcher) {
        readerPlaying(11)
        pages.onLongPress(page = 5, index = 2, menuY = 0)

        playOn(12)

        assertEquals(aya(13), pages.selectedAyaOn(5))
    }

    @Test
    fun `the highlight stays on the aya being bookmarked`() = runTest(mainDispatcherRule.dispatcher) {
        readerPlaying(11)
        pages.onLongPress(page = 5, index = 2, menuY = 0)
        pages.dismissActionsMenu()
        pages.loadBookmarkTypes()
        runCurrent()

        playOn(12)

        assertEquals(aya(13), pages.selectedAyaOn(5))
    }

    @Test
    fun `the page stays while its tafsir is open`() = runTest(mainDispatcherRule.dispatcher) {
        readerPlaying(13)
        mushaf.openTranslation(aya(13))
        runCurrent()

        playOn(14)

        assertEquals(5, page)
    }

    @Test
    fun `the page stays while its tafsir loads`() = runTest(mainDispatcherRule.dispatcher) {
        readerPlaying(13)
        AppPreferencesManager.persistQuranTranslationBook(application, "t1")
        mushafInteractor.onGetTafseerBook = { CompletableDeferred<TranslationBook>().await() }
        mushaf.openTranslation(aya(13))

        playOn(14)

        assertEquals(5, page)
    }

    @Test
    fun `the highlight catches up with the audio once the menu closes`() = runTest(mainDispatcherRule.dispatcher) {
        readerPlaying(11)
        pages.onLongPress(page = 5, index = 2, menuY = 0)
        playOn(12)

        pages.dismissActionsMenu()
        runCurrent()

        assertEquals(aya(12), pages.selectedAyaOn(5))
    }

    @Test
    fun `the page catches up with the audio once the tafsir closes`() = runTest(mainDispatcherRule.dispatcher) {
        readerPlaying(13)
        mushaf.openTranslation(aya(13))
        runCurrent()
        playOn(14)
        playOn(500)

        mushaf.closeTranslation()
        runCurrent()

        assertEquals(80, page)
    }

    @Test
    fun `an aya selected while the audio stays put keeps the highlight`() = runTest(mainDispatcherRule.dispatcher) {
        readerPlaying(11)
        pages.onLongPress(page = 5, index = 2, menuY = 0)

        pages.dismissActionsMenu()
        runCurrent()

        assertEquals(aya(13), pages.selectedAyaOn(5))
    }

    @Test
    fun `listening to the aya whose menu was open keeps the highlight on it`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = readerPlaying(11)
        pages.onLongPress(page = 5, index = 2, menuY = 0)
        playOn(12)
        player.startsLate = true

        pages.dismissActionsMenu()
        audio.listen()
        runCurrent()

        assertEquals(aya(13), pages.selectedAyaOn(5))
    }

    @Test
    fun `a page the user turned to while the tafsir was open stays`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = readerPlaying(11)
        mushaf.openTranslation(aya(11))
        runCurrent()
        playOn(12, playing = false)

        audio.turnTo(6)
        runCurrent()

        assertEquals(6, page)
    }

    @Test
    fun `the highlight still catches up when the reader left the screen meanwhile`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = readerPlaying(11)
        pages.onLongPress(page = 5, index = 2, menuY = 0)
        playOn(12, playing = false)
        following.cancel()
        runCurrent()
        follow(audio)

        pages.dismissActionsMenu()
        runCurrent()

        assertEquals(aya(12), pages.selectedAyaOn(5))
    }

    @Test
    fun `the page still catches up when a rotation closes the tafsir`() = runTest(mainDispatcherRule.dispatcher) {
        readerPlaying(13)
        mushaf.openTranslation(aya(13))
        runCurrent()
        playOn(500, playing = false)
        following.cancel()
        mushaf.closeTranslation()
        runCurrent()

        follow(newReaderAudio())

        assertEquals(80, page)
    }

    @Test
    fun `a reader that caught up stays where the user goes`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = readerPlaying(11)
        playOn(12, playing = false)
        pages.highlightAyaOn(5, 13)
        following.cancel()
        runCurrent()

        follow(audio)

        assertEquals(aya(13), pages.selectedAyaOn(5))
    }

    @Test
    fun `turning to the playing aya's page highlights it`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = readerPlaying(13)
        mushaf.openTranslation(aya(13))
        runCurrent()
        playOn(14)
        playOn(15)

        audio.turnTo(6)
        runCurrent()

        assertEquals(aya(15, page = 6), pages.selectedAyaOn(6))
    }

    // endregion

    // region the user turns the page

    @Test
    fun `turning the page while playing plays its first aya`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = readerPlaying(12)

        pages.events.test {
            audio.turnTo(6)
            runCurrent()

            assertEquals(QuranPageEvent.PlayAya(aya(14, page = 6)), awaitItem())
        }
    }

    @Test
    fun `turning the page while paused plays nothing`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = readerPlaying(12)
        playOn(12, playing = false)

        pages.events.test {
            audio.turnTo(6)
            runCurrent()

            expectNoEvents()
        }
    }

    @Test
    fun `the page the user turned to stays while its first aya waits to play`() =
        runTest(mainDispatcherRule.dispatcher) {
            val audio = readerPlaying(12)
            mushaf.onPagerDragged()
            mushaf.onPageSettled(6)
            audio.onPageChanged(6)

            playOn(13)

            assertEquals(6, page)
        }

    // endregion

    // region repeat

    private val repeat = RepeatModel(fromAyaId = 14, toAyaId = 15, ayaRepeatNum = 1, groupRepeatNum = 2)

    @Test
    fun `a repeat plays from its first aya`() = runTest(mainDispatcherRule.dispatcher) {
        readerPlaying(12).startRepeat(repeat)

        assertEquals(listOf("play 14 repeat $repeat"), player.commands)
    }

    @Test
    fun `a repeat turns to its first aya`() = runTest(mainDispatcherRule.dispatcher) {
        readerPlaying(12).startRepeat(repeat)

        assertEquals(6, page)
    }

    @Test
    fun `a repeat started over an open tafsir turns to its first aya`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = readerPlaying(12)
        mushaf.openTranslation(aya(12))
        runCurrent()

        audio.startRepeat(repeat)

        assertEquals(6, page)
    }

    @Test
    fun `a repeat started after the audio stopped opens the popup on its first aya`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = readerPlaying(12)
        player.playback.value = null
        runCurrent()

        audio.startRepeat(repeat)

        assertEquals(true to 6, popup.open to page)
    }

    @Test
    fun `a repeat from the aya that already plays turns back to its page`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = readerPlaying(12)
        playOn(12, playing = false)
        audio.turnTo(6)

        audio.startRepeat(repeat.copy(fromAyaId = 12))

        assertEquals(5, page)
    }

    // endregion

    // region missing audio

    private fun TestScope.reportMissing(ayaId: Int) {
        player.missing.trySend(ayaId)
        runCurrent()
    }

    @Test
    fun `missing audio asks how much to download from the chosen reciter`() = runTest(mainDispatcherRule.dispatcher) {
        reciterId = "r1"
        readerPlaying(12)

        reportMissing(12)

        assertEquals(listOf("amount r1 sura 2"), prompt.asked)
    }

    @Test
    fun `missing audio asks for a reciter before one was chosen`() = runTest(mainDispatcherRule.dispatcher) {
        readerPlaying(12)

        reportMissing(12)

        assertEquals(listOf("reciter"), prompt.asked)
    }

    @Test
    fun `missing audio asks nothing without the audio popup`() = runTest(mainDispatcherRule.dispatcher) {
        reader()
        playOn(12, playing = false)

        reportMissing(12)

        assertEquals(emptyList<String>(), prompt.asked)
    }

    @Test
    fun `missing audio of an aya the user left asks nothing`() = runTest(mainDispatcherRule.dispatcher) {
        readerPlaying(12)

        reportMissing(11)

        assertEquals(emptyList<String>(), prompt.asked)
    }

    @Test
    fun `a reciter picked for a download asks how much to download`() = runTest(mainDispatcherRule.dispatcher) {
        reader(selected = 12).onReciterSelected("r2", forDownload = true)

        assertEquals(listOf("amount r2 sura 2"), prompt.asked)
    }

    @Test
    fun `a reciter picked to listen plays the selected aya`() = runTest(mainDispatcherRule.dispatcher) {
        reader(selected = 12).onReciterSelected("r2", forDownload = false)

        assertEquals(listOf("play 12"), player.commands)
    }

    @Test
    fun `a finished download plays the aya it started for`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = readerPlaying(12)
        playOn(12, playing = false)
        audio.onDownloadStarted()

        audio.onDownloadFinished()

        assertEquals(listOf("play 12"), player.commands)
    }

    @Test
    fun `a finished download leaves another aya playing`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = readerPlaying(12)
        playOn(12, playing = false)
        audio.onDownloadStarted()
        playOn(13)

        audio.onDownloadFinished()

        assertEquals(emptyList<String>(), player.commands)
    }

    @Test
    fun `a download the reader didn't start plays nothing`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = readerPlaying(12)
        playOn(12, playing = false)

        audio.onDownloadFinished()

        assertEquals(emptyList<String>(), player.commands)
    }

    // endregion

    // region recording

    @Test
    fun `record opens the aya's recording when it has one`() = runTest(mainDispatcherRule.dispatcher) {
        mushafInteractor.recorderPaths[12] = "/records/12.3gp"

        readerPlaying(12).record()

        assertEquals(listOf("open 12"), recorder.calls)
    }

    @Test
    fun `record asks to record an aya without a recording`() = runTest(mainDispatcherRule.dispatcher) {
        readerPlaying(12).record()

        assertEquals(listOf("record 12"), recorder.calls)
    }

    @Test
    fun `record is about the aya the audio went on to`() = runTest(mainDispatcherRule.dispatcher) {
        val audio = readerPlaying(12)
        playOn(13)

        audio.record()

        assertEquals(listOf("record 13"), recorder.calls)
    }

    @Test
    fun `record pauses playing audio`() = runTest(mainDispatcherRule.dispatcher) {
        readerPlaying(12).record()

        assertEquals(listOf("pause"), player.commands)
    }

    @Test
    fun `a saved recording can be opened at once`() = runTest(mainDispatcherRule.dispatcher) {
        readerPlaying(12).onRecordingSaved(12, "/records/12.3gp")

        assertTrue(popup.hasRecorder)
    }

    @Test
    fun `a removed recording can be recorded again`() = runTest(mainDispatcherRule.dispatcher) {
        mushafInteractor.recorderPaths[12] = "/records/12.3gp"

        readerPlaying(12).onRecordingRemoved(12)

        assertFalse(popup.hasRecorder)
    }

    // endregion

    // region opening

    @Test
    fun `listening plays the selected aya in the audio popup`() = runTest(mainDispatcherRule.dispatcher) {
        reader(selected = 12).listen()

        assertEquals(listOf("play 12") to true, player.commands to popup.open)
    }

    @Test
    fun `a reader opened on the playing aya goes to its page`() = runTest(mainDispatcherRule.dispatcher) {
        player.playback.value = AyaPlayback(500, playing = true)

        reader(playingAya = true)

        assertEquals(80, page)
    }

    @Test
    fun `a reader opened on the playing aya shows it playing`() = runTest(mainDispatcherRule.dispatcher) {
        player.playback.value = AyaPlayback(500, playing = true)

        reader(playingAya = true)

        assertTrue(popup.open && popup.playing)
    }

    @Test
    fun `a reader opened on an aya highlights it`() = runTest(mainDispatcherRule.dispatcher) {
        reader(openingAyaId = 13)

        assertEquals(aya(13), pages.selectedAyaOn(5))
    }

    @Test
    fun `a recreated reader doesn't go back to its opening aya`() = runTest(mainDispatcherRule.dispatcher) {
        reader(openingAyaId = 13)
        pages.onLongPress(page = 5, index = null, menuY = 0)

        newReaderAudio().open(ayaId = 13, playingAya = false)

        assertNull(pages.selectedAyaOn(5))
    }

    // endregion
}

/** A player that does at once what it is told, like the service with all audio downloaded. */
private class FakePlayer : AyaAudioPlayer {
    val commands = mutableListOf<String>()

    /** Whether [playback] doesn't yet show what [play] asked for, as while the service starts. */
    var startsLate = false

    override val playback = MutableStateFlow<AyaPlayback?>(null)
    val missing = Channel<Int>(Channel.UNLIMITED)
    override val missingAudio = missing.receiveAsFlow()

    override fun play(ayaId: Int, repeat: RepeatModel?) {
        commands += "play $ayaId" + if (repeat != null) " repeat $repeat" else ""
        if (!startsLate) playback.value = AyaPlayback(ayaId, playing = true)
    }

    override fun resume() {
        commands += "resume"
        playback.value = playback.value?.copy(playing = true)
    }

    override fun pause() {
        commands += "pause"
        playback.value = playback.value?.copy(playing = false)
    }

    override fun stop() {
        commands += "stop"
        playback.value = null
    }
}

private class FakeRecorder : RecordingPrompt {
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
