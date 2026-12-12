package app.quranhub.feature.mushaf.fragments

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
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
import app.quranhub.feature.mushaf.listener.QuranNavigationCallbacks
import app.quranhub.feature.mushaf.model.SearchFilter
import app.quranhub.feature.mushaf.ui.SearchRoute
import app.quranhub.feature.mushaf.viewmodel.SearchViewModel

class SearchFragment : Fragment() {

    private var quranNavigationCallbacks: QuranNavigationCallbacks? = null
    private var navDrawerListener: ToolbarActionsListener? = null
    private lateinit var searchViewModel: SearchViewModel

    override fun onAttach(context: Context) {
        super.onAttach(context)
        navDrawerListener = context as? ToolbarActionsListener
        quranNavigationCallbacks = context as? QuranNavigationCallbacks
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
                    onMenuClick = { navDrawerListener?.onNavDrawerClick() },
                    onFilterClick = ::onFilterClick,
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
            searchViewModel.pickHizb(bundle.getInt(OptionsListDialogFragment.RESULT_ITEM_INDEX))
        }
        childFragmentManager.setFragmentResultListener(REQUEST_QUARTER_FILTER, viewLifecycleOwner) { _, bundle ->
            searchViewModel.pickQuarter(bundle.getInt(OptionsListDialogFragment.RESULT_ITEM_INDEX))
        }
    }

    override fun onDetach() {
        super.onDetach()
        navDrawerListener = null
        quranNavigationCallbacks = null
    }

    /**
     * Filter clicks can be delivered after onSaveInstanceState (queued click, activity
     * going to background), and DialogFragment.show() then throws IllegalStateException.
     * The user is leaving the screen anyway, so drop the click instead of committing.
     */
    private fun showFilterDialog(dialog: DialogFragment, tag: String) {
        if (!isAdded || childFragmentManager.isStateSaved) return
        dialog.show(childFragmentManager, tag)
    }

    private fun onFilterClick(filter: SearchFilter) {
        val filters = searchViewModel.filters.value
        when (filter) {
            SearchFilter.Juz, SearchFilter.Sura -> searchViewModel.openPicker(filter)
            SearchFilter.Hizb -> {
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
            SearchFilter.Quarter -> {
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
        }
    }

    companion object {
        const val HEZB_FILTER_CODE = 3
        const val QUARTER_FILTER_CODE = 4
        private const val REQUEST_HEZB_FILTER = "SearchFragment:hezb_filter"
        private const val REQUEST_QUARTER_FILTER = "SearchFragment:quarter_filter"
    }
}
