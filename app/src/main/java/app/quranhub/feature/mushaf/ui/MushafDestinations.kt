package app.quranhub.feature.mushaf.ui

import android.content.pm.ActivityInfo
import android.os.Parcelable
import android.widget.Toast
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.prefs.AppPreferencesManager.getQuranTranslationLanguage
import app.quranhub.core.data.model.TopicCategory
import app.quranhub.core.ui.dialogs.OptionsListDialog
import app.quranhub.core.ui.util.appViewModel
import app.quranhub.feature.mushaf.model.SearchFilter
import app.quranhub.feature.mushaf.viewmodel.BookmarksViewModel
import app.quranhub.feature.mushaf.viewmodel.Guz2IndexViewModel
import app.quranhub.feature.mushaf.viewmodel.NoteEditorViewModel
import app.quranhub.feature.mushaf.viewmodel.NotesViewModel
import app.quranhub.feature.mushaf.viewmodel.SearchViewModel
import app.quranhub.feature.mushaf.viewmodel.SubjectsViewModel
import app.quranhub.feature.mushaf.viewmodel.SuraIndexViewModel
import app.quranhub.feature.mushaf.viewmodel.TafseerViewModel
import app.quranhub.feature.mushaf.viewmodel.TopicViewModel
import app.quranhub.feature.mushaf.viewmodel.TranslationsViewModel
import kotlinx.parcelize.Parcelize

/** Opens the reader at a page, highlighting an aya. */
typealias OpenAya = (page: Int, ayaId: Int) -> Unit

@Composable
fun SuraJuzIndexDestination(
    initialTab: Int,
    onMenuClick: () -> Unit,
    onOpenPage: (page: Int) -> Unit,
) {
    val suraViewModel = appViewModel { SuraIndexViewModel(it) }
    val juzViewModel = appViewModel { Guz2IndexViewModel(it) }
    var selectedTab by rememberSaveable { mutableIntStateOf(initialTab) }
    var query by rememberSaveable { mutableStateOf("") }
    var juzFilter by rememberSaveable { mutableIntStateOf(Guz2IndexViewModel.ALL_JUZ) }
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

@Composable
fun BookmarksDestination(onMenuClick: () -> Unit, onOpenAya: OpenAya) {
    val keyboard = LocalSoftwareKeyboardController.current
    BookmarksRoute(
        viewModel = appViewModel { BookmarksViewModel(it, createSavedStateHandle()) },
        onMenuClick = onMenuClick,
        onBookmarkClick = {
            keyboard?.hide()
            onOpenAya(it.pageNumber, it.ayaId)
        },
    )
}

@Composable
fun NotesDestination(onMenuClick: () -> Unit, onOpenAya: OpenAya) {
    val viewModel = appViewModel { NotesViewModel(it, createSavedStateHandle()) }
    val noteEditor = appViewModel { NoteEditorViewModel(it, createSavedStateHandle()) }
    val keyboard = LocalSoftwareKeyboardController.current
    val lockPortrait = rememberPortraitLock()
    NotesRoute(
        viewModel = viewModel,
        onMenuClick = onMenuClick,
        onNoteClick = {
            keyboard?.hide()
            onOpenAya(it.page, it.ayaId)
        },
        onNoteDetailsClick = {
            noteEditor.open(it)
            lockPortrait(true)
        },
    )
    NoteEditorRoute(noteEditor, onSaved = { note, _ -> viewModel.updateNote(note) }, onClosed = { lockPortrait(false) })
}

/** Locks the activity to portrait while the note editor is open; leaving the screen unlocks it. */
@Composable
internal fun rememberPortraitLock(): (Boolean) -> Unit {
    val activity = LocalActivity.current
    DisposableEffect(activity) {
        onDispose {
            if (activity?.isChangingConfigurations == false) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }
    return { locked ->
        activity?.requestedOrientation =
            if (locked) ActivityInfo.SCREEN_ORIENTATION_PORTRAIT else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }
}

@Composable
fun TopicsDestination(onMenuClick: () -> Unit, onCategoryClick: (TopicCategory) -> Unit) {
    val viewModel = appViewModel { SubjectsViewModel(it, createSavedStateHandle()) }
    val subjects = stringArrayResource(R.array.subject_name).toList()
    val categories = stringArrayResource(R.array.subject_category_name).toList()
    LaunchedEffect(viewModel) { viewModel.getSubjects(subjects, categories) }
    TopicsRoute(viewModel = viewModel, onMenuClick = onMenuClick, onCategoryClick = onCategoryClick)
}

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

@Composable
fun TranslationsLibraryDestination(
    onMenuClick: () -> Unit,
    onTranslationSelected: (bookDbName: String, bookName: String) -> Unit,
) {
    val context = LocalContext.current
    val viewModel = appViewModel {
        TranslationsViewModel(it, getQuranTranslationLanguage(context), createSavedStateHandle())
    }
    LaunchedEffect(viewModel) { viewModel.refreshSelectedBook() }
    TranslationsLibraryRoute(
        viewModel = viewModel,
        onMenuClick = onMenuClick,
        onTranslationSelected = { book -> onTranslationSelected(book.databaseName, book.name) },
    )
}
