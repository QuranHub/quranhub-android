package app.quranhub.feature.mushaf.common

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import app.quranhub.R
import app.quranhub.core.ui.theme.QuranhubColors
import app.quranhub.core.ui.widget.SearchField

/** Default TextView colour under the Material3 app theme. */
internal val DefaultText = Color(0xFF1C1B1F)
internal val SecondaryText = Color(0xFF49454F)

internal val LibraryPrimary = Color(0xFF212121)
internal val LibraryAccent = Color(0xFF80CBC4)
internal val ThuluthFont = FontFamily(Font(R.font.diwany_thuluth))

/** The theme's text with TextView metrics, unlike a bare [TextStyle]. */
@Composable
internal fun listText(fontSize: TextUnit, color: Color = QuranhubColors.Primary): TextStyle =
    MaterialTheme.typography.bodyMedium.copy(color = color, fontSize = fontSize)

/** zIndex keeps the shadow drawn over the list below. */
@Composable
internal fun ListToolbar(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .zIndex(1f)
            .shadow(8.dp)
            .background(QuranhubColors.Primary)
            .statusBarsPadding(),
        content = content,
    )
}

/** Edit and filter stay tappable while greyed so the ViewModel can explain the empty list. */
@Composable
internal fun EditableListToolbar(
    title: String,
    query: String,
    isEditMode: Boolean,
    isListEditable: Boolean,
    actionsEndPadding: Dp,
    finishEndPadding: Dp,
    onMenuClick: () -> Unit,
    onQueryChange: (String) -> Unit,
    onEditClick: () -> Unit,
    onFilterClick: () -> Unit,
    onFinishEditClick: () -> Unit,
) {
    ListToolbar {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, top = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ToolbarIcon(R.drawable.ic_menu_white_24dp, stringResource(R.string.menu), onMenuClick)
            Text(
                title,
                Modifier.weight(1f).padding(start = 24.dp),
                color = Color.White,
                fontSize = 18.sp,
                maxLines = 1,
            )
            if (isEditMode) {
                ToolbarIcon(
                    R.drawable.check_gold_ic,
                    stringResource(R.string.finish),
                    onFinishEditClick,
                    Modifier.padding(end = finishEndPadding).size(24.dp),
                )
            } else {
                ToolbarIcon(
                    R.drawable.edit_gold_ic,
                    stringResource(R.string.edit),
                    onEditClick,
                    Modifier.padding(end = actionsEndPadding).size(24.dp),
                    dimmed = !isListEditable,
                )
                ToolbarIcon(
                    R.drawable.filter_more_gold_ic,
                    stringResource(R.string.title_options_dialog_filter_guz2_index),
                    onFilterClick,
                    Modifier.padding(end = actionsEndPadding).size(24.dp),
                    dimmed = !isListEditable,
                )
            }
        }
        SearchField(
            query,
            onQueryChange,
            Modifier.padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 8.dp),
        )
    }
}

/** A one-line title centres on the menu icon and may overflow it; a two-line one hangs from the top. */
@Composable
internal fun TitledSearchToolbar(
    title: String,
    query: String,
    onMenuClick: () -> Unit,
    onQueryChange: (String) -> Unit,
    titleMaxLines: Int = 1,
) {
    val singleLine = titleMaxLines == 1
    ListToolbar {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = if (singleLine) 16.dp else 0.dp, end = 16.dp)
                .then(if (singleLine) Modifier.height(24.dp) else Modifier),
            verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top,
        ) {
            ToolbarIcon(
                R.drawable.ic_menu_white_24dp,
                stringResource(R.string.menu),
                onMenuClick,
                if (singleLine) Modifier else Modifier.padding(top = 16.dp),
            )
            Text(
                title,
                Modifier
                    .weight(1f)
                    .padding(start = 24.dp, top = if (singleLine) 0.dp else 12.dp)
                    .wrapContentHeight(unbounded = true),
                color = Color.White,
                fontSize = 18.sp,
                maxLines = titleMaxLines,
                overflow = TextOverflow.Ellipsis,
            )
        }
        SearchField(
            query,
            onQueryChange,
            Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 8.dp),
        )
    }
}

/** Invisible icons keep their space, as View.INVISIBLE did. */
@Composable
internal fun ToolbarIcon(
    @DrawableRes icon: Int,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    visible: Boolean = true,
    dimmed: Boolean = false,
) {
    Image(
        painter = painterResource(icon),
        contentDescription = contentDescription,
        modifier = modifier
            .alpha(if (visible) 1f else 0f)
            .clickable(
                interactionSource = null,
                indication = ripple(bounded = false),
                enabled = visible,
                role = Role.Button,
                onClick = onClick,
            ),
        contentScale = ContentScale.None,
        colorFilter = if (dimmed) ColorFilter.tint(QuranhubColors.DarkGrey) else null,
    )
}

/** Always left to right, so the mirrored ornament stays on the left in Arabic. */
@Composable
internal fun OrnamentedSuraName(
    name: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    ornamentSize: DpSize = DpSize(16.dp, 16.dp),
    nameGap: Dp = 2.dp,
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(modifier, verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.gold_ornament_surah_mirror_ic), null, Modifier.size(ornamentSize))
            Text(name, Modifier.padding(horizontal = nameGap), style = style, maxLines = 1)
            Image(painterResource(R.drawable.gold_ornament_surah_ic), null, Modifier.size(ornamentSize))
        }
    }
}

/** One line of Quran text, right to left and right aligned whatever the app language. */
@Composable
internal fun AyaText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = QuranhubColors.Primary,
    fontSize: TextUnit = 14.sp,
) {
    Text(
        text,
        modifier,
        style = listText(fontSize, color).copy(textAlign = TextAlign.Right, textDirection = TextDirection.Rtl),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
internal fun ListLoading() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(Modifier.size(48.dp), color = QuranhubColors.Accent)
    }
}

@Composable
internal fun EmptyListMessage(text: String) {
    Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
        Text(text, color = QuranhubColors.Primary, fontSize = 16.sp, textAlign = TextAlign.Center)
    }
}

internal fun Modifier.footerBackground() = background(QuranhubColors.LightGrey)
