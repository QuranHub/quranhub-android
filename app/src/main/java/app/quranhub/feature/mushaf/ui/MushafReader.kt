package app.quranhub.feature.mushaf.ui

import android.content.res.Configuration
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.quranhub.core.data.Constants
import app.quranhub.feature.mushaf.geometry.MushafPageGeometry
import app.quranhub.feature.mushaf.viewmodel.MushafViewModel
import app.quranhub.feature.mushaf.viewmodel.QuranPageViewModel
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.launch

/** The reader, its chrome handled by [MushafViewModel] except for the actions passed on to [onAction]. */
@Composable
fun MushafReaderRoute(
    viewModel: MushafViewModel,
    pageViewModel: QuranPageViewModel,
    recitationId: Int,
    onAyaLongPressed: (page: Int, index: Int?, menuY: Int) -> Unit,
    onAction: (ReaderAction) -> Unit,
    onTopBarPlaced: (Rect) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    MushafReaderScreen(
        state = state,
        showSeekbar = LocalConfiguration.current.orientation != Configuration.ORIENTATION_LANDSCAPE,
        onAction = { action ->
            when (action) {
                ReaderAction.ZoomIn -> viewModel.zoomIn()
                ReaderAction.ZoomOut -> viewModel.zoomOut()
                ReaderAction.NightMode -> viewModel.toggleNightMode()
                is ReaderAction.Seek -> viewModel.onSeek(action.page)
                ReaderAction.SeekFinished -> viewModel.onSeekFinished()
                ReaderAction.CloseTranslation -> viewModel.closeTranslation()
                ReaderAction.TranslationMore -> viewModel.onTranslationMore()
                else -> onAction(action)
            }
        },
        onTopBarPlaced = onTopBarPlaced,
    ) {
        ReaderPager(viewModel, pageViewModel, state, recitationId, onAyaLongPressed)
    }
}

/** The reader's pager, kept in step with [MushafViewModel]'s page. */
@Composable
private fun ReaderPager(
    viewModel: MushafViewModel,
    pageViewModel: QuranPageViewModel,
    state: MushafViewModel.MushafUiState,
    recitationId: Int,
    onAyaLongPressed: (page: Int, index: Int?, menuY: Int) -> Unit,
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
            onLongPress = { index, menuY -> onAyaLongPressed(page, index, menuY) },
        )
    }
}
