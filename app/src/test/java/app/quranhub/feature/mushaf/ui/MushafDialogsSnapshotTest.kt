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
import app.quranhub.core.data.model.BookmarkModel
import app.quranhub.core.ui.theme.QuranhubTheme
import app.quranhub.feature.mushaf.model.AyaRepeatForm
import app.quranhub.feature.mushaf.util.Playback
import app.quranhub.feature.mushaf.viewmodel.NoteEditorViewModel.NoteAudio
import app.quranhub.feature.mushaf.viewmodel.NoteEditorViewModel.NoteEditor
import app.quranhub.feature.mushaf.viewmodel.QuranPageViewModel.BookmarkPicker
import app.quranhub.testutil.ArabicRtl
import app.quranhub.testutil.RightToLeft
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

private val Playing = Playback(playing = true, position = 2000, duration = 5000, time = "0:02")

private val Suras = listOf("All suras", "Al-Fatiha", "Al-Baqara", "Al-Imran", "An-Nisa")
private val ArabicSuras = listOf("كل السور", "الفاتحة", "البقرة", "آل عمران", "النساء")

class MushafDialogsSnapshotTest {
    @get:Rule
    val paparazzi = snapshotPaparazzi()

    @Test
    fun `option picker`() = paparazzi.dialog(heightRatio = 0.7f) { OptionPicker(Suras, "Suras") }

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

    @Test
    fun `add note`() = paparazzi.dialog { NoteEditor(NoteEditor(ayaId = 7, editing = false)) }

    @Test
    fun `add note while recording`() = paparazzi.dialog {
        NoteEditor(NoteEditor(ayaId = 7, editing = false, audio = NoteAudio.Recording), recordedSeconds = 12)
    }

    @Test
    fun `edit note with a recording`() = paparazzi.dialog {
        NoteEditor(
            NoteEditor(ayaId = 7, editing = true, type = 2, text = "Lengthen the madd", audio = NoteAudio.Attached),
            Playing,
        )
    }
}

class MushafDialogsArabicSnapshotTest {
    @get:Rule
    val paparazzi = snapshotPaparazzi(ArabicRtl)

    @Test
    fun `option picker in Arabic`() =
        paparazzi.dialog(heightRatio = 0.7f, rtl = true) { OptionPicker(ArabicSuras, "السور") }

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

    @Test
    fun `edit note with a recording in Arabic`() = paparazzi.dialog(rtl = true) {
        NoteEditor(
            NoteEditor(ayaId = 7, editing = true, type = 2, text = "مد لازم", audio = NoteAudio.Attached),
            Playing,
        )
    }
}

@Composable
private fun NoteEditor(editor: NoteEditor, playback: Playback? = null, recordedSeconds: Int = 0) {
    NoteEditorContent(editor, playback, recordedSeconds, {}, {}, {}, {}, {}, {}, {}, {})
}

@Composable
private fun AyaRepeat(form: AyaRepeatForm) {
    AyaRepeatContent(form, {}, {}, {})
}

@Composable
private fun AddBookmark(picker: BookmarkPicker) {
    AddBookmarkContent(Types, picker, {}, {}, {}, {}, {}, {})
}

@Composable
private fun OptionPicker(options: List<String>, title: String) {
    OptionPickerContent(title, filterOptions(options, ""), options[2], "", {}, {})
}

/** A dialog's content over a grey backdrop, sized as its window; null ratios wrap the content. */
private fun Paparazzi.dialog(
    widthRatio: Float? = 0.8f,
    heightRatio: Float? = null,
    rtl: Boolean = false,
    content: @Composable () -> Unit,
) = snapshot {
    val themed = @Composable {
        QuranhubTheme {
            Box(Modifier.fillMaxSize().background(Color.Gray), contentAlignment = Alignment.Center) {
                var modifier: Modifier = Modifier
                if (widthRatio != null) modifier = modifier.fillMaxWidth(widthRatio)
                if (heightRatio != null) modifier = modifier.fillMaxHeight(heightRatio)
                Box(modifier) { content() }
            }
        }
    }
    if (rtl) RightToLeft(themed) else themed()
}
