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
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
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
import kotlinx.coroutines.flow.dropWhile

private val HintGrey = Color(0xFF757575)

/** A field that owns its text: it starts with [text], and each change goes to [onTextChange]. */
@Composable
fun rememberObservedTextFieldState(text: String, onTextChange: (String) -> Unit): TextFieldState {
    val state = rememberTextFieldState(text)
    val currentOnTextChange by rememberUpdatedState(onTextChange)
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.dropWhile { it == text }.collect { currentOnTextChange(it) }
    }
    return state
}

/** White rounded search box with the grey magnifier, as on the list screens' toolbars; [query] is what it starts with. */
@Composable
fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = TextUnit.Unspecified,
    containerColor: Color = Color.White,
    clearable: Boolean = false,
) {
    val verticalPadding = if (clearable) 4.dp else 8.dp
    val textStyle = MaterialTheme.typography.bodyMedium.merge(
        color = Color.Black,
        fontSize = fontSize,
        textDirection = TextDirection.Content,
    )
    val state = rememberObservedTextFieldState(query, onQueryChange)
    BasicTextField(
        state = state,
        modifier = modifier.fillMaxWidth(),
        textStyle = textStyle,
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
        cursorBrush = SolidColor(QuranhubColors.Accent),
        decorator = { innerTextField ->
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
                    if (state.text.isEmpty()) {
                        Text(stringResource(R.string.search), color = HintGrey, style = textStyle)
                    }
                    innerTextField()
                }
                if (clearable && state.text.isNotEmpty()) {
                    Image(
                        painterResource(R.drawable.clear_search_delete_gray_small_ic),
                        contentDescription = stringResource(R.string.search_box_clear),
                        modifier = Modifier.padding(start = 16.dp).clickable(role = Role.Button, onClick = state::clearText),
                        colorFilter = ColorFilter.tint(HintGrey),
                    )
                }
            }
        },
    )
}
