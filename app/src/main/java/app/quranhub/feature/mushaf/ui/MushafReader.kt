package app.quranhub.feature.mushaf.ui

import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.quranhub.core.data.Constants
import app.quranhub.feature.mushaf.geometry.MushafPageGeometry
import app.quranhub.feature.mushaf.viewmodel.MushafViewModel
import app.quranhub.feature.mushaf.viewmodel.QuranPageViewModel
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter
import kotlinx.coroutines.flow.drop

/**
 * The reader's pager: follows [MushafViewModel]'s page and reports settled swipes back to it.
 * [onAyaLongPressed] gets the page, the index of the pressed aya (-1 for none) and the menu y.
 */
@Composable
fun MushafReaderRoute(
    viewModel: MushafViewModel,
    pageViewModel: QuranPageViewModel,
    recitationId: Int,
    onAyaLongPressed: (page: Int, index: Int, menuY: Int) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val pageState by pageViewModel.uiState.collectAsStateWithLifecycle()
    val pagerState = rememberPagerState(initialPage = state.page - 1) { Constants.Quran.NUM_OF_PAGES }
    LaunchedEffect(pagerState) {
        // The first value is the start page, which may already be stale after a programmatic jump.
        snapshotFlow { pagerState.settledPage }.drop(1).collect { viewModel.onPageSettled(it + 1) }
    }
    LaunchedEffect(state.page) {
        val index = state.page - 1
        if (pagerState.currentPage == index) return@LaunchedEffect
        if (state.animatePageChange) pagerState.animateScrollToPage(index) else pagerState.scrollToPage(index)
    }
    MushafPager(pagerState) { page ->
        LaunchedEffect(page) { pageViewModel.loadPage(page) }
        val ayas = pageState.pageAyas[page].orEmpty()
        val ayaPoints = remember(ayas, recitationId) {
            val geometry = MushafPageGeometry(page, recitationId)
            ayas.map { geometry.ayaPoint(it.x, it.y, it.xw, it.yw) }
        }
        val painter = rememberAsyncImagePainter(Constants.Quran.pageImageUrl(recitationId, page))
        val painterState by painter.state.collectAsState()
        QuranPage(
            page = page,
            recitationId = recitationId,
            painter = painter,
            status = when (painterState) {
                is AsyncImagePainter.State.Success -> PageImageStatus.Loaded
                is AsyncImagePainter.State.Error -> PageImageStatus.Failed
                else -> PageImageStatus.Loading
            },
            ayaPoints = ayaPoints,
            selectedIndex = pageState.selection?.takeIf { it.page == page }?.index,
            nightMode = state.nightMode,
            zoom = state.zoom,
            busy = pageState.saving && page == state.page,
            onTap = viewModel::toggleBars,
            onLongPress = { index, menuY -> onAyaLongPressed(page, index, menuY) },
        )
    }
}
