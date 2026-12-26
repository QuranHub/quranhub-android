package app.quranhub.feature.mushaf.reader

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import app.quranhub.R
import app.quranhub.feature.mushaf.reader.MushafViewModel.ShowcaseStep

private val Scrim = Color(0xCC000000)

/**
 * The reader's first-run coach mark: a scrim with a cut-out around [step]'s target and its title.
 * [suraNameBounds] is in window coordinates; the page step circles the middle of the page. Any tap or back calls [onTap].
 */
@Composable
fun ReaderShowcase(step: ShowcaseStep, suraNameBounds: Rect?, onTap: () -> Unit, modifier: Modifier = Modifier) {
    var origin by remember { mutableStateOf(Offset.Zero) }
    BackHandler(onBack = onTap)
    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .onGloballyPositioned { origin = it.positionInWindow() }
            .semantics { isTraversalGroup = true }
            .clickable(
                interactionSource = null,
                indication = null,
                onClickLabel = stringResource(R.string.next),
                role = Role.Button,
                onClick = onTap,
            ),
    ) {
        val circleRadius = min(maxWidth, maxHeight) * 0.3f
        Box(
            Modifier.fillMaxSize().drawBehind {
                val scrim = Path().apply {
                    fillType = PathFillType.EvenOdd
                    addRect(size.toRect())
                    when (step) {
                        ShowcaseStep.SuraName -> suraNameBounds?.let {
                            val target = it.translate(-origin).inflate(4.dp.toPx())
                            addRoundRect(RoundRect(target, CornerRadius(target.height / 2)))
                        }
                        ShowcaseStep.Page -> addOval(Rect(center, circleRadius.toPx()))
                    }
                }
                drawPath(scrim, Scrim)
            },
        )
        val titleArea = when {
            step == ShowcaseStep.SuraName -> Modifier.fillMaxSize()
            maxHeight >= maxWidth -> Modifier.fillMaxWidth().height(maxHeight / 2 - circleRadius)
            else -> Modifier.fillMaxHeight().width(maxWidth / 2 - circleRadius)
        }
        Box(titleArea, contentAlignment = Alignment.Center) {
            Text(
                stringResource(
                    when (step) {
                        ShowcaseStep.SuraName -> R.string.showcase_title_sura_index
                        ShowcaseStep.Page -> R.string.showcase_title_aya_longclick
                    }
                ),
                Modifier.padding(24.dp),
                color = Color.White,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                lineHeight = 40.sp,
            )
        }
    }
}
