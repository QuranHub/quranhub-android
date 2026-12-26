package app.quranhub.feature.mushaf.ui

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.quranhub.R
import app.quranhub.core.ui.dialogs.DialogButton
import app.quranhub.core.ui.dialogs.DialogFrame
import app.quranhub.core.ui.dialogs.ScreenFractionDialog
import app.quranhub.core.ui.theme.QuranhubColors
import app.quranhub.core.ui.widget.rememberObservedTextFieldState
import app.quranhub.feature.mushaf.util.Playback
import app.quranhub.feature.mushaf.viewmodel.NoteEditorViewModel
import app.quranhub.feature.mushaf.viewmodel.NoteEditorViewModel.NoteAudio
import app.quranhub.feature.mushaf.viewmodel.NoteEditorViewModel.NoteEditor
import app.quranhub.feature.mushaf.viewmodel.NoteEditorViewModel.NoteEditorEvent

/** Shows the note editor while [viewModel] has one open, asking for the microphone when recording. */
@Composable
fun NoteEditorRoute(
    viewModel: NoteEditorViewModel,
    onClosed: () -> Unit,
    onSaved: () -> Unit = {},
) {
    val context = LocalContext.current
    val editor by viewModel.state.collectAsStateWithLifecycle()
    val playback by viewModel.playback.state.collectAsStateWithLifecycle()
    val recordedSeconds by viewModel.recordedSeconds.collectAsStateWithLifecycle()
    val currentOnSaved by rememberUpdatedState(onSaved)
    val currentOnClosed by rememberUpdatedState(onClosed)
    val requestRecording = rememberRecordPermissionRequest(viewModel::startRecording)
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                NoteEditorEvent.RequestRecordPermission -> requestRecording()
                is NoteEditorEvent.Saved -> {
                    val message = if (event.edited) R.string.note_edited else R.string.note_added
                    Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                    currentOnSaved()
                    currentOnClosed()
                }
                NoteEditorEvent.Cancelled -> currentOnClosed()
                is NoteEditorEvent.ShowMessage -> Toast.makeText(context, event.message, Toast.LENGTH_LONG).show()
            }
        }
    }
    editor?.let {
        ScreenFractionDialog(onDismiss = viewModel::cancel, dismissOnClickOutside = false) {
            NoteEditorContent(
                editor = it,
                playback = playback,
                recordedSeconds = recordedSeconds,
                onTypeClick = viewModel::selectType,
                onTextChange = viewModel::onTextChange,
                onRecordClick = viewModel::onRecordClick,
                onPlayClick = viewModel.playback::togglePlay,
                onSeek = viewModel.playback::seekTo,
                onRemoveRecordingClick = viewModel::removeRecording,
                onSaveClick = viewModel::save,
                onBackClick = viewModel::cancel,
            )
        }
    }
}

/** Returns a request that runs [onGranted] once the app may record audio, asking for the permission first. */
@Composable
internal fun rememberRecordPermissionRequest(onGranted: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val currentOnGranted by rememberUpdatedState(onGranted)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) currentOnGranted()
        else Toast.makeText(context, R.string.accept_perm, Toast.LENGTH_LONG).show()
    }
    return {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        ) currentOnGranted()
        else launcher.launch(Manifest.permission.RECORD_AUDIO)
    }
}

private val NoteTypes = listOf(R.string.general_comment, R.string.memorize_mistake, R.string.tajweed_mistake)

@Composable
internal fun NoteEditorContent(
    editor: NoteEditor,
    playback: Playback?,
    recordedSeconds: Int,
    onTypeClick: (Int) -> Unit,
    onTextChange: (String) -> Unit,
    onRecordClick: () -> Unit,
    onPlayClick: () -> Unit,
    onSeek: (Int) -> Unit,
    onRemoveRecordingClick: () -> Unit,
    onSaveClick: () -> Unit,
    onBackClick: () -> Unit,
) {
    DialogFrame(
        stringResource(if (editor.editing) R.string.edit_note else R.string.add_note),
        Modifier.height(IntrinsicSize.Min),
        titleFontSize = 18.sp,
    ) {
        Column(Modifier.padding(horizontal = 10.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
                    NoteTypes.forEachIndexed { type, label ->
                        Row(
                            Modifier.selectable(editor.type == type, role = Role.RadioButton) { onTypeClick(type) },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = editor.type == type, onClick = null)
                            Text(stringResource(label), Modifier.padding(start = 4.dp), color = DefaultText, fontSize = 12.sp)
                        }
                    }
                }
            }
            val text = rememberObservedTextFieldState(editor.text, onTextChange)
            BasicTextField(
                state = text,
                modifier = Modifier
                    .padding(top = 10.dp)
                    .fillMaxWidth()
                    .height(108.dp)
                    .border(1.dp, QuranhubColors.DarkGrey)
                    .padding(horizontal = 5.dp),
                textStyle = TextStyle(color = DefaultText, fontSize = 14.sp),
                cursorBrush = SolidColor(QuranhubColors.Accent),
                decorator = { inner ->
                    Box {
                        if (text.text.isEmpty()) {
                            Text(stringResource(R.string.write_here), color = Color.Gray, fontSize = 14.sp)
                        }
                        inner()
                    }
                },
            )
            NoteAudioRow(editor, playback, recordedSeconds, onRecordClick, onPlayClick, onSeek, onRemoveRecordingClick)
            Text(
                stringResource(R.string.note_details),
                Modifier.padding(top = 14.dp),
                color = DefaultText,
                fontSize = 12.sp,
            )
        }
        Row(Modifier.padding(start = 10.dp, top = 10.dp, end = 10.dp, bottom = 10.dp)) {
            DialogButton(stringResource(R.string.back), enabled = true, onClick = onBackClick)
            Spacer(Modifier.size(10.dp))
            DialogButton(
                stringResource(if (editor.editing) R.string.save else R.string.add_note_button),
                enabled = true,
                onClick = onSaveClick,
            )
        }
    }
}

@Composable
private fun ColumnScope.NoteAudioRow(
    editor: NoteEditor,
    playback: Playback?,
    recordedSeconds: Int,
    onRecordClick: () -> Unit,
    onPlayClick: () -> Unit,
    onSeek: (Int) -> Unit,
    onRemoveRecordingClick: () -> Unit,
) {
    val attached = editor.audio == NoteAudio.Attached
    Row(Modifier.fillMaxWidth().padding(top = 10.dp)) {
        Text(
            stringResource(
                when (editor.audio) {
                    NoteAudio.None -> R.string.add_voice
                    NoteAudio.Recording -> R.string.voice_recorded
                    NoteAudio.Attached -> R.string.voice_listen
                }
            ),
            Modifier.weight(1f),
            color = DefaultText,
            fontSize = 14.sp,
        )
        when (editor.audio) {
            NoteAudio.Recording -> Text(elapsedTime(recordedSeconds), color = DefaultText, fontSize = 14.sp)
            NoteAudio.Attached -> Text(elapsedTime((playback?.position ?: 0) / 1000), color = DefaultText, fontSize = 14.sp)
            NoteAudio.None -> Unit
        }
    }
    if (attached) {
        Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier
                    .background(QuranhubColors.Primary, RoundedCornerShape(10.dp))
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PlayButton(playback?.playing == true, onPlayClick)
                PlaybackBar(playback ?: Playback(), onSeek, Modifier.padding(horizontal = 10.dp))
            }
            Image(
                painterResource(R.drawable.ic_delete),
                stringResource(R.string.delete),
                Modifier.padding(start = 10.dp).size(30.dp).clickable(role = Role.Button, onClick = onRemoveRecordingClick),
            )
        }
    } else {
        Image(
            painterResource(R.drawable.player_record_white_ic),
            stringResource(if (editor.audio == NoteAudio.Recording) R.string.stop_recording else R.string.add_voice),
            Modifier
                .padding(top = 10.dp)
                .align(Alignment.CenterHorizontally)
                .size(48.dp)
                .background(
                    if (editor.audio == NoteAudio.Recording) QuranhubColors.Red else QuranhubColors.Primary,
                    RoundedCornerShape(10.dp),
                )
                .clickable(role = Role.Button, onClick = onRecordClick)
                .padding(14.dp),
        )
    }
}
