package app.quranhub.feature.mushaf.ui

import android.content.res.Configuration
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.quranhub.R
import app.quranhub.core.common.util.LocaleUtils.formatNumber
import app.quranhub.core.ui.theme.QuranhubColors
import app.quranhub.feature.mushaf.geometry.AyaPoint
import app.quranhub.feature.mushaf.geometry.MushafPageGeometry

enum class PageImageStatus { Loading, Loaded, Failed }

/** Inverts the page colours and keeps alpha, for night mode on a black background. */
private val NightModeFilter = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            -1f, 0f, 0f, 0f, 255f,
            0f, -1f, 0f, 0f, 255f,
            0f, 0f, -1f, 0f, 255f,
            0f, 0f, 0f, 1f, 0f,
        )
    )
)

/** Right-to-left mushaf pages (index = page - 1); content is LTR as the geometry measures from the left. */
@Composable
fun MushafPager(
    pagerState: PagerState,
    modifier: Modifier = Modifier,
    pageContent: @Composable (page: Int) -> Unit,
) {
    val resources = LocalResources.current
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        HorizontalPager(
            state = pagerState,
            modifier = modifier.semantics {
                stateDescription = resources.getString(R.string.page_num, formatNumber(pagerState.currentPage + 1))
            },
            beyondViewportPageCount = 1,
            key = { it },
        ) { index ->
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                pageContent(index + 1)
            }
        }
    }
}

/** One mushaf page scaled to the screen width with the aya at [selectedIndex] highlighted. */
@Composable
fun QuranPage(
    geometry: MushafPageGeometry,
    painter: Painter,
    status: PageImageStatus,
    ayaPoints: List<AyaPoint>,
    selectedIndex: Int?,
    nightMode: Boolean,
    zoom: Float,
    busy: Boolean,
    onTap: () -> Unit,
    onLongPress: (index: Int?, menuY: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val portrait = LocalConfiguration.current.orientation != Configuration.ORIENTATION_LANDSCAPE
    BoxWithConstraints(modifier.fillMaxSize().background(if (nightMode) Color.Black else Color.White)) {
        val width = constraints.maxWidth
        val viewportHeight = maxHeight
        val height = constraints.maxHeight
        val imageSize = remember(geometry, width, height, portrait) { geometry.measure(width, height, portrait) }
        val density = LocalDensity.current
        val scrollState = rememberScrollState()
        val selected = selectedIndex?.let(ayaPoints::getOrNull)
        val previous = selectedIndex?.let { ayaPoints.getOrNull(it - 1) }
        LaunchedEffect(geometry, imageSize) {
            selected?.let { scrollState.scrollTo(geometry.scrollY(it)) }
        }
        when {
            status == PageImageStatus.Failed -> LoadFailed(Modifier.align(Alignment.Center))
            status == PageImageStatus.Loading || busy ->
                CircularProgressIndicator(Modifier.align(Alignment.Center))
        }
        val currentPoints by rememberUpdatedState(ayaPoints)
        val currentStatus by rememberUpdatedState(status)
        val currentOnTap by rememberUpdatedState(onTap)
        val currentOnLongPress by rememberUpdatedState(onLongPress)
        var imageTop by remember { mutableIntStateOf(0) }
        Column(
            Modifier.fillMaxSize().verticalScroll(scrollState),
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                Modifier.fillMaxWidth().heightIn(min = viewportHeight)
                    .graphicsLayer { scaleX = zoom; scaleY = zoom },
                contentAlignment = Alignment.Center,
            ) {
                val imageModifier = with(density) {
                    if (imageSize == null) Modifier.fillMaxWidth().heightIn(min = viewportHeight)
                    else Modifier.size(imageSize.width.toDp(), imageSize.height.toDp())
                }
                Box(
                    imageModifier
                        .onGloballyPositioned { imageTop = it.positionInWindow().y.toInt() }
                        .pointerInput(geometry, imageSize) {
                            detectTapGestures(
                                onTap = { currentOnTap() },
                                onLongPress = { touch ->
                                    if (currentStatus != PageImageStatus.Loaded) return@detectTapGestures
                                    val points = currentPoints
                                    val index = geometry.hitTest(points, touch.x.toInt(), touch.y.toInt())
                                    val aya = index?.let(points::getOrNull)
                                    currentOnLongPress(index, geometry.actionsMenuY(imageTop, aya))
                                },
                            )
                        },
                ) {
                    Image(
                        painter = painter,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit,
                        colorFilter = if (nightMode) NightModeFilter else null,
                    )
                    if (selected != null && status == PageImageStatus.Loaded) {
                        val lines = geometry.highlightLines(selected, previous)
                        val color = colorResource(
                            if (nightMode) R.color.aya_shadow_color_night_mode else R.color.aya_shadow_color
                        )
                        Canvas(Modifier.fillMaxSize()) {
                            lines.forEach { line ->
                                drawRect(
                                    color,
                                    Offset(line.left.toFloat(), line.top.toFloat()),
                                    Size(line.width.toFloat(), line.height.toFloat()),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LoadFailed(modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Image(painterResource(R.drawable.ic_cloud_off_24px), null, Modifier.size(180.dp))
        Text(
            stringResource(R.string.no_internet),
            color = QuranhubColors.Accent,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}
