package app.quranhub.core.ui.dialogs

import android.app.Application
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.quranhub.R
import app.quranhub.core.data.model.ReciterModel
import app.quranhub.core.ui.theme.QuranhubColors
import app.quranhub.core.ui.viewmodel.ReciterPickerViewModel
import app.quranhub.core.ui.viewmodel.ReciterPickerViewModel.ReciterPickerEvent
import app.quranhub.core.ui.viewmodel.ReciterPickerViewModel.ReciterPickerUiState
import java.util.UUID

/** Lists the reciters of [recitationId]; [onReciterSelected] fires on Select, then the dialog should close. */
@Composable
fun QuranRecitersDialog(
    recitationId: Int,
    onReciterSelected: (recitationId: Int, reciter: ReciterModel) -> Unit,
    onDismiss: () -> Unit,
    selectedReciterId: String? = null,
) {
    val application = LocalContext.current.applicationContext as Application
    val context = LocalContext.current
    // One ViewModel per opening, like the per-show DialogFragment it replaces.
    val opening = rememberSaveable { UUID.randomUUID().toString() }
    val viewModel = viewModel(key = "QuranRecitersDialog:$opening") {
        ReciterPickerViewModel(application, recitationId, selectedReciterId)
    }
    ScreenFractionDialog(onDismiss, StandardDialogSize) {
        QuranRecitersDialogRoute(
            viewModel = viewModel,
            onNoReciters = { Toast.makeText(context, R.string.no_reciters, Toast.LENGTH_SHORT).show() },
            onReciterSelected = onReciterSelected,
            onBackClick = onDismiss,
        )
    }
}

@Composable
private fun QuranRecitersDialogRoute(
    viewModel: ReciterPickerViewModel,
    onNoReciters: () -> Unit,
    onReciterSelected: (recitationId: Int, reciter: ReciterModel) -> Unit,
    onBackClick: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(viewModel, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.events.collect { event ->
                when (event) {
                    is ReciterPickerEvent.NoReciters -> onNoReciters()
                    is ReciterPickerEvent.ReciterSelected ->
                        onReciterSelected(event.recitationId, event.reciterModel)
                }
            }
        }
    }
    QuranRecitersDialogContent(
        state = state,
        onReciterClick = viewModel::onReciterClicked,
        onBackClick = onBackClick,
        onSelectClick = viewModel::onSelectClicked,
    )
}

@Composable
internal fun QuranRecitersDialogContent(
    state: ReciterPickerUiState,
    onReciterClick: (Int) -> Unit,
    onBackClick: () -> Unit,
    onSelectClick: () -> Unit,
) {
    DialogFrame(stringResource(R.string.title_dialog_quran_reciter)) {
        if (state.showDownloadedOnlyMessage) {
            Text(
                text = stringResource(R.string.msg_downloaded_reciters_only),
                modifier = Modifier.padding(horizontal = 10.dp),
                fontSize = 14.sp,
            )
        }
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(bottom = 5.dp)
        ) {
            OptionsList(
                options = state.reciterNames,
                thumbnails = null,
                selectedIndex = state.selectedReciterIndex,
                onOptionClick = onReciterClick,
                modifier = Modifier.fillMaxSize(),
            )
            if (state.loading) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(48.dp),
                    color = QuranhubColors.Accent,
                )
            }
            if (state.showNoInternetMessage) {
                Text(
                    text = stringResource(R.string.msg_internet_connection_failed),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(19.dp),
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }
        Row(
            Modifier.padding(start = 14.dp, end = 14.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            DialogButton(stringResource(R.string.back), enabled = true, onClick = onBackClick)
            DialogButton(
                stringResource(R.string.select),
                enabled = state.isSelectEnabled,
                onClick = onSelectClick,
            )
        }
    }
}

@Composable
internal fun RowScope.DialogButton(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
    fontSize: TextUnit = 14.sp,
    fontWeight: FontWeight? = null,
    singleLine: Boolean = false,
) {
    Button(
        onClick = onClick,
        modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp),
        enabled = enabled,
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = QuranhubColors.Primary,
            contentColor = androidx.compose.ui.graphics.Color.White,
            // What the old disabled @drawable/button rendered as on device.
            disabledContainerColor = androidx.compose.ui.graphics.Color(0xFFE4E4E4),
            disabledContentColor = androidx.compose.ui.graphics.Color.White,
        ),
    ) {
        Text(text, fontSize = fontSize, fontWeight = fontWeight, maxLines = if (singleLine) 1 else Int.MAX_VALUE)
    }
}
