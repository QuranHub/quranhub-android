package app.quranhub.feature.mushaf.ui

import androidx.compose.runtime.Composable
import app.cash.paparazzi.Paparazzi
import app.quranhub.core.data.local.entity.BookmarkType
import app.quranhub.feature.mushaf.model.DisplayableBookmark
import app.quranhub.feature.mushaf.viewmodel.BookmarksViewModel.BookmarksUiState
import app.quranhub.testutil.ArabicRtl
import app.quranhub.testutil.dialog
import app.quranhub.testutil.screen
import app.quranhub.testutil.snapshotPaparazzi
import org.junit.Rule
import org.junit.Test

private val Types = listOf(
    BookmarkType(1, "Favorite"),
    BookmarkType(2, "Reciting"),
    BookmarkType(3, "Note"),
    BookmarkType(4, "Memorize"),
    BookmarkType(5, "Custom", colorIndex = 2),
)

private val Bookmarks = BookmarksUiState(
    loading = false,
    bookmarks = listOf(
        DisplayableBookmark(265, 1, "ألم تر إلى الذي حاج إبراهيم في ربه", 265, 258, 3, 5, 1, "Al-Baqarah", 43),
        DisplayableBookmark(7, 4, "صراط الذين أنعمت عليهم غير المغضوب عليهم ولا الضالين", 7, 7, 1, 1, 1, "Al-Fatihah", 1),
        DisplayableBookmark(300, 5, "يا أيها الذين آمنوا اتقوا الله", 300, 278, 3, 5, 3, "Al-Baqarah", 47, colorIndex = 2),
    ),
    bookmarkTypes = Types,
    isListEditable = true,
)

class BookmarksSnapshotTest {
    @get:Rule
    val paparazzi = snapshotPaparazzi()

    @Test
    fun `bookmarks`() = paparazzi.bookmarks(Bookmarks)

    @Test
    fun `bookmarks in edit mode`() = paparazzi.bookmarks(Bookmarks.copy(isEditMode = true))

    @Test
    fun `bookmarks empty`() = paparazzi.bookmarks(BookmarksUiState(loading = false, bookmarkTypes = Types))

    @Test
    fun `bookmark type filter dialog`() = paparazzi.dialog(heightRatio = 0.6f) { BookmarkTypes(isEdit = false) }

    @Test
    fun `bookmark type edit dialog`() = paparazzi.dialog(heightRatio = 0.6f) { BookmarkTypes(isEdit = true) }
}

class BookmarksArabicSnapshotTest {
    @get:Rule
    val paparazzi = snapshotPaparazzi(ArabicRtl)

    @Test
    fun `bookmarks in Arabic`() = paparazzi.bookmarks(Bookmarks, rtl = true)

    @Test
    fun `bookmarks empty in Arabic`() =
        paparazzi.bookmarks(BookmarksUiState(loading = false), rtl = true)

    @Test
    fun `bookmark type filter dialog in Arabic`() =
        paparazzi.dialog(heightRatio = 0.6f, rtl = true) { BookmarkTypes(isEdit = false) }

    @Test
    fun `bookmark type edit dialog in Arabic`() =
        paparazzi.dialog(heightRatio = 0.6f, rtl = true) { BookmarkTypes(isEdit = true) }
}

private fun Paparazzi.bookmarks(state: BookmarksUiState, rtl: Boolean = false) = screen(rtl) {
    BookmarksScreen(state, {}, {}, {}, {}, {}, {}, {}, {})
}

@Composable
private fun BookmarkTypes(isEdit: Boolean) {
    BookmarkTypeDialogContent(Types, initialSelection = 2, isEdit = isEdit, onBackClick = {}, onConfirmClick = {})
}
