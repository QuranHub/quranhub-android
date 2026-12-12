package app.quranhub.feature.mushaf.fragments

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import app.quranhub.R
import app.quranhub.core.common.util.ScreenUtils.dismissKeyboard
import app.quranhub.core.ui.dialogs.OptionsListDialogFragment
import app.quranhub.core.ui.interfaces.ToolbarActionsListener
import app.quranhub.core.ui.theme.QuranhubTheme
import app.quranhub.feature.mushaf.listener.QuranNavigationCallbacks
import app.quranhub.feature.mushaf.ui.JUZ_INDEX_TAB
import app.quranhub.feature.mushaf.ui.SuraJuzIndexRoute
import app.quranhub.feature.mushaf.viewmodel.Guz2IndexViewModel
import app.quranhub.feature.mushaf.viewmodel.SuraIndexViewModel

class SuraGuz2IndexFragment : Fragment() {

    private var toolbarActionsListener: ToolbarActionsListener? = null
    private var quranNavigationCallbacks: QuranNavigationCallbacks? = null
    private var selectedTab by mutableIntStateOf(SURA_INDEX_TAB)
    private var inputSearch by mutableStateOf("")
    private var selectedGuz2Filter by mutableIntStateOf(Guz2IndexViewModel.ALL_JUZ)

    override fun onAttach(context: Context) {
        super.onAttach(context)
        toolbarActionsListener = context as? ToolbarActionsListener
            ?: error("The parent activity must implement ToolbarActionsListener interface.")
        quranNavigationCallbacks = context as? QuranNavigationCallbacks
            ?: error("The containing Activity must implement QuranNavigationCallbacks interface")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) {
            selectedTab = savedInstanceState.getInt(STATE_SELECTED_TAB)
            inputSearch = savedInstanceState.getString(STATE_INPUT_SEARCH).orEmpty()
            selectedGuz2Filter = savedInstanceState.getInt(STATE_SELECTED_GUZ2_FILTER)
        } else if (arguments != null) {
            selectedTab = requireArguments().getInt(ARG_SELECTED_TAB)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = ComposeView(requireContext()).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        val viewModelProvider = ViewModelProvider(this@SuraGuz2IndexFragment)
        val suraViewModel = viewModelProvider[SuraIndexViewModel::class.java]
        val juzViewModel = viewModelProvider[Guz2IndexViewModel::class.java]
        setContent {
            QuranhubTheme {
                SuraJuzIndexRoute(
                    suraViewModel = suraViewModel,
                    juzViewModel = juzViewModel,
                    selectedTab = selectedTab,
                    query = inputSearch,
                    juzFilter = selectedGuz2Filter,
                    onMenuClick = { toolbarActionsListener?.onNavDrawerClick() },
                    onTabSelected = ::selectTab,
                    onQueryChange = { inputSearch = it },
                    onFilterClick = ::showGuz2FilterDialog,
                    onOpenPage = { page ->
                        dismissKeyboard(requireActivity(), this)
                        quranNavigationCallbacks?.gotoQuranPage(page)
                    },
                )
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        childFragmentManager.setFragmentResultListener(
            REQUEST_GUZ2_FILTER, viewLifecycleOwner
        ) { _, bundle ->
            selectedGuz2Filter = bundle.getInt(OptionsListDialogFragment.RESULT_ITEM_INDEX)
        }
    }

    override fun onDetach() {
        super.onDetach()
        toolbarActionsListener = null
        quranNavigationCallbacks = null
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(STATE_SELECTED_TAB, selectedTab)
        outState.putString(STATE_INPUT_SEARCH, inputSearch)
        outState.putInt(STATE_SELECTED_GUZ2_FILTER, selectedGuz2Filter)
    }

    private fun selectTab(tab: Int) {
        selectedTab = tab
        if (tab == JUZ_INDEX_TAB) inputSearch = ""
    }

    private fun showGuz2FilterDialog() {
        val guz2Options = listOf(getString(R.string.all_guz2)) +
            resources.getStringArray(R.array.agza2_name)
        OptionsListDialogFragment.getInstance(
            getString(R.string.title_options_dialog_filter_guz2_index),
            guz2Options, selectedGuz2Filter, REQUEST_GUZ2_FILTER, RC_GUZ2_FILTER
        ).show(childFragmentManager, "guz2Dialog")
    }

    companion object {
        private const val ARG_SELECTED_TAB = "ARG_SELECTED_TAB"
        private const val STATE_SELECTED_TAB = "STATE_SELECTED_TAB"
        private const val STATE_INPUT_SEARCH = "STATE_INPUT_SEARCH"
        private const val STATE_SELECTED_GUZ2_FILTER = "STATE_SELECTED_GUZ2_FILTER"

        const val SURA_INDEX_TAB = app.quranhub.feature.mushaf.ui.SURA_INDEX_TAB
        const val GUZ2_INDEX_TAB = JUZ_INDEX_TAB
        private const val RC_GUZ2_FILTER = 0
        private const val REQUEST_GUZ2_FILTER = "SuraGuz2IndexFragment:guz2_filter"

        fun newInstance(selectedTab: Int): SuraGuz2IndexFragment {
            val fragment = SuraGuz2IndexFragment()
            val args = Bundle()
            args.putInt(ARG_SELECTED_TAB, selectedTab)
            fragment.arguments = args
            return fragment
        }
    }
}
