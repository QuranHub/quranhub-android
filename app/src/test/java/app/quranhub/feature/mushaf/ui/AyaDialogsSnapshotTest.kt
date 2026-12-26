package app.quranhub.feature.mushaf.ui

import androidx.compose.runtime.Composable
import app.quranhub.core.data.local.entity.BookmarkType
import app.quranhub.core.data.model.BookmarkModel
import app.quranhub.feature.mushaf.model.AyaRepeatForm
import app.quranhub.feature.mushaf.util.Playback
import app.quranhub.feature.mushaf.viewmodel.QuranPageViewModel.BookmarkPicker
import app.quranhub.testutil.ArabicRtl
import app.quranhub.testutil.dialog
import app.quranhub.testutil.snapshotPaparazzi
import org.junit.Rule
import org.junit.Test

private val Types = listOf(
    BookmarkType(1, "Favorite"),
    BookmarkType(2, "Reciting"),
    BookmarkType(3, "Note"),
    BookmarkType(4, "Memorize"),
    BookmarkType(5, "Revision", 5),
)

private val Repeat = AyaRepeatForm.startingAt(List(114) { 286 }, sura = 2, suraAya = 5)

private val Playing = Playback(playing = true, position = 2000, duration = 5000)

class AyaDialogsSnapshotTest {
    @get:Rule
    val paparazzi = snapshotPaparazzi()

    @Test
    fun `aya actions menu`() = paparazzi.dialog(widthRatio = null) { AyaActionsMenuContent(null, hasNote = false) {} }

    @Test
    fun `aya actions menu of a bookmarked aya with a note`() = paparazzi.dialog(widthRatio = null) {
        AyaActionsMenuContent(BookmarkModel(bookmarkTypeId = 5, colorIndex = 5), hasNote = true) {}
    }

    @Test
    fun `add bookmark`() = paparazzi.dialog { AddBookmark(BookmarkPicker(selectedType = 2)) }

    @Test
    fun `add custom bookmark`() = paparazzi.dialog {
        AddBookmark(BookmarkPicker(custom = true, customShown = true, customTitle = "Revision", colorIndex = 3))
    }

    @Test
    fun `aya repeat`() = paparazzi.dialog(heightRatio = 0.8f) { AyaRepeat(Repeat) }

    @Test
    fun `aya repeat with an aya past its sura`() =
        paparazzi.dialog(heightRatio = 0.8f) { AyaRepeat(Repeat.withToAya("300")) }

    @Test
    fun `aya recorder`() = paparazzi.dialog(widthRatio = null) { AyaRecorderContent(seconds = 65) {} }

    @Test
    fun `aya recorder player`() = paparazzi.dialog(widthRatio = null) { AyaRecorderPlayerContent(Playback(), {}, {}, {}) }

    @Test
    fun `aya recorder player playing`() = paparazzi.dialog(widthRatio = null) {
        AyaRecorderPlayerContent(Playing, {}, {}, {})
    }
}

class AyaDialogsArabicSnapshotTest {
    @get:Rule
    val paparazzi = snapshotPaparazzi(ArabicRtl)

    @Test
    fun `aya actions menu in Arabic`() =
        paparazzi.dialog(widthRatio = null, rtl = true) { AyaActionsMenuContent(null, hasNote = false) {} }

    @Test
    fun `add custom bookmark in Arabic`() = paparazzi.dialog(rtl = true) {
        AddBookmark(BookmarkPicker(custom = true, customShown = true, customTitle = "مراجعة", colorIndex = 3))
    }

    @Test
    fun `aya repeat in Arabic`() = paparazzi.dialog(heightRatio = 0.8f, rtl = true) { AyaRepeat(Repeat) }

    @Test
    fun `aya recorder in Arabic`() =
        paparazzi.dialog(widthRatio = null, rtl = true) { AyaRecorderContent(seconds = 65) {} }

    @Test
    fun `aya recorder player playing in Arabic`() = paparazzi.dialog(widthRatio = null, rtl = true) {
        AyaRecorderPlayerContent(Playing, {}, {}, {})
    }
}

@Composable
private fun AyaRepeat(form: AyaRepeatForm) {
    AyaRepeatContent(form, {}, {}, {})
}

@Composable
private fun AddBookmark(picker: BookmarkPicker) {
    AddBookmarkContent(Types, picker, {}, {}, {}, {}, {}, {})
}
