package app.quranhub.feature.mushaf.fragments

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.quranhub.core.data.local.prefs.AppPreferencesManager.getQuranTranslationLanguage
import app.quranhub.core.ui.interfaces.ToolbarActionsListener
import app.quranhub.core.ui.theme.QuranhubTheme
import app.quranhub.feature.main.MainActivity
import app.quranhub.feature.mushaf.ui.TranslationsLibraryRoute
import app.quranhub.feature.mushaf.viewmodel.TranslationsViewModel

class TranslationsLibraryFragment : Fragment() {

    private var navDrawerListener: ToolbarActionsListener? = null

    private val viewModel: TranslationsViewModel by viewModels {
        viewModelFactory {
            initializer {
                TranslationsViewModel(
                    requireActivity().application,
                    getQuranTranslationLanguage(requireContext()),
                    savedState = createSavedStateHandle(),
                )
            }
        }
    }

    override fun onAttach(context: Context) {
        super.onAttach(context)
        navDrawerListener = context as? ToolbarActionsListener
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = ComposeView(requireContext()).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        viewModel.refreshSelectedBook()
        setContent {
            QuranhubTheme {
                TranslationsLibraryRoute(
                    viewModel = viewModel,
                    onMenuClick = { navDrawerListener?.onNavDrawerClick() },
                    onTranslationSelected = { book ->
                        (activity as? MainActivity)?.openTafseerScreen(book.databaseName, book.name)
                    },
                )
            }
        }
    }

    override fun onDetach() {
        super.onDetach()
        navDrawerListener = null
    }
}
