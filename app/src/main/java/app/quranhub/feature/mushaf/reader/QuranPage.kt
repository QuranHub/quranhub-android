package app.quranhub.feature.mushaf.reader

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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.hintText
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.quranhub.R
import app.quranhub.core.common.util.LocaleUtils.formatNumber
import app.quranhub.core.ui.theme.QuranhubColors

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
    ayaDescriptions: List<AnnotatedString> = emptyList(),
) {
    val portrait = LocalConfiguration.current.orientation != Configuration.ORIENTATION_LANDSCAPE
    // verticalScroll lets content draw 30dp past its sides, so a zoomed page would cover the edge of the one beside it.
    BoxWithConstraints(modifier.fillMaxSize().clipToBounds().background(if (nightMode) Color.Black else Color.White)) {
        val width = constraints.maxWidth
        val viewportHeight = maxHeight
        val height = constraints.maxHeight
        val imageSize = remember(geometry, width, height, portrait) { geometry.measure(width, height, portrait) }
        val density = LocalDensity.current
        val scrollState = rememberScrollState()
        val selected = selectedIndex?.let(ayaPoints::getOrNull)
        val previous = selectedIndex?.let { ayaPoints.getOrNull(it - 1) }
        var pressedIndex by remember(geometry) { mutableStateOf<Int?>(null) }
        LaunchedEffect(geometry, imageSize, selected) {
            // The reader sees the aya they pressed, and its menu is open.
            if (selected != null && selectedIndex == pressedIndex) return@LaunchedEffect
            pressedIndex = null
            if (selected == null) return@LaunchedEffect
            geometry.scrollToShow(selected, previous, scrollState.value, height, zoom)
                ?.let { scrollState.animateScrollTo(it) }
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
        var image by remember { mutableStateOf<LayoutCoordinates?>(null) }
        fun openMenu(index: Int?) {
            val menuY = index?.let(currentPoints::getOrNull)?.let(geometry::actionsMenuOffsetY) ?: 0
            pressedIndex = index
            currentOnLongPress(index, image?.localToWindow(Offset(0f, menuY.toFloat()))?.y?.toInt() ?: 0)
        }
        Column(
            Modifier.fillMaxSize().verticalScroll(scrollState),
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                Modifier.fillMaxWidth().heightIn(min = viewportHeight)
                    .graphicsLayer { scaleX = zoom; scaleY = zoom },
                contentAlignment = Alignment.Center,
            ) {
                val imageModifier = with(density) { Modifier.size(imageSize.width.toDp(), imageSize.height.toDp()) }
                Box(
                    imageModifier
                        .semantics { isTraversalGroup = true }
                        .onGloballyPositioned { image = it }
                        .pointerInput(geometry, imageSize) {
                            detectTapGestures(
                                onTap = { currentOnTap() },
                                onLongPress = { touch ->
                                    if (currentStatus != PageImageStatus.Loaded) return@detectTapGestures
                                    openMenu(geometry.hitTest(currentPoints, touch.x.toInt(), touch.y.toInt()))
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
                    if (status == PageImageStatus.Loaded) {
                        val viewConfiguration = LocalViewConfiguration.current
                        CompositionLocalProvider(LocalViewConfiguration provides remember(viewConfiguration) { ExactBounds(viewConfiguration) }) {
                            ayaDescriptions.forEachIndexed { index, description ->
                                val lines = geometry.highlightLines(ayaPoints[index], ayaPoints.getOrNull(index - 1))
                                if (lines.isEmpty()) return@forEachIndexed
                                AyaSemantics(
                                    description = description,
                                    lines = lines,
                                    box = geometry.mainBox(lines),
                                    selected = index == selectedIndex,
                                    onClick = { currentOnTap() },
                                    onLongClick = { openMenu(index) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** A line is lower than the minimum touch target, which would stretch each aya over its neighbors. */
private class ExactBounds(viewConfiguration: ViewConfiguration) : ViewConfiguration by viewConfiguration {
    override val minimumTouchTargetSize get() = DpSize.Zero
}

/**
 * Lets TalkBack read the aya drawn on [lines] of the page image, and tap and long-press it.
 * TalkBack long-presses the center of the node, so the node covers [box] only, and a finger finds it on the other lines too.
 */
@Composable
private fun AyaSemantics(
    description: AnnotatedString,
    lines: List<LineRect>,
    box: LineRect,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val clickLabel = stringResource(R.string.toggle_bars)
    val longClickLabel = stringResource(R.string.aya_options)
    Box(
        Modifier
            .placeAt(box)
            .semantics {
                text = description
                // False would be read out as "not selected" on every aya.
                if (selected) this.selected = true
                onClick(clickLabel) { onClick(); true }
                onLongClick(longClickLabel) { onLongClick(); true }
            }
    ) {
        lines.forEach { line ->
            // The silent hint lets a finger find it. Without one on every aya, Compose reads the ayas out of order.
            Box(Modifier.placeAt(line.copy(left = line.left - box.left, top = line.top - box.top)).semantics { hintText = "" })
        }
    }
}

private fun Modifier.placeAt(rect: LineRect) = layout { measurable, _ ->
    val placeable = measurable.measure(Constraints.fixed(rect.width, rect.height))
    layout(0, 0) { placeable.place(rect.left, rect.top) }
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
