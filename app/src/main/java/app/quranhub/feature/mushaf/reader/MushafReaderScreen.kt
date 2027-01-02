package app.quranhub.feature.mushaf.reader

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetScaffold
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberBottomSheetScaffoldState
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.rememberTooltipState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.foundation.ScrollState
import app.quranhub.R
import app.quranhub.core.common.util.LocaleUtils.formatNumber
import app.quranhub.core.common.util.QuranPageZoom
import app.quranhub.core.data.Constants
import app.quranhub.core.ui.theme.QuranhubColors
import app.quranhub.feature.mushaf.reader.MushafViewModel.AudioPopup
import app.quranhub.feature.mushaf.reader.MushafViewModel.MushafUiState
import app.quranhub.feature.mushaf.reader.MushafViewModel.TranslationPanel

/** What the reader's chrome asks for. */
sealed interface ReaderAction {
    data object Menu : ReaderAction
    data object Sura : ReaderAction
    data object Juz : ReaderAction
    data class ZoomIn(val landscape: Boolean) : ReaderAction
    data class ZoomOut(val landscape: Boolean) : ReaderAction
    data object NightMode : ReaderAction
    data object Search : ReaderAction
    data class Seek(val page: Int) : ReaderAction
    data object SeekFinished : ReaderAction
    data object CloseTranslation : ReaderAction
    data object TranslationBook : ReaderAction
    data object TranslationMore : ReaderAction
    data object TranslationPrevious : ReaderAction
    data object TranslationNext : ReaderAction
    data object AudioRepeat : ReaderAction
    data object AudioReciter : ReaderAction
    data object AudioRecord : ReaderAction
    data object AudioPrevious : ReaderAction
    data object AudioPlay : ReaderAction
    data object AudioNext : ReaderAction
    data object AudioStop : ReaderAction
    data object ShowcaseTap : ReaderAction
}

private val SecondaryFont = FontFamily(Font(R.font.diwany_thuluth))

/** The reader: [pager] under bars toggled by a page tap, the page seekbar, the tafsir panel and the audio popup. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MushafReaderScreen(
    state: MushafUiState,
    showAudioPopup: Boolean,
    landscape: Boolean,
    onAction: (ReaderAction) -> Unit,
    modifier: Modifier = Modifier,
    onTopBarPlaced: () -> Unit = {},
    pager: @Composable () -> Unit,
) {
    // A drag can outlast the panel: it must not move the next sheet or settle on Hidden, which fails to restore.
    val scaffoldState = key(state.translation.open) {
        rememberBottomSheetScaffoldState(
            rememberBottomSheetState(
                initialValue = SheetValue.PartiallyExpanded,
                enabledValues = setOf(SheetValue.PartiallyExpanded, SheetValue.Expanded),
                confirmValueChange = { it != SheetValue.Hidden },
            )
        )
    }
    var suraNameBounds by remember { mutableStateOf<Rect?>(null) }
    BottomSheetScaffold(
        sheetContent = { TranslationPanelContent(state.translation, onAction) },
        modifier = modifier,
        scaffoldState = scaffoldState,
        sheetPeekHeight = if (state.translation.open) 126.dp else 0.dp,
        sheetMaxWidth = Dp.Unspecified,
        sheetShape = RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp),
        sheetContainerColor = Color.White,
        sheetTonalElevation = 0.dp,
        sheetDragHandle = null,
        sheetSwipeEnabled = state.translation.open,
    ) {
        Box(Modifier.fillMaxSize()) {
            pager()
            if (!landscape) {
                PageSeekbar(state, onAction, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
            }
            AnimatedVisibility(state.barsVisible, Modifier.align(Alignment.TopCenter), fadeIn(), fadeOut()) {
                TopBar(
                    state, onAction,
                    Modifier.onGloballyPositioned { onTopBarPlaced() },
                    onSuraNamePlaced = { suraNameBounds = it },
                )
            }
            AnimatedVisibility(state.barsVisible, Modifier.align(Alignment.BottomCenter), fadeIn(), fadeOut()) {
                BottomBar(state, landscape, onAction)
            }
            if (showAudioPopup) {
                Popup(
                    alignment = Alignment.BottomCenter,
                    offset = IntOffset(0, -50),
                    properties = PopupProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
                ) {
                    AyaAudioBar(state.audioPopup, onAction)
                }
            }
            state.showcase?.let { ReaderShowcase(it, suraNameBounds, onTap = { onAction(ReaderAction.ShowcaseTap) }) }
        }
    }
}

// Keeps taps on a bar's empty space from reaching the page below.
private fun Modifier.blockTouches() = pointerInput(Unit) {}

@Composable
private fun TopBar(
    state: MushafUiState,
    onAction: (ReaderAction) -> Unit,
    modifier: Modifier = Modifier,
    onSuraNamePlaced: (Rect) -> Unit,
) {
    val info = state.pageInfo
    val suraName = info?.let { stringArrayResource(R.array.sura_name).getOrNull(it.sura - 1) }.orEmpty()
    val juzName = info?.let { stringArrayResource(R.array.agza2_name).getOrNull(it.juz - 1) }.orEmpty()
    Column(modifier.fillMaxWidth().blockTouches()) {
        Row(
            Modifier.fillMaxWidth().background(Color.White).statusBarsPadding().height(56.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BorderlessIcon(R.drawable.ic_menu_dark_24dp, R.string.menu) { onAction(ReaderAction.Menu) }
            BarTextButton(
                suraName, TextAlign.Start, { onAction(ReaderAction.Sura) },
                Modifier.weight(4f).padding(horizontal = 8.dp).onGloballyPositioned { onSuraNamePlaced(it.boundsInWindow()) },
            )
            val pageSide = stringResource(if (state.pageOnLeft) R.string.tooltip_page_left else R.string.tooltip_page_right)
            WithTooltip(pageSide) {
                Image(
                    painterResource(if (state.pageOnLeft) R.drawable.ic_quran_page_left else R.drawable.ic_quran_page_right),
                    contentDescription = pageSide,
                )
            }
            BarTextButton(
                juzName, TextAlign.End, { onAction(ReaderAction.Juz) },
                Modifier.weight(5f).padding(start = 8.dp),
            )
        }
        Box(Modifier.fillMaxWidth().height(4.dp).background(Brush.verticalGradient(listOf(QuranhubColors.BarShadow, Color.Transparent))))
    }
}

@Composable
private fun BarTextButton(text: String, align: TextAlign, onClick: () -> Unit, modifier: Modifier) {
    Box(
        modifier.height(48.dp).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text.uppercase(),
            Modifier.fillMaxWidth(),
            color = QuranhubColors.Primary,
            fontSize = 16.sp,
            // SecondaryFont has tiny digits and no Latin letters.
            fontFamily = SecondaryFont.takeIf { text.none(Char::isDigit) },
            textAlign = align,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun BottomBar(state: MushafUiState, landscape: Boolean, onAction: (ReaderAction) -> Unit) {
    val zoom = state.zoom(landscape)
    Column(Modifier.fillMaxWidth().background(Color.White).blockTouches().navigationBarsPadding()) {
        Box(Modifier.fillMaxWidth().height(4.dp).background(Brush.verticalGradient(listOf(Color.Transparent, QuranhubColors.BarShadow))))
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BarIconButton(
                R.drawable.ic_zoom_in, R.string.tooltip_zoom_in_quran_page, QuranhubColors.BarButton,
                enabled = QuranPageZoom.canZoomIn(zoom), onClick = { onAction(ReaderAction.ZoomIn(landscape)) },
            )
            Spacer(Modifier.width(16.dp))
            BarIconButton(
                R.drawable.ic_zoom_out, R.string.tooltip_zoom_out_quran_page, QuranhubColors.BarButton,
                enabled = QuranPageZoom.canZoomOut(zoom), onClick = { onAction(ReaderAction.ZoomOut(landscape)) },
            )
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Text(
                    formatNumber(state.page),
                    color = QuranhubColors.PageNumber,
                    fontSize = 18.sp,
                    fontFamily = FontFamily.SansSerif,
                )
            }
            BarIconButton(
                if (state.nightMode) R.drawable.ic_nightmode_on else R.drawable.ic_nightmode_off,
                R.string.tooltip_quran_night_mode, tint = if (state.nightMode) QuranhubColors.Accent else QuranhubColors.BarButton, scale = ContentScale.Inside,
                checked = state.nightMode, onClick = { onAction(ReaderAction.NightMode) },
            )
            Spacer(Modifier.width(16.dp))
            BarIconButton(
                R.drawable.advanced_search_grey_ic, R.string.tooltip_quran_search, QuranhubColors.BarButton,
                scale = ContentScale.Inside, onClick = { onAction(ReaderAction.Search) },
            )
        }
    }
}

@Composable
private fun BarIconButton(
    @DrawableRes icon: Int,
    description: Int,
    tint: Color,
    enabled: Boolean = true,
    scale: ContentScale = ContentScale.Fit,
    checked: Boolean? = null,
    onClick: () -> Unit,
) {
    val text = stringResource(description)
    WithTooltip(text) {
        Image(
            painterResource(icon),
            contentDescription = text,
            modifier = Modifier.size(48.dp)
                .clickable(
                    enabled = enabled,
                    interactionSource = null,
                    indication = ripple(bounded = false),
                    role = if (checked == null) Role.Button else Role.Switch,
                    onClick = onClick,
                )
                .semantics { if (checked != null) toggleableState = ToggleableState(checked) },
            contentScale = scale,
            colorFilter = ColorFilter.tint(if (enabled) tint else QuranhubColors.DisabledBarButton),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WithTooltip(text: String, content: @Composable () -> Unit) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = { PlainTooltip { Text(text) } },
        state = rememberTooltipState(),
        content = content,
    )
}

@Composable
private fun BorderlessIcon(
    @DrawableRes icon: Int,
    @StringRes description: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Image(
        painterResource(icon),
        contentDescription = stringResource(description),
        modifier = modifier.clickable(
            interactionSource = null, indication = ripple(bounded = false), role = Role.Button, onClick = onClick,
        ),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PageSeekbar(state: MushafUiState, onAction: (ReaderAction) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        val seekPage = state.seekPage
        if (seekPage != null) {
            val suraNames = stringArrayResource(R.array.sura_name)
            val suras = state.seekSuras.joinToString(" , ") { suraNames[it - 1] }
            Text(
                "$suras\n${formatNumber(seekPage)}",
                Modifier.padding(bottom = 5.dp)
                    .background(QuranhubColors.Primary, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp),
                color = Color.White,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        // The mushaf opens from the right, so page 1 sits at the right end in every locale.
        CompositionLocalProvider(
            LocalLayoutDirection provides LayoutDirection.Rtl,
            LocalMinimumInteractiveComponentSize provides 0.dp,
        ) {
            val colors = SliderDefaults.colors(
                thumbColor = QuranhubColors.Primary,
                activeTrackColor = QuranhubColors.Accent,
                inactiveTrackColor = QuranhubColors.DarkGrey,
            )
            val sliderState = remember { SliderState(trackRange = 1f..Constants.Quran.NUM_OF_PAGES.toFloat()) }
            sliderState.value = (seekPage ?: state.page).toFloat()
            val description = stringResource(R.string.page)
            Slider(
                state = sliderState,
                onValueChange = { onAction(ReaderAction.Seek(it.toInt())) },
                onValueChangeFinished = { onAction(ReaderAction.SeekFinished) },
                modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 10.dp).fillMaxWidth().height(14.dp)
                    .semantics {
                        contentDescription = description
                        stateDescription = formatNumber(seekPage ?: state.page)
                    },
                colors = colors,
                thumb = { Box(Modifier.size(width = 17.dp, height = 14.dp).background(QuranhubColors.Primary, CircleShape)) },
                track = {
                    SliderDefaults.Track(
                        sliderState = it,
                        modifier = Modifier.height(2.dp),
                        colors = colors,
                        drawStopIndicator = null,
                        thumbTrackGapSize = 0.dp,
                    )
                },
            )
        }
    }
}

@Composable
internal fun TranslationPanelContent(panel: TranslationPanel, onAction: (ReaderAction) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().background(QuranhubColors.Primary, RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.tafseer_text),
                Modifier.padding(start = 10.dp, top = 5.dp, bottom = 5.dp),
                color = Color.White,
                fontSize = 14.sp,
            )
            OutlinedPanelButton(
                panel.bookName,
                Modifier.padding(start = 14.dp).widthIn(max = 108.dp),
                onClick = { onAction(ReaderAction.TranslationBook) },
            )
            Spacer(Modifier.weight(1f))
            OutlinedPanelButton(
                stringResource(R.string.more),
                Modifier.padding(vertical = 7.dp),
                onClick = { onAction(ReaderAction.TranslationMore) },
            )
            BorderlessIcon(
                R.drawable.ic_close_dialog,
                R.string.close,
                modifier = Modifier.padding(start = 19.dp, end = 10.dp),
                onClick = { onAction(ReaderAction.CloseTranslation) },
            )
        }
        Box(Modifier.weight(1f, fill = false).padding(10.dp)) {
            Row {
                if (panel.canStep) {
                    UnmirroredIcon(R.drawable.ic_arrow_left, R.string.prev) { onAction(ReaderAction.TranslationPrevious) }
                }
                val scroll = remember(panel.text) { ScrollState(0) }
                Text(
                    panel.text,
                    Modifier.weight(1f).verticalScroll(scroll).padding(vertical = 7.dp),
                    fontSize = 14.sp,
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (panel.canStep) {
                    UnmirroredIcon(R.drawable.ic_arrow_right, R.string.next) { onAction(ReaderAction.TranslationNext) }
                }
            }
            if (panel.loading) CircularProgressIndicator(Modifier.align(Alignment.Center).padding(7.dp))
        }
    }
}

// The arrows keep their drawn direction in Arabic, where their places swap.
@Composable
private fun UnmirroredIcon(@DrawableRes icon: Int, @StringRes description: Int, onClick: () -> Unit) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BorderlessIcon(icon, description, Modifier.padding(top = 10.dp), onClick)
    }
}

@Composable
private fun OutlinedPanelButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.height(30.dp)
            .border(2.dp, Color.White, RoundedCornerShape(6.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = Color.White, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun AyaAudioBar(popup: AudioPopup, onAction: (ReaderAction) -> Unit) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val shape = RoundedCornerShape(10.dp)
    Row(
        Modifier.shadow(9.dp, shape).background(QuranhubColors.Primary, shape).padding(horizontal = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlayerIcon(R.drawable.player_loop_white_ic, R.string.repeat, 30.dp, 2.dp) { onAction(ReaderAction.AudioRepeat) }
        Box(
            Modifier.padding(horizontal = 5.dp).size(width = 2.dp, height = 44.dp)
                .background(Brush.horizontalGradient(listOf(QuranhubColors.DividerShadow, Color.Transparent)))
        )
        PlayerIcon(R.drawable.ic_reciter, R.string.title_dialog_quran_reciter, 30.dp, 2.dp) {
            onAction(ReaderAction.AudioReciter)
        }
        PlayerIcon(
            if (popup.hasRecorder) R.drawable.play_record else R.drawable.player_record_white_ic,
            if (popup.hasRecorder) R.string.play_recording else R.string.add_voice, 30.dp, 5.dp,
        ) { onAction(ReaderAction.AudioRecord) }
        PlayerIcon(
            if (rtl) R.drawable.player_fast_forward_white_ic else R.drawable.player_fast_rewind_white_ic,
            R.string.prev, 32.dp, 2.dp,
        ) { onAction(ReaderAction.AudioPrevious) }
        PlayerIcon(
            if (popup.playing) R.drawable.ic_pause else R.drawable.player_play_white_ic,
            if (popup.playing) R.string.pause else R.string.resume, 32.dp, 0.dp,
        ) { onAction(ReaderAction.AudioPlay) }
        PlayerIcon(
            if (rtl) R.drawable.player_fast_rewind_white_ic else R.drawable.player_fast_forward_white_ic,
            R.string.next, 32.dp, 2.dp,
        ) { onAction(ReaderAction.AudioNext) }
        PlayerIcon(R.drawable.ic_new_close, R.string.stop, 30.dp, 5.dp) { onAction(ReaderAction.AudioStop) }
    }
}

@Composable
private fun PlayerIcon(
    @DrawableRes icon: Int,
    @StringRes description: Int,
    height: Dp,
    padding: Dp,
    onClick: () -> Unit,
) {
    Image(
        painterResource(icon),
        contentDescription = stringResource(description),
        modifier = Modifier.padding(7.dp).height(height).clickable(role = Role.Button, onClick = onClick).padding(padding),
        contentScale = ContentScale.Fit,
    )
}
