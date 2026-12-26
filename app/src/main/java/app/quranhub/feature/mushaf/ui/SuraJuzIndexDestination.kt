package app.quranhub.feature.mushaf.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import app.quranhub.R
import app.quranhub.core.ui.dialogs.OptionsListDialog
import app.quranhub.core.ui.util.appViewModel
import app.quranhub.feature.mushaf.viewmodel.JuzIndexViewModel
import app.quranhub.feature.mushaf.viewmodel.SuraIndexViewModel

@Composable
fun SuraJuzIndexDestination(
    initialTab: Int,
    onMenuClick: () -> Unit,
    onOpenPage: (page: Int) -> Unit,
) {
    val suraViewModel = appViewModel { SuraIndexViewModel(it) }
    val juzViewModel = appViewModel { JuzIndexViewModel(it) }
    var selectedTab by rememberSaveable { mutableIntStateOf(initialTab) }
    var query by rememberSaveable { mutableStateOf("") }
    var juzFilter by rememberSaveable { mutableIntStateOf(JuzIndexViewModel.ALL_JUZ) }
    var filterOpen by rememberSaveable { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current
    SuraJuzIndexRoute(
        suraViewModel = suraViewModel,
        juzViewModel = juzViewModel,
        selectedTab = selectedTab,
        query = query,
        juzFilter = juzFilter,
        onMenuClick = onMenuClick,
        onTabSelected = { tab ->
            selectedTab = tab
            if (tab == JUZ_INDEX_TAB) query = ""
        },
        onQueryChange = { query = it },
        onFilterClick = { filterOpen = true },
        onOpenPage = { page ->
            keyboard?.hide()
            onOpenPage(page)
        },
    )
    if (filterOpen) {
        OptionsListDialog(
            title = stringResource(R.string.title_options_dialog_filter_guz2_index),
            options = listOf(stringResource(R.string.all_guz2)) + stringArrayResource(R.array.agza2_name),
            selectedIndex = juzFilter,
            onPick = {
                juzFilter = it
                filterOpen = false
            },
            onDismiss = { filterOpen = false },
        )
    }
}
