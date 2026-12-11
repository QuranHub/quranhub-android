package app.quranhub.feature.mushaf.ui

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.quranhub.R
import app.quranhub.core.ui.dialogs.DialogFrame
import app.quranhub.core.ui.dialogs.OptionsList
import app.quranhub.core.ui.widget.SearchField

private val SearchBoxGrey = Color(0xFFE0E0E0)

/** The options containing [query], ignoring case, each with its index in [options]. */
internal fun filterOptions(options: List<String>, query: String): List<IndexedValue<String>> =
    options.withIndex().filter { it.value.contains(query, ignoreCase = true) }

/** A searchable single-choice list; [onPick] gets the picked option's index in [options]. */
@Composable
fun OptionPickerDialog(
    title: String,
    options: List<String>,
    selected: String?,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    var query by rememberSaveable { mutableStateOf("") }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier
                .fillMaxWidth(if (landscape) 0.5f else 0.8f)
                .fillMaxHeight(if (landscape) 0.9f else 0.7f)
        ) {
            OptionPickerContent(title, filterOptions(options, query), selected, query, { query = it }, onPick)
        }
    }
}

@Composable
internal fun OptionPickerContent(
    title: String,
    options: List<IndexedValue<String>>,
    selected: String?,
    query: String,
    onQueryChange: (String) -> Unit,
    onPick: (Int) -> Unit,
) {
    DialogFrame(title, titleFontSize = 18.sp) {
        SearchField(
            query,
            onQueryChange,
            Modifier.padding(start = 14.dp, top = 10.dp, end = 14.dp),
            hintColor = Color.White,
            containerColor = SearchBoxGrey,
            textColor = Color.White,
            icon = R.drawable.search_bar_white_small_ic,
        )
        OptionsList(
            options = options.map { it.value },
            thumbnails = null,
            selectedIndex = options.indexOfFirst { it.value == selected },
            onOptionClick = { onPick(options[it].index) },
            modifier = Modifier.weight(1f).padding(horizontal = 14.dp, vertical = 5.dp),
            dividerAfterLast = true,
        )
    }
}
