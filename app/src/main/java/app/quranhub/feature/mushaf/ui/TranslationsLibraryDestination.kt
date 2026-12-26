package app.quranhub.feature.mushaf.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.createSavedStateHandle
import app.quranhub.core.data.local.prefs.AppPreferencesManager.getQuranTranslationLanguage
import app.quranhub.core.ui.util.appViewModel
import app.quranhub.feature.mushaf.viewmodel.TranslationsViewModel

@Composable
fun TranslationsLibraryDestination(
    onMenuClick: () -> Unit,
    onTranslationSelected: (bookDbName: String, bookName: String) -> Unit,
) {
    val context = LocalContext.current
    val viewModel = appViewModel {
        TranslationsViewModel(it, getQuranTranslationLanguage(context), createSavedStateHandle())
    }
    LaunchedEffect(viewModel) { viewModel.refreshSelectedBook() }
    TranslationsLibraryRoute(
        viewModel = viewModel,
        onMenuClick = onMenuClick,
        onTranslationSelected = { book -> onTranslationSelected(book.databaseName, book.name) },
    )
}
