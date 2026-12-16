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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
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
import app.quranhub.core.common.util.DialogUtils.adjustDialogSize
import app.quranhub.core.data.model.ReciterModel
import app.quranhub.core.ui.dialogs.QuranRecitersDialogFragment.ReciterSelectionListener
import app.quranhub.core.ui.theme.QuranhubColors
import app.quranhub.core.ui.theme.QuranhubTheme
import app.quranhub.core.ui.viewmodel.ReciterPickerViewModel
import app.quranhub.core.ui.viewmodel.ReciterPickerViewModel.ReciterPickerEvent
import app.quranhub.core.ui.viewmodel.ReciterPickerViewModel.ReciterPickerUiState

/**
 * A `DialogFragment` that displays the available Quran reciters for the user to choose from.
 *
 *
 * Activities or parent fragments that shows this DialogFragment must implement the
 * [ReciterSelectionListener] interface to handle interaction events.
 * Use the [QuranRecitersDialogFragment.newInstance] factory method to
 * create an instance of this fragment.
 */
class QuranRecitersDialogFragment : DialogFragment() {

    private var recitationId = 0
    private var selectedReciterId: String? = null
    private var reciterSelectionListener: ReciterSelectionListener? = null

    private val viewModel: ReciterPickerViewModel by viewModels {
        viewModelFactory {
            initializer {
                ReciterPickerViewModel(
                    requireActivity().application, recitationId, selectedReciterId
                )
            }
        }
    }

    override fun onAttach(context: Context) {
        super.onAttach(context)
        reciterSelectionListener = if (context is ReciterSelectionListener) {
            context
        } else if (parentFragment is ReciterSelectionListener) {
            parentFragment as ReciterSelectionListener?
        } else {
            throw RuntimeException(
                "Activities or parent fragments that shows this DialogFragment"
                        + " must implement ReciterSelectionListener"
            )
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let {
            recitationId = it.getInt(ARG_RECITATION_ID)
            selectedReciterId = it.getString(ARG_SELECTED_RECITER_ID)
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
                QuranRecitersDialogRoute(
                    viewModel = viewModel,
                    onNoReciters = {
                        Toast.makeText(requireContext(), R.string.no_reciters, Toast.LENGTH_SHORT)
                            .show()
                    },
                    onReciterSelected = { recitationId, reciter ->
                        reciterSelectionListener!!.onReciterSelected(recitationId, reciter)
                        dismiss()
                    },
                    onBackClick = ::dismiss,
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        adjustDialogSize(this)
    }

    override fun onDetach() {
        super.onDetach()
        reciterSelectionListener = null
    }

    /**
     * This interface must be implemented by activities or parent fragments that contain this
     * dialog fragment to allow an interaction in this fragment to be communicated
     * to the activity or parent fragment.
     */
    interface ReciterSelectionListener {
        fun onReciterSelected(recitationId: Int, reciterModel: ReciterModel)
    }

    companion object {

        private const val ARG_RECITATION_ID = "ARG_RECITATION_ID"
        private const val ARG_SELECTED_RECITER_ID = "ARG_SELECTED_RECITER_ID"

        /**
         * Use this factory method to create a new instance of
         * this fragment using the provided parameters.
         *
         * @param recitationId      A recitation ID as in [Constants.Recitation].
         * @param selectedReciterId The current selected reciter ID.
         * @return A new instance of fragment QuranRecitersDialogFragment.
         */
        @JvmStatic
        @JvmOverloads
        fun newInstance(
            recitationId: Int,
            selectedReciterId: String? = null
        ): QuranRecitersDialogFragment {
            val recitersDialogFragment = QuranRecitersDialogFragment()
            val args = Bundle()
            args.putInt(ARG_RECITATION_ID, recitationId)
            args.putString(ARG_SELECTED_RECITER_ID, selectedReciterId)
            recitersDialogFragment.arguments = args
            return recitersDialogFragment
        }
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
        // STARTED only, so results and dismiss() never land after onSaveInstanceState.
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
