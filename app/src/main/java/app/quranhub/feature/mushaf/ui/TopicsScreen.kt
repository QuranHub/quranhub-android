package app.quranhub.feature.mushaf.ui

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
import androidx.compose.foundation.layout.wrapContentHeight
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.quranhub.R
import app.quranhub.core.data.model.SearchModel
import app.quranhub.core.data.model.TopicCategory
import app.quranhub.core.ui.theme.QuranhubColors
import app.quranhub.core.ui.widget.SearchField
import app.quranhub.feature.mushaf.model.TopicModel
import app.quranhub.feature.mushaf.viewmodel.SubjectsViewModel
import app.quranhub.feature.mushaf.viewmodel.SubjectsViewModel.SubjectsUiState
import app.quranhub.feature.mushaf.viewmodel.TopicViewModel
import app.quranhub.feature.mushaf.viewmodel.TopicViewModel.TopicAyasUiState
import java.util.Locale

@Composable
fun TopicsRoute(
    viewModel: SubjectsViewModel,
    query: String,
    onMenuClick: () -> Unit,
    onQueryChange: (String) -> Unit,
    onCategoryClick: (TopicCategory) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    TopicsScreen(state, query, onMenuClick, onQueryChange, onCategoryClick)
}

/** Every topic starts collapsed again whenever the query changes. */
@Composable
fun TopicsScreen(
    state: SubjectsUiState,
    query: String,
    onMenuClick: () -> Unit,
    onQueryChange: (String) -> Unit,
    onCategoryClick: (TopicCategory) -> Unit,
) {
    val expanded = remember(query) { mutableStateListOf<String>() }
    Column(Modifier.fillMaxSize().background(Color.White)) {
        TitledSearchToolbar(stringResource(R.string.topics_menu), query, onMenuClick, onQueryChange)
        Box(Modifier.weight(1f).fillMaxWidth().background(QuranhubColors.LightGrey)) {
            if (state.loading) {
                ListLoading()
            } else {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = WindowInsets.navigationBars.asPaddingValues()) {
                    state.subjects.orEmpty().filter { it.topicName.containsIgnoringCase(query) }.forEach { topic ->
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
    query: String,
    onMenuClick: () -> Unit,
    onQueryChange: (String) -> Unit,
    onAyaClick: (SearchModel) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    TopicAyasScreen(state, title, query, onMenuClick, onQueryChange, onAyaClick)
}

@Composable
fun TopicAyasScreen(
    state: TopicAyasUiState,
    title: String,
    query: String,
    onMenuClick: () -> Unit,
    onQueryChange: (String) -> Unit,
    onAyaClick: (SearchModel) -> Unit,
) {
    Column(Modifier.fillMaxSize().background(Color.White)) {
        TitledSearchToolbar(title, query, onMenuClick, onQueryChange, titleMaxLines = 2)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (state.loading) {
                ListLoading()
            } else {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = WindowInsets.navigationBars.asPaddingValues()) {
                    items(state.ayahs.orEmpty().filter { it.pureText.orEmpty().containsIgnoringCase(query) }) {
                        AyaSearchRow(it) { onAyaClick(it) }
                    }
                }
            }
        }
    }
}

/** A one-line title centres on the menu icon and may overflow it; a two-line one hangs from the top. */
@Composable
internal fun TitledSearchToolbar(
    title: String,
    query: String,
    onMenuClick: () -> Unit,
    onQueryChange: (String) -> Unit,
    titleMaxLines: Int = 1,
) {
    val singleLine = titleMaxLines == 1
    ListToolbar {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = if (singleLine) 16.dp else 0.dp, end = 16.dp)
                .then(if (singleLine) Modifier.height(24.dp) else Modifier),
            verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top,
        ) {
            ToolbarIcon(
                R.drawable.ic_menu_white_24dp,
                null,
                onMenuClick,
                if (singleLine) Modifier else Modifier.padding(top = 16.dp),
            )
            Text(
                title,
                Modifier
                    .weight(1f)
                    .padding(start = 24.dp, top = if (singleLine) 0.dp else 12.dp)
                    .wrapContentHeight(unbounded = true),
                color = Color.White,
                fontSize = 18.sp,
                maxLines = titleMaxLines,
                overflow = TextOverflow.Ellipsis,
            )
        }
        SearchField(
            query,
            onQueryChange,
            Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 8.dp),
            hintColor = SearchHint,
        )
    }
}

private fun String.containsIgnoringCase(query: String) =
    lowercase(Locale.getDefault()).contains(query.lowercase(Locale.getDefault()))
