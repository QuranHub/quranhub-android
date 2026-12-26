package app.quranhub.feature.mushaf.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.lifecycle.createSavedStateHandle
import app.quranhub.core.ui.util.appViewModel
import app.quranhub.feature.mushaf.viewmodel.BookmarksViewModel

@Composable
fun BookmarksDestination(onMenuClick: () -> Unit, onOpenAya: OpenAya) {
    val keyboard = LocalSoftwareKeyboardController.current
    BookmarksRoute(
        viewModel = appViewModel { BookmarksViewModel(it, createSavedStateHandle()) },
        onMenuClick = onMenuClick,
        onBookmarkClick = {
            keyboard?.hide()
            onOpenAya(it.pageNumber, it.ayaId)
        },
    )
}
