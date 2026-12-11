package app.quranhub.feature.mushaf.fragments

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import app.quranhub.core.common.util.ScreenUtils.dismissKeyboard
import app.quranhub.core.ui.interfaces.ToolbarActionsListener
import app.quranhub.core.ui.theme.QuranhubTheme
import app.quranhub.feature.mushaf.listener.QuranNavigationCallbacks
import app.quranhub.feature.mushaf.ui.BookmarksRoute
import app.quranhub.feature.mushaf.viewmodel.BookmarksViewModel

class BookmarksFragment : Fragment() {

    private var navDrawerListener: ToolbarActionsListener? = null
    private var quranNavigationCallbacks: QuranNavigationCallbacks? = null

    override fun onAttach(context: Context) {
        super.onAttach(context)
        navDrawerListener = context as? ToolbarActionsListener
            ?: error("The parent of this fragment must implement ToolbarActionsListener interface.")
        quranNavigationCallbacks = context as? QuranNavigationCallbacks
            ?: error("The parent of this fragment must implement QuranNavigationCallbacks interface.")
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = ComposeView(requireContext()).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        val viewModel = ViewModelProvider(this@BookmarksFragment)[BookmarksViewModel::class.java]
        setContent {
            QuranhubTheme {
                BookmarksRoute(
                    viewModel = viewModel,
                    onMenuClick = { navDrawerListener?.onNavDrawerClick() },
                    onBookmarkClick = {
                        dismissKeyboard(requireActivity(), this)
                        quranNavigationCallbacks?.gotoQuranPageAya(it.pageNumber, it.ayaId, false)
                    },
                )
            }
        }
    }

    override fun onDetach() {
        super.onDetach()
        navDrawerListener = null
        quranNavigationCallbacks = null
    }

    companion object {
        fun newInstance(): BookmarksFragment = BookmarksFragment()
    }
}
