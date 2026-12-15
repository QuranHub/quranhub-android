package app.quranhub.core.ui.widget

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.quranhub.R
import app.quranhub.core.ui.theme.QuranhubColors

private val HintGrey = Color(0xFFB9C8C3)

/** White rounded search box with the grey magnifier, as on the list screens' toolbars. */
@Composable
fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    hintColor: Color = HintGrey,
) {
    val textStyle = MaterialTheme.typography.bodyMedium.copy(color = Color.Black)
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
                    .background(Color.White)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(painterResource(R.drawable.advanced_search_grey_ic), contentDescription = null)
                Box(Modifier.padding(start = 16.dp).weight(1f)) {
                    if (query.isEmpty()) {
                        Text(stringResource(R.string.search), color = hintColor, style = textStyle)
                    }
                    innerTextField()
                }
            }
        },
    )
}
