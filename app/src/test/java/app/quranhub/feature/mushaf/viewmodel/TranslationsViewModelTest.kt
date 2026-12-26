package app.quranhub.feature.mushaf.viewmodel

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import app.quranhub.core.data.download.TranslationDownload
import app.quranhub.core.data.download.TranslationDownloads
import app.quranhub.core.data.local.entity.TranslationBook
import app.quranhub.core.data.local.prefs.AppPreferencesManager
import app.quranhub.core.data.repository.RemoteTranslationBooks
import app.quranhub.core.data.util.NetworkUtil
import app.quranhub.feature.mushaf.interactor.TranslationsInteractor
import app.quranhub.feature.mushaf.viewmodel.TranslationsViewModel.TranslationsEvent
import app.quranhub.feature.mushaf.viewmodel.TranslationsViewModel.TranslationsUiState
import app.quranhub.testutil.InMemoryPreferencesApplication
import app.quranhub.testutil.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TranslationsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(StandardTestDispatcher())

    private val application = InMemoryPreferencesApplication()
    private val remote = FakeRemoteTranslationBooks()
    private val local = FakeTranslationsInteractor()
    private val downloads = FakeTranslationDownloads()
    private var online = true

    /** (id, status, percentage) of each listed book, in list order. */
    private data class Row(val id: String, val status: Int, val percent: Int)

    private fun book(
        id: String,
        status: Int = NetworkUtil.STATUS_NOT_DOWNLOADED,
        percent: Int = 0,
        name: String = "Book $id",
        author: String = "Author $id"
    ) = TranslationBook(
        id = id, name = name, author = author, language = "en",
        fileDownloadPath = "https://example.com/$id.db", databaseName = "$id.db",
        downloadStatus = status, downloadLevelPercentage = percent
    )

    private fun downloaded(id: String) = book(id, NetworkUtil.STATUS_DOWNLOADED, 100)

    private fun TranslationsViewModel.rows() =
        uiState.value.translations.map { Row(it.id, it.downloadStatus, it.downloadLevelPercentage) }

    private fun notDownloaded(id: String) = Row(id, NetworkUtil.STATUS_NOT_DOWNLOADED, 0)

    private fun downloading(id: String, percent: Int) = Row(id, NetworkUtil.STATUS_DOWNLOADING, percent)

    private fun TestScope.createViewModel(
        languageCode: String? = "en",
        savedState: SavedStateHandle = SavedStateHandle()
    ): TranslationsViewModel {
        val viewModel = TranslationsViewModel(application, languageCode, savedState, remote, local, downloads) { online }
        runCurrent()
        return viewModel
    }

    private fun TestScope.createWith(
        remoteBooks: List<TranslationBook> = emptyList(),
        localBooks: List<TranslationBook> = emptyList()
    ): TranslationsViewModel {
        remote.books.value = remoteBooks
        local.books.value = localBooks
        return createViewModel()
    }

    private fun running(id: String, percent: Int) = TranslationDownload(id, percent, failed = false)

    private fun failed(id: String) = TranslationDownload(id, percent = 0, failed = true)

    private fun TestScope.showDownloads(vararg shown: TranslationDownload) {
        downloads.downloads.value = shown.toList()
        runCurrent()
    }

    private fun TranslationsViewModel.clickAction(id: String) =
        onActionClick(uiState.value.translations.first { it.id == id })

    // region listing

    @Test
    fun `initial state is loading with an empty list`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = TranslationsViewModel(application, "en", SavedStateHandle(), remote, local, downloads)

            assertTrue(viewModel.uiState.value.loading)
            assertTrue(viewModel.uiState.value.translations.isEmpty())
        }

    @Test
    fun `loading ends once the remote books arrive`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createWith(remoteBooks = listOf(book("a")))

            assertFalse(viewModel.uiState.value.loading)
        }

    @Test
    fun `remote books are listed as not downloaded`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createWith(remoteBooks = listOf(book("a"), book("b")))

            assertEquals(listOf(notDownloaded("a"), notDownloaded("b")), viewModel.rows())
        }

    @Test
    fun `local books come first followed by remote books that are not local`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createWith(
                remoteBooks = listOf(book("a"), book("b"), book("c")),
                localBooks = listOf(downloaded("c"))
            )

            assertEquals(
                listOf(Row("c", NetworkUtil.STATUS_DOWNLOADED, 100), notDownloaded("a"), notDownloaded("b")),
                viewModel.rows()
            )
        }

    @Test
    fun `a book that is both local and remote is listed once using the local copy`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createWith(
                remoteBooks = listOf(book("a", name = "Remote name")),
                localBooks = listOf(book("a", NetworkUtil.STATUS_DOWNLOADED, 100, name = "Local name"))
            )

            assertEquals(1, viewModel.uiState.value.translations.size)
            assertEquals("Local name", viewModel.uiState.value.translations.single().name)
            assertEquals(NetworkUtil.STATUS_DOWNLOADED, viewModel.uiState.value.translations.single().downloadStatus)
        }

    @Test
    fun `local books are listed even when the remote list is empty`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createWith(localBooks = listOf(downloaded("x"), downloaded("y")))

            assertEquals(listOf("x", "y"), viewModel.rows().map { it.id })
        }

    @Test
    fun `the listing updates when the local books change`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createWith(remoteBooks = listOf(book("a"), book("b")))

            local.books.value = listOf(downloaded("b"))
            runCurrent()

            assertEquals(listOf("b", "a"), viewModel.rows().map { it.id })
        }

    @Test
    fun `the listing updates when the remote books change`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createWith(remoteBooks = listOf(book("a")))

            remote.books.value = listOf(book("a"), book("b"))
            runCurrent()

            assertEquals(listOf("a", "b"), viewModel.rows().map { it.id })
        }

    @Test
    fun `both sources are queried with the requested language`() =
        runTest(mainDispatcherRule.dispatcher) {
            createViewModel(languageCode = "fr")

            assertEquals(listOf("fr"), remote.requestedLanguages)
            assertEquals(listOf<String?>("fr"), local.requestedLanguages)
        }

    // endregion

    // region fetch failure

    @Test
    fun `a failing remote fetch stops loading and reports FetchFailed`() =
        runTest(mainDispatcherRule.dispatcher) {
            remote.failure = IllegalStateException("firestore unavailable")
            val viewModel = createViewModel()

            assertFalse(viewModel.uiState.value.loading)
            viewModel.events.test {
                assertEquals(TranslationsEvent.FetchFailed, awaitItem())
                expectNoEvents()
            }
        }

    @Test
    fun `no remote books, as without a connection, reports FetchFailed until some arrive`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()

            viewModel.events.test {
                assertEquals(TranslationsEvent.FetchFailed, awaitItem())
                remote.books.value = listOf(book("a"))
                runCurrent()
                expectNoEvents()
            }
            assertEquals(listOf("a"), viewModel.rows().map { it.id })
        }

    @Test
    fun `a failing remote fetch still lists the local books`() =
        runTest(mainDispatcherRule.dispatcher) {
            remote.failure = IllegalStateException("firestore unavailable")
            local.books.value = listOf(downloaded("x"))
            val viewModel = createViewModel()

            assertEquals(listOf("x"), viewModel.rows().map { it.id })
        }

    @Test
    fun `a null language code reports FetchFailed without querying the remote`() =
        runTest(mainDispatcherRule.dispatcher) {
            // Reached via a NullPointerException from `languageCode!!` that the generic catch in
            // fetchTranslationBooks() swallows; an explicit null check would be cleaner.
            // The user-visible outcome (FetchFailed, no crash) is what is asserted here.
            val viewModel = createViewModel(languageCode = null)

            assertTrue(remote.requestedLanguages.isEmpty())
            assertFalse(viewModel.uiState.value.loading)
            viewModel.events.test {
                assertEquals(TranslationsEvent.FetchFailed, awaitItem())
            }
        }

    @Test
    fun `a null language code still queries the local books with null`() =
        runTest(mainDispatcherRule.dispatcher) {
            createViewModel(languageCode = null)

            assertEquals(listOf<String?>(null), local.requestedLanguages)
        }

    // endregion

    // region downloads

    @Test
    fun `the action on a book that is not downloaded starts its download`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createWith(remoteBooks = listOf(book("a"), book("b")))

            viewModel.clickAction("b")

            assertEquals(listOf("start b"), downloads.calls)
        }

    @Test
    fun `the action on a downloading book cancels it`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createWith(remoteBooks = listOf(book("a"), book("b")))
            showDownloads(running("a", 20))

            viewModel.clickAction("a")

            assertEquals(listOf("cancel a"), downloads.calls)
        }

    @Test
    fun `the action on a downloaded book does nothing`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createWith(localBooks = listOf(downloaded("a")))

            viewModel.clickAction("a")

            assertTrue(downloads.calls.isEmpty())
        }

    @Test
    fun `starting a download offline reports NoInternet instead`() =
        runTest(mainDispatcherRule.dispatcher) {
            online = false
            val viewModel = createWith(remoteBooks = listOf(book("a")))

            viewModel.events.test {
                viewModel.clickAction("a")

                assertEquals(TranslationsEvent.NoInternet, awaitItem())
            }
            assertTrue(downloads.calls.isEmpty())
        }

    @Test
    fun `a running download shows on its book only`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createWith(remoteBooks = listOf(book("a"), book("b")))

            showDownloads(running("a", 42))

            assertEquals(listOf(downloading("a", 42), notDownloaded("b")), viewModel.rows())
        }

    @Test
    fun `a download without a connection shows as waiting and can be cancelled`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createWith(remoteBooks = listOf(book("a")))
            showDownloads(TranslationDownload("a", percent = -1, waiting = true))

            viewModel.clickAction("a")

            assertEquals(listOf(Row("a", NetworkUtil.STATUS_WAITING, -1)), viewModel.rows())
            assertEquals(listOf("cancel a"), downloads.calls)
        }

    @Test
    fun `a download that was already running shows when the screen opens`() =
        runTest(mainDispatcherRule.dispatcher) {
            showDownloads(running("a", 42))

            val viewModel = createWith(remoteBooks = listOf(book("a")))

            assertEquals(listOf(downloading("a", 42)), viewModel.rows())
        }

    @Test
    fun `a running download stays shown when the listing changes`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createWith(remoteBooks = listOf(book("a")))
            showDownloads(running("a", 40))

            remote.books.value = listOf(book("a"), book("b"))
            runCurrent()

            assertEquals(listOf(downloading("a", 40), notDownloaded("b")), viewModel.rows())
        }

    @Test
    fun `a cancelled download leaves the book not downloaded without an error`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createWith(remoteBooks = listOf(book("a")))
            showDownloads(running("a", 60))

            showDownloads()

            assertEquals(listOf(notDownloaded("a")), viewModel.rows())
            viewModel.events.test { expectNoEvents() }
        }

    @Test
    fun `a failed download leaves the book not downloaded and reports DownloadFailed`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createWith(remoteBooks = listOf(book("a")))
            showDownloads(running("a", 60))

            showDownloads(failed("a"))

            assertEquals(listOf(notDownloaded("a")), viewModel.rows())
            viewModel.events.test {
                assertEquals(TranslationsEvent.DownloadFailed, awaitItem())
                expectNoEvents()
            }
        }

    @Test
    fun `a failure from before the screen opened is not reported`() =
        runTest(mainDispatcherRule.dispatcher) {
            showDownloads(failed("a"))

            val viewModel = createWith(remoteBooks = listOf(book("a"), book("b")))
            showDownloads(failed("a"), running("b", 10))

            viewModel.events.test { expectNoEvents() }
        }

    @Test
    fun `a failure is reported once while other downloads go on`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createWith(remoteBooks = listOf(book("a"), book("b")))
            showDownloads(running("a", 60), running("b", 10))
            showDownloads(failed("a"), running("b", 10))

            showDownloads(failed("a"), running("b", 20))

            viewModel.events.test {
                assertEquals(TranslationsEvent.DownloadFailed, awaitItem())
                expectNoEvents()
            }
        }

    // endregion

    // region query

    @Test
    fun `the query starts from the saved state`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel(savedState = SavedStateHandle(mapOf("query" to "ali")))

            assertEquals("ali", viewModel.uiState.value.query)
        }

    @Test
    fun `onQueryChange updates the state and saves the query`() =
        runTest(mainDispatcherRule.dispatcher) {
            val savedState = SavedStateHandle()
            val viewModel = createViewModel(savedState = savedState)

            viewModel.onQueryChange("ali")

            assertEquals("ali", viewModel.uiState.value.query)
            assertEquals("ali", savedState.get<String>("query"))
        }

    @Test
    fun `visible translations match the query in the name ignoring case`() {
        val state = TranslationsUiState(translations = listOf(item("a", name = "Sahih"), item("b", name = "Pickthall")), query = "SAH")

        assertEquals(listOf("a"), state.visibleTranslations.map { it.id })
    }

    @Test
    fun `visible translations match the query in the author`() {
        val state = TranslationsUiState(translations = listOf(item("a", author = "Ahmed Ali"), item("b", author = "Yusuf")), query = "ali")

        assertEquals(listOf("a"), state.visibleTranslations.map { it.id })
    }

    @Test
    fun `visible translations are sorted by name ignoring case`() {
        val state = TranslationsUiState(
            translations = listOf(item("a", name = "yusuf"), item("b", name = "Ali"), item("c", name = "pickthall"))
        )

        assertEquals(listOf("b", "c", "a"), state.visibleTranslations.map { it.id })
    }

    // endregion

    // region selection

    @Test
    fun `the selected book id is read from the preferences`() =
        runTest(mainDispatcherRule.dispatcher) {
            AppPreferencesManager.persistQuranTranslationBook(application, "a")

            val viewModel = createViewModel()

            assertEquals("a", viewModel.uiState.value.selectedBookId)
        }

    @Test
    fun `refreshSelectedBook picks up a selection made elsewhere`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()
            AppPreferencesManager.persistQuranTranslationBook(application, "b")

            viewModel.refreshSelectedBook()

            assertEquals("b", viewModel.uiState.value.selectedBookId)
        }

    @Test
    fun `the downloaded selected book is selected`() {
        val selected = item("a", status = NetworkUtil.STATUS_DOWNLOADED)

        assertTrue(TranslationsUiState(selectedBookId = "a").isSelected(selected))
    }

    @Test
    fun `the selected book is not selected while it is not downloaded`() {
        val selected = item("a", status = NetworkUtil.STATUS_DOWNLOADING)

        assertFalse(TranslationsUiState(selectedBookId = "a").isSelected(selected))
    }

    @Test
    fun `clicking a downloaded translation persists it as the selected book`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createWith(localBooks = listOf(downloaded("a")))

            viewModel.onTranslationClick(viewModel.uiState.value.translations.single())

            assertEquals("a", AppPreferencesManager.getQuranTranslationBook(application))
            assertEquals("a", viewModel.uiState.value.selectedBookId)
        }

    @Test
    fun `clicking a downloaded translation reports it as Selected`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createWith(remoteBooks = listOf(book("a")), localBooks = listOf(downloaded("a")))

            viewModel.events.test {
                viewModel.onTranslationClick(viewModel.uiState.value.translations.single())

                assertEquals(TranslationsEvent.Selected(downloaded("a")), awaitItem())
            }
        }

    @Test
    fun `clicking a translation that is not downloaded selects nothing`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createWith(remoteBooks = listOf(book("a")))

            viewModel.onTranslationClick(viewModel.uiState.value.translations.single())
            runCurrent()

            assertEquals(null, AppPreferencesManager.getQuranTranslationBook(application))
            viewModel.events.test { expectNoEvents() }
        }

    // endregion

    private fun item(
        id: String,
        name: String = "Book $id",
        author: String = "Author $id",
        status: Int = NetworkUtil.STATUS_NOT_DOWNLOADED
    ) = book(id, status, name = name, author = author)

    private class FakeRemoteTranslationBooks : RemoteTranslationBooks {
        val books = MutableStateFlow<List<TranslationBook>>(emptyList())
        val requestedLanguages = mutableListOf<String>()
        var failure: Exception? = null

        override fun getTranslationsForLanguage(languageCode: String): Flow<List<TranslationBook>> = flow {
            requestedLanguages += languageCode
            failure?.let { throw it }
            books.collect { emit(it) }
        }
    }

    private class FakeTranslationsInteractor : TranslationsInteractor {
        val books = MutableStateFlow<List<TranslationBook>>(emptyList())
        val requestedLanguages = mutableListOf<String?>()

        override fun getBooksForLanguage(langCode: String?): Flow<List<TranslationBook>> {
            requestedLanguages += langCode
            return books
        }
    }

    private class FakeTranslationDownloads : TranslationDownloads {
        /** `start <book id>` or `cancel <book id>`. */
        val calls = mutableListOf<String>()

        override val downloads = MutableStateFlow<List<TranslationDownload>>(emptyList())

        override fun start(book: TranslationBook) {
            calls += "start ${book.id}"
        }

        override fun cancel(bookId: String) {
            calls += "cancel $bookId"
        }
    }
}
