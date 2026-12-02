package app.quranhub.feature.mushaf.viewmodel

import android.app.Application
import app.cash.turbine.test
import app.quranhub.R
import app.quranhub.core.data.local.entity.Aya
import app.quranhub.core.data.local.entity.TranslationBook
import app.quranhub.core.data.local.prefs.AppPreferencesManager
import app.quranhub.core.data.model.QuranPageInfo
import app.quranhub.core.data.model.SuraVersesNumber
import app.quranhub.feature.mushaf.interactor.Mus7fInteractor
import app.quranhub.feature.mushaf.viewmodel.MushafViewModel.MushafEvent
import app.quranhub.testutil.InMemoryPreferencesApplication
import app.quranhub.testutil.MainDispatcherRule
import app.quranhub.testutil.fakeApplication
import io.mockk.every
import kotlinx.coroutines.ExperimentalCoroutinesApi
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

@OptIn(ExperimentalCoroutinesApi::class)
class MushafViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(StandardTestDispatcher())

    private val pageInfoFailed = "page info failed"

    /** Backs the app's SharedPreferences with in-memory stores so `AppPreferencesManager` works. */
    private val preferences = InMemoryPreferencesApplication()
    private val application: Application = fakeApplication(
        strings = mapOf(R.string.page_info_failed to pageInfoFailed)
    ).also { app ->
        every { app.getSharedPreferences(any(), any()) } answers {
            preferences.getSharedPreferences(firstArg(), secondArg())
        }
    }
    private val interactor = FakeMus7fInteractor()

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
    private fun TestScope.createViewModel(): MushafViewModel {
        val viewModel = MushafViewModel(application, interactor)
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
    fun `zoom scale factor reads the persisted zoom setting`() = runTest(mainDispatcherRule.dispatcher) {
        AppPreferencesManager.persistQuranPageZoomScaleSetting(application, 1.25f)

        assertEquals(1.25f, createViewModel().quranPageZoomScaleFactor, 0f)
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

    // region loadPageInfo

    @Test
    fun `loadPageInfo queries the interactor with the inverted page index`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()

            viewModel.loadPageInfo(1)
            viewModel.loadPageInfo(604)
            viewModel.loadPageInfo(100)
            runCurrent()

            assertEquals(listOf(603, 0, 504), interactor.requestedPageInfos)
        }

    @Test
    fun `loadPageInfo updates the page info`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()
        interactor.pageInfo = QuranPageInfo(juz = 3, sura = 2)

        viewModel.loadPageInfo(50)
        runCurrent()

        assertEquals(QuranPageInfo(juz = 3, sura = 2), viewModel.uiState.value.pageInfo)
    }

    @Test
    fun `loadPageInfo keeps the previous page info when none is found`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()
            interactor.pageInfo = QuranPageInfo(juz = 3, sura = 2)
            viewModel.loadPageInfo(50)
            runCurrent()
            interactor.pageInfo = null

            viewModel.loadPageInfo(51)
            runCurrent()

            assertEquals(QuranPageInfo(juz = 3, sura = 2), viewModel.uiState.value.pageInfo)
            viewModel.assertNoEvents()
        }

    @Test
    fun `loadPageInfo failure shows the page info message and keeps the previous info`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()
            interactor.pageInfo = QuranPageInfo(juz = 3, sura = 2)
            viewModel.loadPageInfo(50)
            runCurrent()
            interactor.onGetPageInfo = { throw IllegalStateException("db closed") }

            viewModel.events.test {
                viewModel.loadPageInfo(51)
                runCurrent()

                assertEquals(MushafEvent.ShowMessage(pageInfoFailed), awaitItem())
                assertEquals(QuranPageInfo(juz = 3, sura = 2), viewModel.uiState.value.pageInfo)
            }
        }

    // endregion

    // region tafseer and translation books

    @Test
    fun `getAyaTafseer emits the tafseer text`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()
        interactor.tafseers[7] = "tafseer of 7"

        viewModel.events.test {
            viewModel.getAyaTafseer(7)
            runCurrent()

            assertEquals(MushafEvent.AyaTafseerLoaded("tafseer of 7"), awaitItem())
        }
    }

    @Test
    fun `getAyaTafseer emits nothing when there is no tafseer`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()

        viewModel.getAyaTafseer(7)
        runCurrent()

        viewModel.assertNoEvents()
    }

    @Test
    fun `getAyaTafseer failure shows the page info message`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()
        interactor.onGetAyaTafseer = { throw IllegalStateException("db closed") }

        viewModel.events.test {
            viewModel.getAyaTafseer(7)
            runCurrent()

            assertEquals(MushafEvent.ShowMessage(pageInfoFailed), awaitItem())
        }
    }

    @Test
    fun `loadTafseerBook opens the book's translation database and emits the book`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()
            interactor.tafseerBooks["t1"] = book("t1")

            viewModel.events.test {
                viewModel.loadTafseerBook("t1")
                runCurrent()

                assertEquals(MushafEvent.TranslationBookLoaded(book("t1")), awaitItem())
                assertEquals(listOf("db_t1"), interactor.initializedTranslationDbs)
            }
        }

    @Test
    fun `loadTafseerBook emits NoTranslationBooks and opens no database when the book is missing`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()

            viewModel.events.test {
                viewModel.loadTafseerBook("missing")
                runCurrent()

                assertEquals(MushafEvent.NoTranslationBooks, awaitItem())
                assertEquals(emptyList<String>(), interactor.initializedTranslationDbs)
            }
        }

    @Test
    fun `loadTafseerBook failure emits NoTranslationBooks`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()
        interactor.onGetTafseerBook = { throw IllegalStateException("db closed") }

        viewModel.events.test {
            viewModel.loadTafseerBook("t1")
            runCurrent()

            assertEquals(MushafEvent.NoTranslationBooks, awaitItem())
        }
    }

    @Test
    fun `selectTranslationBook opens the book's translation database and emits the book`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()

            viewModel.events.test {
                viewModel.selectTranslationBook(book("t2"))
                runCurrent()

                assertEquals(MushafEvent.TranslationBookLoaded(book("t2")), awaitItem())
                assertEquals(listOf("db_t2"), interactor.initializedTranslationDbs)
            }
        }

    // endregion

    // region recorder

    @Test
    fun `checkAyaHasRecorder emits the recorder path when one exists`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()
            interactor.recorderPaths[7] = "/records/7.3gp"

            viewModel.events.test {
                viewModel.checkAyaHasRecorder(7)
                runCurrent()

                assertEquals(MushafEvent.AyaRecorderFound("/records/7.3gp"), awaitItem())
            }
        }

    @Test
    fun `checkAyaHasRecorder stays silent when the aya has no recorder`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()

            viewModel.checkAyaHasRecorder(7)
            runCurrent()

            viewModel.assertNoEvents()
        }

    @Test
    fun `checkAyaHasRecorder failure is swallowed without emitting`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()
            interactor.onCheckAyaHasRecorder = { throw IllegalStateException("db closed") }

            viewModel.checkAyaHasRecorder(7)
            runCurrent()

            viewModel.assertNoEvents()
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

    // region page and notification lookups

    @Test
    fun `getFromAyaPage emits the page of the aya`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()
        interactor.ayaPages[7] = 42

        viewModel.events.test {
            viewModel.getFromAyaPage(7)
            runCurrent()

            assertEquals(MushafEvent.FromAyaPageLoaded(42), awaitItem())
        }
    }

    @Test
    fun `getFromAyaPage emits nothing for an unknown aya`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()

        viewModel.getFromAyaPage(7)
        runCurrent()

        viewModel.assertNoEvents()
    }

    @Test
    fun `getFromAyaPage failure is swallowed without emitting`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()
        interactor.onGetFromAyaPage = { throw IllegalStateException("db closed") }

        viewModel.getFromAyaPage(7)
        runCurrent()

        viewModel.assertNoEvents()
    }

    @Test
    fun `getNotificationAya emits the aya`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()
        interactor.ayas[7] = aya(7)

        viewModel.events.test {
            viewModel.getNotificationAya(7)
            runCurrent()

            assertEquals(MushafEvent.NotificationAyaLoaded(aya(7)), awaitItem())
        }
    }

    @Test
    fun `getNotificationAya emits nothing for an unknown aya`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()

        viewModel.getNotificationAya(7)
        runCurrent()

        viewModel.assertNoEvents()
    }

    @Test
    fun `getNotificationAya failure is swallowed without emitting`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()
        interactor.onGetAya = { throw IllegalStateException("db closed") }

        viewModel.getNotificationAya(7)
        runCurrent()

        viewModel.assertNoEvents()
    }

    // endregion
}

/** In-memory [Mus7fInteractor]; each operation can be overridden with an `onX` hook to throw. */
private class FakeMus7fInteractor : Mus7fInteractor {

    var pageInfo: QuranPageInfo? = null
    val tafseers = mutableMapOf<Int, String>()
    val tafseerBooks = mutableMapOf<String, TranslationBook>()
    var pageSuras: ArrayList<ArrayList<Int>> = arrayListOf()
    var suraVersesNumbers: ArrayList<SuraVersesNumber> = arrayListOf()
    val recorderPaths = mutableMapOf<Int, String>()
    val ayaPages = mutableMapOf<Int, Int>()
    val ayas = mutableMapOf<Int, Aya>()

    val requestedPageInfos = mutableListOf<Int>()
    val initializedTranslationDbs = mutableListOf<String>()

    var onGetPageInfo: suspend (Int) -> QuranPageInfo? = { pageInfo }
    var onGetAyaTafseer: suspend (Int) -> String? = { tafseers[it] }
    var onGetTafseerBook: suspend (String) -> TranslationBook? = { tafseerBooks[it] }
    var onGetPageSuras: suspend () -> ArrayList<ArrayList<Int>> = { pageSuras }
    var onGetSuraNumofVerses: suspend () -> ArrayList<SuraVersesNumber> = { suraVersesNumbers }
    var onCheckAyaHasRecorder: suspend (Int) -> String? = { recorderPaths[it] }
    var onSaveRecorderPath: suspend (Int, String) -> Unit = { id, path -> recorderPaths[id] = path }
    var onDeleteAyaVoiceRecorder: suspend (Int) -> Unit = { recorderPaths.remove(it) }
    var onGetFromAyaPage: suspend (Int) -> Int? = { ayaPages[it] }
    var onGetAya: suspend (Int) -> Aya? = { ayas[it] }

    override suspend fun getPageInfo(currentPage: Int): QuranPageInfo? {
        requestedPageInfos += currentPage
        return onGetPageInfo(currentPage)
    }

    override suspend fun getAyaTafseer(ayaId: Int): String? = onGetAyaTafseer(ayaId)

    override suspend fun getTafseerBook(currentTafsserId: String): TranslationBook? =
        onGetTafseerBook(currentTafsserId)

    override fun initTranslationDB(dbName: String) {
        initializedTranslationDbs += dbName
    }

    override suspend fun getPageSuras(): ArrayList<ArrayList<Int>> = onGetPageSuras()

    override suspend fun checkAyaHasRecorder(id: Int): String? = onCheckAyaHasRecorder(id)

    override suspend fun saveRecorderPath(ayaId: Int, recorderPath: String) =
        onSaveRecorderPath(ayaId, recorderPath)

    override suspend fun deleteAyaVoiceRecorder(ayaId: Int) = onDeleteAyaVoiceRecorder(ayaId)

    override suspend fun getSuraNumofVerses(): ArrayList<SuraVersesNumber> = onGetSuraNumofVerses()

    override suspend fun getFromAyaPage(fromAya: Int): Int? = onGetFromAyaPage(fromAya)

    override suspend fun getAya(currentAyaId: Int): Aya? = onGetAya(currentAyaId)
}
