package app.quranhub.feature.mushaf.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import app.quranhub.core.data.local.entity.TranslationBook
import app.quranhub.core.data.local.prefs.AppPreferencesManager
import app.quranhub.core.data.remote.TranslationBookDownloader
import app.quranhub.core.data.remote.TranslationBookDownloaderFactory
import app.quranhub.core.data.remote.TranslationDownloader.TranslationDownloadCallback
import app.quranhub.core.data.repository.RemoteTranslationBooks
import app.quranhub.core.data.util.NetworkUtil
import app.quranhub.feature.mushaf.interactor.TranslationsInteractor
import app.quranhub.feature.mushaf.model.DisplayableTranslation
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
    private val downloaders = FakeDownloaderFactory()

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
        val viewModel = TranslationsViewModel(application, languageCode, remote, local, downloaders, savedState)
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

    /** Starts a download for [id] (which must be listed) and returns its fake downloader. */
    private fun TestScope.startDownload(viewModel: TranslationsViewModel, id: String): FakeDownloader {
        val listed = viewModel.uiState.value.translations.first { it.id == id }.translationBook
        viewModel.downloadTranslation(listed)
        runCurrent()
        return downloaders.created.last { it.translationBook.id == id }
    }

    // region listing

    @Test
    fun `initial state is loading with an empty list`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = TranslationsViewModel(application, "en", remote, local, downloaders)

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
    fun `downloadTranslation starts the downloader created for that book`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createWith(remoteBooks = listOf(book("a")))

            val downloader = startDownload(viewModel, "a")

            assertEquals(1, downloaders.created.size)
            assertEquals("a", downloader.translationBook.id)
            assertEquals(1, downloader.downloadCalls)
        }

    @Test
    fun `downloadTranslation marks only that book as downloading at zero percent`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createWith(remoteBooks = listOf(book("a"), book("b")))

            startDownload(viewModel, "a")

            assertEquals(listOf(downloading("a", 0), notDownloaded("b")), viewModel.rows())
        }

    @Test
    fun `progress updates only the matching book`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createWith(remoteBooks = listOf(book("a"), book("b")))
            val downloader = startDownload(viewModel, "a")

            downloader.callback.onDownloadProgress(downloader.translationBook, 42)

            assertEquals(listOf(downloading("a", 42), notDownloaded("b")), viewModel.rows())
        }

    @Test
    fun `download started marks the book downloading with its current percentage`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createWith(remoteBooks = listOf(book("a")))
            val downloader = startDownload(viewModel, "a")
            downloader.translationBook.downloadLevelPercentage = 30

            downloader.callback.onDownloadStarted(downloader.translationBook)

            assertEquals(listOf(downloading("a", 30)), viewModel.rows())
        }

    @Test
    fun `download finished marks the book downloaded at 100 percent`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createWith(remoteBooks = listOf(book("a"), book("b")))
            val downloader = startDownload(viewModel, "a")

            downloader.callback.onDownloadFinished(downloader.translationBook)

            assertEquals(
                listOf(Row("a", NetworkUtil.STATUS_DOWNLOADED, 100), notDownloaded("b")),
                viewModel.rows()
            )
        }

    @Test
    fun `download finished forgets the downloader so later listings are not overlaid`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createWith(remoteBooks = listOf(book("a")))
            val downloader = startDownload(viewModel, "a")
            downloader.callback.onDownloadFinished(downloader.translationBook)

            remote.books.value = listOf(book("a"), book("b"))
            runCurrent()

            assertEquals(listOf(notDownloaded("a"), notDownloaded("b")), viewModel.rows())
        }

    @Test
    fun `download cancelled resets the book to not downloaded without an error event`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createWith(remoteBooks = listOf(book("a")))
            val downloader = startDownload(viewModel, "a")
            downloader.callback.onDownloadProgress(downloader.translationBook, 60)

            downloader.callback.onDownloadCancelled(downloader.translationBook)
            runCurrent()

            assertEquals(listOf(notDownloaded("a")), viewModel.rows())
            viewModel.events.test { expectNoEvents() }
        }

    @Test
    fun `download failed resets the book to not downloaded and reports DownloadFailed`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createWith(remoteBooks = listOf(book("a"), book("b")))
            val downloader = startDownload(viewModel, "a")
            downloader.callback.onDownloadProgress(downloader.translationBook, 60)

            downloader.callback.onDownloadFailed(downloader.translationBook)
            runCurrent()

            assertEquals(listOf(notDownloaded("a"), notDownloaded("b")), viewModel.rows())
            viewModel.events.test {
                assertEquals(TranslationsEvent.DownloadFailed, awaitItem())
                expectNoEvents()
            }
        }

    @Test
    fun `callbacks for a book that is not listed leave the list unchanged`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createWith(remoteBooks = listOf(book("a")))
            val downloader = startDownload(viewModel, "a")
            val before = viewModel.rows()
            val stranger = book("zzz")

            downloader.callback.onDownloadProgress(stranger, 50)
            downloader.callback.onDownloadFinished(stranger)
            downloader.callback.onDownloadCancelled(stranger)

            assertEquals(before, viewModel.rows())
        }

    @Test
    fun `a listing refresh during a download keeps the in-flight status and percentage`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createWith(remoteBooks = listOf(book("a"), book("b")))
            val downloader = startDownload(viewModel, "a")
            downloader.translationBook.downloadLevelPercentage = 40

            remote.books.value = listOf(book("a"), book("b"), book("c"))
            runCurrent()

            assertEquals(listOf(downloading("a", 40), notDownloaded("b"), notDownloaded("c")), viewModel.rows())
        }

    @Test
    fun `a local copy of a book that is downloading is overlaid with the in-flight progress`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createWith(remoteBooks = listOf(book("a")))
            val downloader = startDownload(viewModel, "a")
            downloader.translationBook.downloadLevelPercentage = 75

            local.books.value = listOf(book("a", NetworkUtil.STATUS_NOT_DOWNLOADED, 0))
            runCurrent()

            assertEquals(listOf(downloading("a", 75)), viewModel.rows())
        }

    // endregion

    // region cancel

    @Test
    fun `cancelDownload cancels the downloader and marks the book not downloaded`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createWith(remoteBooks = listOf(book("a"), book("b")))
            val downloader = startDownload(viewModel, "a")
            downloader.callback.onDownloadProgress(downloader.translationBook, 20)

            viewModel.cancelDownload(downloader.translationBook)

            assertEquals(1, downloader.cancelCalls)
            assertEquals(listOf(notDownloaded("a"), notDownloaded("b")), viewModel.rows())
        }

    @Test
    fun `cancelDownload does not cancel the downloaders of other books`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createWith(remoteBooks = listOf(book("a"), book("b")))
            val first = startDownload(viewModel, "a")
            val second = startDownload(viewModel, "b")

            viewModel.cancelDownload(first.translationBook)

            assertEquals(0, second.cancelCalls)
            assertEquals(listOf(notDownloaded("a"), downloading("b", 0)), viewModel.rows())
        }

    @Test
    fun `cancelDownload removes the downloader so a later refresh is not overlaid`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createWith(remoteBooks = listOf(book("a")))
            val downloader = startDownload(viewModel, "a")
            viewModel.cancelDownload(downloader.translationBook)

            remote.books.value = listOf(book("a"), book("b"))
            runCurrent()

            assertEquals(listOf(notDownloaded("a"), notDownloaded("b")), viewModel.rows())
        }

    @Test
    fun `cancelDownload for a book without a downloader just marks it not downloaded`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createWith(remoteBooks = listOf(book("a")), localBooks = emptyList())

            viewModel.cancelDownload(book("a", NetworkUtil.STATUS_DOWNLOADING, 10))

            assertTrue(downloaders.created.isEmpty())
            assertEquals(listOf(notDownloaded("a")), viewModel.rows())
        }

    // endregion

    // region onCleared

    @Test
    fun `clearing the ViewModel cancels every downloader that is still running`() =
        runTest(mainDispatcherRule.dispatcher) {
            val store = ViewModelStore()
            val viewModel = ViewModelProvider.create(store, factory { createViewModelForStore() })[TranslationsViewModel::class.java]
            remote.books.value = listOf(book("a"), book("b"), book("c"))
            runCurrent()
            val a = startDownload(viewModel, "a")
            val b = startDownload(viewModel, "b")
            val c = startDownload(viewModel, "c")
            c.callback.onDownloadFinished(c.translationBook)

            store.clear()

            assertEquals(1, a.cancelCalls)
            assertEquals(1, b.cancelCalls)
            assertEquals(0, c.cancelCalls)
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
            assertEquals("Book a", AppPreferencesManager.getQuranBookName(application))
            assertEquals("a", viewModel.uiState.value.selectedBookId)
        }

    @Test
    fun `clicking a downloaded translation reports it as Selected`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createWith(localBooks = listOf(downloaded("a")))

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

    // region action button

    @Test
    fun `the action on a book that is not downloaded starts its download`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createWith(remoteBooks = listOf(book("a")))

            viewModel.onActionClick(viewModel.uiState.value.translations.single())

            assertEquals(1, downloaders.created.single().downloadCalls)
            assertEquals(listOf(downloading("a", 0)), viewModel.rows())
        }

    @Test
    fun `the action on a downloading book cancels it`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createWith(remoteBooks = listOf(book("a")))
            val downloader = startDownload(viewModel, "a")

            viewModel.onActionClick(viewModel.uiState.value.translations.single())

            assertEquals(1, downloader.cancelCalls)
            assertEquals(listOf(notDownloaded("a")), viewModel.rows())
        }

    @Test
    fun `the action on a downloaded book does nothing`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createWith(localBooks = listOf(downloaded("a")))

            viewModel.onActionClick(viewModel.uiState.value.translations.single())

            assertTrue(downloaders.created.isEmpty())
            assertEquals(listOf(Row("a", NetworkUtil.STATUS_DOWNLOADED, 100)), viewModel.rows())
        }

    // endregion

    private fun item(
        id: String,
        name: String = "Book $id",
        author: String = "Author $id",
        status: Int = NetworkUtil.STATUS_NOT_DOWNLOADED
    ) = DisplayableTranslation(book(id, status, name = name, author = author))

    private fun createViewModelForStore() =
        TranslationsViewModel(application, "en", remote, local, downloaders)

    private fun factory(create: () -> ViewModel) = object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = create() as T
    }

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

        override suspend fun saveBook(book: TranslationBook) = Unit

        override suspend fun deleteBook(book: TranslationBook) = Unit
    }

    private class FakeDownloader(
        override val translationBook: TranslationBook,
        val callback: TranslationDownloadCallback
    ) : TranslationBookDownloader {
        var downloadCalls = 0
            private set
        var cancelCalls = 0
            private set

        override fun download() {
            downloadCalls++
        }

        override fun cancel() {
            cancelCalls++
        }
    }

    private class FakeDownloaderFactory : TranslationBookDownloaderFactory {
        val created = mutableListOf<FakeDownloader>()

        override fun create(book: TranslationBook, callback: TranslationDownloadCallback): TranslationBookDownloader =
            FakeDownloader(book, callback).also { created += it }
    }
}
