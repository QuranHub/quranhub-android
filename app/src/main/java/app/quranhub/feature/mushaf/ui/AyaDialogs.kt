package app.quranhub.feature.mushaf.ui

import android.view.Gravity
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
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.integerArrayResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.hintText
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import app.quranhub.R
import app.quranhub.core.common.util.LocaleUtils.formatNumber
import app.quranhub.core.data.local.entity.BookmarkType
import app.quranhub.core.data.model.BookmarkModel
import app.quranhub.core.ui.dialogs.DialogButton
import app.quranhub.core.ui.dialogs.DialogFrame
import app.quranhub.core.ui.dialogs.DialogSize
import app.quranhub.core.ui.dialogs.ScreenFractionDialog
import app.quranhub.core.ui.theme.QuranhubColors
import app.quranhub.feature.mushaf.model.AyaRepeatForm
import app.quranhub.feature.mushaf.util.Playback
import app.quranhub.feature.mushaf.viewmodel.QuranPageViewModel.BookmarkPicker
import java.util.Locale

enum class AyaAction { Share, Bookmark, Listen, Tafseer, Note }

/** The aya actions menu, centred horizontally with its top at window y [y], kept within the visible frame. */
@Composable
fun AyaActionsMenu(
    y: Int,
    bookmark: BookmarkModel?,
    hasNote: Boolean,
    onAction: (AyaAction) -> Unit,
    onDismiss: () -> Unit,
) {
    val view = LocalView.current
    val position = remember(y, view) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize,
            ): IntOffset {
                // windowSize is the visible frame's size, but the offset is in window coordinates.
                val frame = android.graphics.Rect().also(view::getWindowVisibleDisplayFrame)
                return IntOffset(
                    frame.left + (frame.width() - popupContentSize.width) / 2,
                    y.coerceIn(frame.top, (frame.bottom - popupContentSize.height).coerceAtLeast(frame.top)),
                )
            }
        }
    }
    Popup(popupPositionProvider = position, onDismissRequest = onDismiss, properties = PopupProperties(focusable = true)) {
        AyaActionsMenuContent(bookmark, hasNote, onAction)
    }
}

@Composable
internal fun AyaActionsMenuContent(bookmark: BookmarkModel?, hasNote: Boolean, onAction: (AyaAction) -> Unit) {
    val (bookmarkIcon, bookmarkTint) = bookmark?.let { bookmarkTypeIcon(it.bookmarkTypeId, it.colorIndex, onPrimary = true) }
        ?: (R.drawable.bookmark_ayha_action_white_ic to null)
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
        Modifier.clickable(role = Role.Button, onClick = onClick).padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(painterResource(icon), null, Modifier.size(16.dp), colorFilter = colorFilter)
        Text(stringResource(label), Modifier.padding(top = 4.dp), color = Color.White, fontSize = 10.sp)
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
    ScreenFractionDialog(onDismiss) {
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
        stringResource(R.string.choose_bookmark_type),
        Modifier.height(IntrinsicSize.Min),
        titleFontSize = 18.sp,
        titleStartPadding = 14.dp,
    ) {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            types.forEachIndexed { index, type ->
                BookmarkTypeOption(
                    type = type,
                    position = index,
                    selected = !picker.custom && picker.selectedType == type.typeId,
                    onClick = { onTypeClick(type.typeId) },
                )
            }
            Row(
                Modifier.fillMaxWidth()
                    .selectable(picker.custom, role = Role.RadioButton, onClick = onCustomClick)
                    .padding(top = 10.dp, end = 14.dp),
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
            val name = stringResource(R.string.bookmark_color, formatNumber(index + 1))
            Box(
                Modifier
                    .size(36.dp)
                    .background(Color(color), CircleShape)
                    .selectable(index == selected, role = Role.RadioButton) { onColorClick(index) }
                    .semantics { contentDescription = name },
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(16.dp).alpha(if (index == selected) 1f else 0f).border(3.dp, Color.White, CircleShape))
            }
        }
    }
}

@Composable
fun AyaRepeatDialog(
    form: AyaRepeatForm,
    onEdit: ((AyaRepeatForm) -> AyaRepeatForm) -> Unit,
    onRepeatClick: () -> Unit,
    onDismiss: () -> Unit,
) {
    val size = DialogSize(landscapeWidth = 0.7f, portraitHeight = 0.8f, landscapeHeight = 0.9f)
    ScreenFractionDialog(onDismiss, size, dismissOnClickOutside = false) {
        AyaRepeatContent(form, onEdit, onRepeatClick, onDismiss)
    }
}

@Composable
internal fun AyaRepeatContent(
    form: AyaRepeatForm,
    onEdit: ((AyaRepeatForm) -> AyaRepeatForm) -> Unit,
    onRepeatClick: () -> Unit,
    onBackClick: () -> Unit,
) {
    val suraNames = stringArrayResource(R.array.sura_name)
    DialogFrame(stringResource(R.string.repeat), titleFontSize = 18.sp, titleStartPadding = 14.dp) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 14.dp),
        ) {
            RepeatRow(R.string.from_aya, Modifier.padding(top = 10.dp)) {
                SuraDropdown(suraNames, form.fromSura) { sura -> onEdit { it.withFromSura(sura) } }
                Spacer(Modifier.weight(1f))
                NumberField(R.string.from_aya, form.fromAya, 36.dp, AyaRepeatForm.AYA_DIGITS, form.fromAyaInvalid, form.fromSura) { text ->
                    onEdit { it.withFromAya(text) }
                }
            }
            RepeatRow(R.string.to_aya, Modifier.padding(top = 10.dp)) {
                SuraDropdown(suraNames, form.toSura) { sura -> onEdit { it.withToSura(sura) } }
                Spacer(Modifier.weight(1f))
                NumberField(R.string.to_aya, form.toAya, 36.dp, AyaRepeatForm.AYA_DIGITS, form.toAyaInvalid, form.toSura) { text ->
                    onEdit { it.withToAya(text) }
                }
            }
            RepeatRow(R.string.aya_group_number_repeating, Modifier.padding(top = 19.dp), labelWeight = true) {
                NumberField(R.string.aya_group_number_repeating, form.groupRepeat, 30.dp) { text -> onEdit { it.withGroupRepeat(text) } }
            }
            RepeatRow(R.string.aya_repeat, Modifier.padding(top = 19.dp), labelWeight = true) {
                NumberField(R.string.aya_repeat, form.ayaRepeat, 30.dp) { text -> onEdit { it.withAyaRepeat(text) } }
            }
            Text(
                stringResource(R.string.teacher_reading),
                Modifier.align(Alignment.CenterHorizontally).padding(top = 22.dp),
                color = DefaultText,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
            RepeatRow(R.string.delay_time, Modifier.padding(top = 7.dp)) {
                Spacer(Modifier.weight(1f))
                NumberField(R.string.delay_time, form.delay, 30.dp) { text -> onEdit { it.withDelay(text) } }
            }
        }
        Row(Modifier.padding(start = 12.dp, top = 10.dp, end = 12.dp, bottom = 10.dp)) {
            DialogButton(
                stringResource(R.string.back),
                enabled = true,
                onClick = onBackClick,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                singleLine = true,
            )
            Spacer(Modifier.size(16.dp))
            DialogButton(
                stringResource(R.string.start_repeating),
                enabled = true,
                onClick = onRepeatClick,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                singleLine = true,
            )
        }
    }
}

private val RepeatFieldFontSize = 16.sp

@Composable
private fun RepeatRow(
    @StringRes label: Int,
    modifier: Modifier = Modifier,
    labelWeight: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(label),
            if (labelWeight) Modifier.weight(1f) else Modifier.padding(end = 8.dp),
            color = DefaultText,
            fontSize = 14.sp,
        )
        content()
    }
}

@Composable
private fun SuraDropdown(suraNames: Array<String>, selected: Int, onSelect: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier
                .background(QuranhubColors.Primary, RoundedCornerShape(10.dp))
                .clickable(role = Role.DropdownList) { expanded = true }
                .padding(horizontal = 5.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(suraNames[selected], color = Color.White, fontSize = 14.sp)
            Image(
                painterResource(R.drawable.dropdown_arrow_gold_small_ic),
                null,
                Modifier.padding(start = 5.dp).size(14.dp),
            )
        }
        DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
            suraNames.forEachIndexed { index, name ->
                DropdownMenuItem(
                    text = { Text(name) },
                    onClick = {
                        expanded = false
                        if (index != selected) onSelect(index)
                    },
                )
            }
        }
    }
}

@Composable
private fun NumberField(
    @StringRes label: Int,
    value: String,
    width: Dp,
    maxDigits: Int = AyaRepeatForm.COUNT_DIGITS,
    invalid: Boolean = false,
    sura: Int? = null,
    onValueChange: (String) -> Unit,
) {
    // Writing each new value back would undo what was typed since, so only another sura does.
    val state = key(sura) { rememberTextFieldState(value) }
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    LaunchedEffect(state) { snapshotFlow { state.text.toString() }.collect { currentOnValueChange(it) } }
    val description = stringResource(label)
    val invalidMessage = stringResource(R.string.enter_valid_aya)
    BasicTextField(
        state = state,
        modifier = Modifier.width(width).semantics {
            hintText = description
            if (invalid) error(invalidMessage)
        },
        inputTransformation = {
            if (length > maxDigits || !asCharSequence().all(Char::isDigit)) revertAllChanges()
        },
        textStyle = TextStyle(color = DefaultText, fontSize = RepeatFieldFontSize, textAlign = TextAlign.Center),
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        cursorBrush = SolidColor(QuranhubColors.Accent),
        decorator = { inner ->
            Column {
                Box(Modifier.padding(vertical = 6.dp)) { inner() }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(if (invalid) 2.dp else 1.dp)
                        .background(if (invalid) QuranhubColors.Red else QuranhubColors.Accent)
                )
            }
        },
    )
}

@Composable
private fun BottomDialog(onDismiss: () -> Unit, dismissOnClickOutside: Boolean, content: @Composable () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(dismissOnClickOutside = dismissOnClickOutside)) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect { window?.setGravity(Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL) }
        content()
    }
}

/** Records the reader's recitation of an aya; back discards it. */
@Composable
fun AyaRecorderDialog(seconds: Int, onStopClick: () -> Unit, onDismiss: () -> Unit) {
    BottomDialog(onDismiss, dismissOnClickOutside = false) { AyaRecorderContent(seconds, onStopClick) }
}

@Composable
internal fun AyaRecorderContent(seconds: Int, onStopClick: () -> Unit) {
    Row(
        Modifier.background(QuranhubColors.Primary, RoundedCornerShape(10.dp)).height(IntrinsicSize.Min).padding(7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.recording), Modifier.padding(start = 10.dp), color = Color.White, fontSize = 14.sp)
        Text(elapsedTime(seconds), Modifier.padding(start = 10.dp), color = Color.White, fontSize = 14.sp)
        VerticalShadow(Modifier.padding(start = 34.dp))
        Row(Modifier.clickable(role = Role.Button, onClick = onStopClick), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.stop_recording),
                Modifier.padding(start = 10.dp),
                color = Color.White,
                fontSize = 14.sp,
            )
            Image(
                painterResource(R.drawable.recording),
                null,
                Modifier.padding(start = 5.dp).size(width = 24.dp, height = 18.dp),
            )
        }
    }
}

internal fun elapsedTime(seconds: Int) = "%02d:%02d".format(Locale.US, seconds / 60, seconds % 60)

@Composable
fun AyaRecorderPlayerDialog(
    playback: Playback,
    onPlayClick: () -> Unit,
    onSeek: (Int) -> Unit,
    onDeleteClick: () -> Unit,
    onDismiss: () -> Unit,
) {
    BottomDialog(onDismiss, dismissOnClickOutside = true) {
        AyaRecorderPlayerContent(playback, onPlayClick, onSeek, onDeleteClick)
    }
}

@Composable
internal fun AyaRecorderPlayerContent(
    playback: Playback,
    onPlayClick: () -> Unit,
    onSeek: (Int) -> Unit,
    onDeleteClick: () -> Unit,
) {
    Row(
        Modifier
            .background(QuranhubColors.Primary, RoundedCornerShape(10.dp))
            .height(IntrinsicSize.Min)
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlayButton(playback.playing, onPlayClick)
        PlaybackBar(playback, onSeek, Modifier.padding(start = 10.dp))
        Text(
            elapsedTime(playback.position / 1000),
            Modifier.padding(start = 10.dp),
            color = Color.White,
            fontSize = 14.sp,
        )
        VerticalShadow(Modifier.padding(start = 10.dp))
        Image(
            painterResource(R.drawable.ic_delete),
            stringResource(R.string.delete),
            Modifier.padding(horizontal = 10.dp).size(24.dp).clickable(role = Role.Button, onClick = onDeleteClick),
        )
    }
}

@Composable
private fun VerticalShadow(modifier: Modifier = Modifier) {
    Box(
        modifier
            .width(2.dp)
            .fillMaxHeight()
            .background(Brush.horizontalGradient(listOf(QuranhubColors.DividerShadow, Color.Transparent)))
    )
}

@Composable
internal fun PlayButton(playing: Boolean, onClick: () -> Unit) {
    Image(
        painterResource(if (playing) R.drawable.ic_pause else R.drawable.player_play_white_ic),
        stringResource(if (playing) R.string.pause else R.string.play_recording),
        Modifier
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = 10.dp)
            .size(width = 20.dp, height = 24.dp),
    )
}

/** The recording's progress, draggable to seek; the drag holds its value until released. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlaybackBar(playback: Playback, onSeek: (Int) -> Unit, modifier: Modifier = Modifier) {
    var dragged by remember { mutableStateOf<Float?>(null) }
    val max = playback.duration.coerceAtLeast(1).toFloat()
    val state = remember(max) { SliderState(trackRange = 0f..max) }
    state.value = dragged ?: playback.position.coerceIn(0, playback.duration).toFloat()
    val description = stringResource(R.string.playback_position)
    Slider(
        state = state,
        onValueChange = { dragged = it },
        onValueChangeFinished = {
            dragged?.let { onSeek(it.toInt()) }
            dragged = null
        },
        modifier = modifier.width(168.dp).height(12.dp).semantics {
            contentDescription = description
            stateDescription = elapsedTime(state.value.toInt() / 1000)
        },
        thumb = {},
        track = {
            val shape = RoundedCornerShape(8.dp)
            Box(Modifier.fillMaxWidth().height(12.dp).background(Color.White, shape)) {
                Box(
                    Modifier
                        .fillMaxWidth(it.value / it.trackRange.endInclusive)
                        .fillMaxHeight()
                        .background(QuranhubColors.Accent, shape)
                )
            }
        },
    )
}
