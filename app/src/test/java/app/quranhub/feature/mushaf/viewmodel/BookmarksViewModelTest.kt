package app.quranhub.feature.mushaf.viewmodel

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import app.quranhub.R
import app.quranhub.core.data.local.entity.Aya
import app.quranhub.core.data.local.entity.AyaBookmark
import app.quranhub.core.data.local.entity.BookmarkType
import app.quranhub.core.data.model.HizbQuarterDataModel
import app.quranhub.feature.mushaf.interactor.BookmarksInteractor
import app.quranhub.feature.mushaf.model.DisplayableBookmark
import app.quranhub.feature.mushaf.viewmodel.BookmarksViewModel.BookmarksEvent
import app.quranhub.feature.mushaf.viewmodel.BookmarksViewModel.BookmarksUiState
import app.quranhub.feature.mushaf.viewmodel.BookmarksViewModel.TypeEdit
import app.quranhub.testutil.MainDispatcherRule
import app.quranhub.testutil.fakeApplication
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
class BookmarksViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(StandardTestDispatcher())

    private val errorMessage = "data failed"
    private val suraNames = arrayOf("Al-Fatihah", "Al-Baqarah", "Aal-Imran")
    private val application = fakeApplication(
        strings = mapOf(R.string.data_failed to errorMessage),
        stringArrays = mapOf(R.array.sura_name to suraNames)
    )
    private val interactor = FakeBookmarksInteractor()
    private val savedState = SavedStateHandle()

    private val green = BookmarkType(typeId = 1, bookmarkTypeName = "Green", colorIndex = 3)
    private val blue = BookmarkType(typeId = 2, bookmarkTypeName = "Blue", colorIndex = 5)

    private fun aya(id: Int, sura: Int = 1, suraAya: Int = id, juz: Int = 1, page: Int = 1) = Aya(
        id = id, sura = sura, suraAya = suraAya, text = "text $id", pureText = "pure $id",
        page = page, amount = 0.0, juz = juz, x = 0, y = 0, xw = 0, yw = 0, tafseer = ""
    )

    private fun bookmark(bookmarkId: Int, typeId: Int, aya: Aya) =
        AyaBookmark(bookmarkId = bookmarkId, bookmarkTypeId = typeId, aya = aya)

    private fun hizbQuarter(hizb: Int, quarter: Int) = HizbQuarterDataModel(
        suraNumber = 1, ayaNumber = 1, ayaText = "", startPage = 1, endPage = 1,
        juz = 1, hizb = hizb, quarter = quarter
    )

    /** Creates the ViewModel and lets its initial load finish. */
    private fun TestScope.createViewModel(): BookmarksViewModel {
        val viewModel = BookmarksViewModel(application, savedState, interactor)
        runCurrent()
        return viewModel
    }

    private fun seedTwoBookmarks() {
        interactor.types = listOf(green, blue)
        interactor.bookmarks = mutableListOf(
            bookmark(bookmarkId = 10, typeId = 1, aya = aya(id = 1)),
            bookmark(bookmarkId = 11, typeId = 2, aya = aya(id = 8, sura = 2, suraAya = 2))
        )
    }

    // region loading

    @Test
    fun `initial state is loading and not editable until the interactor answers`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = BookmarksViewModel(application, savedState, interactor)

            assertEquals(BookmarksUiState(loading = true, isListEditable = false), viewModel.uiState.value)
            assertEquals(BookmarksViewModel.ALL_BOOKMARK_FILTER, viewModel.uiState.value.filterType)
        }

    @Test
    fun `init loads bookmarks and types and stops loading`() = runTest(mainDispatcherRule.dispatcher) {
        seedTwoBookmarks()

        val state = createViewModel().uiState.value

        assertFalse(state.loading)
        assertEquals(listOf(10, 11), state.bookmarks.map { it.bookmarkId })
        assertEquals(listOf(green, blue), state.bookmarkTypes)
    }

    @Test
    fun `loading stays true while the interactor has not returned`() = runTest(mainDispatcherRule.dispatcher) {
        val pending = CompletableDeferred<List<AyaBookmark>>()
        interactor.onGetBookmarks = { pending.await() }

        val viewModel = createViewModel()
        assertTrue(viewModel.uiState.value.loading)

        pending.complete(emptyList())
        runCurrent()
        assertFalse(viewModel.uiState.value.loading)
    }

    @Test
    fun `bookmark is mapped to its displayable fields`() = runTest(mainDispatcherRule.dispatcher) {
        interactor.types = listOf(green)
        interactor.bookmarks = mutableListOf(
            bookmark(bookmarkId = 10, typeId = 1, aya = aya(id = 8, sura = 2, suraAya = 2, juz = 1, page = 3))
        )
        interactor.hizbQuarters[8] = hizbQuarter(hizb = 1, quarter = 2)

        val displayed = createViewModel().uiState.value.bookmarks.single()

        assertEquals(
            DisplayableBookmark(
                bookmarkId = 10,
                bookmarkType = 1,
                ayaContent = "pure 8",
                ayaId = 8,
                suraAyaNumber = 2,
                guz2Number = 1,
                hizbNumber = 1,
                rub3Number = 2,
                suraName = "Al-Baqarah",
                pageNumber = 3,
                colorIndex = 3
            ),
            displayed
        )
    }

    @Test
    fun `hizb and quarter fall back to zero when the aya has no hizb-quarter row`() =
        runTest(mainDispatcherRule.dispatcher) {
            interactor.types = listOf(green)
            interactor.bookmarks = mutableListOf(bookmark(10, 1, aya(id = 1)))

            val displayed = createViewModel().uiState.value.bookmarks.single()

            assertEquals(0, displayed.hizbNumber)
            assertEquals(0, displayed.rub3Number)
        }

    @Test
    fun `hizb and quarter are looked up per bookmark aya`() = runTest(mainDispatcherRule.dispatcher) {
        seedTwoBookmarks()
        interactor.hizbQuarters[1] = hizbQuarter(hizb = 1, quarter = 1)
        interactor.hizbQuarters[8] = hizbQuarter(hizb = 2, quarter = 4)

        val bookmarks = createViewModel().uiState.value.bookmarks

        assertEquals(listOf(1 to 1, 2 to 4), bookmarks.map { it.hizbNumber to it.rub3Number })
    }

    @Test
    fun `sura name is taken from the sura name array by sura number`() = runTest(mainDispatcherRule.dispatcher) {
        interactor.types = listOf(green)
        interactor.bookmarks = mutableListOf(
            bookmark(1, 1, aya(id = 1, sura = 1)),
            bookmark(2, 1, aya(id = 300, sura = 3))
        )

        val bookmarks = createViewModel().uiState.value.bookmarks

        assertEquals(listOf("Al-Fatihah", "Aal-Imran"), bookmarks.map { it.suraName })
    }

    @Test
    fun `sura name is null instead of crashing for a sura outside the array`() =
        runTest(mainDispatcherRule.dispatcher) {
            interactor.types = listOf(green)
            interactor.bookmarks = mutableListOf(
                bookmark(1, 1, aya(id = 1, sura = 0)),
                bookmark(2, 1, aya(id = 2, sura = suraNames.size + 1))
            )

            val bookmarks = createViewModel().uiState.value.bookmarks

            assertEquals(listOf(null, null), bookmarks.map { it.suraName })
        }

    @Test
    fun `color index comes from the bookmark's type`() = runTest(mainDispatcherRule.dispatcher) {
        seedTwoBookmarks()

        val bookmarks = createViewModel().uiState.value.bookmarks

        assertEquals(listOf(3, 5), bookmarks.map { it.colorIndex })
    }

    @Test
    fun `color index is zero when the bookmark's type no longer exists`() =
        runTest(mainDispatcherRule.dispatcher) {
            interactor.types = listOf(green)
            interactor.bookmarks = mutableListOf(bookmark(10, typeId = 99, aya = aya(1)))

            val displayed = createViewModel().uiState.value.bookmarks.single()

            assertEquals(0, displayed.colorIndex)
            assertEquals(99, displayed.bookmarkType)
        }

    @Test
    fun `list is not editable when there are no bookmarks`() = runTest(mainDispatcherRule.dispatcher) {
        assertFalse(createViewModel().uiState.value.isListEditable)
    }

    @Test
    fun `list is editable when there are bookmarks`() = runTest(mainDispatcherRule.dispatcher) {
        seedTwoBookmarks()

        assertTrue(createViewModel().uiState.value.isListEditable)
    }

    @Test
    fun `load failure stops loading and shows an error`() = runTest(mainDispatcherRule.dispatcher) {
        interactor.onGetBookmarks = { throw IllegalStateException("db closed") }
        val viewModel = BookmarksViewModel(application, savedState, interactor)

        viewModel.bookmarksEvents.test {
            runCurrent()

            assertEquals(BookmarksEvent.ShowError(errorMessage), awaitItem())
            assertEquals(
                BookmarksUiState(loading = false, bookmarks = emptyList(), isListEditable = false),
                viewModel.uiState.value
            )
        }
    }

    @Test
    fun `failure while loading the bookmark types shows an error and keeps the list empty`() =
        runTest(mainDispatcherRule.dispatcher) {
            seedTwoBookmarks()
            interactor.onGetTypes = { throw IllegalStateException("db closed") }
            val viewModel = BookmarksViewModel(application, savedState, interactor)

            viewModel.bookmarksEvents.test {
                runCurrent()

                assertEquals(BookmarksEvent.ShowError(errorMessage), awaitItem())
                assertTrue(viewModel.uiState.value.bookmarks.isEmpty())
                assertFalse(viewModel.uiState.value.loading)
            }
        }

    @Test
    fun `failure while resolving one bookmark's hizb discards the whole list and shows an error`() =
        runTest(mainDispatcherRule.dispatcher) {
            seedTwoBookmarks()
            interactor.onGetHizbQuarter = { ayaId -> if (ayaId == 8) throw IllegalStateException() else null }
            val viewModel = BookmarksViewModel(application, savedState, interactor)

            viewModel.bookmarksEvents.test {
                runCurrent()

                assertEquals(BookmarksEvent.ShowError(errorMessage), awaitItem())
                assertTrue(viewModel.uiState.value.bookmarks.isEmpty())
            }
        }

    // endregion

    // region edit and filter gating

    @Test
    fun `edit click on an empty list emits ListNotEditable and does not enter edit mode`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()

            viewModel.bookmarksEvents.test {
                viewModel.onEditClicked()
                runCurrent()

                assertEquals(BookmarksEvent.ListNotEditable, awaitItem())
                assertFalse(viewModel.uiState.value.isEditMode)
            }
        }

    @Test
    fun `edit click before the first load finished is rejected like an empty list`() =
        runTest(mainDispatcherRule.dispatcher) {
            seedTwoBookmarks()
            val viewModel = BookmarksViewModel(application, savedState, interactor)

            viewModel.bookmarksEvents.test {
                viewModel.onEditClicked()
                runCurrent()

                assertEquals(BookmarksEvent.ListNotEditable, awaitItem())
                assertFalse(viewModel.uiState.value.isEditMode)
            }
        }

    @Test
    fun `edit click on a non-empty list enters edit mode without an event`() =
        runTest(mainDispatcherRule.dispatcher) {
            seedTwoBookmarks()
            val viewModel = createViewModel()

            viewModel.bookmarksEvents.test {
                viewModel.onEditClicked()
                runCurrent()

                assertTrue(viewModel.uiState.value.isEditMode)
                expectNoEvents()
            }
        }

    @Test
    fun `finish edit leaves edit mode`() = runTest(mainDispatcherRule.dispatcher) {
        seedTwoBookmarks()
        val viewModel = createViewModel()
        viewModel.onEditClicked()

        viewModel.onFinishEditClicked()

        assertFalse(viewModel.uiState.value.isEditMode)
    }

    @Test
    fun `filter click on an empty list emits ListNotEditable`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()

        viewModel.bookmarksEvents.test {
            viewModel.onFilterClicked()
            runCurrent()

            assertEquals(BookmarksEvent.ListNotEditable, awaitItem())
            assertFalse(viewModel.uiState.value.isEditMode)
        }
    }

    @Test
    fun `filter click on a non-empty list emits nothing and changes nothing`() =
        runTest(mainDispatcherRule.dispatcher) {
            seedTwoBookmarks()
            val viewModel = createViewModel()
            val before = viewModel.uiState.value

            viewModel.bookmarksEvents.test {
                viewModel.onFilterClicked()
                runCurrent()

                expectNoEvents()
                assertEquals(before, viewModel.uiState.value)
            }
        }

    // endregion

    // region search and filter state

    @Test
    fun `search query change only updates the query`() = runTest(mainDispatcherRule.dispatcher) {
        seedTwoBookmarks()
        val viewModel = createViewModel()
        val before = viewModel.uiState.value

        viewModel.onSearchQueryChanged("fatiha")

        assertEquals(before.copy(searchQuery = "fatiha"), viewModel.uiState.value)
        assertEquals(1, interactor.getBookmarksCalls)
    }

    @Test
    fun `filter type selection only updates the filter type`() = runTest(mainDispatcherRule.dispatcher) {
        seedTwoBookmarks()
        val viewModel = createViewModel()
        val before = viewModel.uiState.value

        viewModel.onFilterTypeSelected(2)

        assertEquals(before.copy(filterType = 2), viewModel.uiState.value)
        assertEquals(1, interactor.getBookmarksCalls)
    }

    private fun displayable(id: Int, type: Int, ayaContent: String) =
        DisplayableBookmark(bookmarkId = id, bookmarkType = type, ayaContent = ayaContent)

    private val listed = listOf(
        displayable(1, type = 1, ayaContent = "In the Name of Allah"),
        displayable(2, type = 2, ayaContent = "All praise is for Allah"),
        displayable(3, type = 2, ayaContent = "Guide us"),
    )

    @Test
    fun `visible bookmarks are all of them without a query or a type`() {
        assertEquals(listed, BookmarksUiState(bookmarks = listed).visibleBookmarks)
    }

    @Test
    fun `visible bookmarks are those whose aya text contains the query ignoring case`() {
        val state = BookmarksUiState(bookmarks = listed, searchQuery = "allah")

        assertEquals(listOf(1, 2), state.visibleBookmarks.map { it.bookmarkId })
    }

    @Test
    fun `visible bookmarks are those of the selected type`() {
        val state = BookmarksUiState(bookmarks = listed, filterType = 2)

        assertEquals(listOf(2, 3), state.visibleBookmarks.map { it.bookmarkId })
    }

    @Test
    fun `visible bookmarks match both the query and the selected type`() {
        val state = BookmarksUiState(bookmarks = listed, searchQuery = "allah", filterType = 2)

        assertEquals(listOf(2), state.visibleBookmarks.map { it.bookmarkId })
    }

    // endregion

    // region type dialog

    @Test
    fun `tapping a bookmark's type opens the type dialog on its current type`() =
        runTest(mainDispatcherRule.dispatcher) {
            seedTwoBookmarks()
            val viewModel = createViewModel()

            viewModel.onTypeClicked(viewModel.uiState.value.bookmarks.first { it.bookmarkId == 11 })

            assertEquals(TypeEdit(bookmarkId = 11, bookmarkType = 2), viewModel.uiState.value.typeEdit)
        }

    @Test
    fun `tapping a bookmark's type does nothing while there are no types`() =
        runTest(mainDispatcherRule.dispatcher) {
            interactor.bookmarks = mutableListOf(bookmark(bookmarkId = 10, typeId = 1, aya = aya(id = 1)))
            val viewModel = createViewModel()

            viewModel.onTypeClicked(viewModel.uiState.value.bookmarks.single())

            assertEquals(null, viewModel.uiState.value.typeEdit)
        }

    @Test
    fun `dismissing the type dialog closes it`() = runTest(mainDispatcherRule.dispatcher) {
        seedTwoBookmarks()
        val viewModel = createViewModel()
        viewModel.onTypeClicked(viewModel.uiState.value.bookmarks.first())

        viewModel.onTypeDialogDismissed()

        assertEquals(null, viewModel.uiState.value.typeEdit)
    }

    // endregion

    // region delete and change type

    @Test
    fun `deleting a bookmark removes it and reloads the list`() = runTest(mainDispatcherRule.dispatcher) {
        seedTwoBookmarks()
        val viewModel = createViewModel()

        viewModel.deleteBookmark(10)
        runCurrent()

        assertEquals(listOf(10), interactor.deletedIds)
        assertEquals(listOf(11), viewModel.uiState.value.bookmarks.map { it.bookmarkId })
    }

    @Test
    fun `deleting the last bookmark makes the list not editable`() = runTest(mainDispatcherRule.dispatcher) {
        interactor.types = listOf(green)
        interactor.bookmarks = mutableListOf(bookmark(10, 1, aya(1)))
        val viewModel = createViewModel()

        viewModel.deleteBookmark(10)
        runCurrent()

        assertTrue(viewModel.uiState.value.bookmarks.isEmpty())
        assertFalse(viewModel.uiState.value.isListEditable)
    }

    @Test
    fun `KNOWN ISSUE deleting the last bookmark while editing leaves edit mode on for an empty list`() =
        runTest(mainDispatcherRule.dispatcher) {
            interactor.types = listOf(green)
            interactor.bookmarks = mutableListOf(bookmark(10, 1, aya(1)))
            val viewModel = createViewModel()
            viewModel.onEditClicked()

            viewModel.deleteBookmark(10)
            runCurrent()

            assertFalse(viewModel.uiState.value.isListEditable)
            assertTrue(viewModel.uiState.value.isEditMode)
        }

    @Test
    fun `reload after a delete keeps the search query filter type and edit mode`() =
        runTest(mainDispatcherRule.dispatcher) {
            seedTwoBookmarks()
            val viewModel = createViewModel()
            viewModel.onEditClicked()
            viewModel.onSearchQueryChanged("query")
            viewModel.onFilterTypeSelected(2)

            viewModel.deleteBookmark(10)
            runCurrent()

            val state = viewModel.uiState.value
            assertEquals("query", state.searchQuery)
            assertEquals(2, state.filterType)
            assertTrue(state.isEditMode)
        }

    @Test
    fun `reload after a type change keeps the search query filter type and edit mode`() =
        runTest(mainDispatcherRule.dispatcher) {
            seedTwoBookmarks()
            val viewModel = createViewModel()
            viewModel.onEditClicked()
            viewModel.onSearchQueryChanged("query")
            viewModel.onFilterTypeSelected(2)

            viewModel.changeBookmarkType(bookmarkId = 10, bookmarkTypeId = 2)
            runCurrent()

            val state = viewModel.uiState.value
            assertEquals("query", state.searchQuery)
            assertEquals(2, state.filterType)
            assertTrue(state.isEditMode)
            assertEquals(2, state.bookmarks.first { it.bookmarkId == 10 }.bookmarkType)
        }

    @Test
    fun `a delete followed by a type change once each reload finished shows both changes`() =
        runTest(mainDispatcherRule.dispatcher) {
            seedTwoBookmarks()
            val viewModel = createViewModel()

            viewModel.deleteBookmark(10)
            runCurrent()
            viewModel.changeBookmarkType(bookmarkId = 11, bookmarkTypeId = 1)
            runCurrent()

            val bookmarks = viewModel.uiState.value.bookmarks
            assertEquals(listOf(11), bookmarks.map { it.bookmarkId })
            assertEquals(1, bookmarks.single().bookmarkType)
            assertEquals(green.colorIndex, bookmarks.single().colorIndex)
        }

    @Test
    fun `a slower older reload does not overwrite the result of a newer reload`() =
        runTest(mainDispatcherRule.dispatcher) {
            seedTwoBookmarks()
            val viewModel = createViewModel()
            // The reload started by the delete reads its snapshot immediately but returns late.
            val olderReloadMayReturn = CompletableDeferred<Unit>()
            interactor.onGetBookmarks = {
                if (interactor.getBookmarksCalls == 2) {
                    val snapshot = interactor.bookmarks.toList()
                    olderReloadMayReturn.await()
                    snapshot
                } else {
                    null
                }
            }

            viewModel.deleteBookmark(10)
            runCurrent()
            viewModel.changeBookmarkType(bookmarkId = 11, bookmarkTypeId = 1)
            runCurrent()
            assertEquals(1, viewModel.uiState.value.bookmarks.single().bookmarkType)

            olderReloadMayReturn.complete(Unit)
            runCurrent()

            // The older reload was cancelled when the newer one started, so the newer data stays.
            assertEquals(1, viewModel.uiState.value.bookmarks.single().bookmarkType)
        }

    @Test
    fun `a superseded reload reports no error`() =
        runTest(mainDispatcherRule.dispatcher) {
            seedTwoBookmarks()
            val viewModel = createViewModel()
            val olderReloadMayReturn = CompletableDeferred<Unit>()
            interactor.onGetBookmarks = {
                if (interactor.getBookmarksCalls == 2) olderReloadMayReturn.await()
                null
            }

            viewModel.bookmarksEvents.test {
                viewModel.deleteBookmark(10)
                runCurrent()
                viewModel.changeBookmarkType(bookmarkId = 11, bookmarkTypeId = 1)
                runCurrent()
                olderReloadMayReturn.complete(Unit)
                runCurrent()

                expectNoEvents()
            }
        }

    @Test
    fun `failed delete shows an error keeps the list and does not reload`() =
        runTest(mainDispatcherRule.dispatcher) {
            seedTwoBookmarks()
            val viewModel = createViewModel()
            interactor.onDelete = { throw IllegalStateException("db closed") }

            viewModel.bookmarksEvents.test {
                viewModel.deleteBookmark(10)
                runCurrent()

                assertEquals(BookmarksEvent.ShowError(errorMessage), awaitItem())
                assertEquals(listOf(10, 11), viewModel.uiState.value.bookmarks.map { it.bookmarkId })
                assertEquals(1, interactor.getBookmarksCalls)
            }
        }

    @Test
    fun `changing a bookmark's type updates it and its color after the reload`() =
        runTest(mainDispatcherRule.dispatcher) {
            seedTwoBookmarks()
            val viewModel = createViewModel()

            viewModel.changeBookmarkType(bookmarkId = 10, bookmarkTypeId = 2)
            runCurrent()

            val changed = viewModel.uiState.value.bookmarks.first { it.bookmarkId == 10 }
            assertEquals(2, changed.bookmarkType)
            assertEquals(blue.colorIndex, changed.colorIndex)
            assertEquals(listOf(10 to 2), interactor.typeChanges)
        }

    @Test
    fun `failed type change shows an error and keeps the list unchanged`() =
        runTest(mainDispatcherRule.dispatcher) {
            seedTwoBookmarks()
            val viewModel = createViewModel()
            val before = viewModel.uiState.value
            interactor.onChangeType = { _, _ -> throw IllegalStateException("db closed") }

            viewModel.bookmarksEvents.test {
                viewModel.changeBookmarkType(10, 2)
                runCurrent()

                assertEquals(BookmarksEvent.ShowError(errorMessage), awaitItem())
                assertEquals(before, viewModel.uiState.value)
                assertEquals(1, interactor.getBookmarksCalls)
            }
        }

    @Test
    fun `reload failing after a successful delete shows an error and keeps the previous list`() =
        runTest(mainDispatcherRule.dispatcher) {
            seedTwoBookmarks()
            val viewModel = createViewModel()
            interactor.onGetBookmarks = { throw IllegalStateException("db closed") }

            viewModel.bookmarksEvents.test {
                viewModel.deleteBookmark(10)
                runCurrent()

                assertEquals(BookmarksEvent.ShowError(errorMessage), awaitItem())
                assertEquals(listOf(10), interactor.deletedIds)
                assertFalse(viewModel.uiState.value.loading)
                assertEquals(listOf(10, 11), viewModel.uiState.value.bookmarks.map { it.bookmarkId })
            }
        }

    @Test
    fun `the search and filter survive process death`() = runTest(mainDispatcherRule.dispatcher) {
        createViewModel().run {
            onSearchQueryChanged("query")
            onFilterTypeSelected(2)
        }

        val restored = createViewModel().uiState.value

        assertEquals("query" to 2, restored.searchQuery to restored.filterType)
    }

    // endregion

    private class FakeBookmarksInteractor : BookmarksInteractor {
        var bookmarks = mutableListOf<AyaBookmark>()
        var types = listOf<BookmarkType>()
        val hizbQuarters = mutableMapOf<Int, HizbQuarterDataModel>()

        var getBookmarksCalls = 0
            private set
        val deletedIds = mutableListOf<Int>()
        val typeChanges = mutableListOf<Pair<Int, Int>>()

        var onGetBookmarks: (suspend () -> List<AyaBookmark>?)? = null
        var onGetTypes: (suspend () -> List<BookmarkType>)? = null
        var onGetHizbQuarter: (suspend (Int) -> HizbQuarterDataModel?)? = null
        var onDelete: (suspend (Int) -> Unit)? = null
        var onChangeType: (suspend (Int, Int) -> Unit)? = null

        override suspend fun getBookmarks(): List<AyaBookmark> {
            getBookmarksCalls++
            return onGetBookmarks?.invoke() ?: bookmarks.toList()
        }

        override suspend fun getBookmarkTypes(): List<BookmarkType> = onGetTypes?.invoke() ?: types

        override suspend fun getHizbQuarterForAya(ayaId: Int): HizbQuarterDataModel? =
            onGetHizbQuarter?.invoke(ayaId) ?: hizbQuarters[ayaId]

        override suspend fun deleteBookmark(bookmarkId: Int) {
            onDelete?.invoke(bookmarkId)
            deletedIds += bookmarkId
            bookmarks.removeAll { it.bookmarkId == bookmarkId }
        }

        override suspend fun changeBookmarkType(bookmarkId: Int, bookmarkTypeId: Int) {
            onChangeType?.invoke(bookmarkId, bookmarkTypeId)
            typeChanges += bookmarkId to bookmarkTypeId
            bookmarks.replaceAll { if (it.bookmarkId == bookmarkId) it.copy(bookmarkTypeId = bookmarkTypeId) else it }
        }
    }
}
