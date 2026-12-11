package app.quranhub.core.ui.dialogs

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.quranhub.R
import app.quranhub.core.common.util.DialogUtils.DIALOG_STD_WIDTH_SCREEN_RATIO_LANDSCAPE
import app.quranhub.core.common.util.DialogUtils.DIALOG_STD_WIDTH_SCREEN_RATIO_PORTRAIT

/** Asks before deleting downloaded files; [description] says what goes. */
@Composable
fun DeleteConfirmationDialog(
    description: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val widthRatio =
        if (LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE) {
            DIALOG_STD_WIDTH_SCREEN_RATIO_LANDSCAPE
        } else {
            DIALOG_STD_WIDTH_SCREEN_RATIO_PORTRAIT
        }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(Modifier.fillMaxWidth(widthRatio)) {
            DeleteConfirmationDialogContent(description, onDismiss, onConfirm)
        }
    }
}

@Composable
internal fun DeleteConfirmationDialogContent(
    description: String,
    onBackClick: () -> Unit,
    onDeleteClick: () -> Unit,
) {
    // DialogFrame fills its bounds, so cap them at the content's height.
    DialogFrame(
        stringResource(R.string.confirm_delete_title),
        Modifier.height(IntrinsicSize.Min),
    ) {
        Text(description, Modifier.padding(19.dp), color = Color(0xFF49454F), fontSize = 16.sp)
        Row(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 10.dp)) {
            DialogButton(stringResource(R.string.back), enabled = true, onClick = onBackClick)
            Spacer(Modifier.size(10.dp))
            DialogButton(stringResource(R.string.delete), enabled = true, onClick = onDeleteClick)
        }
    }
}
