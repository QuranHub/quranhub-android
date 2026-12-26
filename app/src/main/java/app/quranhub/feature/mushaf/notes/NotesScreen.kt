package app.quranhub.feature.mushaf.notes

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import app.quranhub.R
import app.quranhub.core.common.util.LocaleUtils.formatNumber
import app.quranhub.core.ui.dialogs.DialogFrame
import app.quranhub.core.ui.dialogs.OptionRow
import app.quranhub.feature.mushaf.common.AyaText
import app.quranhub.feature.mushaf.common.DefaultText
import app.quranhub.feature.mushaf.common.EditableListToolbar
import app.quranhub.feature.mushaf.common.EmptyListMessage
import app.quranhub.feature.mushaf.common.ListLoading
import app.quranhub.feature.mushaf.common.OrnamentedSuraName
import app.quranhub.feature.mushaf.common.footerBackground
import app.quranhub.feature.mushaf.common.listText
import app.quranhub.feature.mushaf.notes.NotesViewModel.NotesEvent
import app.quranhub.feature.mushaf.notes.NotesViewModel.NotesUiState

@Composable
fun NotesRoute(
    viewModel: NotesViewModel,
    onMenuClick: () -> Unit,
    onNoteClick: (DisplayedNote) -> Unit,
    onNoteDetailsClick: (DisplayedNote) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resources = LocalResources.current
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(viewModel, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.notesEvents.collect { event ->
                when (event) {
                    is NotesEvent.ListNotEditable ->
                        Toast.makeText(context, resources.getString(R.string.no_notes), Toast.LENGTH_SHORT).show()
                    is NotesEvent.ShowError -> Toast.makeText(context, event.message, Toast.LENGTH_LONG).show()
                }
            }
        }
    }
    var filterDialogOpen by rememberSaveable { mutableStateOf(false) }
    NotesScreen(
        state = state,
        onMenuClick = onMenuClick,
        onQueryChange = viewModel::onSearchQueryChanged,
        onEditClick = viewModel::onNoteEditClicked,
        onFilterClick = {
            if (state.isListEditable) filterDialogOpen = true else viewModel.onFilterClicked()
        },
        onFinishEditClick = viewModel::onFinishEditClicked,
        onNoteClick = onNoteClick,
        onNoteDetailsClick = onNoteDetailsClick,
        onDeleteClick = { viewModel.deleteNote(it.ayaId) },
    )
    if (filterDialogOpen) {
        val dismiss = { filterDialogOpen = false }
        Dialog(onDismissRequest = dismiss) {
            NotesFilterDialogContent(state.filterType) {
                viewModel.onFilterTypeSelected(it)
                dismiss()
            }
        }
    }
}

@Composable
fun NotesScreen(
    state: NotesUiState,
    onMenuClick: () -> Unit,
    onQueryChange: (String) -> Unit,
    onEditClick: () -> Unit,
    onFilterClick: () -> Unit,
    onFinishEditClick: () -> Unit,
    onNoteClick: (DisplayedNote) -> Unit,
    onNoteDetailsClick: (DisplayedNote) -> Unit,
    onDeleteClick: (DisplayedNote) -> Unit,
) {
    Column(Modifier.fillMaxSize().background(Color.White)) {
        EditableListToolbar(
            title = stringResource(R.string.notes_menu),
            query = state.searchQuery,
            isEditMode = state.isEditMode,
            isListEditable = state.isListEditable,
            actionsEndPadding = 16.dp,
            finishEndPadding = 16.dp,
            onMenuClick = onMenuClick,
            onQueryChange = onQueryChange,
            onEditClick = onEditClick,
            onFilterClick = onFilterClick,
            onFinishEditClick = onFinishEditClick,
        )
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                state.loading -> ListLoading()
                state.notes.isEmpty() -> EmptyListMessage(stringResource(R.string.no_notes))
                else -> {
                    val noteTypes = listOf(
                        stringResource(R.string.general_comment),
                        stringResource(R.string.memorize_mistake),
                        stringResource(R.string.tajweed_mistake),
                    )
                    val suraNames = stringArrayResource(R.array.sura_name)
                    LazyColumn(
                        Modifier.fillMaxSize(),
                        contentPadding = WindowInsets.navigationBars.asPaddingValues(),
                    ) {
                        items(state.visibleNotes, key = { it.ayaId }) { note ->
                            NoteRow(
                                note = note,
                                suraName = suraNames[note.sura - 1],
                                noteType = noteTypes[note.noteType],
                                isEditMode = state.isEditMode,
                                onClick = { onNoteClick(note) },
                                onDetailsClick = { onNoteDetailsClick(note) },
                                onDeleteClick = { onDeleteClick(note) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NoteRow(
    note: DisplayedNote,
    suraName: String,
    noteType: String,
    isEditMode: Boolean,
    onClick: () -> Unit,
    onDetailsClick: () -> Unit,
    onDeleteClick: () -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
            Image(
                painterResource(if (isEditMode) R.drawable.ic_delete else R.drawable.arrow_backward_gray_ic),
                contentDescription = "${stringResource(if (isEditMode) R.string.delete else R.string.edit_note)} $suraName ${formatNumber(note.suraAya)}",
                modifier = Modifier
                    .padding(start = 8.dp)
                    .width(24.dp)
                    .then(if (isEditMode) Modifier else Modifier.height(24.dp))
                    .clickable(role = Role.Button, onClick = if (isEditMode) onDeleteClick else onDetailsClick),
            )
            AyaText(
                note.text.orEmpty(),
                Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp)
                    .clickable(onClick = onClick)
                    .padding(vertical = 8.dp),
                color = DefaultText,
            )
        }
        Row(
            Modifier.fillMaxWidth().footerBackground().padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "${stringResource(R.string.aya)} ${formatNumber(note.suraAya)}",
                Modifier.padding(start = 8.dp),
                style = listText(14.sp, DefaultText),
            )
            Box(Modifier.weight(1f).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
                OrnamentedSuraName(
                    suraName,
                    listText(12.sp).copy(fontWeight = FontWeight.Bold),
                )
            }
            Text(noteType, Modifier.padding(end = 12.dp), style = listText(12.sp, DefaultText))
        }
    }
}

@Composable
internal fun NotesFilterDialogContent(selectedFilter: Int, onFilterSelected: (Int) -> Unit) {
    val options = listOf(
        R.string.all_types,
        R.string.general_comment,
        R.string.memorize_mistake,
        R.string.tajweed_mistake,
    )
    DialogFrame(
        stringResource(R.string.note_filter),
        Modifier.width(320.dp).height(IntrinsicSize.Min),
        titleFontSize = 18.sp,
        titleFontWeight = FontWeight.Normal,
    ) {
        options.forEachIndexed { index, option ->
            OptionRow(
                text = stringResource(option),
                thumbnail = null,
                selected = index == selectedFilter,
                onClick = { onFilterSelected(index) },
            )
        }
    }
}
