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
import androidx.core.os.BundleCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import app.quranhub.R
import app.quranhub.core.common.util.ScreenUtils
import app.quranhub.core.common.util.ScreenUtils.dismissKeyboard
import app.quranhub.core.common.util.ScreenUtils.getOrientationState
import app.quranhub.core.data.local.entity.Note
import app.quranhub.core.ui.interfaces.ToolbarActionsListener
import app.quranhub.core.ui.theme.QuranhubTheme
import app.quranhub.feature.mushaf.dialogs.AddNoteDialog.AddNoteListener
import app.quranhub.feature.mushaf.dialogs.AddNoteDialog.Companion.getInstance
import app.quranhub.feature.mushaf.listener.QuranNavigationCallbacks
import app.quranhub.feature.mushaf.model.DisplayedNote
import app.quranhub.feature.mushaf.ui.NotesRoute
import app.quranhub.feature.mushaf.viewmodel.NotesViewModel

class MyNotesFragment : Fragment(), AddNoteListener {

    private var navDrawerListener: ToolbarActionsListener? = null
    private var quranNavigationCallbacks: QuranNavigationCallbacks? = null
    private lateinit var viewModel: NotesViewModel
    private var openDialog = false
    private var selectedAyaNote: DisplayedNote? = null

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
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        savedInstanceState?.let { getPrevState(it) }
    }

    private fun getPrevState(savedInstanceState: Bundle) {
        openDialog = savedInstanceState.getBoolean("open_dialog")
        if (openDialog) {
            openDialog = false
            selectedAyaNote = BundleCompat.getParcelable(savedInstanceState, "selected_note", DisplayedNote::class.java)
            openAddNoteDialog(selectedAyaNote)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean("open_dialog", openDialog)
        outState.putParcelable("selected_note", selectedAyaNote)
    }

    private fun onGetNoteDetails(displayedNote: DisplayedNote) {
        if (getOrientationState(requireActivity()) === ScreenUtils.PORTRAIT_STATE) {
            openAddNoteDialog(displayedNote)
        } else {
            openDialog = true
            selectedAyaNote = displayedNote
        }
        requireActivity().requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    }

    private fun openAddNoteDialog(displayedNote: DisplayedNote?) {
        val note = Note(
            displayedNote!!.ayaId,
            displayedNote.noteType,
            displayedNote.noteText,
            displayedNote.noteRecorderPath
        )
        val dialog = getInstance(note)
        dialog.show(childFragmentManager, "AddNoteDialog")
    }

    override fun onAddNote(note: Note?, isEditable: Boolean) {
        requireActivity().requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        Toast.makeText(activity, getString(R.string.note_edited), Toast.LENGTH_LONG).show()
        viewModel.updateNote(note!!)
    }

    override fun onDismissDialog() {
        requireActivity().requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }
}
