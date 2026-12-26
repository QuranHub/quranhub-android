package app.quranhub.feature.mushaf.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.res.stringArrayResource
import androidx.lifecycle.createSavedStateHandle
import app.quranhub.R
import app.quranhub.core.data.model.TopicCategory
import app.quranhub.core.ui.util.appViewModel
import app.quranhub.feature.mushaf.viewmodel.SubjectsViewModel

@Composable
fun TopicsDestination(onMenuClick: () -> Unit, onCategoryClick: (TopicCategory) -> Unit) {
    val viewModel = appViewModel { SubjectsViewModel(it, createSavedStateHandle()) }
    val subjects = stringArrayResource(R.array.subject_name).toList()
    val categories = stringArrayResource(R.array.subject_category_name).toList()
    LaunchedEffect(viewModel) { viewModel.getSubjects(subjects, categories) }
    TopicsRoute(viewModel = viewModel, onMenuClick = onMenuClick, onCategoryClick = onCategoryClick)
}
