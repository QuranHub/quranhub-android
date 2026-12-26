package app.quranhub.core.ui.dialogs

import android.app.Application
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.quranhub.R
import app.quranhub.core.common.util.DialogUtils.DIALOG_STD_WIDTH_SCREEN_RATIO_LANDSCAPE
import app.quranhub.core.common.util.DialogUtils.DIALOG_STD_WIDTH_SCREEN_RATIO_PORTRAIT
import app.quranhub.core.data.util.NetworkUtil.isNetworkAvailable
import app.quranhub.core.ui.theme.QuranhubColors
import app.quranhub.core.ui.viewmodel.AudioDownloadAmountViewModel
import app.quranhub.core.ui.viewmodel.AudioDownloadAmountViewModel.AudioDownloadAmountEvent
import app.quranhub.core.ui.viewmodel.AudioDownloadAmountViewModel.AudioDownloadAmountUiState
import app.quranhub.core.ui.viewmodel.AudioDownloadAmountViewModel.Companion.OPTION_DOWNLOAD_ALL
import app.quranhub.core.ui.viewmodel.AudioDownloadAmountViewModel.Companion.OPTION_DOWNLOAD_SURA
import java.util.UUID
import androidx.compose.ui.graphics.Color as ComposeColor

/** Picks how much of [reciterId]'s audio to download; [onDownloadStarted] fires once it starts. */
@Composable
fun AudioDownloadAmountDialog(
    recitationId: Int,
    reciterId: String,
    onDownloadStarted: () -> Unit,
    onDismiss: () -> Unit,
    suraId: Int = 1,
) {
    val application = LocalContext.current.applicationContext as Application
    val context = LocalContext.current
    // Keyed per opening: each opening starts fresh, and rotation keeps it.
    val opening = rememberSaveable { UUID.randomUUID().toString() }
    val viewModel = viewModel(key = "AudioDownloadAmountDialog:$opening") {
        AudioDownloadAmountViewModel(application, recitationId, reciterId, suraId)
    }
    ScreenFractionDialog(onDismiss, DownloadAmountDialogSize) {
        AudioDownloadAmountDialogRoute(
            viewModel = viewModel,
            onDownloadStarted = {
                Toast.makeText(context, R.string.msg_quran_audio_download_started, Toast.LENGTH_SHORT).show()
                onDownloadStarted()
            },
            onCancelClick = onDismiss,
            onDownloadClick = {
                if (isNetworkAvailable(context)) {
                    viewModel.startDownload()
                } else {
                    Toast.makeText(context, R.string.no_internet, Toast.LENGTH_LONG).show()
                }
            },
        )
    }
}

private val DownloadAmountDialogSize = DialogSize(
    portraitWidth = DIALOG_STD_WIDTH_SCREEN_RATIO_PORTRAIT,
    landscapeWidth = DIALOG_STD_WIDTH_SCREEN_RATIO_LANDSCAPE,
    portraitHeight = 0.4f,
    landscapeHeight = 0.7f,
)

private val OptionDivider = ComposeColor(0xFFB9C8C3)
private val OptionText = ComposeColor(0xFF49454F)

@Composable
private fun AudioDownloadAmountDialogRoute(
    viewModel: AudioDownloadAmountViewModel,
    onDownloadStarted: () -> Unit,
    onCancelClick: () -> Unit,
    onDownloadClick: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(viewModel, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.events.collect { event ->
                when (event) {
                    is AudioDownloadAmountEvent.DownloadStarted -> onDownloadStarted()
                }
            }
        }
    }
    AudioDownloadAmountDialogContent(
        state = state,
        onSuraSelected = viewModel::onSuraSelected,
        onSuraOptionClick = viewModel::onSuraDownloadOptionSelected,
        onAllOptionClick = viewModel::onDownloadAllOptionSelected,
        onCancelClick = onCancelClick,
        onDownloadClick = onDownloadClick,
    )
}

@Composable
internal fun AudioDownloadAmountDialogContent(
    state: AudioDownloadAmountUiState,
    onSuraSelected: (suraId: Int) -> Unit,
    onSuraOptionClick: () -> Unit,
    onAllOptionClick: () -> Unit,
    onCancelClick: () -> Unit,
    onDownloadClick: () -> Unit,
) {
    DialogFrame(stringResource(R.string.title_dialog_audio_download_amount)) {
        Column(
            Modifier
                .weight(1f)
                .padding(bottom = 10.dp)
                .verticalScroll(rememberScrollState())
        ) {
            AmountOption(
                text = stringResource(R.string.download_amount_option_one_sura),
                selected = state.selectedOption == OPTION_DOWNLOAD_SURA,
                onClick = onSuraOptionClick,
            ) {
                SuraPicker(state.suraId, onSuraSelected)
            }
            OptionDividerLine()
            AmountOption(
                text = stringResource(R.string.download_amount_option_all_suras),
                selected = state.selectedOption == OPTION_DOWNLOAD_ALL,
                onClick = onAllOptionClick,
            ) {
                Spacer(Modifier.padding(end = 19.dp))
            }
            OptionDividerLine()
        }
        Row(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 10.dp)) {
            DialogButton(stringResource(R.string.cancel), enabled = true, onClick = onCancelClick)
            Spacer(Modifier.size(10.dp))
            DialogButton(stringResource(R.string.download), enabled = true, onClick = onDownloadClick)
        }
    }
}

@Composable
private fun AmountOption(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    trailing: @Composable RowScope.() -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, Modifier.weight(1f), color = OptionText, fontSize = 14.sp)
        trailing()
        Image(
            painter = painterResource(R.drawable.check_gold_ic),
            contentDescription = null,
            modifier = Modifier
                .size(19.dp)
                .alpha(if (selected) 1f else 0f),
        )
    }
}

@Composable
private fun SuraPicker(suraId: Int, onSuraSelected: (suraId: Int) -> Unit) {
    val suras = stringArrayResource(R.array.sura_name)
    var expanded by remember { mutableStateOf(false) }
    Box(Modifier.padding(start = 10.dp, end = 19.dp)) {
        Row(
            Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(QuranhubColors.Primary)
                .clickable(role = Role.DropdownList) { expanded = true }
                .padding(horizontal = 5.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = suras[suraId - 1],
                modifier = Modifier.padding(start = 8.dp),
                color = ComposeColor.White,
                fontSize = 14.sp,
            )
            Image(
                painter = painterResource(R.drawable.dropdown_arrow_gold_small_ic),
                contentDescription = null,
                modifier = Modifier
                    .padding(start = 2.dp, end = 5.dp)
                    .size(14.dp),
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = ComposeColor.White,
        ) {
            suras.forEachIndexed { index, sura ->
                DropdownMenuItem(
                    text = { Text(sura, fontSize = 14.sp) },
                    onClick = {
                        expanded = false
                        onSuraSelected(index + 1)
                    },
                )
            }
        }
    }
}

@Composable
private fun OptionDividerLine() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(OptionDivider)
    )
}
