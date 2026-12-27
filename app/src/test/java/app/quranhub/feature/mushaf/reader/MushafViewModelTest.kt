package app.quranhub.feature.mushaf.reader

import android.app.Application
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import app.cash.turbine.test
import app.quranhub.R
import app.quranhub.core.data.local.entity.Aya
import app.quranhub.core.data.local.entity.TranslationBook
import app.quranhub.core.data.local.prefs.AppPreferencesManager
import app.quranhub.core.data.model.QuranPageInfo
import app.quranhub.core.data.model.SuraVersesNumber
import app.quranhub.feature.mushaf.audio.RepeatModel
import app.quranhub.feature.mushaf.reader.MushafViewModel.MushafEvent
import app.quranhub.feature.mushaf.reader.MushafViewModel.ShowcaseStep
import app.quranhub.feature.mushaf.reader.MushafViewModel.TranslationPanel
import app.quranhub.testutil.InMemoryPreferencesApplication
import app.quranhub.testutil.MainDispatcherRule
import app.quranhub.testutil.fakeApplication
import io.mockk.every
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MushafViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(StandardTestDispatcher())

    private val pageInfoFailed = "page info failed"
    private val dataFailed = "data failed"
    private val noBooks = "no downloaded books"
    private val chooseBook = "choose a book"
    private val muyassar = "muyassar"
    private val repeatInvalid = "enter a valid aya"

    /** Backs the app's SharedPreferences with in-memory stores so `AppPreferencesManager` works. */
    private val preferences = InMemoryPreferencesApplication()
    private val application: Application = fakeApplication(
        strings = mapOf(
            R.string.page_info_failed to pageInfoFailed,
            R.string.no_downloaded_books to noBooks,
            R.string.data_failed to dataFailed,
            R.string.choose_book to chooseBook,
            R.string.translation_muyassar to muyassar,
            R.string.enter_valid_aya to repeatInvalid,
        ),
        stringArrays = mapOf(R.array.sura_name to arrayOf("Al-Fatihah", "Al-Baqarah")),
    ).also { app ->
        every { app.getSharedPreferences(any(), any()) } answers {
            preferences.getSharedPreferences(firstArg(), secondArg())
        }
    }
    private val interactor = FakeMushafInteractor()

    private fun aya(id: Int) = Aya(
        id = id, sura = 1, suraAya = id, text = "text $id", pureText = "pure $id", page = 1,
        amount = 0.0, juz = 1, x = 0, y = 0, xw = 0, yw = 0, tafseer = ""
    )

    private fun book(id: String = "book") = TranslationBook(
        id = id, name = "name $id", author = "author", language = "en",
        fileDownloadPath = "path", databaseName = "db_$id", downloadStatus = 0,
        downloadLevelPercentage = 0
    )

    /** Creates the ViewModel and lets its initial loads finish. */
    private fun TestScope.createViewModel(
        initialPage: Int = 1,
        savedState: SavedStateHandle = SavedStateHandle(mapOf(MushafViewModel.ARG_INIT_PAGE to initialPage)),
    ): MushafViewModel {
        val viewModel = MushafViewModel(application, savedState, interactor)
        runCurrent()
        return viewModel
    }

    private suspend fun MushafViewModel.assertNoEvents() {
        events.test { expectNoEvents() }
    }

    // region init

    @Test
    fun `night mode starts off when the preference was never set`() = runTest(mainDispatcherRule.dispatcher) {
        assertFalse(createViewModel().uiState.value.nightMode)
    }

    @Test
    fun `night mode starts on when the preference is on`() = runTest(mainDispatcherRule.dispatcher) {
        AppPreferencesManager.persistNightModeSetting(application, true)

        assertTrue(createViewModel().uiState.value.nightMode)
    }

    @Test
    fun `bars are visible initially`() = runTest(mainDispatcherRule.dispatcher) {
        assertTrue(createViewModel().uiState.value.barsVisible)
    }

    @Test
    fun `init loads the page suras and sura verse counts`() = runTest(mainDispatcherRule.dispatcher) {
        interactor.pageSuras = arrayListOf(arrayListOf(1), arrayListOf(1, 2))
        interactor.suraVersesNumbers = arrayListOf(SuraVersesNumber(1, 7), SuraVersesNumber(2, 286))

        val state = createViewModel().uiState.value

        assertEquals(arrayListOf(arrayListOf(1), arrayListOf(1, 2)), state.pageSuras)
        assertEquals(arrayListOf(SuraVersesNumber(1, 7), SuraVersesNumber(2, 286)), state.suraVersesNumbers)
        assertNull(state.pageInfo)
    }

    @Test
    fun `init failures leave page suras and verse counts unset without emitting events`() =
        runTest(mainDispatcherRule.dispatcher) {
            interactor.onGetPageSuras = { throw IllegalStateException("db closed") }
            interactor.onGetSuraNumofVerses = { throw IllegalStateException("db closed") }

            val viewModel = createViewModel()

            assertNull(viewModel.uiState.value.pageSuras)
            assertNull(viewModel.uiState.value.suraVersesNumbers)
            viewModel.assertNoEvents()
        }

    @Test
    fun `each orientation starts at its persisted zoom setting`() = runTest(mainDispatcherRule.dispatcher) {
        AppPreferencesManager.persistQuranPageZoomScaleSetting(application, landscape = false, scale = 1.25f)
        AppPreferencesManager.persistQuranPageZoomScaleSetting(application, landscape = true, scale = 1.1f)

        val state = createViewModel().uiState.value

        assertEquals(1.25f, state.zoom(landscape = false), 0f)
        assertEquals(1.1f, state.zoom(landscape = true), 0f)
    }

    // endregion

    // region night mode and bars

    @Test
    fun `toggleNightMode turns night mode on and persists it`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()

        viewModel.toggleNightMode()

        assertTrue(viewModel.uiState.value.nightMode)
        assertTrue(AppPreferencesManager.getNightModeSetting(application))
    }

    @Test
    fun `toggleNightMode twice turns night mode back off and persists it`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()

            viewModel.toggleNightMode()
            viewModel.toggleNightMode()

            assertFalse(viewModel.uiState.value.nightMode)
            assertFalse(AppPreferencesManager.getNightModeSetting(application))
        }

    @Test
    fun `toggleNightMode from a persisted on state turns it off`() = runTest(mainDispatcherRule.dispatcher) {
        AppPreferencesManager.persistNightModeSetting(application, true)
        val viewModel = createViewModel()

        viewModel.toggleNightMode()

        assertFalse(viewModel.uiState.value.nightMode)
        assertFalse(AppPreferencesManager.getNightModeSetting(application))
    }

    @Test
    fun `toggleBars hides the bars and toggling again shows them`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()

        viewModel.toggleBars()
        assertFalse(viewModel.uiState.value.barsVisible)

        viewModel.toggleBars()
        assertTrue(viewModel.uiState.value.barsVisible)
    }

    @Test
    fun `toggleBars does not touch night mode`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()

        viewModel.toggleBars()

        assertFalse(viewModel.uiState.value.nightMode)
    }

    // endregion

    // region page

    @Test
    fun `the reader starts on the initial page`() = runTest(mainDispatcherRule.dispatcher) {
        assertEquals(224, createViewModel(initialPage = 224).uiState.value.page)
    }

    @Test
    fun `the reader starts on the first page without a start page argument`() =
        runTest(mainDispatcherRule.dispatcher) {
            assertEquals(1, createViewModel(savedState = SavedStateHandle()).uiState.value.page)
        }

    @Test
    fun `the default ViewModel factory finds the constructor that reads the start page`() {
        MushafViewModel::class.java.getConstructor(Application::class.java, SavedStateHandle::class.java)
    }

    @Test
    fun `a saved page wins over the initial page`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel(
            savedState = SavedStateHandle(mapOf(MushafViewModel.ARG_INIT_PAGE to 1, "page" to 224)),
        )

        assertEquals(224, viewModel.uiState.value.page)
    }

    @Test
    fun `init loads the info of the starting page by its page number`() =
        runTest(mainDispatcherRule.dispatcher) {
            createViewModel(initialPage = 224)

            assertEquals(listOf(224), interactor.requestedPageInfos)
        }

    @Test
    fun `init stores the starting page as the last read page`() = runTest(mainDispatcherRule.dispatcher) {
        createViewModel(initialPage = 224)

        assertEquals(224, AppPreferencesManager.getLastReadPage(application))
    }

    @Test
    fun `goToPage moves to the page`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel(initialPage = 10)

        viewModel.goToPage(11, animate = true)

        assertEquals(11, viewModel.uiState.value.page)
    }

    @Test
    fun `goToPage keeps whether the move is animated`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel(initialPage = 10)

        viewModel.goToPage(11, animate = true)

        assertTrue(viewModel.uiState.value.animatePageChange)
    }

    @Test
    fun `goToPage below page one goes to page one`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel(initialPage = 10)

        viewModel.goToPage(0, animate = false)

        assertEquals(1, viewModel.uiState.value.page)
    }

    @Test
    fun `goToPage loads the page info of the new page`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel(initialPage = 10)
        interactor.pageInfo = QuranPageInfo(juz = 3, sura = 2)

        viewModel.goToPage(50, animate = false)
        runCurrent()

        assertEquals(listOf(10, 50), interactor.requestedPageInfos)
        assertEquals(QuranPageInfo(juz = 3, sura = 2), viewModel.uiState.value.pageInfo)
    }

    @Test
    fun `goToPage stores the page as the last read page`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel(initialPage = 10)

        viewModel.goToPage(50, animate = false)

        assertEquals(50, AppPreferencesManager.getLastReadPage(application))
    }

    @Test
    fun `goToPage saves the page for a recreated reader`() = runTest(mainDispatcherRule.dispatcher) {
        val savedState = SavedStateHandle()
        val viewModel = createViewModel(initialPage = 10, savedState = savedState)

        viewModel.goToPage(50, animate = false)

        assertEquals(50, createViewModel(initialPage = 10, savedState = savedState).uiState.value.page)
    }

    @Test
    fun `goToPage announces the page change`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel(initialPage = 10)

        viewModel.events.test {
            viewModel.goToPage(50, animate = false)

            assertEquals(MushafEvent.PageChanged(50), awaitItem())
        }
    }

    @Test
    fun `goToPage to the current page changes nothing`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel(initialPage = 10)

        viewModel.goToPage(10, animate = true)
        runCurrent()

        assertFalse(viewModel.uiState.value.animatePageChange)
        assertEquals(listOf(10), interactor.requestedPageInfos)
        viewModel.assertNoEvents()
    }

    @Test
    fun `a settled swipe moves to the page without animating`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel(initialPage = 10)
        viewModel.goToPage(11, animate = true)
        viewModel.onPageSettled(11)

        viewModel.onPageSettled(12)

        assertEquals(12, viewModel.uiState.value.page)
        assertFalse(viewModel.uiState.value.animatePageChange)
    }

    @Test
    fun `a jump leaves the page unsettled until the pager reaches it`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel(initialPage = 10)
        viewModel.onPageSettled(10)

        viewModel.goToPage(50, animate = false)

        assertFalse(viewModel.uiState.value.pageSettled)
    }

    @Test
    fun `the pager reaching a jump's page settles it`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel(initialPage = 10)
        viewModel.goToPage(50, animate = false)

        viewModel.onPageSettled(50)

        assertTrue(viewModel.uiState.value.pageSettled)
    }

    @Test
    fun `a settled page short of a jump's page is ignored`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel(initialPage = 10)
        viewModel.goToPage(50, animate = false)

        viewModel.onPageSettled(10)

        assertEquals(50, viewModel.uiState.value.page)
        assertFalse(viewModel.uiState.value.pageSettled)
    }

    @Test
    fun `a jump before the pager's first settle is not undone by its start page`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel(initialPage = 1)
            viewModel.onPagerAttached()
            viewModel.goToPage(224, animate = false)

            viewModel.onPageSettled(1)

            assertEquals(224, viewModel.uiState.value.page)
        }

    @Test
    fun `a recreated pager starting on another page keeps the reader's page`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel(initialPage = 224)
            viewModel.onPageSettled(224)

            viewModel.onPagerAttached()
            viewModel.onPageSettled(1)

            assertEquals(224, viewModel.uiState.value.page)
        }

    @Test
    fun `a recreated pager on the reader's page settles it`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel(initialPage = 224)

        viewModel.onPagerAttached()
        viewModel.onPageSettled(224)

        assertTrue(viewModel.uiState.value.pageSettled)
    }

    @Test
    fun `a drag during a jump lets the pager settle on another page`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel(initialPage = 10)
        viewModel.goToPage(11, animate = true)

        viewModel.onPagerDragged()
        viewModel.onPageSettled(9)

        assertEquals(9, viewModel.uiState.value.page)
    }

    @Test
    fun `no pager scroll is needed when the pager shows the reader's page`() =
        runTest(mainDispatcherRule.dispatcher) {
            assertNull(createViewModel(initialPage = 10).pagerScroll(10))
        }

    @Test
    fun `a seekbar jump scrolls the pager without animating`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel(initialPage = 10)

        viewModel.goToPage(300, animate = false)

        assertEquals(MushafViewModel.PagerScroll(300, animate = false), viewModel.pagerScroll(10))
    }

    @Test
    fun `an audio page turn animates the pager`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel(initialPage = 10)

        viewModel.goToPage(11, animate = true)

        assertEquals(MushafViewModel.PagerScroll(11, animate = true), viewModel.pagerScroll(10))
    }

    @Test
    fun `a settled swipe on the current page changes nothing`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel(initialPage = 10)

        viewModel.onPageSettled(10)
        runCurrent()

        assertEquals(listOf(10), interactor.requestedPageInfos)
        viewModel.assertNoEvents()
    }

    @Test
    fun `page info not found keeps the previous page info`() = runTest(mainDispatcherRule.dispatcher) {
        interactor.pageInfo = QuranPageInfo(juz = 3, sura = 2)
        val viewModel = createViewModel(initialPage = 10)
        interactor.pageInfo = null

        viewModel.goToPage(11, animate = false)
        runCurrent()

        assertEquals(QuranPageInfo(juz = 3, sura = 2), viewModel.uiState.value.pageInfo)
    }

    @Test
    fun `page info failure shows the page info message and keeps the previous info`() =
        runTest(mainDispatcherRule.dispatcher) {
            interactor.pageInfo = QuranPageInfo(juz = 3, sura = 2)
            val viewModel = createViewModel(initialPage = 10)
            interactor.onGetPageInfo = { throw IllegalStateException("db closed") }

            viewModel.events.test {
                viewModel.goToPage(11, animate = false)
                runCurrent()

                assertEquals(MushafEvent.PageChanged(11), awaitItem())
                assertEquals(MushafEvent.ShowMessage(pageInfoFailed), awaitItem())
                assertEquals(QuranPageInfo(juz = 3, sura = 2), viewModel.uiState.value.pageInfo)
            }
        }

    // endregion

    // region zoom

    @Test
    fun `zoomIn enlarges the page by one step and persists it`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()

        viewModel.zoomIn(landscape = false)

        assertEquals(1.05f, viewModel.uiState.value.portraitZoom, 0f)
        assertEquals(1.05f, AppPreferencesManager.getQuranPageZoomScaleSetting(application, landscape = false), 0f)
    }

    @Test
    fun `zoomOut shrinks the page by one step and persists it`() = runTest(mainDispatcherRule.dispatcher) {
        AppPreferencesManager.persistQuranPageZoomScaleSetting(application, landscape = false, scale = 1.25f)
        val viewModel = createViewModel()

        viewModel.zoomOut(landscape = false)

        assertEquals(1.2f, viewModel.uiState.value.portraitZoom, 0f)
        assertEquals(1.2f, AppPreferencesManager.getQuranPageZoomScaleSetting(application, landscape = false), 0f)
    }

    @Test
    fun `zoomOut stops at the normal size`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()

        viewModel.zoomOut(landscape = false)

        assertEquals(1f, viewModel.uiState.value.portraitZoom, 0f)
    }

    @Test
    fun `zoomIn stops at the largest size`() = runTest(mainDispatcherRule.dispatcher) {
        AppPreferencesManager.persistQuranPageZoomScaleSetting(application, landscape = false, scale = 1.5f)
        val viewModel = createViewModel()

        viewModel.zoomIn(landscape = false)

        assertEquals(1.5f, viewModel.uiState.value.portraitZoom, 0f)
    }

    @Test
    fun `zooming in landscape leaves the portrait zoom`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()

        viewModel.zoomIn(landscape = true)

        assertEquals(1.05f, viewModel.uiState.value.landscapeZoom, 0f)
        assertEquals(1f, viewModel.uiState.value.portraitZoom, 0f)
        assertEquals(1.05f, AppPreferencesManager.getQuranPageZoomScaleSetting(application, landscape = true), 0f)
        assertEquals(1f, AppPreferencesManager.getQuranPageZoomScaleSetting(application, landscape = false), 0f)
    }

    @Test
    fun `zooming portrait out to the normal size leaves the landscape zoom`() = runTest(mainDispatcherRule.dispatcher) {
        AppPreferencesManager.persistQuranPageZoomScaleSetting(application, landscape = false, scale = 1.05f)
        AppPreferencesManager.persistQuranPageZoomScaleSetting(application, landscape = true, scale = 1.05f)
        val viewModel = createViewModel()

        viewModel.zoomOut(landscape = false)

        assertEquals(1f, viewModel.uiState.value.portraitZoom, 0f)
        assertEquals(1.05f, viewModel.uiState.value.landscapeZoom, 0f)
        assertEquals(1.05f, AppPreferencesManager.getQuranPageZoomScaleSetting(application, landscape = true), 0f)
    }

    // endregion

    // region translation panel

    private fun ayaWithTafseer(id: Int) = aya(id).copy(sura = 2, suraAya = id + 10, tafseer = "own tafseer of $id")

    private fun chooseTranslation(language: String, bookId: String? = null) {
        AppPreferencesManager.persistQuranTranslationLanguage(application, language)
        if (bookId != null) AppPreferencesManager.persistQuranTranslationBook(application, bookId)
    }

    @Test
    fun `the translation panel names the default muyassar book`() = runTest(mainDispatcherRule.dispatcher) {
        assertEquals(muyassar, createViewModel().uiState.value.translation.bookName)
    }

    @Test
    fun `opening the translation in Arabic without a book shows the aya's own tafseer`() =
        runTest(mainDispatcherRule.dispatcher) {
            chooseTranslation("ar")
            val viewModel = createViewModel()

            viewModel.openTranslation(ayaWithTafseer(7))
            runCurrent()

            assertEquals(
                TranslationPanel(open = true, text = "own tafseer of 7", bookName = muyassar, canStep = true),
                viewModel.uiState.value.translation,
            )
        }

    @Test
    fun `opening the translation with a chosen book shows the book's tafseer`() =
        runTest(mainDispatcherRule.dispatcher) {
            chooseTranslation("en", bookId = "t1")
            interactor.tafseerBooks["t1"] = book("t1")
            interactor.tafseers[7] = "book tafseer of 7"
            val viewModel = createViewModel()

            viewModel.openTranslation(ayaWithTafseer(7))
            runCurrent()

            assertEquals(
                TranslationPanel(open = true, text = "book tafseer of 7", bookName = "name t1", canStep = true),
                viewModel.uiState.value.translation,
            )
        }

    @Test
    fun `opening the translation with a chosen book reads the book's translation database`() =
        runTest(mainDispatcherRule.dispatcher) {
            chooseTranslation("en", bookId = "t1")
            interactor.tafseerBooks["t1"] = book("t1")
            val viewModel = createViewModel()

            viewModel.openTranslation(ayaWithTafseer(7))
            runCurrent()

            assertEquals(listOf("db_t1"), interactor.readTranslationDbs)
        }

    @Test
    fun `opening the translation again reuses the loaded book`() = runTest(mainDispatcherRule.dispatcher) {
        chooseTranslation("en", bookId = "t1")
        interactor.tafseerBooks["t1"] = book("t1")
        interactor.tafseers[8] = "book tafseer of 8"
        val viewModel = createViewModel()
        viewModel.openTranslation(ayaWithTafseer(7))
        runCurrent()
        interactor.onGetTafseerBook = { throw IllegalStateException("book loaded twice") }

        viewModel.openTranslation(ayaWithTafseer(8))
        runCurrent()

        assertEquals("book tafseer of 8", viewModel.uiState.value.translation.text)
    }

    @Test
    fun `opening the translation without a chosen book outside Arabic shows the no books message`() =
        runTest(mainDispatcherRule.dispatcher) {
            chooseTranslation("en")
            val viewModel = createViewModel()

            viewModel.openTranslation(ayaWithTafseer(7))
            runCurrent()

            assertEquals(
                TranslationPanel(open = true, text = noBooks, bookName = chooseBook),
                viewModel.uiState.value.translation,
            )
        }

    @Test
    fun `a chosen book missing from the database shows the no books message`() =
        runTest(mainDispatcherRule.dispatcher) {
            chooseTranslation("en", bookId = "missing")
            val viewModel = createViewModel()

            viewModel.openTranslation(ayaWithTafseer(7))
            runCurrent()

            assertEquals(
                TranslationPanel(open = true, text = noBooks, bookName = chooseBook),
                viewModel.uiState.value.translation,
            )
        }

    @Test
    fun `a chosen book missing from the database shows the aya's own tafseer in Arabic`() =
        runTest(mainDispatcherRule.dispatcher) {
            chooseTranslation("ar", bookId = "missing")
            val viewModel = createViewModel()

            viewModel.openTranslation(ayaWithTafseer(7))
            runCurrent()

            assertEquals(
                TranslationPanel(open = true, text = "own tafseer of 7", bookName = muyassar, canStep = true),
                viewModel.uiState.value.translation,
            )
        }

    @Test
    fun `a chosen book missing from the database is no longer chosen`() = runTest(mainDispatcherRule.dispatcher) {
        chooseTranslation("en", bookId = "missing")
        val viewModel = createViewModel()

        viewModel.openTranslation(ayaWithTafseer(7))
        runCurrent()

        assertNull(AppPreferencesManager.getQuranTranslationBook(application))
    }

    @Test
    fun `a missing book opens no translation database`() = runTest(mainDispatcherRule.dispatcher) {
        chooseTranslation("en", bookId = "missing")
        val viewModel = createViewModel()

        viewModel.openTranslation(ayaWithTafseer(7))
        runCurrent()

        assertEquals(emptyList<String>(), interactor.readTranslationDbs)
    }

    @Test
    fun `a book that fails to load shows the no books message`() = runTest(mainDispatcherRule.dispatcher) {
        chooseTranslation("en", bookId = "t1")
        interactor.onGetTafseerBook = { throw IllegalStateException("db closed") }
        val viewModel = createViewModel()

        viewModel.openTranslation(ayaWithTafseer(7))
        runCurrent()

        assertEquals(noBooks, viewModel.uiState.value.translation.text)
    }

    @Test
    fun `the translation panel stays closed while the tafseer loads`() = runTest(mainDispatcherRule.dispatcher) {
        chooseTranslation("en", bookId = "t1")
        interactor.tafseerBooks["t1"] = book("t1")
        interactor.onGetAyaTafseer = { CompletableDeferred<String>().await() }
        val viewModel = createViewModel()

        viewModel.openTranslation(ayaWithTafseer(7))
        runCurrent()

        assertEquals(
            TranslationPanel(loading = true, bookName = "name t1", canStep = true),
            viewModel.uiState.value.translation,
        )
    }

    @Test
    fun `the translation panel peeks once the tafseer arrives`() = runTest(mainDispatcherRule.dispatcher) {
        chooseTranslation("en", bookId = "t1")
        interactor.tafseerBooks["t1"] = book("t1")
        val gate = CompletableDeferred<String>()
        interactor.onGetAyaTafseer = { gate.await() }
        val viewModel = createViewModel()
        viewModel.openTranslation(ayaWithTafseer(7))
        runCurrent()

        gate.complete("book tafseer of 7")
        runCurrent()

        assertTrue(viewModel.uiState.value.translation.open)
    }

    @Test
    fun `an aya the book has no tafseer for says so in the panel`() = runTest(mainDispatcherRule.dispatcher) {
        chooseTranslation("en", bookId = "t1")
        interactor.tafseerBooks["t1"] = book("t1")
        val viewModel = createViewModel()

        viewModel.openTranslation(ayaWithTafseer(7))
        runCurrent()

        assertEquals(
            TranslationPanel(open = true, text = dataFailed, bookName = "name t1", canStep = true),
            viewModel.uiState.value.translation,
        )
    }

    @Test
    fun `a tafseer that can't be read says so in the panel`() = runTest(mainDispatcherRule.dispatcher) {
        chooseTranslation("en", bookId = "t1")
        interactor.tafseerBooks["t1"] = book("t1")
        interactor.onGetAyaTafseer = { throw IllegalStateException("db closed") }
        val viewModel = createViewModel()

        viewModel.openTranslation(ayaWithTafseer(7))
        runCurrent()

        assertEquals(
            TranslationPanel(open = true, text = dataFailed, bookName = "name t1", canStep = true),
            viewModel.uiState.value.translation,
        )
    }

    @Test
    fun `a book chosen elsewhere replaces the loaded one`() = runTest(mainDispatcherRule.dispatcher) {
        chooseTranslation("en", bookId = "t1")
        interactor.tafseerBooks["t1"] = book("t1")
        interactor.tafseerBooks["t2"] = book("t2")
        val viewModel = createViewModel()
        viewModel.openTranslation(ayaWithTafseer(7))
        runCurrent()
        chooseTranslation("en", bookId = "t2")

        viewModel.openTranslation(ayaWithTafseer(7))
        runCurrent()

        assertEquals("name t2", viewModel.uiState.value.translation.bookName)
        assertEquals(listOf("db_t1", "db_t2"), interactor.readTranslationDbs)
    }

    @Test
    fun `a book that fails to load doesn't show the one before it`() = runTest(mainDispatcherRule.dispatcher) {
        chooseTranslation("en", bookId = "t1")
        interactor.tafseerBooks["t1"] = book("t1")
        val viewModel = createViewModel()
        viewModel.openTranslation(ayaWithTafseer(7))
        runCurrent()
        chooseTranslation("en", bookId = "t2")
        interactor.onGetTafseerBook = { throw IllegalStateException("db closed") }

        viewModel.openTranslation(ayaWithTafseer(7))
        runCurrent()

        assertEquals(chooseBook, viewModel.uiState.value.translation.bookName)
    }

    @Test
    fun `changing to Arabic goes back to the aya's own tafseer`() = runTest(mainDispatcherRule.dispatcher) {
        chooseTranslation("en", bookId = "t1")
        interactor.tafseerBooks["t1"] = book("t1")
        val viewModel = createViewModel()
        viewModel.openTranslation(ayaWithTafseer(7))
        runCurrent()
        chooseTranslation("ar")

        viewModel.openTranslation(ayaWithTafseer(7))
        runCurrent()

        assertEquals(
            TranslationPanel(open = true, text = "own tafseer of 7", bookName = muyassar, canStep = true),
            viewModel.uiState.value.translation,
        )
    }

    @Test
    fun `more after changing to Arabic opens the default book`() = runTest(mainDispatcherRule.dispatcher) {
        chooseTranslation("en", bookId = "t1")
        interactor.tafseerBooks["t1"] = book("t1")
        val viewModel = createViewModel()
        viewModel.openTranslation(ayaWithTafseer(7))
        runCurrent()
        chooseTranslation("ar")
        viewModel.openTranslation(ayaWithTafseer(7))
        runCurrent()

        viewModel.events.test {
            viewModel.onTranslationMore()

            assertEquals(MushafEvent.OpenTafseerScreen("Al-Baqarah", 2, "default", muyassar, 17), awaitItem())
        }
    }

    @Test
    fun `changing to a language without a book stops the panel's stepping`() = runTest(mainDispatcherRule.dispatcher) {
        chooseTranslation("ar")
        val viewModel = createViewModel()
        viewModel.openTranslation(ayaWithTafseer(7))
        runCurrent()
        chooseTranslation("en")

        viewModel.openTranslation(ayaWithTafseer(7))
        runCurrent()

        assertEquals(
            TranslationPanel(open = true, text = noBooks, bookName = chooseBook),
            viewModel.uiState.value.translation,
        )
    }

    @Test
    fun `a slow tafseer doesn't replace the one stepped to since`() = runTest(mainDispatcherRule.dispatcher) {
        chooseTranslation("en", bookId = "t1")
        interactor.tafseerBooks["t1"] = book("t1")
        val slow = CompletableDeferred<String>()
        interactor.onGetAyaTafseer = { if (it == 7) slow.await() else "book tafseer of $it" }
        val viewModel = createViewModel()
        viewModel.openTranslation(ayaWithTafseer(7))
        runCurrent()

        viewModel.stepTranslation(ayaWithTafseer(8))
        slow.complete("book tafseer of 7")
        runCurrent()

        assertEquals("book tafseer of 8", viewModel.uiState.value.translation.text)
    }

    @Test
    fun `a page change while the tafseer loads keeps the panel closed`() = runTest(mainDispatcherRule.dispatcher) {
        chooseTranslation("en", bookId = "t1")
        interactor.tafseerBooks["t1"] = book("t1")
        val slow = CompletableDeferred<String>()
        interactor.onGetAyaTafseer = { slow.await() }
        val viewModel = createViewModel(initialPage = 10)
        viewModel.openTranslation(ayaWithTafseer(7))
        runCurrent()

        viewModel.goToPage(11, animate = false)
        slow.complete("book tafseer of 7")
        runCurrent()

        assertEquals(false to false, viewModel.uiState.value.translation.run { open to loading })
    }

    @Test
    fun `a page change keeps the panel closed when the tafseer's read fails later`() =
        runTest(mainDispatcherRule.dispatcher) {
            chooseTranslation("en", bookId = "t1")
            interactor.tafseerBooks["t1"] = book("t1")
            val viewModel = createViewModel(initialPage = 10)
            val slow = CompletableDeferred<Unit>()
            interactor.onGetAyaTafseer = { withContext(NonCancellable) { slow.await(); error("broken file") } }
            viewModel.openTranslation(ayaWithTafseer(7))
            runCurrent()
            viewModel.goToPage(11, animate = false)

            slow.complete(Unit)
            runCurrent()

            assertFalse(viewModel.uiState.value.translation.open)
        }

    @Test
    fun `the books are closed with the ViewModel`() = runTest(mainDispatcherRule.dispatcher) {
        val store = ViewModelStore().apply { put("mushaf", createViewModel()) }

        store.clear()

        assertTrue(interactor.closed)
    }

    @Test
    fun `selecting a translation book shows the panel's aya from it`() = runTest(mainDispatcherRule.dispatcher) {
        chooseTranslation("ar")
        interactor.tafseers[7] = "book tafseer of 7"
        val viewModel = createViewModel()
        viewModel.openTranslation(ayaWithTafseer(7))
        runCurrent()

        viewModel.selectTranslationBook(book("t2"))
        runCurrent()

        assertEquals(
            TranslationPanel(open = true, text = "book tafseer of 7", bookName = "name t2", canStep = true),
            viewModel.uiState.value.translation,
        )
    }

    @Test
    fun `stepping the translation without a book shows the aya's own tafseer`() =
        runTest(mainDispatcherRule.dispatcher) {
            chooseTranslation("ar")
            val viewModel = createViewModel()
            viewModel.openTranslation(ayaWithTafseer(7))

            viewModel.stepTranslation(ayaWithTafseer(8))
            runCurrent()

            assertEquals("own tafseer of 8", viewModel.uiState.value.translation.text)
        }

    @Test
    fun `stepping the translation with a book shows the aya's tafseer from it`() =
        runTest(mainDispatcherRule.dispatcher) {
            chooseTranslation("en", bookId = "t1")
            interactor.tafseerBooks["t1"] = book("t1")
            interactor.tafseers[8] = "book tafseer of 8"
            val viewModel = createViewModel()
            viewModel.openTranslation(ayaWithTafseer(7))
            runCurrent()

            viewModel.stepTranslation(ayaWithTafseer(8))
            runCurrent()

            assertEquals("book tafseer of 8", viewModel.uiState.value.translation.text)
        }

    @Test
    fun `closeTranslation closes the panel`() = runTest(mainDispatcherRule.dispatcher) {
        chooseTranslation("ar")
        val viewModel = createViewModel()
        viewModel.openTranslation(ayaWithTafseer(7))

        viewModel.closeTranslation()

        assertFalse(viewModel.uiState.value.translation.open)
    }

    @Test
    fun `a page change closes the translation panel`() = runTest(mainDispatcherRule.dispatcher) {
        chooseTranslation("ar")
        val viewModel = createViewModel(initialPage = 10)
        viewModel.openTranslation(ayaWithTafseer(7))

        viewModel.goToPage(11, animate = false)

        assertFalse(viewModel.uiState.value.translation.open)
    }

    @Test
    fun `more opens the tafseer screen at the panel's aya in the default book`() =
        runTest(mainDispatcherRule.dispatcher) {
            chooseTranslation("ar")
            val viewModel = createViewModel()
            viewModel.openTranslation(ayaWithTafseer(7))

            viewModel.events.test {
                viewModel.onTranslationMore()
                runCurrent()

                assertEquals(
                    MushafEvent.OpenTafseerScreen("Al-Baqarah", 2, "default", muyassar, 17),
                    awaitItem(),
                )
            }
        }

    @Test
    fun `more opens the tafseer screen in the loaded book`() = runTest(mainDispatcherRule.dispatcher) {
        chooseTranslation("en", bookId = "t1")
        interactor.tafseerBooks["t1"] = book("t1")
        val viewModel = createViewModel()
        viewModel.openTranslation(ayaWithTafseer(7))
        runCurrent()

        viewModel.events.test {
            viewModel.onTranslationMore()
            runCurrent()

            assertEquals(MushafEvent.OpenTafseerScreen("Al-Baqarah", 2, "db_t1", "name t1", 17), awaitItem())
        }
    }

    // endregion

    // region audio popup

    @Test
    fun `showAudioPopup opens the popup`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()

        viewModel.showAudioPopup()

        assertTrue(viewModel.uiState.value.audioPopup.open)
    }

    @Test
    fun `showAudioPopup hides the bars`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()

        viewModel.showAudioPopup()

        assertFalse(viewModel.uiState.value.barsVisible)
    }

    @Test
    fun `stopAudio closes the popup and forgets its playback and recording`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()
            viewModel.showAudioPopup()
            viewModel.setAudioPlaying(true)
            viewModel.setAudioAya(aya(7))

            viewModel.stopAudio()

            assertEquals(MushafViewModel.AudioPopup(), viewModel.uiState.value.audioPopup)
        }

    @Test
    fun `the audio follows the pages while the open popup plays`() {
        assertTrue(MushafViewModel.AudioPopup(open = true, playing = true).followsPages)
    }

    @Test
    fun `the audio does not follow the pages once the popup closed`() {
        assertFalse(MushafViewModel.AudioPopup(open = false, playing = true).followsPages)
    }

    @Test
    fun `the audio does not follow the pages while paused`() {
        assertFalse(MushafViewModel.AudioPopup(open = true, playing = false).followsPages)
    }

    // endregion

    // region showcase

    private val seenShowcases get() = preferences.preferences("PrefShowCaseView")

    private fun markSeen(step: ShowcaseStep) = seenShowcases.edit().putBoolean(step.seenKey, true).apply()

    @Test
    fun `the top bar's first placement shows the sura name step`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()

        viewModel.onTopBarPlaced()

        assertEquals(ShowcaseStep.SuraName, viewModel.uiState.value.showcase)
    }

    @Test
    fun `showing a step marks it seen under the old showcase key`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()

        viewModel.onTopBarPlaced()

        assertTrue(seenShowcases.getBoolean("sura_name_showcase", false))
    }

    @Test
    fun `tapping the sura name step shows the page step`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()
        viewModel.onTopBarPlaced()

        viewModel.onShowcaseTapped()

        assertEquals(ShowcaseStep.Page, viewModel.uiState.value.showcase)
    }

    @Test
    fun `the page step is marked seen under the old showcase key`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()
        viewModel.onTopBarPlaced()

        viewModel.onShowcaseTapped()

        assertTrue(seenShowcases.getBoolean("aya_longclick_showcase", false))
    }

    @Test
    fun `tapping the page step ends the showcase`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()
        viewModel.onTopBarPlaced()
        viewModel.onShowcaseTapped()

        viewModel.onShowcaseTapped()

        assertNull(viewModel.uiState.value.showcase)
    }

    @Test
    fun `a seen sura name step is skipped`() = runTest(mainDispatcherRule.dispatcher) {
        markSeen(ShowcaseStep.SuraName)
        val viewModel = createViewModel()

        viewModel.onTopBarPlaced()

        assertEquals(ShowcaseStep.Page, viewModel.uiState.value.showcase)
    }

    @Test
    fun `a seen page step is skipped after the sura name step`() = runTest(mainDispatcherRule.dispatcher) {
        markSeen(ShowcaseStep.Page)
        val viewModel = createViewModel()
        viewModel.onTopBarPlaced()

        viewModel.onShowcaseTapped()

        assertNull(viewModel.uiState.value.showcase)
    }

    @Test
    fun `nothing is shown once both steps were seen`() = runTest(mainDispatcherRule.dispatcher) {
        markSeen(ShowcaseStep.SuraName)
        markSeen(ShowcaseStep.Page)
        val viewModel = createViewModel()

        viewModel.onTopBarPlaced()

        assertNull(viewModel.uiState.value.showcase)
    }

    @Test
    fun `a later placement of the top bar keeps the step on screen`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()
        viewModel.onTopBarPlaced()

        viewModel.onTopBarPlaced()

        assertEquals(ShowcaseStep.SuraName, viewModel.uiState.value.showcase)
    }

    @Test
    fun `a finished showcase stops reading the seen flags`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()
        viewModel.onTopBarPlaced()
        viewModel.onShowcaseTapped()
        viewModel.onShowcaseTapped()
        seenShowcases.edit().clear().apply()

        viewModel.onTopBarPlaced()

        assertNull(viewModel.uiState.value.showcase)
    }

    @Test
    fun `a showcase seen in full before stops reading the seen flags`() = runTest(mainDispatcherRule.dispatcher) {
        markSeen(ShowcaseStep.SuraName)
        markSeen(ShowcaseStep.Page)
        val viewModel = createViewModel()
        viewModel.onTopBarPlaced()
        seenShowcases.edit().clear().apply()

        viewModel.onTopBarPlaced()

        assertNull(viewModel.uiState.value.showcase)
    }

    // endregion

    // region seekbar

    @Test
    fun `an even page lies on the left`() = runTest(mainDispatcherRule.dispatcher) {
        assertTrue(createViewModel(initialPage = 224).uiState.value.pageOnLeft)
    }

    @Test
    fun `an odd page lies on the right`() = runTest(mainDispatcherRule.dispatcher) {
        assertFalse(createViewModel(initialPage = 223).uiState.value.pageOnLeft)
    }

    @Test
    fun `seeking shows the sought page`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel(initialPage = 10)

        viewModel.onSeek(300)

        assertEquals(300, viewModel.uiState.value.seekPage)
    }

    @Test
    fun `seeking lists the suras on the sought page`() = runTest(mainDispatcherRule.dispatcher) {
        interactor.pageSuras = arrayListOf(arrayListOf(1), arrayListOf(1), arrayListOf(1, 2))
        val viewModel = createViewModel()

        viewModel.onSeek(2)

        assertEquals(listOf(1, 2), viewModel.uiState.value.seekSuras)
    }

    @Test
    fun `finishing a seek goes to the sought page without animating`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel(initialPage = 10)
        viewModel.onSeek(300)

        viewModel.onSeekFinished()

        assertEquals(MushafViewModel.PagerScroll(300, animate = false), viewModel.pagerScroll(10))
    }

    @Test
    fun `the sought page still shows just under a second after the seek finishes`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel(initialPage = 10)
            viewModel.onSeek(300)
            viewModel.onSeekFinished()

            advanceTimeBy(999)

            assertEquals(300, viewModel.uiState.value.seekPage)
        }

    @Test
    fun `the sought page hides a second after the seek finishes`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel(initialPage = 10)
        viewModel.onSeek(300)
        viewModel.onSeekFinished()

        advanceTimeBy(1001)

        assertNull(viewModel.uiState.value.seekPage)
    }

    @Test
    fun `seeking again within the second keeps the sought page`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel(initialPage = 10)
        viewModel.onSeek(300)
        viewModel.onSeekFinished()
        advanceTimeBy(500)

        viewModel.onSeek(310)
        advanceTimeBy(1000)

        assertEquals(310, viewModel.uiState.value.seekPage)
    }

    // endregion

    // region repeat dialog

    /** Creates the ViewModel with suras of 7 and 286 ayas loaded. */
    private fun TestScope.createViewModelWithSuras(savedState: SavedStateHandle = SavedStateHandle()): MushafViewModel {
        interactor.suraVersesNumbers = arrayListOf(SuraVersesNumber(1, 7), SuraVersesNumber(2, 286))
        return createViewModel(savedState = savedState)
    }

    @Test
    fun `openRepeat opens the repeat dialog from the aya`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModelWithSuras()

        viewModel.openRepeat(aya(3))

        assertEquals(AyaRepeatForm.startingAt(listOf(7, 286), 1, 3), viewModel.uiState.value.repeatForm)
    }

    @Test
    fun `openRepeat before the sura verse counts load leaves the dialog closed`() =
        runTest(mainDispatcherRule.dispatcher) {
            interactor.onGetSuraNumofVerses = { throw IllegalStateException("db closed") }
            val viewModel = createViewModel()

            viewModel.openRepeat(aya(3))

            assertNull(viewModel.uiState.value.repeatForm)
        }

    @Test
    fun `editRepeat edits the repeat form`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModelWithSuras()
        viewModel.openRepeat(aya(3))

        viewModel.editRepeat { it.withDelay("4") }

        assertEquals("4", viewModel.uiState.value.repeatForm?.delay)
    }

    @Test
    fun `dismissRepeat closes the repeat dialog`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModelWithSuras()
        viewModel.openRepeat(aya(3))

        viewModel.dismissRepeat()

        assertNull(viewModel.uiState.value.repeatForm)
    }

    /** Opens a valid repeat from aya 3 of sura 1 and returns the repeat it starts. */
    private fun MushafViewModel.openValidRepeat(): RepeatModel {
        openRepeat(aya(3))
        return (uiState.value.repeatForm!!.validate() as AyaRepeatForm.Result.Valid).repeat
    }

    @Test
    fun `confirming a valid repeat starts it`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModelWithSuras()
        val repeat = viewModel.openValidRepeat()

        viewModel.events.test {
            viewModel.confirmRepeat()

            assertEquals(MushafEvent.StartRepeat(repeat), awaitItem())
        }
    }

    @Test
    fun `confirming a valid repeat closes the dialog`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModelWithSuras()
        viewModel.openRepeat(aya(3))

        viewModel.confirmRepeat()

        assertNull(viewModel.uiState.value.repeatForm)
    }

    @Test
    fun `confirming an invalid repeat shows why`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModelWithSuras()
        viewModel.openRepeat(aya(3))
        viewModel.editRepeat { it.withToAya("9") }

        viewModel.events.test {
            viewModel.confirmRepeat()

            assertEquals(MushafEvent.ShowMessage(repeatInvalid), awaitItem())
        }
    }

    @Test
    fun `confirming an invalid repeat keeps the dialog open`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModelWithSuras()
        viewModel.openRepeat(aya(3))
        viewModel.editRepeat { it.withToAya("9") }

        viewModel.confirmRepeat()

        assertNotNull(viewModel.uiState.value.repeatForm)
    }

    // endregion

    // region recorder

    @Test
    fun `setAudioAya points the popup at the aya and its page`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()

        viewModel.setAudioAya(aya(7).copy(page = 9))

        assertEquals(7 to 9, viewModel.uiState.value.audioPopup.run { ayaId to ayaPage })
    }

    @Test
    fun `setAudioAya finds the aya's recording`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()
        interactor.recorderPaths[7] = "/records/7.3gp"

        viewModel.setAudioAya(aya(7))
        runCurrent()

        assertTrue(viewModel.uiState.value.audioPopup.hasRecorder)
    }

    @Test
    fun `setAudioAya forgets the recording of the aya before it`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()
        interactor.recorderPaths[7] = "/records/7.3gp"
        viewModel.setAudioAya(aya(7))
        runCurrent()

        viewModel.setAudioAya(aya(8))

        assertFalse(viewModel.uiState.value.audioPopup.hasRecorder)
    }

    @Test
    fun `a recording found late isn't shown on the next aya`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()
        val found = CompletableDeferred<String?>()
        interactor.onCheckAyaHasRecorder = { if (it == 7) found.await() else null }

        viewModel.setAudioAya(aya(7))
        viewModel.setAudioAya(aya(8))
        runCurrent()
        found.complete("/records/7.3gp")
        runCurrent()

        assertFalse(viewModel.uiState.value.audioPopup.hasRecorder)
    }

    @Test
    fun `setAudioAya with a failing lookup shows no recording`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()
        interactor.onCheckAyaHasRecorder = { throw IllegalStateException("db closed") }

        viewModel.setAudioAya(aya(7))
        runCurrent()

        assertFalse(viewModel.uiState.value.audioPopup.hasRecorder)
    }

    @Test
    fun `saveRecorderPath hands the path to the interactor`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()

        viewModel.saveRecorderPath(7, "/records/7.3gp")
        runCurrent()

        assertEquals(mapOf(7 to "/records/7.3gp"), interactor.recorderPaths)
    }

    @Test
    fun `saveRecorderPath failure is swallowed without emitting`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()
        interactor.onSaveRecorderPath = { _, _ -> throw IllegalStateException("db closed") }

        viewModel.saveRecorderPath(7, "/records/7.3gp")
        runCurrent()

        viewModel.assertNoEvents()
    }

    @Test
    fun `deleteAyaVoiceRecorder removes the aya's recorder`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()
        interactor.recorderPaths[7] = "/records/7.3gp"
        interactor.recorderPaths[8] = "/records/8.3gp"

        viewModel.deleteAyaVoiceRecorder(7)
        runCurrent()

        assertEquals(mapOf(8 to "/records/8.3gp"), interactor.recorderPaths)
    }

    @Test
    fun `deleteAyaVoiceRecorder failure is swallowed without emitting`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()
            interactor.onDeleteAyaVoiceRecorder = { throw IllegalStateException("db closed") }

            viewModel.deleteAyaVoiceRecorder(7)
            runCurrent()

            viewModel.assertNoEvents()
        }

    // endregion

    // region opening aya and downloads

    @Test
    fun `an aya waiting for its download is taken once`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()
        viewModel.onAudioDownloadStarted(7)

        assertEquals(listOf(7, null), List(2) { viewModel.takeDownloadedAya() })
    }

    @Test
    fun `a failed aya lookup finds nothing`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()
        interactor.onGetAya = { throw IllegalStateException("db closed") }

        assertNull(viewModel.getAya(7))
    }

    @Test
    fun `the opening aya is taken once`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()
        viewModel.takeOpeningAya()

        assertFalse(viewModel.takeOpeningAya())
    }

    @Test
    fun `the opening aya is first taken by a new reader`() = runTest(mainDispatcherRule.dispatcher) {
        assertTrue(createViewModel().takeOpeningAya())
    }

    @Test
    fun `a recreated reader does not take its opening aya again`() = runTest(mainDispatcherRule.dispatcher) {
        val savedState = SavedStateHandle()
        createViewModel(savedState = savedState).takeOpeningAya()

        assertFalse(createViewModel(savedState = savedState).takeOpeningAya())
    }

    // endregion
}

/** In-memory [MushafInteractor]; each operation can be overridden with an `onX` hook to throw. */
internal class FakeMushafInteractor : MushafInteractor {

    var pageInfo: QuranPageInfo? = null
    val tafseers = mutableMapOf<Int, String>()
    val tafseerBooks = mutableMapOf<String, TranslationBook>()
    var pageSuras: ArrayList<ArrayList<Int>> = arrayListOf()
    var suraVersesNumbers: ArrayList<SuraVersesNumber> = arrayListOf()
    val recorderPaths = mutableMapOf<Int, String>()
    val ayas = mutableMapOf<Int, Aya>()

    val requestedPageInfos = mutableListOf<Int>()
    val readTranslationDbs = mutableListOf<String>()
    var closed = false

    var onGetPageInfo: suspend (Int) -> QuranPageInfo? = { pageInfo }
    var onGetAyaTafseer: suspend (Int) -> String? = { tafseers[it] }
    var onGetTafseerBook: suspend (String) -> TranslationBook? = { tafseerBooks[it] }
    var onGetPageSuras: suspend () -> ArrayList<ArrayList<Int>> = { pageSuras }
    var onGetSuraNumofVerses: suspend () -> ArrayList<SuraVersesNumber> = { suraVersesNumbers }
    var onCheckAyaHasRecorder: suspend (Int) -> String? = { recorderPaths[it] }
    var onSaveRecorderPath: suspend (Int, String) -> Unit = { id, path -> recorderPaths[id] = path }
    var onDeleteAyaVoiceRecorder: suspend (Int) -> Unit = { recorderPaths.remove(it) }
    var onGetAya: suspend (Int) -> Aya? = { ayas[it] }

    override suspend fun getPageInfo(currentPage: Int): QuranPageInfo? {
        requestedPageInfos += currentPage
        return onGetPageInfo(currentPage)
    }

    override suspend fun getAyaTafseer(bookDbName: String, ayaId: Int): String? {
        readTranslationDbs += bookDbName
        return onGetAyaTafseer(ayaId)
    }

    override suspend fun getTafseerBook(currentTafsserId: String): TranslationBook? =
        onGetTafseerBook(currentTafsserId)

    override suspend fun getPageSuras(): ArrayList<ArrayList<Int>> = onGetPageSuras()

    override suspend fun checkAyaHasRecorder(id: Int): String? = onCheckAyaHasRecorder(id)

    override suspend fun saveRecorderPath(ayaId: Int, recorderPath: String) =
        onSaveRecorderPath(ayaId, recorderPath)

    override suspend fun deleteAyaVoiceRecorder(ayaId: Int) = onDeleteAyaVoiceRecorder(ayaId)

    override suspend fun getSuraNumofVerses(): ArrayList<SuraVersesNumber> = onGetSuraNumofVerses()

    override suspend fun getAya(currentAyaId: Int): Aya? = onGetAya(currentAyaId)

    override fun close() {
        closed = true
    }
}
