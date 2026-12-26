package app.quranhub.feature.mushaf.ui

import androidx.compose.runtime.Composable
import app.cash.paparazzi.Paparazzi
import app.quranhub.feature.mushaf.model.DisplayedNote
import app.quranhub.feature.mushaf.util.Playback
import app.quranhub.feature.mushaf.viewmodel.NoteEditorViewModel.NoteAudio
import app.quranhub.feature.mushaf.viewmodel.NoteEditorViewModel.NoteEditor
import app.quranhub.feature.mushaf.viewmodel.NotesViewModel.NotesUiState
import app.quranhub.testutil.ArabicRtl
import app.quranhub.testutil.dialog
import app.quranhub.testutil.screen
import app.quranhub.testutil.snapshotPaparazzi
import org.junit.Rule
import org.junit.Test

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

private val Playing = Playback(playing = true, position = 2000, duration = 5000)

class NotesSnapshotTest {
    @get:Rule
    val paparazzi = snapshotPaparazzi()

    @Test
    fun `notes`() = paparazzi.notes(Notes)

    @Test
    fun `notes in edit mode`() = paparazzi.notes(Notes.copy(isEditMode = true))

    @Test
    fun `notes empty`() = paparazzi.notes(NotesUiState(loading = false))

    @Test
    fun `notes filter dialog`() = paparazzi.dialog(widthRatio = null) { NotesFilterDialogContent(2) {} }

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

class NotesArabicSnapshotTest {
    @get:Rule
    val paparazzi = snapshotPaparazzi(ArabicRtl)

    @Test
    fun `notes in Arabic`() = paparazzi.notes(Notes, rtl = true)

    @Test
    fun `notes empty in Arabic`() = paparazzi.notes(NotesUiState(loading = false), rtl = true)

    @Test
    fun `notes filter dialog in Arabic`() =
        paparazzi.dialog(widthRatio = null, rtl = true) { NotesFilterDialogContent(0) {} }

    @Test
    fun `edit note with a recording in Arabic`() = paparazzi.dialog(rtl = true) {
        NoteEditor(
            NoteEditor(ayaId = 7, editing = true, type = 2, text = "مد لازم", audio = NoteAudio.Attached),
            Playing,
        )
    }
}

private fun Paparazzi.notes(state: NotesUiState, rtl: Boolean = false) = screen(rtl) {
    NotesScreen(state, {}, {}, {}, {}, {}, {}, {}, {})
}

@Composable
private fun NoteEditor(editor: NoteEditor, playback: Playback? = null, recordedSeconds: Int = 0) {
    NoteEditorContent(editor, playback, recordedSeconds, {}, {}, {}, {}, {}, {}, {}, {})
}
