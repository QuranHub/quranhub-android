package app.quranhub.core.ui.dialogs

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.paint
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.quranhub.R
import app.quranhub.core.ui.theme.QuranhubColors

private val DialogCorner = 10.dp
private val ListDivider = Color(0xFFE0E0E0)

/** White rounded dialog card with the app's dark title header. */
@Composable
internal fun DialogFrame(
    title: String,
    modifier: Modifier = Modifier,
    titleFontSize: TextUnit = 16.sp,
    titleFontWeight: FontWeight = FontWeight.Bold,
    titleStartPadding: Dp = 19.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(DialogCorner))
            .background(Color.White)
    ) {
        Text(
            text = title,
            modifier = Modifier
                .fillMaxWidth()
                .background(QuranhubColors.Primary)
                .padding(start = titleStartPadding, end = 19.dp, top = 10.dp, bottom = 10.dp),
            color = Color.White,
            fontSize = titleFontSize,
            fontWeight = titleFontWeight,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        content()
    }
}

/** Single-selection list; the selected option shows a check mark. */
@Composable
internal fun OptionsList(
    options: List<String>,
    @DrawableRes thumbnails: IntArray?,
    selectedIndex: Int,
    onOptionClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
    dividerAfterLast: Boolean = false,
) {
    LazyColumn(modifier) {
        itemsIndexed(options) { index, option ->
            if (index > 0) HorizontalDivider(thickness = 1.dp, color = ListDivider)
            OptionRow(
                text = option,
                thumbnail = thumbnails?.getOrNull(index),
                selected = index == selectedIndex,
                onClick = { onOptionClick(index) },
            )
            if (dividerAfterLast && index == options.lastIndex) {
                HorizontalDivider(thickness = 1.dp, color = ListDivider)
            }
        }
    }
}

@Composable
internal fun OptionRow(
    text: String,
    @DrawableRes thumbnail: Int?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .selectable(selected, role = Role.RadioButton, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (thumbnail != null) {
            // Spacer + paint keeps the flag out of the row's intrinsic height, like the old 0dp-high ImageView.
            Spacer(
                Modifier
                    .padding(start = 14.dp, top = 5.dp, bottom = 5.dp)
                    .width(48.dp)
                    .fillMaxHeight()
                    .paint(
                        painterResource(thumbnail),
                        sizeToIntrinsics = false,
                        contentScale = ContentScale.Inside,
                    )
            )
        }
        Text(
            text = text,
            modifier = Modifier
                .weight(1f)
                .padding(start = 14.dp, end = 19.dp, top = 14.dp, bottom = 14.dp),
            color = QuranhubColors.Primary,
            fontSize = 14.sp,
        )
        Image(
            painter = painterResource(R.drawable.check_gold_ic),
            contentDescription = null,
            modifier = Modifier
                .padding(end = 14.dp, top = 14.dp, bottom = 14.dp)
                .alpha(if (selected) 1f else 0f),
        )
    }
}
