package app.quranhub.core.ui.dialogs

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import app.quranhub.R
import app.quranhub.core.data.Constants
import app.quranhub.core.ui.theme.QuranhubTheme
import app.quranhub.core.ui.viewmodel.ReciterPickerViewModel.ReciterPickerUiState
import app.quranhub.core.ui.viewmodel.AudioDownloadAmountViewModel.AudioDownloadAmountUiState
import app.quranhub.core.ui.viewmodel.AudioDownloadAmountViewModel.Companion.OPTION_DOWNLOAD_ALL
import app.quranhub.testutil.ArabicRtl
import app.quranhub.testutil.RightToLeft
import app.quranhub.testutil.snapshotPaparazzi
import org.junit.Rule
import org.junit.Test

class DialogsSnapshotTest {

    @get:Rule
    val paparazzi = snapshotPaparazzi()

    @Test
    fun `options list with thumbnails`() = snapshot {
        OptionsListDialogContent(
            title = stringResource(R.string.app_lang_setting_dialog_title),
            options = Constants.Language.NAMES_STR_IDS.map { stringResource(it) },
            thumbnails = Constants.Language.FLAGS_DRAWABLE_IDS,
            selectedIndex = 0,
            onOptionClick = {},
        )
    }

    @Test
    fun `options list without thumbnails`() = snapshot {
        OptionsListDialogContent(
            title = stringResource(R.string.recitation_setting_dialog_title),
            options = Constants.Recitation.NAMES_STR_IDS.map { stringResource(it) },
            thumbnails = null,
            selectedIndex = 1,
            onOptionClick = {},
        )
    }

    @Test
    fun `reciters loading`() = recitersSnapshot(ReciterPickerUiState())

    @Test
    fun `reciters loaded with a selection`() = recitersSnapshot(
        ReciterPickerUiState(
            loading = false,
            reciterNames = listOf("Mishary Alafasy", "Ibrahim Al-Dosary", "Yassin Al-Jazaery"),
            selectedReciterIndex = 1,
            isSelectEnabled = true,
        )
    )

    @Test
    fun `reciters offline showing downloaded only`() = recitersSnapshot(
        ReciterPickerUiState(
            loading = false,
            reciterNames = listOf("Ibrahim Al-Dosary"),
            showDownloadedOnlyMessage = true,
        )
    )

    @Test
    fun `reciters offline with none downloaded`() = recitersSnapshot(
        ReciterPickerUiState(loading = false, showNoInternetMessage = true)
    )

    @Test
    fun `audio amount one sura`() = amountSnapshot(AudioDownloadAmountUiState(suraId = 2))

    @Test
    fun `audio amount all suras`() =
        amountSnapshot(AudioDownloadAmountUiState(selectedOption = OPTION_DOWNLOAD_ALL))

    @Test
    fun `delete confirmation`() = paparazzi.snapshot { DeleteConfirmation() }

    private fun amountSnapshot(state: AudioDownloadAmountUiState) = snapshot(heightRatio = 0.4f) {
        AudioAmount(state)
    }

    private fun recitersSnapshot(state: ReciterPickerUiState) = snapshot {
        QuranRecitersDialogContent(state, {}, {}, {})
    }

    // Same 80% x 60% window the DialogFragments get from adjustDialogSize().
    private fun snapshot(heightRatio: Float = 0.6f, content: @Composable () -> Unit) =
        paparazzi.snapshot { DialogWindow(heightRatio, content) }
}

class DialogsArabicSnapshotTest {

    @get:Rule
    val paparazzi = snapshotPaparazzi(ArabicRtl)

    @Test
    fun `audio amount one sura in Arabic`() = paparazzi.snapshot {
        RightToLeft { DialogWindow(0.4f) { AudioAmount(AudioDownloadAmountUiState()) } }
    }

    @Test
    fun `delete confirmation in Arabic`() = paparazzi.snapshot {
        RightToLeft { DeleteConfirmation() }
    }
}

@Composable
private fun DialogWindow(heightRatio: Float, content: @Composable () -> Unit) {
    QuranhubTheme {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Gray),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.fillMaxWidth(0.8f).fillMaxHeight(heightRatio)) { content() }
        }
    }
}

@Composable
private fun AudioAmount(state: AudioDownloadAmountUiState) {
    AudioDownloadAmountDialogContent(state, {}, {}, {}, {}, {})
}

// The delete dialog wraps its height, so only the width is fixed.
@Composable
private fun DeleteConfirmation() {
    QuranhubTheme {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Gray),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.fillMaxWidth(0.8f)) {
                DeleteConfirmationDialogContent(
                    stringResource(R.string.confirm_delete_description_reciters), {}, {}
                )
            }
        }
    }
}
