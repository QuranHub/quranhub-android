package app.quranhub.core.ui.dialogs

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.quranhub.core.common.util.DialogUtils

/** Screen fractions a dialog takes up; a null height wraps the content. */
data class DialogSize(
    val portraitWidth: Float = DialogUtils.DIALOG_STD_WIDTH_SCREEN_RATIO_PORTRAIT,
    val landscapeWidth: Float = DialogUtils.DIALOG_STD_WIDTH_SCREEN_RATIO_LANDSCAPE,
    val portraitHeight: Float? = null,
    val landscapeHeight: Float? = null,
)

@Composable
fun ScreenFractionDialog(
    onDismiss: () -> Unit,
    size: DialogSize = DialogSize(),
    dismissOnClickOutside: Boolean = true,
    content: @Composable () -> Unit,
) {
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val height = if (landscape) size.landscapeHeight else size.portraitHeight
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = dismissOnClickOutside),
    ) {
        Box(
            Modifier
                .fillMaxWidth(if (landscape) size.landscapeWidth else size.portraitWidth)
                .then(if (height != null) Modifier.fillMaxHeight(height) else Modifier)
        ) { content() }
    }
}
