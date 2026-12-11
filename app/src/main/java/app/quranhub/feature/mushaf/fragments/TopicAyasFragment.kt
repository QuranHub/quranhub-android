package app.quranhub.feature.mushaf.fragments

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.os.BundleCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import app.quranhub.core.common.util.ScreenUtils.dismissKeyboard
import app.quranhub.core.data.model.TopicCategory
import app.quranhub.core.ui.interfaces.ToolbarActionsListener
import app.quranhub.core.ui.theme.QuranhubTheme
import app.quranhub.feature.mushaf.listener.QuranNavigationCallbacks
import app.quranhub.feature.mushaf.ui.TopicAyasRoute
import app.quranhub.feature.mushaf.viewmodel.TopicViewModel

class TopicAyasFragment : Fragment() {

    private var quranNavigationCallbacks: QuranNavigationCallbacks? = null
    private var navDrawerListener: ToolbarActionsListener? = null
    private var query by mutableStateOf("")

    override fun onAttach(context: Context) {
        super.onAttach(context)
        navDrawerListener = context as? ToolbarActionsListener
        quranNavigationCallbacks = context as? QuranNavigationCallbacks
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        query = savedInstanceState?.getString(STATE_QUERY).orEmpty()
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = ComposeView(requireContext()).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        val category = BundleCompat.getParcelable(requireArguments(), CATEGORY_ARGS, TopicCategory::class.java)!!
        val viewModel = ViewModelProvider(this@TopicAyasFragment)[TopicViewModel::class.java]
        viewModel.getAyas(category.categoryId)
        setContent {
            QuranhubTheme {
                TopicAyasRoute(
                    viewModel = viewModel,
                    title = category.categoryName.orEmpty(),
                    query = query,
                    onMenuClick = { navDrawerListener?.onNavDrawerClick() },
                    onQueryChange = { query = it },
                    onAyaClick = {
                        dismissKeyboard(requireContext(), this)
                        quranNavigationCallbacks?.gotoQuranPageAya(it.page, it.id, false)
                    },
                )
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_QUERY, query)
    }

    override fun onDetach() {
        super.onDetach()
        navDrawerListener = null
        quranNavigationCallbacks = null
    }

    companion object {
        private const val CATEGORY_ARGS = "CATEGORY_ARGS"
        private const val STATE_QUERY = "input_search"
        fun getInstance(category: TopicCategory?): TopicAyasFragment {
            val bundle = Bundle()
            bundle.putParcelable(CATEGORY_ARGS, category)
            val fragment = TopicAyasFragment()
            fragment.arguments = bundle
            return fragment
        }
    }
}
