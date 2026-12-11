package app.quranhub.feature.mushaf.ui

import android.content.res.Configuration
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.integerArrayResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import app.quranhub.R
import app.quranhub.core.common.util.DialogUtils
import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.entity.BookmarkType
import app.quranhub.core.data.model.BookmarkModel
import app.quranhub.core.ui.dialogs.DialogButton
import app.quranhub.core.ui.dialogs.DialogFrame
import app.quranhub.core.ui.theme.QuranhubColors
import app.quranhub.feature.mushaf.viewmodel.QuranPageViewModel.BookmarkPicker

enum class AyaAction { Share, Bookmark, Listen, Tafseer, Note }

/** The aya actions menu, centred horizontally with its top at window y [y], kept on screen. */
@Composable
fun AyaActionsMenu(
    y: Int,
    bookmark: BookmarkModel?,
    hasNote: Boolean,
    onAction: (AyaAction) -> Unit,
    onDismiss: () -> Unit,
) {
    val position = remember(y) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize,
            ) = IntOffset(
                (windowSize.width - popupContentSize.width) / 2,
                y.coerceIn(0, (windowSize.height - popupContentSize.height).coerceAtLeast(0)),
            )
        }
    }
    Popup(popupPositionProvider = position, onDismissRequest = onDismiss, properties = PopupProperties(focusable = true)) {
        AyaActionsMenuContent(bookmark, hasNote, onAction)
    }
}

@Composable
internal fun AyaActionsMenuContent(bookmark: BookmarkModel?, hasNote: Boolean, onAction: (AyaAction) -> Unit) {
    val colors = integerArrayResource(R.array.bookmark_colors)
    val (bookmarkIcon, bookmarkTint) = when (bookmark?.bookmarkTypeId) {
        null -> R.drawable.bookmark_ayha_action_white_ic to null
        Constants.BookmarkType.NOTE -> R.drawable.bookmark_green_selected to null
        Constants.BookmarkType.MEMORIZE -> R.drawable.bookmark_red_selected to null
        Constants.BookmarkType.RECITING -> R.drawable.bookmark_gold_selected to null
        Constants.BookmarkType.FAVORITE -> R.drawable.fav_added__gold_ic to null
        else -> R.drawable.bookmark_green_selected to ColorFilter.tint(Color(colors[bookmark.colorIndex]))
    }
    Row(Modifier.background(QuranhubColors.Primary, RoundedCornerShape(10.dp))) {
        ActionItem(R.drawable.share_ayha_action_white_ic, R.string.share_dialog) { onAction(AyaAction.Share) }
        ActionItem(bookmarkIcon, R.string.fasil_dialog, bookmarkTint) { onAction(AyaAction.Bookmark) }
        ActionItem(R.drawable.play_ayha_action_white_ic, R.string.listen_dialog) { onAction(AyaAction.Listen) }
        ActionItem(R.drawable.explain_tafseer_ayha_action_white_ic, R.string.tafseer_dialog) {
            onAction(AyaAction.Tafseer)
        }
        ActionItem(
            if (hasNote) R.drawable.notes_gold_sidemenu_ic else R.drawable.add_note_ayha_action_white_ic,
            R.string.notes_dialog,
        ) { onAction(AyaAction.Note) }
    }
}

@Composable
private fun ActionItem(
    @DrawableRes icon: Int,
    @StringRes label: Int,
    colorFilter: ColorFilter? = null,
    onClick: () -> Unit,
) {
    Column(
        Modifier.clickable(onClick = onClick).padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(painterResource(icon), null, Modifier.size(16.dp), colorFilter = colorFilter)
        Text(stringResource(label), Modifier.padding(top = 4.dp), color = Color.White, fontSize = 10.sp)
    }
}

/** Wraps its height, at the standard dialog width. */
@Composable
internal fun StandardWidthDialog(onDismiss: () -> Unit, dismissOnClickOutside: Boolean = true, content: @Composable () -> Unit) {
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = dismissOnClickOutside),
    ) {
        Box(
            Modifier.fillMaxWidth(
                if (landscape) DialogUtils.DIALOG_STD_WIDTH_SCREEN_RATIO_LANDSCAPE
                else DialogUtils.DIALOG_STD_WIDTH_SCREEN_RATIO_PORTRAIT
            )
        ) { content() }
    }
}

@Composable
fun AddBookmarkDialog(
    types: List<BookmarkType>,
    picker: BookmarkPicker,
    onTypeClick: (Int) -> Unit,
    onCustomClick: () -> Unit,
    onTitleChange: (String) -> Unit,
    onColorClick: (Int) -> Unit,
    onAddClick: () -> Unit,
    onDismiss: () -> Unit,
) {
    StandardWidthDialog(onDismiss) {
        AddBookmarkContent(types, picker, onTypeClick, onCustomClick, onTitleChange, onColorClick, onDismiss, onAddClick)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AddBookmarkContent(
    types: List<BookmarkType>,
    picker: BookmarkPicker,
    onTypeClick: (Int) -> Unit,
    onCustomClick: () -> Unit,
    onTitleChange: (String) -> Unit,
    onColorClick: (Int) -> Unit,
    onBackClick: () -> Unit,
    onAddClick: () -> Unit,
) {
    // DialogFrame fills its bounds, so cap them at the content's height.
    DialogFrame(
        stringResource(R.string.add_bookmark),
        Modifier.height(IntrinsicSize.Min),
        titleFontSize = 18.sp,
        titleStartPadding = 14.dp,
    ) {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            types.forEachIndexed { index, type ->
                BookmarkTypeOption(
                    type = type,
                    position = index,
                    selected = !picker.custom && picker.selectedType == index + 1,
                    onClick = { onTypeClick(index + 1) },
                )
            }
            Row(
                Modifier.fillMaxWidth().clickable(onClick = onCustomClick).padding(top = 10.dp, end = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(
                    painterResource(R.drawable.ic_add_bookmark),
                    null,
                    Modifier.padding(start = 14.dp).size(width = 27.dp, height = 29.dp),
                    contentScale = ContentScale.FillBounds,
                )
                Text(
                    stringResource(R.string.add_custom_bookmark),
                    Modifier.weight(1f).padding(start = 14.dp),
                    color = QuranhubColors.Primary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
                CheckMark(picker.custom)
            }
            if (picker.customShown) {
                TextField(
                    value = picker.customTitle,
                    onValueChange = onTitleChange,
                    modifier = Modifier.fillMaxWidth().padding(start = 14.dp, top = 5.dp, end = 14.dp),
                    placeholder = { Text(stringResource(R.string.enter_bookmark_type)) },
                    singleLine = true,
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                    ),
                )
                ColorPalette(picker.colorIndex, onColorClick)
            }
        }
        Row(Modifier.padding(start = 12.dp, top = 10.dp, end = 12.dp, bottom = 10.dp)) {
            DialogButton(stringResource(R.string.back), enabled = true, onClick = onBackClick)
            Spacer(Modifier.size(16.dp))
            DialogButton(stringResource(R.string.add), enabled = true, onClick = onAddClick)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorPalette(selected: Int, onColorClick: (Int) -> Unit) {
    val colors = integerArrayResource(R.array.bookmark_colors)
    FlowRow(
        Modifier.fillMaxWidth().padding(start = 14.dp, top = 14.dp, end = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        colors.forEachIndexed { index, color ->
            Box(
                Modifier
                    .size(36.dp)
                    .background(Color(color), CircleShape)
                    .clickable { onColorClick(index) },
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(16.dp).alpha(if (index == selected) 1f else 0f).border(3.dp, Color.White, CircleShape))
            }
        }
    }
}
