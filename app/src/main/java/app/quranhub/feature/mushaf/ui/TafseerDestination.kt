package app.quranhub.feature.mushaf.ui

import android.os.Parcelable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import app.quranhub.R
import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.prefs.AppPreferencesManager.getQuranTranslationLanguage
import app.quranhub.core.ui.dialogs.OptionsListDialog
import app.quranhub.core.ui.util.appViewModel
import app.quranhub.feature.mushaf.viewmodel.TafseerViewModel
import kotlinx.parcelize.Parcelize

private enum class TafseerPicker { Language, Book }

/** Which tafsir book the tafsir screen opens, on [aya] of [sura]. */
@Parcelize
data class TafseerArgs(
    val suraName: String?,
    val sura: Int,
    val bookDbName: String?,
    val bookName: String?,
    val aya: Int,
) : Parcelable

@Composable
fun TafseerDestination(args: TafseerArgs, onMenuClick: () -> Unit) {
    val viewModel = appViewModel { TafseerViewModel(it, createSavedStateHandle()) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var picker by rememberSaveable { mutableStateOf<TafseerPicker?>(null) }
    LaunchedEffect(viewModel) {
        viewModel.start(
            suraName = args.suraName.orEmpty(),
            suraNumber = args.sura,
            ayaNumber = args.aya,
            bookDbName = args.bookDbName,
            bookName = args.bookName,
        )
        viewModel.refreshLanguages()
    }
    TafseerRoute(
        viewModel = viewModel,
        onMenuClick = onMenuClick,
        onLanguageClick = { picker = TafseerPicker.Language },
        onBookClick = { picker = TafseerPicker.Book },
    )
    when (picker) {
        TafseerPicker.Language -> OptionsListDialog(
            title = stringResource(R.string.translation_lang_setting_dialog_title),
            options = Constants.Language.NAMES_STR_IDS.map { stringResource(it) },
            selectedIndex = state.languageIndex,
            onPick = {
                viewModel.onTranslationLanguageChanged(Constants.Language.CODES[it])
                picker = TafseerPicker.Book
            },
            onDismiss = { picker = null },
        )
        TafseerPicker.Book -> TranslationsDialog(
            languageCode = getQuranTranslationLanguage(context),
            onTranslationSelected = { book ->
                viewModel.onBookSelected(book.databaseName, book.id, book.name)
                picker = null
            },
            onDismiss = { picker = null },
        )
        null -> Unit
    }
}
