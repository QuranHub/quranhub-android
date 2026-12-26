package app.quranhub.feature.mushaf.topics

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.quranhub.R
import app.quranhub.core.data.model.SearchModel
import app.quranhub.core.data.model.TopicCategory
import app.quranhub.core.ui.theme.QuranhubColors
import app.quranhub.feature.mushaf.common.LibraryPrimary
import app.quranhub.feature.mushaf.common.ListLoading
import app.quranhub.feature.mushaf.common.SecondaryText
import app.quranhub.feature.mushaf.common.TitledSearchToolbar
import app.quranhub.feature.mushaf.common.listText
import app.quranhub.feature.mushaf.search.AyaSearchRow
import app.quranhub.feature.mushaf.topics.SubjectsViewModel.SubjectsUiState
import app.quranhub.feature.mushaf.topics.TopicViewModel.TopicAyasUiState

@Composable
fun TopicsRoute(
    viewModel: SubjectsViewModel,
    onMenuClick: () -> Unit,
    onCategoryClick: (TopicCategory) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    TopicsScreen(state, onMenuClick, viewModel::onQueryChange, onCategoryClick)
}

/** Every topic starts collapsed again whenever the query changes. */
@Composable
fun TopicsScreen(
    state: SubjectsUiState,
    onMenuClick: () -> Unit,
    onQueryChange: (String) -> Unit,
    onCategoryClick: (TopicCategory) -> Unit,
) {
    val expanded = remember(state.query) { mutableStateListOf<String>() }
    Column(Modifier.fillMaxSize().background(Color.White)) {
        TitledSearchToolbar(stringResource(R.string.topics_menu), state.query, onMenuClick, onQueryChange)
        Box(Modifier.weight(1f).fillMaxWidth().background(QuranhubColors.LightGrey)) {
            if (state.loading) {
                ListLoading()
            } else {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = WindowInsets.navigationBars.asPaddingValues()) {
                    state.visibleSubjects.forEach { topic ->
                        val isExpanded = topic.topicName in expanded
                        item(key = topic.topicName) {
                            TopicHeader(topic, isExpanded) {
                                if (isExpanded) expanded.remove(topic.topicName) else expanded.add(topic.topicName)
                            }
                        }
                        if (isExpanded) {
                            items(topic.topicCategories) { CategoryRow(it) { onCategoryClick(it) } }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TopicHeader(topic: TopicModel, expanded: Boolean, onClick: () -> Unit) {
    val rotation by animateFloatAsState(if (expanded) 180f else 0f, tween(350), label = "arrow")
    Column {
        Spacer(Modifier.height(14.dp))
        Row(
            Modifier.fillMaxWidth().background(Color.White).clickable(onClick = onClick).padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f).heightIn(min = 30.dp).padding(start = 14.dp, end = 8.dp), Alignment.CenterStart) {
                Text(topic.topicName, style = listText(14.sp, LibraryPrimary).copy(fontWeight = FontWeight.Bold))
            }
            Image(
                painterResource(R.drawable.ic_down_arrow),
                null,
                Modifier.padding(end = 14.dp).width(30.dp).rotate(rotation),
            )
        }
    }
}

@Composable
private fun CategoryRow(category: TopicCategory, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 29.dp)) {
        Text(
            category.categoryName.orEmpty(),
            Modifier.padding(top = 10.dp),
            style = listText(14.sp, SecondaryText),
        )
        HorizontalDivider(Modifier.padding(top = 10.dp), thickness = 0.6.dp, color = QuranhubColors.DarkGrey)
    }
}

@Composable
fun TopicAyasRoute(
    viewModel: TopicViewModel,
    title: String,
    onMenuClick: () -> Unit,
    onAyaClick: (SearchModel) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    TopicAyasScreen(state, title, onMenuClick, viewModel::onQueryChange, onAyaClick)
}

@Composable
fun TopicAyasScreen(
    state: TopicAyasUiState,
    title: String,
    onMenuClick: () -> Unit,
    onQueryChange: (String) -> Unit,
    onAyaClick: (SearchModel) -> Unit,
) {
    Column(Modifier.fillMaxSize().background(Color.White)) {
        TitledSearchToolbar(title, state.query, onMenuClick, onQueryChange, titleMaxLines = 2)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (state.loading) {
                ListLoading()
            } else {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = WindowInsets.navigationBars.asPaddingValues()) {
                    items(state.visibleAyahs) {
                        AyaSearchRow(it) { onAyaClick(it) }
                    }
                }
            }
        }
    }
}
