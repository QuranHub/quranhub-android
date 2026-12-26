package app.quranhub.feature.mushaf.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.lifecycle.createSavedStateHandle
import app.quranhub.core.data.model.TopicCategory
import app.quranhub.core.ui.util.appViewModel
import app.quranhub.feature.mushaf.viewmodel.TopicViewModel

@Composable
fun TopicAyasDestination(category: TopicCategory, onMenuClick: () -> Unit, onOpenAya: OpenAya) {
    val viewModel = appViewModel { TopicViewModel(it, createSavedStateHandle()) }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(viewModel) { viewModel.getAyas(category.categoryId) }
    TopicAyasRoute(
        viewModel = viewModel,
        title = category.categoryName.orEmpty(),
        onMenuClick = onMenuClick,
        onAyaClick = {
            keyboard?.hide()
            onOpenAya(it.page, it.id)
        },
    )
}
