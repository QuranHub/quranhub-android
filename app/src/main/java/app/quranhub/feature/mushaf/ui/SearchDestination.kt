package app.quranhub.feature.mushaf.ui

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import app.quranhub.R
import app.quranhub.core.ui.dialogs.OptionsListDialog
import app.quranhub.core.ui.util.appViewModel
import app.quranhub.feature.mushaf.model.SearchFilter
import app.quranhub.feature.mushaf.viewmodel.SearchViewModel

private enum class SearchPicker { Hizb, Quarter }

@Composable
fun SearchDestination(onMenuClick: () -> Unit, onOpenAya: OpenAya) {
    val viewModel = appViewModel { SearchViewModel(it, createSavedStateHandle()) }
    val filters by viewModel.filters.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    var picker by rememberSaveable { mutableStateOf<SearchPicker?>(null) }
    SearchRoute(
        viewModel = viewModel,
        onMenuClick = onMenuClick,
        onFilterClick = { filter ->
            when (filter) {
                SearchFilter.Juz, SearchFilter.Sura -> viewModel.openPicker(filter)
                SearchFilter.Hizb ->
                    if (filters.canPickHizb) picker = SearchPicker.Hizb
                    else Toast.makeText(context, R.string.select_juz_first, Toast.LENGTH_LONG).show()
                SearchFilter.Quarter ->
                    if (filters.canPickQuarter) picker = SearchPicker.Quarter
                    else Toast.makeText(context, R.string.select_hezb_first, Toast.LENGTH_LONG).show()
            }
        },
        onResultClick = {
            keyboard?.hide()
            onOpenAya(it.page, it.id)
        },
    )
    when (picker) {
        SearchPicker.Hizb -> OptionsListDialog(
            title = stringResource(R.string.hizb),
            options = listOf(stringResource(R.string.all_hezb)) + stringArrayResource(R.array.hezb_name),
            selectedIndex = filters.hizb,
            onPick = {
                viewModel.pickHizb(it)
                picker = null
            },
            onDismiss = { picker = null },
        )
        SearchPicker.Quarter -> OptionsListDialog(
            title = stringResource(R.string.rub3),
            options = listOf(stringResource(R.string.all_quarters)) + stringArrayResource(R.array.quarter_name),
            selectedIndex = filters.quarter,
            onPick = {
                viewModel.pickQuarter(it)
                picker = null
            },
            onDismiss = { picker = null },
        )
        null -> Unit
    }
}
