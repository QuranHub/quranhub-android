package app.quranhub.feature.mushaf.search

import android.content.res.Configuration
import android.widget.Toast
import androidx.annotation.ArrayRes
import androidx.annotation.StringRes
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import app.quranhub.R
import app.quranhub.core.common.util.LocaleUtils.formatNumber
import app.quranhub.core.data.model.SearchModel
import app.quranhub.core.ui.theme.QuranhubColors
import app.quranhub.core.ui.widget.SearchField
import app.quranhub.feature.mushaf.common.AyaText
import app.quranhub.feature.mushaf.common.EmptyListMessage
import app.quranhub.feature.mushaf.common.ListLoading
import app.quranhub.feature.mushaf.common.ListToolbar
import app.quranhub.feature.mushaf.common.OptionPickerDialog
import app.quranhub.feature.mushaf.common.OrnamentedSuraName
import app.quranhub.feature.mushaf.common.SecondaryText
import app.quranhub.feature.mushaf.common.ToolbarIcon
import app.quranhub.feature.mushaf.common.footerBackground
import app.quranhub.feature.mushaf.common.listText
import app.quranhub.feature.mushaf.search.SearchViewModel.SearchEvent
import app.quranhub.feature.mushaf.search.SearchViewModel.SearchUiState

@Composable
fun SearchRoute(
    viewModel: SearchViewModel,
    onMenuClick: () -> Unit,
    onFilterClick: (SearchFilter) -> Unit,
    onResultClick: (SearchModel) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val filters by viewModel.filters.collectAsStateWithLifecycle()
    val filtersShown by viewModel.filtersShown.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(viewModel, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.events.collect { event ->
                when (event) {
                    is SearchEvent.ShowError -> Toast.makeText(context, event.message, Toast.LENGTH_LONG).show()
                }
            }
        }
    }
    SearchScreen(
        state, query, filters, filtersShown, onMenuClick, viewModel::onQueryChange, viewModel::toggleFilters,
        onFilterClick, onResultClick,
    )
    val picker by viewModel.picker.collectAsStateWithLifecycle()
    picker?.let {
        OptionPickerDialog(
            title = stringResource(it.title),
            options = it.choices.options,
            selected = it.choices.selected,
            onPick = viewModel::onPickerOptionClick,
            onDismiss = viewModel::dismissPicker,
        )
    }
}

@Composable
fun SearchScreen(
    state: SearchUiState,
    query: String,
    filters: SearchFilters,
    filtersShown: Boolean,
    onMenuClick: () -> Unit,
    onQueryChange: (String) -> Unit,
    onToggleFilters: () -> Unit,
    onFilterClick: (SearchFilter) -> Unit,
    onResultClick: (SearchModel) -> Unit,
) {
    Column(Modifier.fillMaxSize().background(Color.White)) {
        ListToolbar {
            Column(Modifier.padding(horizontal = 16.dp)) {
                Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    ToolbarIcon(R.drawable.ic_menu_white_24dp, stringResource(R.string.menu), onMenuClick)
                    Text(
                        stringResource(R.string.search),
                        Modifier.padding(start = 24.dp),
                        color = Color.White,
                        fontSize = 18.sp,
                    )
                }
                Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    ToolbarIcon(
                        R.drawable.filter_more_gold_ic,
                        stringResource(R.string.title_options_dialog_filter_guz2_index),
                        onToggleFilters,
                        Modifier.size(24.dp),
                    )
                    SearchField(
                        query,
                        onQueryChange,
                        Modifier.padding(start = 8.dp),
                        fontSize = 18.sp,
                        clearable = true,
                    )
                }
                if (filtersShown) {
                    SearchFilterBar(filters, onFilterClick)
                }
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            val results = state.results.orEmpty()
            if (results.isEmpty()) {
                if (!state.loading) EmptyListMessage(stringResource(R.string.no_search_result))
            } else {
                Column(Modifier.fillMaxSize()) {
                    SearchResultCount(results.size)
                    LazyColumn(
                        Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = WindowInsets.navigationBars.asPaddingValues(),
                    ) {
                        items(results) { AyaSearchRow(it) { onResultClick(it) } }
                    }
                }
            }
            if (state.loading) ListLoading()
        }
    }
}

/**
 * How many ayas the list below shows. It stays while a newer search loads, like the list itself, so the
 * list doesn't jump on every keystroke; TalkBack reads it out when it changes.
 */
@Composable
internal fun SearchResultCount(count: Int) {
    Text(
        pluralStringResource(R.plurals.search_results_count, count, formatNumber(count)),
        Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, top = 4.dp, end = 16.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        // Droid Kufi's font padding adds a lot of empty space above and below one line.
        style = listText(14.sp, SecondaryText).copy(platformStyle = PlatformTextStyle(includeFontPadding = false)),
    )
}

@Composable
private fun SearchFilterBar(filters: SearchFilters, onFilterClick: (SearchFilter) -> Unit) {
    val labels = mapOf(
        // The number instead of the name: long Arabic juz names don't fit the cell.
        SearchFilter.Juz to
            if (filters.juz == 0) stringResource(R.string.juz) else stringResource(R.string.juz_num, formatNumber(filters.juz)),
        SearchFilter.Sura to filterLabel(filters.sura, R.string.sura, R.array.sura_name),
        SearchFilter.Hizb to filterLabel(filters.hizb, R.string.hizb, R.array.hezb_name),
        SearchFilter.Quarter to filterLabel(filters.quarter, R.string.rub3, R.array.quarter_name),
    )
    val cells: List<@Composable (Modifier) -> Unit> = labels.map { (filter, label) ->
        { FilterCell(label, { onFilterClick(filter) }, it) }
    }
    Column(Modifier.padding(bottom = 14.dp)) {
        if (LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE) {
            Row { cells.forEach { it(Modifier.weight(1f)) } }
        } else {
            Row { cells.take(2).forEach { it(Modifier.weight(1f)) } }
            Row(Modifier.padding(top = 19.dp)) { cells.drop(2).forEach { it(Modifier.weight(1f)) } }
        }
    }
}

@Composable
private fun filterLabel(value: Int, @StringRes all: Int, @ArrayRes names: Int): String =
    if (value == 0) stringResource(all) else stringArrayResource(names)[value - 1]

@Composable
private fun FilterCell(label: String, onClick: () -> Unit, modifier: Modifier) {
    Box(modifier.clickable(role = Role.DropdownList, onClick = onClick)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp)) {
            Text(label, color = Color.White, fontSize = 14.sp, maxLines = 1)
            HorizontalDivider(thickness = 1.dp, color = QuranhubColors.Accent)
        }
        Image(
            painterResource(R.drawable.dropdown_arrow_gold_small_ic),
            null,
            Modifier.align(Alignment.CenterEnd).padding(end = 22.dp).size(12.dp),
        )
    }
}

/** A matched aya with its juz, hizb, quarter, sura and page; also lists a topic's ayas. */
@Composable
internal fun AyaSearchRow(aya: SearchModel, onClick: () -> Unit) {
    val text = listText(14.sp)
    val small = listText(12.sp)
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
            AyaText(aya.pureText.orEmpty(), Modifier.weight(1f).padding(start = 8.dp, end = 24.dp))
            Text(stringResource(R.string.aya), Modifier.padding(end = 8.dp), style = text)
            Text(formatNumber(aya.suraAya), Modifier.padding(end = 16.dp), style = text)
        }
        Row(
            Modifier.fillMaxWidth().footerBackground().padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.juz), Modifier.padding(start = 12.dp), style = small)
            Text(formatNumber(aya.juz), Modifier.padding(start = 2.dp), style = small)
            Text(stringResource(R.string.hizb), Modifier.padding(start = 12.dp), style = small)
            Text(formatNumber(aya.hizb), Modifier.padding(start = 2.dp), style = small)
            Text(stringResource(R.string.rub3), Modifier.padding(start = 12.dp), style = small)
            Text(formatNumber(aya.quarter), Modifier.padding(start = 2.dp), style = small)
            Spacer(Modifier.weight(0.4f))
            OrnamentedSuraName(
                stringArrayResource(R.array.sura_name)[aya.sura - 1],
                small.copy(fontWeight = FontWeight.Bold),
                Modifier.padding(horizontal = 8.dp),
            )
            Spacer(Modifier.weight(0.6f))
            Text(stringResource(R.string.page), Modifier.padding(end = 2.dp), style = small)
            Text(formatNumber(aya.page), Modifier.padding(end = 12.dp), style = small)
        }
    }
}
