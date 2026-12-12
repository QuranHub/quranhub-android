package app.quranhub.core.ui.dialogs

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.Window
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.quranhub.R
import app.quranhub.core.common.util.DialogUtils.DIALOG_STD_WIDTH_SCREEN_RATIO_LANDSCAPE
import app.quranhub.core.common.util.DialogUtils.DIALOG_STD_WIDTH_SCREEN_RATIO_PORTRAIT
import app.quranhub.core.common.util.DialogUtils.adjustDialogSize
import app.quranhub.core.data.util.NetworkUtil.isNetworkAvailable
import app.quranhub.core.ui.theme.QuranhubColors
import app.quranhub.core.ui.theme.QuranhubTheme
import app.quranhub.core.ui.viewmodel.AudioDownloadAmountViewModel
import app.quranhub.core.ui.viewmodel.AudioDownloadAmountViewModel.AudioDownloadAmountEvent
import app.quranhub.core.ui.viewmodel.AudioDownloadAmountViewModel.AudioDownloadAmountUiState
import app.quranhub.core.ui.viewmodel.AudioDownloadAmountViewModel.Companion.OPTION_DOWNLOAD_ALL
import app.quranhub.core.ui.viewmodel.AudioDownloadAmountViewModel.Companion.OPTION_DOWNLOAD_SURA
import androidx.compose.ui.graphics.Color as ComposeColor

/**
 * A `DialogFragment` that allows the user to choose the Quran audio amount he wants to download.
 * Use the [AudioDownloadAmountDialogFragment.newInstance] factory method to
 * create an instance of this fragment.
 */
class AudioDownloadAmountDialogFragment : DialogFragment() {

    private var recitationId = 0
    private var reciterId: String? = null
    private var suraId = 0 // [optional, defaults to 1]
    private var listener: AudioDownloadListener? = null

    private val viewModel: AudioDownloadAmountViewModel by viewModels {
        viewModelFactory {
            initializer {
                AudioDownloadAmountViewModel(
                    requireActivity().application, recitationId, reciterId!!, suraId
                )
            }
        }
    }

    override fun onAttach(context: Context) {
        super.onAttach(context)
        listener = if (context is AudioDownloadListener) {
            context
        } else if (parentFragment is AudioDownloadListener) {
            parentFragment as AudioDownloadListener?
        } else {
            throw RuntimeException(
                "The containing fragment or activity must implement" +
                        " AudioDownloadAmountDialogFragment#AudioDownloadListener interface"
            )
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let {
            recitationId = it.getInt(ARG_RECITATION_ID)
            reciterId = it.getString(ARG_RECITER_ID)
            suraId = it.getInt(ARG_SURA_ID, 1)
        }
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val dialog = super.onCreateDialog(savedInstanceState)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window!!.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        return dialog
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = ComposeView(requireContext()).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        setContent {
            QuranhubTheme {
                AudioDownloadAmountDialogRoute(
                    viewModel = viewModel,
                    onDownloadStarted = {
                        Toast.makeText(
                            requireContext(), R.string.msg_quran_audio_download_started,
                            Toast.LENGTH_SHORT
                        ).show()
                        listener!!.onClickDownload()
                        dismiss()
                    },
                    onCancelClick = ::dismiss,
                    onDownloadClick = ::onDownloadButtonClick,
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        adjustDialogSize(
            this, DIALOG_STD_WIDTH_SCREEN_RATIO_PORTRAIT, 0.4f,
            DIALOG_STD_WIDTH_SCREEN_RATIO_LANDSCAPE, 0.7f
        )
    }

    private fun onDownloadButtonClick() {
        if (!isNetworkAvailable(requireContext())) {
            Toast.makeText(activity, getString(R.string.no_internet), Toast.LENGTH_LONG).show()
            return
        }
        viewModel.startDownload()
    }

    interface AudioDownloadListener {
        fun onClickDownload()
    }

    companion object {
        private const val ARG_RECITATION_ID = "ARG_RECITATION_ID"
        private const val ARG_RECITER_ID = "ARG_RECITER_ID"
        private const val ARG_SURA_ID = "ARG_SURA_ID" // [optional]

        /**
         * Use this factory method to create a new instance of
         * this fragment using the provided parameters.
         *
         * @param recitationId Recitation ID as in [app.quranhub.core.data.Constants.Recitation]
         * @param reciterId    A reciter ID.
         * @param suraId       A sura ID to be selected when opening the dialog.
         * @return A new instance of fragment AudioDownloadAmountDialogFragment.
         */
        @JvmOverloads
        fun newInstance(
            recitationId: Int, reciterId: String, suraId: Int = 1
        ): AudioDownloadAmountDialogFragment {
            val dialogFragment = AudioDownloadAmountDialogFragment()
            val args = Bundle()
            args.putInt(ARG_RECITATION_ID, recitationId)
            args.putString(ARG_RECITER_ID, reciterId)
            args.putInt(ARG_SURA_ID, suraId)
            dialogFragment.arguments = args
            return dialogFragment
        }
    }
}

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
        // STARTED only, so dismiss() never lands after onSaveInstanceState.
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
            .clickable(onClick = onClick)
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
                .clickable { expanded = true }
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
