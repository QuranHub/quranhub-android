package app.quranhub.feature.mushaf.fragments

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import app.quranhub.R
import app.quranhub.core.common.util.ScreenUtils.dismissKeyboard
import app.quranhub.core.ui.dialogs.OptionsListDialogFragment
import app.quranhub.core.ui.interfaces.ToolbarActionsListener
import app.quranhub.core.ui.theme.QuranhubTheme
import app.quranhub.feature.mushaf.dialogs.OptionDialog
import app.quranhub.feature.mushaf.listener.QuranNavigationCallbacks
import app.quranhub.feature.mushaf.model.SearchFilters
import app.quranhub.feature.mushaf.ui.SearchRoute
import app.quranhub.feature.mushaf.viewmodel.SearchViewModel

class SearchFragment : Fragment(), OptionDialog.ItemClickListener {

    private var quranNavigationCallbacks: QuranNavigationCallbacks? = null
    private var navDrawerListener: ToolbarActionsListener? = null
    private lateinit var searchViewModel: SearchViewModel
    private var query by mutableStateOf("")
    private var filters by mutableStateOf(SearchFilters())
    private var filtersShown by mutableStateOf(false)

    override fun onAttach(context: Context) {
        super.onAttach(context)
        navDrawerListener = context as? ToolbarActionsListener
        quranNavigationCallbacks = context as? QuranNavigationCallbacks
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) {
            query = savedInstanceState.getString(STATE_QUERY).orEmpty()
            filters = SearchFilters(
                juz = savedInstanceState.getInt(STATE_JUZ),
                sura = savedInstanceState.getInt(STATE_SURA),
                hizb = savedInstanceState.getInt(STATE_HIZB),
                quarter = savedInstanceState.getInt(STATE_QUARTER),
            )
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = ComposeView(requireContext()).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        searchViewModel = ViewModelProvider(this@SearchFragment)[SearchViewModel::class.java]
        setContent {
            QuranhubTheme {
                SearchRoute(
                    viewModel = searchViewModel,
                    query = query,
                    filters = filters,
                    filtersShown = filtersShown,
                    onMenuClick = { navDrawerListener?.onNavDrawerClick() },
                    onQueryChange = {
                        query = it
                        search()
                    },
                    onToggleFilters = { filtersShown = !filtersShown },
                    onJuzClick = ::onClickJuzFilter,
                    onSuraClick = ::onClickSuraFilter,
                    onHizbClick = ::onClickHizbFilter,
                    onQuarterClick = ::onClickQuarterFilter,
                    onResultClick = {
                        dismissKeyboard(requireContext(), this)
                        quranNavigationCallbacks?.gotoQuranPageAya(it.page, it.id, true)
                    },
                )
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        childFragmentManager.setFragmentResultListener(REQUEST_HEZB_FILTER, viewLifecycleOwner) { _, bundle ->
            filters = filters.pickHizb(bundle.getInt(OptionsListDialogFragment.RESULT_ITEM_INDEX))
            search()
        }
        childFragmentManager.setFragmentResultListener(REQUEST_QUARTER_FILTER, viewLifecycleOwner) { _, bundle ->
            filters = filters.pickQuarter(bundle.getInt(OptionsListDialogFragment.RESULT_ITEM_INDEX))
            search()
        }
    }

    override fun onDetach() {
        super.onDetach()
        navDrawerListener = null
        quranNavigationCallbacks = null
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_QUERY, query)
        outState.putInt(STATE_JUZ, filters.juz)
        outState.putInt(STATE_SURA, filters.sura)
        outState.putInt(STATE_HIZB, filters.hizb)
        outState.putInt(STATE_QUARTER, filters.quarter)
    }

    private fun search() = searchViewModel.search(query, filters)

    /**
     * Filter clicks can be delivered after onSaveInstanceState (queued click, activity
     * going to background), and DialogFragment.show() then throws IllegalStateException.
     * The user is leaving the screen anyway, so drop the click instead of committing.
     */
    private fun showFilterDialog(dialog: DialogFragment, tag: String) {
        if (!isAdded || childFragmentManager.isStateSaved) return
        dialog.show(childFragmentManager, tag)
    }

    private fun onClickJuzFilter() {
        val juzNames = resources.getStringArray(R.array.agza2_name)
        val options = listOf(getString(R.string.all_guz2)) + juzNames
        val selected = if (filters.juz == 0) getString(R.string.all_guz2) else juzNames[filters.juz - 1]
        showFilterDialog(
            OptionDialog.getInstance(ArrayList(options), selected, JUZ_FILTER_CODE, getString(R.string.chapters)),
            "JuzDialog",
        )
    }

    private fun onClickSuraFilter() {
        val suraNames = resources.getStringArray(R.array.sura_name)
        val options = if (filters.juz == 0) {
            listOf(getString(R.string.all_sura)) + suraNames
        } else {
            searchViewModel.suras.value.orEmpty().map { suraNames[it - 1] }
        }
        val selected = if (filters.sura == 0) getString(R.string.all_sura) else suraNames[filters.sura - 1]
        showFilterDialog(
            OptionDialog.getInstance(ArrayList(options), selected, SURA_FILTER_CODE, getString(R.string.suras)),
            "OptionDialog",
        )
    }

    private fun onClickHizbFilter() {
        if (!filters.canPickHizb) {
            Toast.makeText(activity, R.string.select_juz_first, Toast.LENGTH_LONG).show()
            return
        }
        val options = listOf(getString(R.string.all_hezb)) + resources.getStringArray(R.array.hezb_name)
        showFilterDialog(
            OptionsListDialogFragment.getInstance(
                getString(R.string.hizb), options, filters.hizb, REQUEST_HEZB_FILTER, HEZB_FILTER_CODE
            ),
            "HizbFilterDialog",
        )
    }

    private fun onClickQuarterFilter() {
        if (!filters.canPickQuarter) {
            Toast.makeText(activity, R.string.select_hezb_first, Toast.LENGTH_LONG).show()
            return
        }
        val options = listOf(getString(R.string.all_quarters)) + resources.getStringArray(R.array.quarter_name)
        showFilterDialog(
            OptionsListDialogFragment.getInstance(
                getString(R.string.rub3), options, filters.quarter, REQUEST_QUARTER_FILTER, QUARTER_FILTER_CODE
            ),
            "QuarterFilterDialog",
        )
    }

    override fun onItemClick(optionName: String?, optionIndex: Int, requestCode: Int) {
        if (requestCode == SURA_FILTER_CODE) {
            filters = filters.pickSura(optionIndex, searchViewModel.suras.value)
            search()
        } else if (requestCode == JUZ_FILTER_CODE) {
            val juzChanged = optionIndex != filters.juz
            filters = filters.pickJuz(optionIndex)
            if (optionIndex != 0) searchViewModel.getChapterSuras(optionIndex)
            if (juzChanged) search()
        }
    }

    companion object {
        const val SURA_FILTER_CODE = 1
        const val JUZ_FILTER_CODE = 2
        const val HEZB_FILTER_CODE = 3
        const val QUARTER_FILTER_CODE = 4
        private const val REQUEST_HEZB_FILTER = "SearchFragment:hezb_filter"
        private const val REQUEST_QUARTER_FILTER = "SearchFragment:quarter_filter"
        private const val STATE_QUERY = "input_search"
        private const val STATE_JUZ = "selected_juz"
        private const val STATE_SURA = "selected_sura"
        private const val STATE_HIZB = "input_hezb"
        private const val STATE_QUARTER = "input_qurater"
    }
}
