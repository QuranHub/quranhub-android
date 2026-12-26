package app.quranhub.feature.mushaf.bookmarks

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.integerArrayResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import app.quranhub.R
import app.quranhub.core.common.util.DialogUtils
import app.quranhub.core.common.util.LocaleUtils.formatNumber
import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.entity.BookmarkType
import app.quranhub.core.ui.dialogs.DialogButton
import app.quranhub.core.ui.dialogs.DialogFrame
import app.quranhub.core.ui.dialogs.DialogSize
import app.quranhub.core.ui.dialogs.ScreenFractionDialog
import app.quranhub.core.ui.theme.QuranhubColors
import app.quranhub.feature.mushaf.bookmarks.BookmarksViewModel.BookmarksEvent
import app.quranhub.feature.mushaf.bookmarks.BookmarksViewModel.BookmarksUiState
import app.quranhub.feature.mushaf.bookmarks.BookmarksViewModel.Companion.ALL_BOOKMARK_FILTER
import app.quranhub.feature.mushaf.common.AyaText
import app.quranhub.feature.mushaf.common.DefaultText
import app.quranhub.feature.mushaf.common.EditableListToolbar
import app.quranhub.feature.mushaf.common.EmptyListMessage
import app.quranhub.feature.mushaf.common.ListLoading
import app.quranhub.feature.mushaf.common.OrnamentedSuraName
import app.quranhub.feature.mushaf.common.ThuluthFont
import app.quranhub.feature.mushaf.common.ToolbarIcon
import app.quranhub.feature.mushaf.common.footerBackground
import app.quranhub.feature.mushaf.common.listText

private val ListDivider = Color(0xFFDDDDDD)

@Composable
fun BookmarksRoute(
    viewModel: BookmarksViewModel,
    onMenuClick: () -> Unit,
    onBookmarkClick: (DisplayableBookmark) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resources = LocalResources.current
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(viewModel, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.bookmarksEvents.collect { event ->
                val message = when (event) {
                    is BookmarksEvent.ListNotEditable -> resources.getString(R.string.msg_no_bookmarks)
                    is BookmarksEvent.ShowError -> event.message
                }
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            }
        }
    }
    var filterDialogOpen by rememberSaveable { mutableStateOf(false) }
    BookmarksScreen(
        state = state,
        onMenuClick = onMenuClick,
        onQueryChange = viewModel::onSearchQueryChanged,
        onEditClick = viewModel::onEditClicked,
        onFilterClick = {
            if (!state.isListEditable) {
                viewModel.onFilterClicked()
            } else if (state.bookmarkTypes.isNotEmpty()) {
                filterDialogOpen = true
            }
        },
        onFinishEditClick = viewModel::onFinishEditClicked,
        onBookmarkClick = onBookmarkClick,
        onDeleteClick = { viewModel.deleteBookmark(it.bookmarkId) },
        onTypeClick = viewModel::onTypeClicked,
    )
    if (filterDialogOpen) {
        BookmarkTypeDialog(
            types = state.bookmarkTypes,
            initialSelection = state.filterType,
            isEdit = false,
            onDismiss = { filterDialogOpen = false },
            onConfirm = viewModel::onFilterTypeSelected,
        )
    }
    state.typeEdit?.let { edit ->
        BookmarkTypeDialog(
            types = state.bookmarkTypes,
            initialSelection = edit.bookmarkType,
            isEdit = true,
            onDismiss = viewModel::onTypeDialogDismissed,
            onConfirm = { viewModel.changeBookmarkType(edit.bookmarkId, it) },
        )
    }
}

@Composable
fun BookmarksScreen(
    state: BookmarksUiState,
    onMenuClick: () -> Unit,
    onQueryChange: (String) -> Unit,
    onEditClick: () -> Unit,
    onFilterClick: () -> Unit,
    onFinishEditClick: () -> Unit,
    onBookmarkClick: (DisplayableBookmark) -> Unit,
    onDeleteClick: (DisplayableBookmark) -> Unit,
    onTypeClick: (DisplayableBookmark) -> Unit,
) {
    Column(Modifier.fillMaxSize().background(Color.White)) {
        EditableListToolbar(
            title = stringResource(R.string.fwasil_menu),
            query = state.searchQuery,
            isEditMode = state.isEditMode,
            isListEditable = state.isListEditable,
            actionsEndPadding = 14.dp,
            finishEndPadding = 29.dp,
            onMenuClick = onMenuClick,
            onQueryChange = onQueryChange,
            onEditClick = onEditClick,
            onFilterClick = onFilterClick,
            onFinishEditClick = onFinishEditClick,
        )
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                state.loading -> ListLoading()
                state.bookmarks.isEmpty() -> EmptyListMessage(stringResource(R.string.empty_bookmarks_list))
                else -> LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = WindowInsets.navigationBars.asPaddingValues(),
                ) {
                    items(state.visibleBookmarks, key = { it.bookmarkId }) { bookmark ->
                        BookmarkRow(
                            bookmark = bookmark,
                            isEditMode = state.isEditMode,
                            onClick = { onBookmarkClick(bookmark) },
                            onDeleteClick = { onDeleteClick(bookmark) },
                            onTypeClick = { onTypeClick(bookmark) },
                        )
                        HorizontalDivider(thickness = 1.dp, color = ListDivider)
                    }
                }
            }
        }
    }
}

@Composable
private fun BookmarkRow(
    bookmark: DisplayableBookmark,
    isEditMode: Boolean,
    onClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onTypeClick: () -> Unit,
) {
    val small = listText(12.sp)
    val aya = "${bookmark.suraName.orEmpty()} ${formatNumber(bookmark.suraAyaNumber)}"
    Column(Modifier.fillMaxWidth().clickable(enabled = !isEditMode, onClick = onClick)) {
        Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
            BookmarkTypeIcon(
                bookmark.bookmarkType,
                bookmark.colorIndex,
                if (isEditMode) "${stringResource(R.string.choose_bookmark_type)} $aya" else null,
                Modifier
                    .padding(start = 24.dp)
                    .size(32.dp)
                    .then(if (isEditMode) Modifier.clickable(role = Role.Button, onClick = onTypeClick) else Modifier)
                    .padding(4.dp),
            )
            AyaText(
                bookmark.ayaContent.orEmpty(),
                Modifier.weight(1f).padding(start = 8.dp, end = 24.dp),
            )
            Text(stringResource(R.string.aya), Modifier.padding(end = 8.dp), style = listText(14.sp))
            Text(formatNumber(bookmark.suraAyaNumber), Modifier.padding(end = 24.dp), style = listText(14.sp))
            if (isEditMode) {
                ToolbarIcon(
                    R.drawable.ic_delete,
                    "${stringResource(R.string.delete)} $aya",
                    onDeleteClick,
                    Modifier.padding(end = 24.dp).size(24.dp),
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().footerBackground().padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.juz), Modifier.padding(start = 12.dp), style = small)
            Text(formatNumber(bookmark.juzNumber), Modifier.padding(start = 2.dp), style = small)
            Text(stringResource(R.string.hizb), Modifier.padding(start = 12.dp), style = small)
            Text(formatNumber(bookmark.hizbNumber), Modifier.padding(start = 2.dp), style = small)
            Text(stringResource(R.string.rub3), Modifier.padding(start = 12.dp), style = small)
            Text(formatNumber(bookmark.rub3Number), Modifier.padding(start = 2.dp), style = small)
            Spacer(Modifier.weight(0.4f))
            OrnamentedSuraName(
                bookmark.suraName.orEmpty(),
                small.copy(fontFamily = ThuluthFont, fontWeight = FontWeight.Bold),
                Modifier.padding(horizontal = 8.dp),
            )
            Spacer(Modifier.weight(0.6f))
            Text(stringResource(R.string.page), Modifier.padding(end = 2.dp), style = small)
            Text(formatNumber(bookmark.pageNumber), Modifier.padding(end = 12.dp), style = small)
        }
    }
}

@Composable
private fun BookmarkTypeIcon(type: Int, colorIndex: Int, contentDescription: String?, modifier: Modifier = Modifier) {
    val (icon, tint) = bookmarkTypeIcon(type, colorIndex, onPrimary = false)
    Image(painterResource(icon), contentDescription = contentDescription, modifier = modifier, colorFilter = tint)
}

/** Bookmark [type]'s icon, and the tint of a custom type's colour; [onPrimary] picks the variant for a primary background. */
@Composable
internal fun bookmarkTypeIcon(type: Int, colorIndex: Int, onPrimary: Boolean): Pair<Int, ColorFilter?> {
    val icon = when (type) {
        Constants.BookmarkType.NOTE -> if (onPrimary) R.drawable.bookmark_green_selected else R.drawable.bookmark_green
        Constants.BookmarkType.MEMORIZE -> if (onPrimary) R.drawable.bookmark_red_selected else R.drawable.bookmark_red
        Constants.BookmarkType.RECITING -> if (onPrimary) R.drawable.bookmark_gold_selected else R.drawable.bookmark_gold
        Constants.BookmarkType.FAVORITE -> R.drawable.fav_added__gold_ic
        else -> return (if (onPrimary) R.drawable.bookmark_green_selected else R.drawable.bookmark_gold) to
            ColorFilter.tint(Color(integerArrayResource(R.array.bookmark_colors)[colorIndex]))
    }
    return icon to null
}

/** Selections count types from one in list order; 0 is "all bookmarks" when filtering. */
@Composable
private fun BookmarkTypeDialog(
    types: List<BookmarkType>,
    initialSelection: Int,
    isEdit: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    val size = DialogSize(
        portraitHeight = DialogUtils.DIALOG_STD_HEIGHT_SCREEN_RATIO_PORTRAIT,
        landscapeHeight = DialogUtils.DIALOG_STD_HEIGHT_SCREEN_RATIO_LANDSCAPE,
    )
    ScreenFractionDialog(onDismiss, size) {
        BookmarkTypeDialogContent(
            types = types,
            initialSelection = initialSelection,
            isEdit = isEdit,
            onBackClick = onDismiss,
            onConfirmClick = {
                onConfirm(it)
                onDismiss()
            },
        )
    }
}

@Composable
internal fun BookmarkTypeDialogContent(
    types: List<BookmarkType>,
    initialSelection: Int,
    isEdit: Boolean,
    onBackClick: () -> Unit,
    onConfirmClick: (Int) -> Unit,
) {
    var selection by rememberSaveable { mutableIntStateOf(initialSelection) }
    DialogFrame(
        stringResource(R.string.bookmark_filter_header),
        titleFontSize = 18.sp,
        titleFontWeight = FontWeight.Normal,
        titleStartPadding = 14.dp,
    ) {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            if (!isEdit) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .selectable(selection == ALL_BOOKMARK_FILTER, role = Role.RadioButton) { selection = ALL_BOOKMARK_FILTER }
                        .padding(start = 14.dp, top = 10.dp, end = 14.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(R.string.all_bookmark),
                        Modifier.weight(1f),
                        style = listText(16.sp, DefaultText),
                    )
                    CheckMark(selection == ALL_BOOKMARK_FILTER)
                }
            }
            types.forEachIndexed { index, type ->
                BookmarkTypeOption(
                    type = type,
                    position = index,
                    selected = selection == index + 1,
                    onClick = { selection = index + 1 },
                )
            }
        }
        Row(Modifier.padding(start = 16.dp, top = 10.dp, end = 16.dp, bottom = 10.dp)) {
            DialogButton(stringResource(R.string.back), enabled = true, onClick = onBackClick)
            Spacer(Modifier.size(16.dp))
            DialogButton(
                stringResource(if (isEdit) R.string.edit else R.string.show),
                enabled = true,
                onClick = { onConfirmClick(selection) },
            )
        }
    }
}

@Composable
internal fun BookmarkTypeOption(type: BookmarkType, position: Int, selected: Boolean, onClick: () -> Unit) {
    val (icon, name) = when (position) {
        0 -> R.drawable.fav_gold_sidemenu_ic to stringResource(R.string.fasil_favorite)
        1 -> R.drawable.bookmark_gold to stringResource(R.string.fasil_read)
        2 -> R.drawable.bookmark_green to stringResource(R.string.fasil_note)
        3 -> R.drawable.bookmark_red to stringResource(R.string.fasil_memorize)
        else -> R.drawable.bookmark_gold to type.bookmarkTypeName.orEmpty()
    }
    val colors = integerArrayResource(R.array.bookmark_colors)
    Column(Modifier.fillMaxWidth().selectable(selected, role = Role.RadioButton, onClick = onClick).padding(horizontal = 14.dp)) {
        Row(Modifier.padding(top = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Image(
                painterResource(icon),
                contentDescription = null,
                modifier = Modifier.size(width = 16.dp, height = 24.dp),
                colorFilter = if (position > 3) ColorFilter.tint(Color(colors[type.colorIndex])) else null,
            )
            Text(name, Modifier.weight(1f).padding(start = 16.dp, end = 8.dp), style = listText(16.sp, DefaultText))
            CheckMark(selected)
        }
        if (position == 0) {
            Box(
                Modifier
                    .padding(top = 7.dp)
                    .fillMaxWidth()
                    .height(2.7.dp)
                    .background(Brush.verticalGradient(listOf(Color(0x40000000), Color.Transparent)))
            )
        } else {
            Spacer(Modifier.padding(top = 7.dp).height(2.7.dp))
        }
        HorizontalDivider(Modifier.padding(top = 2.dp), thickness = 0.7.dp, color = QuranhubColors.DarkGrey)
    }
}

@Composable
internal fun CheckMark(visible: Boolean) {
    Image(
        painterResource(R.drawable.check_gold_ic),
        contentDescription = null,
        modifier = Modifier.alpha(if (visible) 1f else 0f),
    )
}
