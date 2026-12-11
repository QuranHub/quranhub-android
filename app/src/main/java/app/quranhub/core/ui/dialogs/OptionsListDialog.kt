package app.quranhub.core.ui.dialogs

import androidx.compose.runtime.Composable
import app.quranhub.core.common.util.DialogUtils

/** The standard dialog size, as a fraction of the screen. */
val StandardDialogSize = DialogSize(
    portraitHeight = DialogUtils.DIALOG_STD_HEIGHT_SCREEN_RATIO_PORTRAIT,
    landscapeHeight = DialogUtils.DIALOG_STD_HEIGHT_SCREEN_RATIO_LANDSCAPE,
)

/** A single-choice list; [onPick] gets the picked option's index. */
@Composable
fun OptionsListDialog(
    title: String,
    options: List<String>,
    selectedIndex: Int,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit,
    thumbnails: IntArray? = null,
) {
    ScreenFractionDialog(onDismiss, StandardDialogSize) {
        OptionsListDialogContent(title, options, thumbnails, selectedIndex, onPick)
    }
}

@Composable
internal fun OptionsListDialogContent(
    title: String,
    options: List<String>,
    thumbnails: IntArray?,
    selectedIndex: Int,
    onOptionClick: (Int) -> Unit,
) {
    DialogFrame(title) {
        OptionsList(options, thumbnails, selectedIndex, onOptionClick)
    }
}
