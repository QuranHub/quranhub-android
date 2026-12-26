package app.quranhub.feature.mushaf.index

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch
import app.quranhub.R
import app.quranhub.core.common.util.LocaleUtils.formatNumber
import app.quranhub.core.data.model.HizbQuarterDataModel
import app.quranhub.core.ui.theme.QuranhubColors
import app.quranhub.core.ui.widget.SearchField
import app.quranhub.feature.mushaf.common.AyaText
import app.quranhub.feature.mushaf.common.ListLoading
import app.quranhub.feature.mushaf.common.ListToolbar
import app.quranhub.feature.mushaf.common.OrnamentedSuraName
import app.quranhub.feature.mushaf.common.ThuluthFont
import app.quranhub.feature.mushaf.common.ToolbarIcon
import app.quranhub.feature.mushaf.common.footerBackground
import app.quranhub.feature.mushaf.common.listText
import app.quranhub.feature.mushaf.index.JuzIndexViewModel.JuzIndexUiState
import app.quranhub.feature.mushaf.index.SuraIndexViewModel.SuraIndexEvent
import app.quranhub.feature.mushaf.index.SuraIndexViewModel.SuraIndexUiState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

const val SURA_INDEX_TAB = 0
const val JUZ_INDEX_TAB = 1

private val ListDivider = Color(0xFFDDDDDD)

@Composable
fun SuraJuzIndexRoute(
    suraViewModel: SuraIndexViewModel,
    juzViewModel: JuzIndexViewModel,
    selectedTab: Int,
    query: String,
    juzFilter: Int,
    onMenuClick: () -> Unit,
    onTabSelected: (Int) -> Unit,
    onQueryChange: (String) -> Unit,
    onFilterClick: () -> Unit,
    onOpenPage: (page: Int) -> Unit,
) {
    val suraState by suraViewModel.uiState.collectAsStateWithLifecycle()
    val juzState by juzViewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val currentOnOpenPage by rememberUpdatedState(onOpenPage)
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(suraViewModel, juzViewModel, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            launch {
                suraViewModel.suraIndexEvents.collect { event ->
                    when (event) {
                        is SuraIndexEvent.NavigateToSura -> currentOnOpenPage(event.page)
                        is SuraIndexEvent.ShowError ->
                            Toast.makeText(context, event.message, Toast.LENGTH_LONG).show()
                    }
                }
            }
            juzViewModel.indexItemClickEvents.collect { currentOnOpenPage(it.page) }
        }
    }
    SuraJuzIndexScreen(
        selectedTab = selectedTab,
        query = query,
        suraState = suraState,
        juzState = juzState,
        juzFilter = juzFilter,
        onMenuClick = onMenuClick,
        onTabSelected = onTabSelected,
        onQueryChange = onQueryChange,
        onFilterClick = onFilterClick,
        // The page is a localized number string; parseInt reads Arabic-Indic digits too.
        onSuraClick = { suraViewModel.onSuraItemClick(Integer.valueOf(it.page.orEmpty())) },
        onQuarterClick = juzViewModel::notifyIndexItemClick,
    )
}

@Composable
fun SuraJuzIndexScreen(
    selectedTab: Int,
    query: String,
    suraState: SuraIndexUiState,
    juzState: JuzIndexUiState,
    juzFilter: Int,
    onMenuClick: () -> Unit,
    onTabSelected: (Int) -> Unit,
    onQueryChange: (String) -> Unit,
    onFilterClick: () -> Unit,
    onSuraClick: (SuraIndexModelMapper) -> Unit,
    onQuarterClick: (indexInAll: Int) -> Unit,
) {
    Column(Modifier.fillMaxSize().background(Color.White)) {
        ListToolbar {
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, top = 16.dp, end = 16.dp)) {
                ToolbarIcon(R.drawable.ic_menu_white_24dp, stringResource(R.string.menu), onMenuClick)
                Box(Modifier.weight(1f), contentAlignment = Alignment.TopCenter) {
                    IndexTabs(selectedTab, onTabSelected)
                }
                ToolbarIcon(
                    R.drawable.filter_more_gold_ic,
                    stringResource(R.string.title_options_dialog_filter_guz2_index),
                    onFilterClick,
                    Modifier.size(24.dp),
                    visible = selectedTab == JUZ_INDEX_TAB,
                )
            }
            if (selectedTab == SURA_INDEX_TAB) {
                SearchField(
                    query,
                    onQueryChange,
                    Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 8.dp),
                )
            } else {
                Spacer(Modifier.height(16.dp))
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (selectedTab == SURA_INDEX_TAB) {
                SuraIndexList(suraState, query, onSuraClick)
            } else {
                JuzIndexList(juzState, juzFilter, onQuarterClick)
            }
        }
    }
}

@Composable
private fun IndexTabs(selectedTab: Int, onTabSelected: (Int) -> Unit) {
    val shape = RoundedCornerShape(4.dp)
    Row(Modifier.width(240.dp).height(28.dp).border(2.dp, Color.White, shape)) {
        listOf(R.string.sura_index, R.string.guz2_index).forEachIndexed { index, label ->
            val selected = index == selectedTab
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(shape)
                    .background(if (selected) Color.White else Color.Transparent)
                    .selectable(selected, role = Role.Tab) { onTabSelected(index) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(label).uppercase(),
                    color = if (selected) QuranhubColors.Primary else Color.White,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.SansSerif,
                    
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun SuraIndexList(
    state: SuraIndexUiState,
    query: String,
    onSuraClick: (SuraIndexModelMapper) -> Unit,
) {
    if (state.loading) {
        ListLoading()
        return
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = WindowInsets.navigationBars.asPaddingValues()) {
        items(state.itemsMatching(query)) { sura -> SuraRow(sura) { onSuraClick(sura) } }
    }
}

@Composable
private fun SuraRow(sura: SuraIndexModelMapper, onClick: () -> Unit) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val text = listText(14.sp)
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(top = 7.dp, bottom = 4.dp)) {
        Box(Modifier.fillMaxWidth().height(65.dp)) {
            Box(
                Modifier.align(Alignment.CenterStart).padding(start = 8.dp).size(45.dp),
                contentAlignment = Alignment.Center,
            ) {
                Image(painterResource(R.drawable.gold_ornament_index_ic), null, Modifier.fillMaxSize())
                Text(sura.id.orEmpty(), color = QuranhubColors.Primary, fontSize = 12.sp)
            }
            OrnamentedSuraName(
                name = sura.name.orEmpty(),
                style = if (rtl) {
                    text.copy(fontSize = 16.sp, fontFamily = ThuluthFont, fontWeight = FontWeight.Bold)
                } else {
                    text.copy(fontSize = 16.sp)
                },
                ornamentSize = DpSize(24.dp, 29.dp),
                modifier = Modifier.align(Alignment.Center),
                nameGap = 0.dp,
            )
            Text(
                stringResource(R.string.page_num, sura.page.orEmpty()),
                Modifier.align(Alignment.CenterEnd).padding(end = 12.dp),
                style = text,
            )
        }
        Row(
            Modifier.fillMaxWidth().footerBackground().padding(vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(sura.suraType.orEmpty(), Modifier.padding(start = 8.dp), style = text)
            Text(stringResource(R.string.ayas_num, sura.numOfAya.orEmpty()), Modifier.padding(start = 12.dp), style = text)
            Spacer(Modifier.weight(1f))
            Text(stringResource(R.string.juz_num, sura.guz.orEmpty()), Modifier.padding(end = 12.dp), style = text)
        }
        HorizontalDivider(Modifier.padding(horizontal = 12.dp), thickness = 0.4.dp, color = QuranhubColors.DarkGrey)
    }
}

@Composable
private fun JuzIndexList(state: JuzIndexUiState, juzFilter: Int, onQuarterClick: (Int) -> Unit) {
    if (state.loading) {
        ListLoading()
        return
    }
    val juzNames = stringArrayResource(R.array.agza2_name)
    val suraNames = stringArrayResource(R.array.sura_name)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = WindowInsets.navigationBars.asPaddingValues()) {
        items(state.itemsInJuz(juzFilter), key = { it.index }) { (index, quarter) ->
            QuarterRow(
                quarter = quarter,
                juzName = juzNames[quarter.juz - 1],
                suraName = suraNames[quarter.suraNumber - 1],
                onClick = { onQuarterClick(index) },
            )
            HorizontalDivider(thickness = 1.dp, color = ListDivider)
        }
    }
}

@Composable
private fun QuarterRow(
    quarter: HizbQuarterDataModel,
    juzName: String,
    suraName: String,
    onClick: () -> Unit,
) {
    val small = listText(12.sp)
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        if (quarter.quarter == 1) {
            Row(
                Modifier.fillMaxWidth().background(QuranhubColors.Primary).padding(1.dp),
                horizontalArrangement = Arrangement.Center,
            ) {
                listOf(juzName, "${stringResource(R.string.hizb)} ${formatNumber(quarter.hizb)}").forEach {
                    Text(it, Modifier.padding(horizontal = 10.dp), color = Color.White, fontSize = 14.sp)
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Image(
                painterResource(quarterIndicator(quarter.quarter)),
                null,
                Modifier.padding(start = 19.dp).size(26.dp),
            )
            AyaText(quarter.ayaText, Modifier.weight(1f).padding(horizontal = 19.dp))
        }
        Row(
            Modifier.fillMaxWidth().footerBackground().padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.rub3), Modifier.padding(start = 12.dp), style = small)
            Text(formatNumber(quarter.quarter), Modifier.padding(start = 2.dp), style = small)
            Box(Modifier.weight(1f).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
                OrnamentedSuraName(
                    suraName,
                    small.copy(fontWeight = FontWeight.Bold),
                )
            }
            Text(stringResource(R.string.aya), Modifier.padding(end = 2.dp), style = small)
            Text(formatNumber(quarter.ayaNumber), Modifier.padding(end = 12.dp), style = small)
            Text(stringResource(R.string.page), Modifier.padding(end = 2.dp), style = small)
            Text(
                "${formatNumber(quarter.startPage)}:${formatNumber(quarter.endPage)}",
                Modifier.padding(end = 12.dp),
                style = small,
            )
        }
    }
}

private fun quarterIndicator(quarter: Int) = when (quarter) {
    1 -> R.drawable.juz2_0
    2 -> R.drawable.juz2_1_4
    3 -> R.drawable.juz2_1_2
    else -> R.drawable.juz2_3_4
}
