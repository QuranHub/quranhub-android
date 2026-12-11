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
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import app.quranhub.R
import app.quranhub.core.ui.interfaces.ToolbarActionsListener
import app.quranhub.core.ui.theme.QuranhubTheme
import app.quranhub.feature.main.MainActivity
import app.quranhub.feature.mushaf.ui.TopicsRoute
import app.quranhub.feature.mushaf.viewmodel.SubjectsViewModel

class QuranTopicsFragment : Fragment() {

    private var navDrawerListener: ToolbarActionsListener? = null
    private var query by mutableStateOf("")

    override fun onAttach(context: Context) {
        super.onAttach(context)
        navDrawerListener = context as? ToolbarActionsListener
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
        val viewModel = ViewModelProvider(this@QuranTopicsFragment)[SubjectsViewModel::class.java]
        viewModel.getSubjects(
            resources.getStringArray(R.array.subject_name).toList(),
            resources.getStringArray(R.array.subject_category_name).toList(),
        )
        setContent {
            QuranhubTheme {
                TopicsRoute(
                    viewModel = viewModel,
                    query = query,
                    onMenuClick = { navDrawerListener?.onNavDrawerClick() },
                    onQueryChange = { query = it },
                    onCategoryClick = { (activity as? MainActivity)?.openTopicAyasFragment(it) },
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
    }

    private companion object {
        const val STATE_QUERY = "input_search"
    }
}
