package app.quranhub.feature.mushaf.viewmodel

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import app.quranhub.R
import app.quranhub.core.data.local.entity.Aya
import app.quranhub.core.data.local.entity.AyaBookmark
import app.quranhub.core.data.local.entity.BookmarkType
import app.quranhub.core.data.local.entity.Note
import app.quranhub.core.data.model.BookmarkModel
import app.quranhub.feature.mushaf.audio_manager.AyaStep
import app.quranhub.feature.mushaf.interactor.QuranPageInteractor
import app.quranhub.feature.mushaf.viewmodel.QuranPageViewModel.BookmarkPicker
import app.quranhub.feature.mushaf.viewmodel.QuranPageViewModel.QuranPageEvent
import app.quranhub.testutil.MainDispatcherRule
import app.quranhub.testutil.fakeApplication
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class QuranPageViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(StandardTestDispatcher())

    private val pageInfoFailed = "page info failed"
    private val bookmarkSaved = "bookmark saved"
    private val bookmarkFailed = "bookmark failed"
    private val bookmarkRemoveFailed = "bookmark remove failed"
    private val selectAyaFailed = "select aya failed"
    private val enterBookmarkTitle = "enter bookmark title"
    private val application = fakeApplication(
        strings = mapOf(
            R.string.page_info_failed to pageInfoFailed,
            R.string.success_insert_bookmark to bookmarkSaved,
            R.string.insert_bookmark_failed to bookmarkFailed,
            R.string.bookmark_failed_removed to bookmarkRemoveFailed,
            R.string.select_aya_fail to selectAyaFailed,
            R.string.enter_bookmark_title to enterBookmarkTitle,
        )
    )
    private val interactor = FakeQuranPageInteractor()

    private fun aya(id: Int, page: Int = 5) = Aya(
        id = id, sura = 1, suraAya = id, text = "text $id", pureText = "pure $id", page = page,
        amount = 0.0, juz = 1, x = 0, y = 0, xw = 0, yw = 0, tafseer = ""
    )

    private fun TestScope.createViewModel(
        savedState: SavedStateHandle = SavedStateHandle(),
    ): QuranPageViewModel {
        val viewModel = QuranPageViewModel(application, interactor, savedState)
        runCurrent()
        return viewModel
    }

    /** Creates a ViewModel with page 5 loaded and [selected] chosen by a long press. */
    private fun TestScope.createViewModelWithSelectedAya(selected: Aya = aya(7)): QuranPageViewModel {
        interactor.pageAyas[5] = listOf(aya(6), selected, aya(8))
        val viewModel = createViewModel()
        viewModel.loadPage(5)
        runCurrent()
        viewModel.onLongPress(page = 5, index = 1, menuY = 0)
        runCurrent()
        return viewModel
    }

    /** Creates a ViewModel with page [page] holding [count] ayas, loaded and with nothing selected. */
    private fun TestScope.createViewModelWithPage(page: Int = 5, count: Int = 4): QuranPageViewModel {
        interactor.pageAyas[page] = (1..count).map { aya(page * 100 + it, page) }
        val viewModel = createViewModel()
        viewModel.loadPage(page)
        runCurrent()
        return viewModel
    }

    /**
     * Records every `saving` value [viewModel] publishes from now on. The collector is unconfined,
     * so even a transient `true` that is reset before the test body resumes is captured.
     */
    private fun TestScope.recordSavingStates(viewModel: QuranPageViewModel): List<Boolean> {
        val states = mutableListOf<Boolean>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect { states += it.saving }
        }
        return states
    }

    /** The reader settled on [page] and its image loaded. */
    private fun QuranPageViewModel.showPage(page: Int) {
        onReaderPage(page, settled = true)
        onPageImageLoaded(page, loaded = true)
    }

    private suspend fun QuranPageViewModel.assertNoEvents() {
        events.test { expectNoEvents() }
    }

    // region loading pages

    @Test
    fun `loadPage loads the ayas of the page`() = runTest(mainDispatcherRule.dispatcher) {
        interactor.pageAyas[5] = listOf(aya(1), aya(2))
        val viewModel = createViewModel()

        viewModel.loadPage(5)
        runCurrent()

        assertEquals(listOf(aya(1), aya(2)), viewModel.uiState.value.pageAyas[5])
    }

    @Test
    fun `loadPage does not reload a loaded page`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModelWithPage(page = 5)

        viewModel.loadPage(5)
        runCurrent()

        assertEquals(listOf(5), interactor.requestedPages)
    }

    @Test
    fun `loadPage drops pages far from the reader's page`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModelWithPage(page = 5)
        interactor.pageAyas[9] = listOf(aya(900, 9))
        viewModel.onReaderPage(9, settled = true)

        viewModel.loadPage(9)
        runCurrent()

        assertEquals(setOf(9), viewModel.uiState.value.pageAyas.keys)
    }

    @Test
    fun `a late load of a page far from the reader keeps the reader's page`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()
            viewModel.onReaderPage(5, settled = true)
            interactor.pageAyas[5] = listOf(aya(500))
            interactor.pageAyas[50] = listOf(aya(5000, 50))
            viewModel.loadPage(5)
            runCurrent()

            viewModel.loadPage(50)
            runCurrent()

            assertEquals(setOf(5, 50), viewModel.uiState.value.pageAyas.keys)
        }

    @Test
    fun `loadPage keeps the page holding the selection`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModelWithSelectedAya()
        interactor.pageAyas[9] = listOf(aya(900, 9))

        viewModel.loadPage(9)
        runCurrent()

        assertEquals(setOf(5, 9), viewModel.uiState.value.pageAyas.keys)
    }

    @Test
    fun `initial state has no selection and is not saving`() = runTest(mainDispatcherRule.dispatcher) {
        val state = createViewModel().uiState.value

        assertNull(state.selectedAya)
        assertNull(state.selectedAyaBookmarkType)
        assertNull(state.selectedAyaNote)
        assertFalse(state.saving)
        assertEquals(emptyList<BookmarkType>(), state.bookmarkTypes)
    }

    @Test
    fun `a failed page load shows the page info message and leaves the page unloaded`() =
        runTest(mainDispatcherRule.dispatcher) {
            interactor.onGetPageAyas = { throw IllegalStateException("db closed") }
            val viewModel = createViewModel()

            viewModel.events.test {
                viewModel.loadPage(5)
                runCurrent()

                assertEquals(QuranPageEvent.ShowMessage(pageInfoFailed), awaitItem())
                assertNull(viewModel.uiState.value.pageAyas[5])
            }
        }

    // endregion

    // region selection

    @Test
    fun `a long press on an aya selects it`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModelWithPage(page = 5)

        viewModel.onLongPress(page = 5, index = 2, menuY = 0)

        assertEquals(aya(503), viewModel.uiState.value.selectedAya)
    }

    @Test
    fun `a long press beside the ayas clears the selection`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModelWithSelectedAya()

        viewModel.onLongPress(page = 5, index = null, menuY = 0)

        assertNull(viewModel.uiState.value.selection)
    }

    @Test
    fun `a long press on a page whose ayas are not loaded shows the selection failure`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()

            viewModel.events.test {
                viewModel.onLongPress(page = 5, index = 0, menuY = 0)

                assertEquals(QuranPageEvent.ShowMessage(selectAyaFailed), awaitItem())
            }
        }

    @Test
    fun `a long press loads the bookmark type and note of the aya`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModelWithPage(page = 5)
            interactor.bookmarkTypeByAya[503] = BookmarkModel(bookmarkTypeId = 2, colorIndex = 3)
            interactor.notes[503] = note(503)

            viewModel.onLongPress(page = 5, index = 2, menuY = 0)
            runCurrent()

            val state = viewModel.uiState.value
            assertEquals(BookmarkModel(bookmarkTypeId = 2, colorIndex = 3), state.selectedAyaBookmarkType)
            assertEquals(note(503), state.selectedAyaNote)
        }

    @Test
    fun `a long press resets the previous aya's bookmark type and note`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModelWithPage(page = 5)
            interactor.bookmarkTypeByAya[501] = BookmarkModel(bookmarkTypeId = 2, colorIndex = 3)
            interactor.notes[501] = note(501)
            viewModel.onLongPress(page = 5, index = 0, menuY = 0)
            runCurrent()

            viewModel.onLongPress(page = 5, index = 1, menuY = 0)

            assertNull(viewModel.uiState.value.selectedAyaBookmarkType)
            assertNull(viewModel.uiState.value.selectedAyaNote)
        }

    @Test
    fun `a long press marks the aya audio as not prepared`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModelWithPage(page = 5)
        viewModel.setAudioPrepared(true)

        viewModel.onLongPress(page = 5, index = 1, menuY = 0)

        assertFalse(viewModel.uiState.value.audioPrepared)
    }

    @Test
    fun `the selected aya is only reported for its own page`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModelWithSelectedAya(aya(7))

        assertEquals(aya(7), viewModel.selectedAyaOn(5))
        assertNull(viewModel.selectedAyaOn(6))
    }

    @Test
    fun `the selection survives a recreated ViewModel`() = runTest(mainDispatcherRule.dispatcher) {
        val savedState = SavedStateHandle()
        interactor.pageAyas[5] = listOf(aya(6), aya(7))
        val viewModel = createViewModel(savedState)
        viewModel.loadPage(5)
        runCurrent()
        viewModel.onLongPress(page = 5, index = 1, menuY = 0)

        val recreated = createViewModel(savedState)
        recreated.loadPage(5)
        runCurrent()

        assertEquals(aya(7), recreated.uiState.value.selectedAya)
    }

    @Test
    fun `highlightAyaOn selects the aya once its page loads`() = runTest(mainDispatcherRule.dispatcher) {
        interactor.pageAyas[5] = listOf(aya(6), aya(7))
        val viewModel = createViewModel()

        viewModel.highlightAyaOn(page = 5, ayaId = 7)
        viewModel.onReaderPage(5, settled = true)
        runCurrent()

        assertEquals(aya(7), viewModel.uiState.value.selectedAya)
        viewModel.assertNoEvents()
    }

    @Test
    fun `highlightAyaOn an aya missing from the page selects nothing`() =
        runTest(mainDispatcherRule.dispatcher) {
            interactor.pageAyas[5] = listOf(aya(6), aya(7))
            val viewModel = createViewModel()

            viewModel.highlightAyaOn(page = 5, ayaId = 99)
            viewModel.onReaderPage(5, settled = true)
            runCurrent()

            assertNull(viewModel.uiState.value.selection)
        }

    @Test
    fun `stepWithinPage moves the selection to the next aya`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModelWithSelectedAya(aya(7))

        assertEquals(aya(8), viewModel.stepWithinPage(page = 5, forward = true))
        assertEquals(aya(8), viewModel.uiState.value.selectedAya)
    }

    @Test
    fun `stepWithinPage keeps the selection at the page edge`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModelWithPage(page = 5, count = 3)
        viewModel.onLongPress(page = 5, index = 2, menuY = 0)

        assertNull(viewModel.stepWithinPage(page = 5, forward = true))
        assertEquals(aya(503), viewModel.uiState.value.selectedAya)
    }

    // endregion

    // region audio

    @Test
    fun `playFirstAyaOn selects the first aya of the page and plays it`() =
        runTest(mainDispatcherRule.dispatcher) {
            interactor.pageAyas[5] = listOf(aya(6), aya(7))
            val viewModel = createViewModel()

            viewModel.events.test {
                viewModel.playFirstAyaOn(5)
                viewModel.showPage(5)
                runCurrent()

                assertEquals(QuranPageEvent.PlayAya(aya(6)), awaitItem())
                assertEquals(aya(6), viewModel.uiState.value.selectedAya)
            }
        }

    @Test
    fun `playFirstAyaOn a page without ayas plays nothing`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()

        viewModel.playFirstAyaOn(5)
        viewModel.showPage(5)
        runCurrent()

        assertNull(viewModel.uiState.value.selection)
        viewModel.assertNoEvents()
    }

    @Test
    fun `playRepeatStartOn plays the aya the repeat starts from`() = runTest(mainDispatcherRule.dispatcher) {
        val start = aya(id = 40, page = 5).copy(sura = 2, suraAya = 4)
        interactor.pageAyas[5] = listOf(
            aya(38, 5).copy(sura = 1, suraAya = 7), aya(39, 5).copy(sura = 2, suraAya = 3), start
        )
        val viewModel = createViewModel()

        viewModel.events.test {
            viewModel.playRepeatStartOn(page = 5, sura = 2, suraAya = 4)
            viewModel.showPage(5)
            runCurrent()

            assertEquals(QuranPageEvent.PlayAya(start), awaitItem())
        }
    }

    @Test
    fun `playRepeatStartOn falls back to the nearest aya when the start is not on the page`() =
        runTest(mainDispatcherRule.dispatcher) {
            interactor.pageAyas[5] = listOf(aya(6), aya(7), aya(8))
            val viewModel = createViewModel()

            viewModel.events.test {
                viewModel.playRepeatStartOn(page = 5, sura = 1, suraAya = 50)
                viewModel.showPage(5)
                runCurrent()

                assertEquals(QuranPageEvent.PlayAya(aya(8)), awaitItem())
            }
        }

    @Test
    fun `an audio step inside the page moves the selection to the next aya`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModelWithSelectedAya(aya(7))

            assertEquals(AyaStep.ToAya(2), viewModel.stepAudio(page = 5, forward = true))
            assertEquals(aya(8), viewModel.uiState.value.selectedAya)
        }

    @Test
    fun `an audio step past the last aya plays the first aya of the next page`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModelWithPage(page = 5, count = 2)
            viewModel.onLongPress(page = 5, index = 1, menuY = 0)
            interactor.pageAyas[6] = listOf(aya(601, 6), aya(602, 6))

            viewModel.events.test {
                assertEquals(AyaStep.ToPage(6), viewModel.stepAudio(page = 5, forward = true))
                viewModel.showPage(6)
                runCurrent()

                assertEquals(QuranPageEvent.PlayAya(aya(601, 6)), awaitItem())
            }
        }

    @Test
    fun `an audio step before the first aya plays the first aya of the previous page`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModelWithPage(page = 5, count = 2)
            viewModel.onLongPress(page = 5, index = 0, menuY = 0)
            interactor.pageAyas[4] = listOf(aya(401, 4), aya(402, 4))

            viewModel.events.test {
                assertEquals(AyaStep.ToPage(4), viewModel.stepAudio(page = 5, forward = false))
                viewModel.showPage(4)
                runCurrent()

                assertEquals(QuranPageEvent.PlayAya(aya(401, 4)), awaitItem())
            }
        }

    @Test
    fun `an audio step before the first aya of page one stays put`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModelWithPage(page = 1, count = 2)
            viewModel.onLongPress(page = 1, index = 0, menuY = 0)

            assertEquals(AyaStep.None, viewModel.stepAudio(page = 1, forward = false))
            assertEquals(aya(101, 1), viewModel.uiState.value.selectedAya)
        }

    @Test
    fun `an audio step without a selection on the page stays put`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModelWithPage(page = 5)

            assertEquals(AyaStep.None, viewModel.stepAudio(page = 5, forward = true))
        }

    @Test
    fun `peekStep reports the next aya without moving the selection`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModelWithSelectedAya(aya(7))

            assertEquals(AyaStep.ToAya(2), viewModel.peekStep(page = 5, forward = true))
            assertEquals(aya(7), viewModel.uiState.value.selectedAya)
        }

    @Test
    fun `a page change marks the aya audio as not prepared`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModelWithPage(page = 5)
        viewModel.setAudioPrepared(true)

        viewModel.onPageChanged(6, audioPlaying = false)

        assertFalse(viewModel.uiState.value.audioPrepared)
    }

    @Test
    fun `a page change while the audio plays plays the first aya of the page`() =
        runTest(mainDispatcherRule.dispatcher) {
            interactor.pageAyas[6] = listOf(aya(601, 6), aya(602, 6))
            val viewModel = createViewModel()

            viewModel.events.test {
                viewModel.onPageChanged(6, audioPlaying = true)
                viewModel.showPage(6)
                runCurrent()

                assertEquals(QuranPageEvent.PlayAya(aya(601, 6)), awaitItem())
            }
        }

    @Test
    fun `a page change while the audio is paused plays nothing`() = runTest(mainDispatcherRule.dispatcher) {
        interactor.pageAyas[6] = listOf(aya(601, 6))
        val viewModel = createViewModel()

        viewModel.onPageChanged(6, audioPlaying = false)
        viewModel.showPage(6)
        runCurrent()

        viewModel.assertNoEvents()
    }

    @Test
    fun `a page change away from a page waiting to play drops its audio`() =
        runTest(mainDispatcherRule.dispatcher) {
            interactor.pageAyas[6] = listOf(aya(601, 6))
            val viewModel = createViewModel()
            viewModel.playFirstAyaOn(6)

            viewModel.onPageChanged(7, audioPlaying = false)
            viewModel.showPage(6)
            runCurrent()

            viewModel.assertNoEvents()
        }

    @Test
    fun `audio waits for the page image to load`() = runTest(mainDispatcherRule.dispatcher) {
        interactor.pageAyas[5] = listOf(aya(6), aya(7))
        val viewModel = createViewModel()
        viewModel.onReaderPage(5, settled = true)

        viewModel.playFirstAyaOn(5)
        runCurrent()

        viewModel.assertNoEvents()
    }

    @Test
    fun `audio on a page whose image failed to load never plays`() = runTest(mainDispatcherRule.dispatcher) {
        interactor.pageAyas[5] = listOf(aya(6), aya(7))
        val viewModel = createViewModel()
        viewModel.onReaderPage(5, settled = true)
        viewModel.onPageImageLoaded(5, loaded = false)

        viewModel.playFirstAyaOn(5)
        runCurrent()

        viewModel.assertNoEvents()
    }

    @Test
    fun `audio waits for the page turn to finish`() = runTest(mainDispatcherRule.dispatcher) {
        interactor.pageAyas[5] = listOf(aya(6), aya(7))
        val viewModel = createViewModel()
        viewModel.onPageImageLoaded(5, loaded = true)
        viewModel.onReaderPage(5, settled = false)

        viewModel.playFirstAyaOn(5)
        runCurrent()

        viewModel.assertNoEvents()
    }

    @Test
    fun `audio plays once the page turn finishes`() = runTest(mainDispatcherRule.dispatcher) {
        interactor.pageAyas[5] = listOf(aya(6), aya(7))
        val viewModel = createViewModel()
        viewModel.onPageImageLoaded(5, loaded = true)
        viewModel.onReaderPage(5, settled = false)
        viewModel.playFirstAyaOn(5)
        runCurrent()

        viewModel.events.test {
            viewModel.onReaderPage(5, settled = true)

            assertEquals(QuranPageEvent.PlayAya(aya(6)), awaitItem())
        }
    }

    @Test
    fun `skipping the audio inside the page leaves the selection to the service`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModelWithSelectedAya(aya(7))

            assertEquals(AyaStep.ToAya(2), viewModel.skipAudio(page = 5, forward = true))
            assertEquals(aya(7), viewModel.uiState.value.selectedAya)
        }

    @Test
    fun `skipping the audio past the last aya plays the first aya of the next page`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModelWithPage(page = 5, count = 2)
            viewModel.onLongPress(page = 5, index = 1, menuY = 0)
            interactor.pageAyas[6] = listOf(aya(601, 6), aya(602, 6))

            viewModel.events.test {
                assertEquals(AyaStep.ToPage(6), viewModel.skipAudio(page = 5, forward = true))
                viewModel.showPage(6)
                runCurrent()

                assertEquals(QuranPageEvent.PlayAya(aya(601, 6)), awaitItem())
            }
        }

    @Test
    fun `a notification aya with playing audio reports the audio once highlighted`() =
        runTest(mainDispatcherRule.dispatcher) {
            interactor.pageAyas[5] = listOf(aya(6), aya(7))
            val viewModel = createViewModel()

            viewModel.events.test {
                viewModel.showNotificationAya(page = 5, ayaId = 7, audioPlaying = true)
                viewModel.onReaderPage(5, settled = true)
                runCurrent()

                assertEquals(QuranPageEvent.NotificationAudioPlaying, awaitItem())
                assertEquals(aya(7), viewModel.uiState.value.selectedAya)
            }
        }

    @Test
    fun `a notification aya with paused audio only highlights it`() = runTest(mainDispatcherRule.dispatcher) {
        interactor.pageAyas[5] = listOf(aya(6), aya(7))
        val viewModel = createViewModel()

        viewModel.showNotificationAya(page = 5, ayaId = 7, audioPlaying = false)
        viewModel.onReaderPage(5, settled = true)
        runCurrent()

        assertEquals(aya(7), viewModel.uiState.value.selectedAya)
        viewModel.assertNoEvents()
    }

    // endregion

    // region insertAyaBookmark

    @Test
    fun `insertAyaBookmark saves the bookmark for the selected aya and shows the success message`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModelWithSelectedAya(aya(7))

            viewModel.events.test {
                viewModel.insertAyaBookmark(bookmarkTypeId = 3)
                runCurrent()

                assertEquals(QuranPageEvent.ShowMessage(bookmarkSaved), awaitItem())
                assertEquals(listOf(AyaBookmark(7, 3, aya(7))), interactor.insertedBookmarks)
            }
        }

    @Test
    fun `insertAyaBookmark is saving until the interactor returns`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModelWithSelectedAya()
            val pending = CompletableDeferred<Unit>()
            interactor.onInsertAyaBookmark = { pending.await() }

            viewModel.insertAyaBookmark(1)
            runCurrent()
            assertTrue(viewModel.uiState.value.saving)

            pending.complete(Unit)
            runCurrent()
            assertFalse(viewModel.uiState.value.saving)
        }

    @Test
    fun `the selected aya's page is busy while its bookmark saves`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModelWithSelectedAya()
        interactor.onInsertAyaBookmark = { CompletableDeferred<Unit>().await() }

        viewModel.insertAyaBookmark(1)
        runCurrent()

        assertEquals(5, viewModel.uiState.value.busyPage)
    }

    @Test
    fun `no page is busy when nothing is saving`() = runTest(mainDispatcherRule.dispatcher) {
        assertNull(createViewModelWithSelectedAya().uiState.value.busyPage)
    }

    @Test
    fun `insertAyaBookmark failure shows the failure message and stops saving`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModelWithSelectedAya()
            val pending = CompletableDeferred<Unit>()
            interactor.onInsertAyaBookmark = {
                pending.await()
                throw IllegalStateException("db closed")
            }

            viewModel.events.test {
                viewModel.insertAyaBookmark(1)
                runCurrent()
                assertTrue(viewModel.uiState.value.saving)

                pending.complete(Unit)
                runCurrent()

                assertEquals(QuranPageEvent.ShowMessage(bookmarkFailed), awaitItem())
                assertFalse(viewModel.uiState.value.saving)
                assertEquals(emptyList<AyaBookmark>(), interactor.insertedBookmarks)
            }
        }

    @Test
    fun `insertAyaBookmark does nothing when no aya is selected`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()
            val savingStates = recordSavingStates(viewModel)

            viewModel.insertAyaBookmark(1)
            runCurrent()

            assertEquals(emptyList<AyaBookmark>(), interactor.insertedBookmarks)
            assertEquals(listOf(false), savingStates) // never became true
            viewModel.assertNoEvents()
        }

    // endregion

    // region addCustomBookmark

    @Test
    fun `addCustomBookmark saves a new type for the selected aya and shows the success message`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModelWithSelectedAya(aya(7))
            interactor.bookmarkTypes = listOf(type(1), type(2))
            viewModel.loadBookmarkTypes()
            runCurrent()

            viewModel.events.test {
                viewModel.addCustomBookmark("Memorize", colorIndex = 4)
                runCurrent()

                assertEquals(QuranPageEvent.ShowMessage(bookmarkSaved), awaitItem())
                assertEquals(
                    listOf(aya(7) to BookmarkType(3, "Memorize", 4)),
                    interactor.insertedCustomBookmarks
                )
            }
        }

    @Test
    fun `addCustomBookmark is saving until the interactor returns`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModelWithSelectedAya()
            val pending = CompletableDeferred<Unit>()
            interactor.onInsertCustomBookmark = { _, _ -> pending.await() }

            viewModel.addCustomBookmark("Memorize", 1)
            runCurrent()
            assertTrue(viewModel.uiState.value.saving)

            pending.complete(Unit)
            runCurrent()
            assertFalse(viewModel.uiState.value.saving)
        }

    @Test
    fun `addCustomBookmark failure shows the failure message and stops saving`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModelWithSelectedAya()
            val pending = CompletableDeferred<Unit>()
            interactor.onInsertCustomBookmark = { _, _ ->
                pending.await()
                throw IllegalStateException("db closed")
            }

            viewModel.events.test {
                viewModel.addCustomBookmark("Memorize", 1)
                runCurrent()
                assertTrue(viewModel.uiState.value.saving)

                pending.complete(Unit)
                runCurrent()

                assertEquals(QuranPageEvent.ShowMessage(bookmarkFailed), awaitItem())
                assertFalse(viewModel.uiState.value.saving)
            }
        }

    @Test
    fun `addCustomBookmark does nothing when no aya is selected`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()
            val savingStates = recordSavingStates(viewModel)

            viewModel.addCustomBookmark("Memorize", 1)
            runCurrent()

            assertEquals(emptyList<Pair<Aya, BookmarkType>>(), interactor.insertedCustomBookmarks)
            assertEquals(listOf(false), savingStates) // never became true
            viewModel.assertNoEvents()
        }

    @Test
    fun `KNOWN ISSUE addCustomBookmark derives the type id from stale state when types were never loaded`() =
        runTest(mainDispatcherRule.dispatcher) {
            // Three types already exist, but the ViewModel never loaded them, so it believes
            // there are none and proposes id 1, which collides with the existing type 1.
            interactor.bookmarkTypes = listOf(type(1), type(2), type(3))
            val viewModel = createViewModelWithSelectedAya()

            viewModel.addCustomBookmark("Memorize", 1)
            runCurrent()

            assertEquals(1, interactor.insertedCustomBookmarks.single().second.typeId)
        }

    @Test
    fun `KNOWN ISSUE addCustomBookmark reuses the same type id when called twice without reloading types`() =
        runTest(mainDispatcherRule.dispatcher) {
            interactor.bookmarkTypes = listOf(type(1), type(2))
            val viewModel = createViewModelWithSelectedAya()
            viewModel.loadBookmarkTypes()
            runCurrent()

            viewModel.addCustomBookmark("First", 1)
            runCurrent()
            viewModel.addCustomBookmark("Second", 2)
            runCurrent()

            assertEquals(listOf(3, 3), interactor.insertedCustomBookmarks.map { it.second.typeId })
        }

    // endregion

    // region loadBookmarkTypes

    @Test
    fun `loadBookmarkTypes updates the types`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()
            interactor.bookmarkTypes = listOf(type(1), type(2))

            viewModel.loadBookmarkTypes()
            runCurrent()

            assertEquals(listOf(type(1), type(2)), viewModel.uiState.value.bookmarkTypes)
        }

    @Test
    fun `loadBookmarkTypes opens the bookmark picker on the first type`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()

            viewModel.loadBookmarkTypes()
            runCurrent()

            assertEquals(BookmarkPicker(selectedType = 1), viewModel.uiState.value.bookmarkPicker)
        }

    @Test
    fun `loadBookmarkTypes failure keeps the types and does not show the picker`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()
            interactor.onGetBookmarkTypes = { throw IllegalStateException("db closed") }

            viewModel.loadBookmarkTypes()
            runCurrent()

            assertEquals(emptyList<BookmarkType>(), viewModel.uiState.value.bookmarkTypes)
            assertNull(viewModel.uiState.value.bookmarkPicker)
        }

    // endregion

    // region actions menu

    @Test
    fun `a long press on an aya opens the actions menu at the given y`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModelWithPage()

        viewModel.onLongPress(page = 5, index = 1, menuY = 420)

        assertEquals(420, viewModel.uiState.value.actionsMenuY)
    }

    @Test
    fun `a long press off the ayas leaves the actions menu closed`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModelWithPage()

        viewModel.onLongPress(page = 5, index = null, menuY = 420)

        assertNull(viewModel.uiState.value.actionsMenuY)
    }

    @Test
    fun `a long press on a page whose ayas did not load leaves the actions menu closed`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()

            viewModel.onLongPress(page = 5, index = 1, menuY = 420)

            assertNull(viewModel.uiState.value.actionsMenuY)
        }

    @Test
    fun `dismissActionsMenu closes the actions menu`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModelWithSelectedAya()

        viewModel.dismissActionsMenu()

        assertNull(viewModel.uiState.value.actionsMenuY)
    }

    @Test
    fun `the bookmark action closes the actions menu`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModelWithSelectedAya()

        viewModel.onBookmarkAction()

        assertNull(viewModel.uiState.value.actionsMenuY)
    }

    @Test
    fun `the bookmark action on a bookmarked aya removes its bookmark`() = runTest(mainDispatcherRule.dispatcher) {
        interactor.bookmarkTypeByAya[7] = BookmarkModel(1, 0)
        val viewModel = createViewModelWithSelectedAya(aya(7))

        viewModel.onBookmarkAction()
        runCurrent()

        assertEquals(listOf(7), interactor.removedBookmarkAyaIds)
    }

    @Test
    fun `the bookmark action on an aya without a bookmark opens the bookmark picker`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModelWithSelectedAya()

            viewModel.onBookmarkAction()
            runCurrent()

            assertNotNull(viewModel.uiState.value.bookmarkPicker)
        }

    // endregion

    // region bookmark picker

    /** Creates a ViewModel with aya 7 selected and the bookmark picker open. */
    private fun TestScope.createViewModelWithBookmarkPicker(): QuranPageViewModel {
        interactor.bookmarkTypes = listOf(type(1), type(2))
        val viewModel = createViewModelWithSelectedAya(aya(7))
        viewModel.loadBookmarkTypes()
        runCurrent()
        return viewModel
    }

    @Test
    fun `choosing a custom bookmark shows its fields`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModelWithBookmarkPicker()

        viewModel.chooseCustomBookmark()

        assertEquals(BookmarkPicker(custom = true, customShown = true), viewModel.uiState.value.bookmarkPicker)
    }

    @Test
    fun `selecting a type after choosing a custom bookmark keeps the custom fields shown`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModelWithBookmarkPicker()
            viewModel.chooseCustomBookmark()

            viewModel.selectBookmarkType(2)

            assertEquals(
                BookmarkPicker(selectedType = 2, custom = false, customShown = true),
                viewModel.uiState.value.bookmarkPicker,
            )
        }

    @Test
    fun `confirming a picked type bookmarks the aya with it`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModelWithBookmarkPicker()
        viewModel.selectBookmarkType(2)

        viewModel.confirmBookmark()
        runCurrent()

        assertEquals(listOf(2), interactor.insertedBookmarks.map { it.bookmarkTypeId })
    }

    @Test
    fun `confirming a bookmark closes the picker`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModelWithBookmarkPicker()

        viewModel.confirmBookmark()

        assertNull(viewModel.uiState.value.bookmarkPicker)
    }

    @Test
    fun `confirming a custom bookmark adds a type with its title and colour`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModelWithBookmarkPicker()
            viewModel.chooseCustomBookmark()
            viewModel.onCustomBookmarkTitleChange("Review")
            viewModel.selectCustomBookmarkColor(5)

            viewModel.confirmBookmark()
            runCurrent()

            assertEquals(listOf(BookmarkType(3, "Review", 5)), interactor.insertedCustomBookmarks.map { it.second })
        }

    @Test
    fun `confirming a custom bookmark without a title asks for one`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModelWithBookmarkPicker()
        viewModel.chooseCustomBookmark()

        viewModel.events.test {
            viewModel.confirmBookmark()

            assertEquals(QuranPageEvent.ShowMessage(enterBookmarkTitle), awaitItem())
        }
    }

    @Test
    fun `confirming a custom bookmark without a title keeps the picker open`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModelWithBookmarkPicker()
            viewModel.chooseCustomBookmark()

            viewModel.confirmBookmark()

            assertNotNull(viewModel.uiState.value.bookmarkPicker)
        }

    @Test
    fun `dismissBookmarkPicker closes the picker`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModelWithBookmarkPicker()

        viewModel.dismissBookmarkPicker()

        assertNull(viewModel.uiState.value.bookmarkPicker)
    }

    // endregion

    // region removeBookmark

    @Test
    fun `removeBookmark removes the selected aya's bookmark and emits BookmarkRemoved`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModelWithSelectedAya(aya(7))

            viewModel.events.test {
                viewModel.removeBookmark()
                runCurrent()

                assertEquals(QuranPageEvent.BookmarkRemoved, awaitItem())
                assertEquals(listOf(7), interactor.removedBookmarkAyaIds)
            }
        }

    @Test
    fun `removeBookmark is saving until the interactor returns`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModelWithSelectedAya()
            val pending = CompletableDeferred<Unit>()
            interactor.onRemoveBookmark = { pending.await() }

            viewModel.removeBookmark()
            runCurrent()
            assertTrue(viewModel.uiState.value.saving)

            pending.complete(Unit)
            runCurrent()
            assertFalse(viewModel.uiState.value.saving)
        }

    @Test
    fun `removeBookmark failure shows the removal failure message and stops saving`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModelWithSelectedAya()
            val pending = CompletableDeferred<Unit>()
            interactor.onRemoveBookmark = {
                pending.await()
                throw IllegalStateException("db closed")
            }

            viewModel.events.test {
                viewModel.removeBookmark()
                runCurrent()
                assertTrue(viewModel.uiState.value.saving)

                pending.complete(Unit)
                runCurrent()

                assertEquals(QuranPageEvent.ShowMessage(bookmarkRemoveFailed), awaitItem())
                assertFalse(viewModel.uiState.value.saving)
            }
        }

    @Test
    fun `removeBookmark does nothing when no aya is selected`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()
        val savingStates = recordSavingStates(viewModel)

        viewModel.removeBookmark()
        runCurrent()

        assertEquals(emptyList<Int>(), interactor.removedBookmarkAyaIds)
        assertEquals(listOf(false), savingStates) // never became true
        viewModel.assertNoEvents()
    }

    // endregion

    // region saveNote

    @Test
    fun `saveNote hands the note to the interactor`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()

        viewModel.saveNote(note(7, "remember"))
        runCurrent()

        assertEquals(listOf(note(7, "remember")), interactor.addedNotes)
    }

    @Test
    fun `saveNote is saving until the interactor returns`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()
        val pending = CompletableDeferred<Unit>()
        interactor.onAddNote = { pending.await() }

        viewModel.saveNote(note(7))
        runCurrent()
        assertTrue(viewModel.uiState.value.saving)

        pending.complete(Unit)
        runCurrent()
        assertFalse(viewModel.uiState.value.saving)
    }

    @Test
    fun `saveNote failure stops saving and shows no message`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()
        val pending = CompletableDeferred<Unit>()
        interactor.onAddNote = {
            pending.await()
            throw IllegalStateException("db closed")
        }

        viewModel.saveNote(note(7))
        runCurrent()
        assertTrue(viewModel.uiState.value.saving)

        pending.complete(Unit)
        runCurrent()

        assertFalse(viewModel.uiState.value.saving)
        viewModel.assertNoEvents()
    }

    // endregion

    private fun type(id: Int) = BookmarkType(id, "type $id", id)

    private fun note(ayaId: Int, text: String? = "note $ayaId") = Note(ayaId, 1, text, null)
}

/**
 * In-memory [QuranPageInteractor]. Every operation records its input and can be overridden with
 * a hook (`onX`) to suspend or throw.
 */
private class FakeQuranPageInteractor : QuranPageInteractor {

    val pageAyas = mutableMapOf<Int, List<Aya>>()
    val bookmarkTypeByAya = mutableMapOf<Int, BookmarkModel>()
    val notes = mutableMapOf<Int, Note>()
    var bookmarkTypes: List<BookmarkType> = emptyList()

    val requestedPages = mutableListOf<Int>()
    val insertedBookmarks = mutableListOf<AyaBookmark>()
    val insertedCustomBookmarks = mutableListOf<Pair<Aya, BookmarkType>>()
    val removedBookmarkAyaIds = mutableListOf<Int>()
    val addedNotes = mutableListOf<Note>()

    var onGetPageAyas: suspend (Int) -> List<Aya> = { pageAyas[it].orEmpty() }
    var onGetBookmarkType: suspend (Int) -> BookmarkModel? = { bookmarkTypeByAya[it] }
    var onInsertAyaBookmark: suspend (AyaBookmark) -> Unit = {}
    var onRemoveBookmark: suspend (Int) -> Unit = {}
    var onAddNote: suspend (Note) -> Unit = {}
    var onGetBookmarkTypes: suspend () -> List<BookmarkType> = { bookmarkTypes }
    var onInsertCustomBookmark: suspend (Aya, BookmarkType) -> Unit = { _, _ -> }

    override suspend fun getPageAyas(page: Int): List<Aya> {
        requestedPages += page
        return onGetPageAyas(page)
    }

    override suspend fun getBookmarkType(ayaId: Int): BookmarkModel? = onGetBookmarkType(ayaId)

    override suspend fun insertAyaBookmark(ayaBookmark: AyaBookmark) {
        onInsertAyaBookmark(ayaBookmark)
        insertedBookmarks += ayaBookmark
    }

    override suspend fun removeBookmark(ayaId: Int) {
        onRemoveBookmark(ayaId)
        removedBookmarkAyaIds += ayaId
    }

    override suspend fun addNote(note: Note) {
        onAddNote(note)
        addedNotes += note
    }

    override suspend fun checkAyaNote(ayaId: Int): Note? = notes[ayaId]

    override suspend fun getBookmarkTypes(): List<BookmarkType> = onGetBookmarkTypes()

    override suspend fun insertCustomBookmark(currentAya: Aya, type: BookmarkType) {
        onInsertCustomBookmark(currentAya, type)
        insertedCustomBookmarks += currentAya to type
    }
}
