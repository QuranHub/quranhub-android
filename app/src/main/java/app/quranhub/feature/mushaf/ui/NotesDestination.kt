package app.quranhub.feature.mushaf.ui

import android.content.pm.ActivityInfo
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.lifecycle.createSavedStateHandle
import app.quranhub.core.ui.util.appViewModel
import app.quranhub.feature.mushaf.viewmodel.NoteEditorViewModel
import app.quranhub.feature.mushaf.viewmodel.NotesViewModel

@Composable
fun NotesDestination(onMenuClick: () -> Unit, onOpenAya: OpenAya) {
    val viewModel = appViewModel { NotesViewModel(it, createSavedStateHandle()) }
    val noteEditor = appViewModel { NoteEditorViewModel(it, createSavedStateHandle()) }
    val keyboard = LocalSoftwareKeyboardController.current
    val lockPortrait = rememberPortraitLock()
    NotesRoute(
        viewModel = viewModel,
        onMenuClick = onMenuClick,
        onNoteClick = {
            keyboard?.hide()
            onOpenAya(it.page, it.ayaId)
        },
        onNoteDetailsClick = {
            noteEditor.open(it)
            lockPortrait(true)
        },
    )
    NoteEditorRoute(noteEditor, onSaved = viewModel::loadNotes, onClosed = { lockPortrait(false) })
}

/** Locks the activity to portrait while the note editor is open; leaving the screen unlocks it. */
@Composable
internal fun rememberPortraitLock(): (Boolean) -> Unit {
    val activity = LocalActivity.current
    DisposableEffect(activity) {
        onDispose {
            if (activity?.isChangingConfigurations == false) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }
    return { locked ->
        activity?.requestedOrientation =
            if (locked) ActivityInfo.SCREEN_ORIENTATION_PORTRAIT else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }
}
