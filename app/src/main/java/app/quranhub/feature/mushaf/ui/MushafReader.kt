package app.quranhub.feature.mushaf.ui

import android.content.res.Configuration
import android.widget.Toast
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.withStyle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.quranhub.R
import app.quranhub.core.common.util.LocaleUtils.formatNumber
import app.quranhub.core.data.Constants
import app.quranhub.feature.mushaf.geometry.MushafPageGeometry
import app.quranhub.feature.mushaf.viewmodel.MushafViewModel
import app.quranhub.feature.mushaf.viewmodel.QuranPageViewModel
import app.quranhub.feature.mushaf.viewmodel.VoiceRecorderViewModel
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.launch

/** The reader and its chrome, whose actions go to [onAction]. */
@Composable
fun MushafReaderRoute(
    viewModel: MushafViewModel,
    pageViewModel: QuranPageViewModel,
    recorderViewModel: VoiceRecorderViewModel,
    recitationId: Int,
    drawerOpen: Boolean,
    onAction: (ReaderAction) -> Unit,
    onAyaAction: (AyaAction) -> Unit,
    onRecordingSaved: (ayaId: Int, path: String) -> Unit,
    onRecordingRemoved: (ayaId: Int) -> Unit,
    onTopBarPlaced: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val recorder by recorderViewModel.state.collectAsStateWithLifecycle()
    MushafReaderScreen(
        state = state,
        // The popup is a window of its own, so it would cover them.
        showAudioPopup = state.audioPopup.open && !state.translation.open && !drawerOpen && recorder == null,
        showSeekbar = LocalConfiguration.current.orientation != Configuration.ORIENTATION_LANDSCAPE,
        onAction = onAction,
        onTopBarPlaced = onTopBarPlaced,
    ) {
        ReaderPager(viewModel, pageViewModel, state, recitationId)
    }
    AyaDialogs(pageViewModel, onAyaAction)
    state.repeatForm?.let { form ->
        AyaRepeatDialog(form, viewModel::editRepeat, viewModel::confirmRepeat, viewModel::dismissRepeat)
    }
    RecorderDialogs(recorderViewModel, onRecordingSaved, onRecordingRemoved)
}

@Composable
private fun RecorderDialogs(
    viewModel: VoiceRecorderViewModel,
    onRecordingSaved: (ayaId: Int, path: String) -> Unit,
    onRecordingRemoved: (ayaId: Int) -> Unit,
) {
    val context = LocalContext.current
    val recorder by viewModel.state.collectAsStateWithLifecycle()
    val playback by viewModel.playback.state.collectAsStateWithLifecycle()
    val seconds by viewModel.recordedSeconds.collectAsStateWithLifecycle()
    val currentOnSaved by rememberUpdatedState(onRecordingSaved)
    val currentOnRemoved by rememberUpdatedState(onRecordingRemoved)
    val requestRecording = rememberRecordPermissionRequest(viewModel::onRecordPermissionGranted)
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                VoiceRecorderViewModel.RecorderEvent.RequestRecordPermission -> requestRecording()
                is VoiceRecorderViewModel.RecorderEvent.RecordingSaved -> currentOnSaved(event.ayaId, event.path)
                is VoiceRecorderViewModel.RecorderEvent.RecordingRemoved -> currentOnRemoved(event.ayaId)
                is VoiceRecorderViewModel.RecorderEvent.ShowMessage ->
                    Toast.makeText(context, event.message, Toast.LENGTH_LONG).show()
            }
        }
    }
    when (recorder) {
        is VoiceRecorderViewModel.RecorderDialog.Recording ->
            AyaRecorderDialog(seconds, viewModel::stopRecording, viewModel::close)
        is VoiceRecorderViewModel.RecorderDialog.Player -> playback?.let {
            AyaRecorderPlayerDialog(
                it,
                viewModel.playback::togglePlay,
                viewModel.playback::seekTo,
                viewModel::deleteRecording,
                viewModel::close,
            )
        }
        null -> Unit
    }
}

@Composable
private fun AyaDialogs(pageViewModel: QuranPageViewModel, onAyaAction: (AyaAction) -> Unit) {
    val pageState by pageViewModel.uiState.collectAsStateWithLifecycle()
    pageState.actionsMenuY?.let { y ->
        AyaActionsMenu(
            y = y,
            bookmark = pageState.selectedAyaBookmarkType,
            hasNote = pageState.selectedAyaNote != null,
            onAction = onAyaAction,
            onDismiss = pageViewModel::dismissActionsMenu,
        )
    }
    pageState.bookmarkPicker?.let { picker ->
        AddBookmarkDialog(
            types = pageState.bookmarkTypes,
            picker = picker,
            onTypeClick = pageViewModel::selectBookmarkType,
            onCustomClick = pageViewModel::chooseCustomBookmark,
            onTitleChange = pageViewModel::onCustomBookmarkTitleChange,
            onColorClick = pageViewModel::selectCustomBookmarkColor,
            onAddClick = pageViewModel::confirmBookmark,
            onDismiss = pageViewModel::dismissBookmarkPicker,
        )
    }
}

/** The reader's pager, kept in step with [MushafViewModel]'s page. */
@Composable
private fun ReaderPager(
    viewModel: MushafViewModel,
    pageViewModel: QuranPageViewModel,
    state: MushafViewModel.MushafUiState,
    recitationId: Int,
) {
    val pageState by pageViewModel.uiState.collectAsStateWithLifecycle()
    val pagerState = rememberPagerState(initialPage = state.page - 1) { Constants.Quran.NUM_OF_PAGES }
    LaunchedEffect(pagerState) {
        viewModel.onPagerAttached()
        launch {
            pagerState.interactionSource.interactions.filterIsInstance<DragInteraction.Start>()
                .collect { viewModel.onPagerDragged() }
        }
        snapshotFlow { pagerState.settledPage }.collect { viewModel.onPageSettled(it + 1) }
    }
    LaunchedEffect(state.page, state.pageSettled) { pageViewModel.onReaderPage(state.page, state.pageSettled) }
    LaunchedEffect(state.page) {
        val scroll = viewModel.pagerScroll(pagerState.currentPage + 1) ?: return@LaunchedEffect
        if (scroll.animate) pagerState.animateScrollToPage(scroll.page - 1) else pagerState.scrollToPage(scroll.page - 1)
    }
    MushafPager(pagerState) { page ->
        LaunchedEffect(page) { pageViewModel.loadPage(page) }
        val ayas = pageState.pageAyas[page].orEmpty()
        val geometry = remember(page, recitationId) { MushafPageGeometry(page, recitationId) }
        val ayaPoints = remember(ayas, geometry) { ayas.map { geometry.ayaPoint(it.x, it.y, it.xw, it.yw) } }
        val resources = LocalResources.current
        val ayaDescriptions = remember(ayas, resources) {
            val suraNames = resources.getStringArray(R.array.sura_name)
            ayas.map { aya ->
                buildAnnotatedString {
                    if (aya.suraAya == 1) append("${suraNames[aya.sura - 1]}, ")
                    append("${resources.getString(R.string.aya_num, formatNumber(aya.suraAya))}, ")
                    withStyle(SpanStyle(localeList = LocaleList("ar"))) { append(aya.text) }
                }
            }
        }
        val painter = rememberAsyncImagePainter(Constants.Quran.pageImageUrl(recitationId, page))
        val painterState by painter.state.collectAsState()
        val status = when (painterState) {
            is AsyncImagePainter.State.Success -> PageImageStatus.Loaded
            is AsyncImagePainter.State.Error -> PageImageStatus.Failed
            else -> PageImageStatus.Loading
        }
        LaunchedEffect(page, status) { pageViewModel.onPageImageLoaded(page, status == PageImageStatus.Loaded) }
        QuranPage(
            geometry = geometry,
            painter = painter,
            status = status,
            ayaPoints = ayaPoints,
            selectedIndex = pageState.selection?.takeIf { it.page == page }?.index,
            nightMode = state.nightMode,
            zoom = state.zoom,
            busy = pageState.busyPage == page,
            onTap = viewModel::toggleBars,
            onLongPress = { index, menuY -> pageViewModel.onLongPress(page, index, menuY) },
            ayaDescriptions = ayaDescriptions,
        )
    }
}
