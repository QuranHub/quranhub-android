package app.quranhub.feature.mushaf.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import app.cash.paparazzi.Paparazzi
import app.quranhub.core.data.local.entity.BookmarkType
import app.quranhub.core.data.model.HizbQuarterDataModel
import app.quranhub.core.ui.theme.QuranhubTheme
import app.quranhub.feature.mushaf.model.DisplayableBookmark
import app.quranhub.feature.mushaf.model.DisplayedNote
import app.quranhub.feature.mushaf.model.SuraIndexModelMapper
import app.quranhub.feature.mushaf.viewmodel.BookmarksViewModel.BookmarksUiState
import app.quranhub.feature.mushaf.viewmodel.Guz2IndexViewModel.Companion.ALL_JUZ
import app.quranhub.feature.mushaf.viewmodel.Guz2IndexViewModel.JuzIndexUiState
import app.quranhub.feature.mushaf.viewmodel.NotesViewModel.NotesUiState
import app.quranhub.feature.mushaf.viewmodel.SuraIndexViewModel.SuraIndexUiState
import app.quranhub.testutil.ArabicRtl
import app.quranhub.testutil.RightToLeft
import app.quranhub.testutil.snapshotPaparazzi
import org.junit.Rule
import org.junit.Test

private val Suras = SuraIndexUiState(
    loading = false,
    items = listOf(
        SuraIndexModelMapper("1", "Al-Fatihah", "1", "1", "Makki", "7"),
        SuraIndexModelMapper("2", "Al-Baqarah", "1", "2", "Madani", "286"),
        SuraIndexModelMapper("3", "Al 'Imran", "3", "50", "Madani", "200"),
    ),
)

private val ArabicSuras = SuraIndexUiState(
    loading = false,
    items = listOf(
        SuraIndexModelMapper("١", "الفاتحة", "١", "١", "مكية", "٧"),
        SuraIndexModelMapper("٢", "البقرة", "١", "٢", "مدنية", "٢٨٦"),
    ),
)

private val Quarters = JuzIndexUiState(
    loading = false,
    items = listOf(
        HizbQuarterDataModel(1, 1, "بسم الله الرحمن الرحيم", 1, 5, 1, 1, 1),
        HizbQuarterDataModel(2, 26, "إن الله لا يستحيي أن يضرب مثلا ما بعوضة فما فوقها", 5, 7, 1, 1, 2),
        HizbQuarterDataModel(2, 44, "أتأمرون الناس بالبر وتنسون أنفسكم وأنتم تتلون الكتاب", 7, 9, 1, 1, 3),
        HizbQuarterDataModel(2, 60, "وإذ استسقى موسى لقومه فقلنا اضرب بعصاك الحجر", 9, 11, 1, 1, 4),
        HizbQuarterDataModel(2, 75, "أفتطمعون أن يؤمنوا لكم وقد كان فريق منهم", 11, 14, 1, 2, 1),
    ),
)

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

private val Notes = NotesUiState(
    loading = false,
    notes = listOf(
        note(266, type = 2, suraAya = 259, text = "أَوْ كَالَّذِي مَرَّ عَلَىٰ قَرْيَةٍ وَهِيَ خَاوِيَةٌ عَلَىٰ عُرُوشِهَا", page = 43),
        note(267, type = 0, suraAya = 260, text = "وَإِذْ قَالَ إِبْرَاهِيمُ رَبِّ أَرِنِي كَيْفَ تُحْيِي الْمَوْتَىٰ", page = 44),
    ),
    isListEditable = true,
)

private fun note(ayaId: Int, type: Int, suraAya: Int, text: String, page: Int) =
    DisplayedNote(ayaId, type, "note", null, 2, suraAya, text, text, page)

class MushafListsSnapshotTest {

    @get:Rule
    val paparazzi = snapshotPaparazzi()

    @Test
    fun `sura index`() = paparazzi.index(SURA_INDEX_TAB, Suras)

    @Test
    fun `sura index with no search match`() = paparazzi.index(SURA_INDEX_TAB, Suras, query = "xyz")

    @Test
    fun `juz index`() = paparazzi.index(JUZ_INDEX_TAB, Suras)

    @Test
    fun `bookmarks`() = paparazzi.bookmarks(Bookmarks)

    @Test
    fun `bookmarks in edit mode`() = paparazzi.bookmarks(Bookmarks.copy(isEditMode = true))

    @Test
    fun `bookmarks empty`() = paparazzi.bookmarks(BookmarksUiState(loading = false, bookmarkTypes = Types))

    @Test
    fun `bookmark type filter dialog`() = paparazzi.dialog { BookmarkTypes(isEdit = false) }

    @Test
    fun `bookmark type edit dialog`() = paparazzi.dialog { BookmarkTypes(isEdit = true) }

    @Test
    fun `notes`() = paparazzi.notes(Notes)

    @Test
    fun `notes in edit mode`() = paparazzi.notes(Notes.copy(isEditMode = true))

    @Test
    fun `notes empty`() = paparazzi.notes(NotesUiState(loading = false))

    @Test
    fun `notes filter dialog`() = paparazzi.dialog(heightRatio = null) { NotesFilterDialogContent(2) {} }
}

class MushafListsArabicSnapshotTest {

    @get:Rule
    val paparazzi = snapshotPaparazzi(ArabicRtl)

    @Test
    fun `sura index in Arabic`() = paparazzi.index(SURA_INDEX_TAB, ArabicSuras, rtl = true)

    @Test
    fun `juz index in Arabic`() = paparazzi.index(JUZ_INDEX_TAB, ArabicSuras, rtl = true)

    @Test
    fun `bookmarks in Arabic`() = paparazzi.bookmarks(Bookmarks, rtl = true)

    @Test
    fun `bookmarks empty in Arabic`() =
        paparazzi.bookmarks(BookmarksUiState(loading = false), rtl = true)

    @Test
    fun `bookmark type filter dialog in Arabic`() =
        paparazzi.dialog(rtl = true) { BookmarkTypes(isEdit = false) }

    @Test
    fun `bookmark type edit dialog in Arabic`() =
        paparazzi.dialog(rtl = true) { BookmarkTypes(isEdit = true) }

    @Test
    fun `notes in Arabic`() = paparazzi.notes(Notes, rtl = true)

    @Test
    fun `notes empty in Arabic`() = paparazzi.notes(NotesUiState(loading = false), rtl = true)

    @Test
    fun `notes filter dialog in Arabic`() =
        paparazzi.dialog(heightRatio = null, rtl = true) { NotesFilterDialogContent(0) {} }
}

private fun Paparazzi.index(tab: Int, suras: SuraIndexUiState, query: String = "", rtl: Boolean = false) =
    screen(rtl) {
        SuraJuzIndexScreen(
            selectedTab = tab,
            query = query,
            suraState = suras,
            juzState = Quarters,
            juzFilter = ALL_JUZ,
            onMenuClick = {},
            onTabSelected = {},
            onQueryChange = {},
            onFilterClick = {},
            onSuraClick = {},
            onQuarterClick = {},
        )
    }

private fun Paparazzi.bookmarks(state: BookmarksUiState, rtl: Boolean = false) = screen(rtl) {
    BookmarksScreen(state, {}, {}, {}, {}, {}, {}, {}, {})
}

private fun Paparazzi.notes(state: NotesUiState, rtl: Boolean = false) = screen(rtl) {
    NotesScreen(state, {}, {}, {}, {}, {}, {}, {}, {})
}

private fun Paparazzi.screen(rtl: Boolean, content: @Composable () -> Unit) = snapshot {
    val themed = @Composable { QuranhubTheme(content = content) }
    if (rtl) RightToLeft(themed) else themed()
}

// Bookmark dialogs get the standard 80% x 60% window; the notes filter wraps its size.
private fun Paparazzi.dialog(
    heightRatio: Float? = 0.6f,
    rtl: Boolean = false,
    content: @Composable () -> Unit,
) = screen(rtl) {
    Box(Modifier.fillMaxSize().background(Color.Gray), contentAlignment = Alignment.Center) {
        if (heightRatio == null) {
            content()
        } else {
            Box(Modifier.fillMaxWidth(0.8f).fillMaxHeight(heightRatio)) { content() }
        }
    }
}

@Composable
private fun BookmarkTypes(isEdit: Boolean) {
    BookmarkTypeDialogContent(Types, initialSelection = 2, isEdit = isEdit, onBackClick = {}, onConfirmClick = {})
}
