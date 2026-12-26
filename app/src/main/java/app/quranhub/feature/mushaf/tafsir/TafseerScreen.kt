package app.quranhub.feature.mushaf.tafsir

import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import app.quranhub.R
import app.quranhub.core.data.Constants
import app.quranhub.core.data.model.TafseerModel
import app.quranhub.core.ui.theme.QuranhubColors
import app.quranhub.core.ui.widget.SearchField
import app.quranhub.feature.mushaf.common.DefaultText
import app.quranhub.feature.mushaf.common.LibraryAccent
import app.quranhub.feature.mushaf.common.LibraryPrimary
import app.quranhub.feature.mushaf.common.ListLoading
import app.quranhub.feature.mushaf.common.ListToolbar
import app.quranhub.feature.mushaf.common.OptionPickerDialog
import app.quranhub.feature.mushaf.common.ToolbarIcon
import app.quranhub.feature.mushaf.common.listText
import app.quranhub.feature.mushaf.tafsir.TafseerViewModel.TafseerEvent
import app.quranhub.feature.mushaf.tafsir.TafseerViewModel.TafseerUiState

private const val COLLAPSED_LINES = 4

@Composable
fun TafseerRoute(
    viewModel: TafseerViewModel,
    onMenuClick: () -> Unit,
    onLanguageClick: () -> Unit,
    onBookClick: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resources = LocalResources.current
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(viewModel, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.tafseerEvents.collect { event ->
                val message = when (event) {
                    TafseerEvent.NoDownloadedBooks -> R.string.no_downloaded_books
                    TafseerEvent.DataLoadFailed -> R.string.data_failed
                }
                Toast.makeText(context, resources.getString(message), Toast.LENGTH_LONG).show()
            }
        }
    }
    val listState = rememberLazyListState()
    LaunchedEffect(state.loading, state.tafseerItems, state.scrollPending) {
        state.scrollIndex?.let { listState.scrollToItem(it) }
        if (!state.loading) viewModel.onListShown()
    }
    TafseerScreen(
        state = state,
        languageName = stringResource(state.languageName),
        bookName = when {
            state.chooseBook -> stringResource(R.string.choose_book)
            state.bookName == null && state.translationLanguage == Constants.Language.ARABIC_CODE ->
                stringResource(R.string.translation_muyassar)
            else -> state.bookName.orEmpty()
        },
        listState = listState,
        onMenuClick = onMenuClick,
        onLanguageClick = onLanguageClick,
        onSuraClick = viewModel::openSuraPicker,
        onBookClick = onBookClick,
        onQueryChange = viewModel::onQueryChange,
    )
    if (state.suraPickerOpen) {
        val suraNames = stringArrayResource(R.array.sura_name)
        OptionPickerDialog(
            title = stringResource(R.string.suras),
            options = suraNames.toList(),
            selected = state.suraName,
            onPick = { viewModel.onSuraPicked(it, suraNames[it]) },
            onDismiss = viewModel::dismissSuraPicker,
        )
    }
}

@Composable
fun TafseerScreen(
    state: TafseerUiState,
    languageName: String,
    bookName: String,
    onMenuClick: () -> Unit,
    onLanguageClick: () -> Unit,
    onSuraClick: () -> Unit,
    onBookClick: () -> Unit,
    onQueryChange: (String) -> Unit,
    listState: LazyListState = rememberLazyListState(),
) {
    var expanded by rememberSaveable(state.tafseerItems) { mutableStateOf(listOf<Int>()) }
    Column(Modifier.fillMaxSize().background(Color.White)) {
        ListToolbar {
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, top = 16.dp, end = 16.dp).height(24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ToolbarIcon(R.drawable.ic_menu_white_24dp, stringResource(R.string.menu), onMenuClick)
                ToolbarLabel(languageName, Modifier.padding(start = 12.dp).widthIn(max = 72.dp))
                FilterButton(R.string.setting_quran_translation_lang, onLanguageClick)
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.Center) {
                    Spacer(Modifier.size(24.dp))
                    ToolbarLabel(state.suraName)
                    FilterButton(R.string.suras, onSuraClick)
                }
                ToolbarLabel(bookName, Modifier.widthIn(max = 84.dp))
                FilterButton(R.string.choose_book, onBookClick)
            }
            key(state.searchResets) {
                SearchField(
                    state.query,
                    onQueryChange,
                    Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 8.dp),
                )
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            val direction = if (state.rowsLeftToRight) LayoutDirection.Ltr else LayoutDirection.Rtl
            CompositionLocalProvider(LocalLayoutDirection provides direction) {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    state = listState,
                    contentPadding = WindowInsets.navigationBars.asPaddingValues(),
                ) {
                    items(state.visibleTafseers, key = { it.index }) { (index, item) ->
                        TafseerRow(item, index in expanded) {
                            expanded = if (index in expanded) expanded - index else expanded + index
                        }
                    }
                }
            }
            if (state.loading) ListLoading()
        }
    }
}

@Composable
private fun ToolbarLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier.wrapContentHeight(unbounded = true),
        color = Color.White,
        fontSize = 12.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun FilterButton(@StringRes description: Int, onClick: () -> Unit) {
    Image(
        painterResource(R.drawable.filter_more_gold_ic),
        contentDescription = stringResource(description),
        modifier = Modifier.size(24.dp).clickable(role = Role.Button, onClick = onClick),
        contentScale = ContentScale.None,
    )
}

/** "More" shows only when the tafsir runs past four lines at the row's full width. */
@Composable
private fun TafseerRow(item: TafseerModel, expanded: Boolean, onToggle: () -> Unit) {
    val tafseerStyle = listText(16.sp, DefaultText).copy(fontFamily = FontFamily.Default)
    Column(Modifier.fillMaxWidth().background(Color.White)) {
        Text(
            item.text,
            Modifier.fillMaxWidth().padding(start = 12.dp, top = 10.dp, end = 14.dp),
            style = listText(12.sp, LibraryPrimary).copy(
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Right,
                textDirection = TextDirection.Rtl,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val measurer = rememberTextMeasurer()
            val fullWidth = constraints.maxWidth - with(LocalDensity.current) { 17.dp.roundToPx() }
            val overflows = remember(item.tafseer, fullWidth) {
                measurer.measure(item.tafseer, tafseerStyle, constraints = Constraints(maxWidth = fullWidth))
                    .lineCount > COLLAPSED_LINES
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    item.tafseer,
                    Modifier.weight(1f).padding(start = 12.dp, top = 10.dp, end = 5.dp).animateContentSize(tween(400)),
                    style = tafseerStyle,
                    maxLines = if (expanded) Int.MAX_VALUE else COLLAPSED_LINES,
                    overflow = TextOverflow.Ellipsis,
                )
                if (overflows) {
                    Text(
                        stringResource(if (expanded) R.string.collapse else R.string.more),
                        Modifier.clickable(role = Role.Button, onClick = onToggle).padding(horizontal = 5.dp),
                        color = LibraryAccent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
        HorizontalDivider(Modifier.padding(top = 14.dp), thickness = 0.5.dp, color = QuranhubColors.DarkGrey)
    }
}
