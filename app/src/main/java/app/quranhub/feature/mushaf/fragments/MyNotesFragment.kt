package app.quranhub.feature.mushaf.fragments

import android.content.Context
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.ViewModelProvider
import app.quranhub.R
import app.quranhub.core.common.util.ScreenUtils.dismissKeyboard
import app.quranhub.core.data.local.entity.Note
import app.quranhub.core.ui.interfaces.ToolbarActionsListener
import app.quranhub.core.ui.theme.QuranhubTheme
import app.quranhub.feature.mushaf.listener.QuranNavigationCallbacks
import app.quranhub.feature.mushaf.model.DisplayedNote
import app.quranhub.feature.mushaf.ui.NoteEditorRoute
import app.quranhub.feature.mushaf.ui.NotesRoute
import app.quranhub.feature.mushaf.viewmodel.NoteEditorViewModel
import app.quranhub.feature.mushaf.viewmodel.NotesViewModel

class MyNotesFragment : Fragment() {

    private var navDrawerListener: ToolbarActionsListener? = null
    private var quranNavigationCallbacks: QuranNavigationCallbacks? = null
    private lateinit var viewModel: NotesViewModel
    private val noteEditor: NoteEditorViewModel by viewModels()

    override fun onAttach(context: Context) {
        super.onAttach(context)
        if (context is ToolbarActionsListener) {
            navDrawerListener = context
        }
        if (context is QuranNavigationCallbacks) {
            quranNavigationCallbacks = context
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = ComposeView(requireContext()).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        viewModel = ViewModelProvider(this@MyNotesFragment)[NotesViewModel::class.java]
        setContent {
            QuranhubTheme {
                NotesRoute(
                    viewModel = viewModel,
                    onMenuClick = { navDrawerListener!!.onNavDrawerClick() },
                    onNoteClick = {
                        dismissKeyboard(requireContext(), this)
                        quranNavigationCallbacks!!.gotoQuranPageAya(it.page, it.ayaId, false)
                    },
                    onNoteDetailsClick = ::onGetNoteDetails,
                )
                NoteEditorRoute(noteEditor, ::onNoteSaved, ::onNoteEditorClosed)
            }
        }
    }

    private fun onGetNoteDetails(displayedNote: DisplayedNote) {
        val note = Note(
            displayedNote.ayaId,
            displayedNote.noteType,
            displayedNote.noteText,
            displayedNote.noteRecorderPath
        )
        noteEditor.open(note.ayaId, note)
        requireActivity().requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    }

    private fun onNoteSaved(note: Note, edited: Boolean) {
        Toast.makeText(activity, getString(R.string.note_edited), Toast.LENGTH_LONG).show()
        viewModel.updateNote(note)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        if (!requireActivity().isChangingConfigurations) onNoteEditorClosed()
    }

    private fun onNoteEditorClosed() {
        requireActivity().requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }
}
