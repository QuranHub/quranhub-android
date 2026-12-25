package app.quranhub.core.ui.widget

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import app.quranhub.R
import app.quranhub.core.ui.theme.QuranhubColors

private val HintGrey = Color(0xFF757575)

/** White rounded search box with the grey magnifier, as on the list screens' toolbars. */
@Composable
fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = TextUnit.Unspecified,
    containerColor: Color = Color.White,
    onClear: (() -> Unit)? = null,
) {
    val verticalPadding = if (onClear != null) 4.dp else 8.dp
    val textStyle = MaterialTheme.typography.bodyMedium.merge(
        color = Color.Black,
        fontSize = fontSize,
        textDirection = TextDirection.Content,
    )
    BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier.fillMaxWidth(),
        textStyle = textStyle,
        singleLine = true,
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
        cursorBrush = SolidColor(QuranhubColors.Accent),
        decorationBox = { innerTextField ->
            Row(
                Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(containerColor)
                    .padding(start = 16.dp, end = 16.dp, top = verticalPadding, bottom = verticalPadding),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(
                    painterResource(R.drawable.advanced_search_grey_ic),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(HintGrey),
                )
                Box(Modifier.padding(start = 16.dp).weight(1f), propagateMinConstraints = true) {
                    if (query.isEmpty()) {
                        Text(stringResource(R.string.search), color = HintGrey, style = textStyle)
                    }
                    innerTextField()
                }
                if (onClear != null && query.isNotEmpty()) {
                    Image(
                        painterResource(R.drawable.clear_search_delete_gray_small_ic),
                        contentDescription = stringResource(R.string.search_box_clear),
                        modifier = Modifier.padding(start = 16.dp).clickable(role = Role.Button, onClick = onClear),
                        colorFilter = ColorFilter.tint(HintGrey),
                    )
                }
            }
        },
    )
}
