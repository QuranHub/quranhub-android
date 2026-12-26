package app.quranhub.feature.mushaf.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import app.cash.paparazzi.Paparazzi
import app.quranhub.core.data.local.entity.TranslationBook
import app.quranhub.core.data.util.NetworkUtil
import app.quranhub.core.ui.theme.QuranhubTheme
import app.quranhub.feature.mushaf.viewmodel.TranslationsViewModel.TranslationsUiState
import app.quranhub.testutil.ArabicRtl
import app.quranhub.testutil.RightToLeft
import app.quranhub.testutil.snapshotPaparazzi
import org.junit.Rule
import org.junit.Test

private fun translation(id: String, name: String, author: String, status: Int, percent: Int = 0) =
    TranslationBook(id, name, author, "en", "", "$id.db", status, percent)

private val Books = TranslationsUiState(
    loading = false,
    selectedBookId = "ahmedali",
    translations = listOf(
        translation("ahmedali", "English translation", "Ahmed Ali", NetworkUtil.STATUS_DOWNLOADED, 100),
        translation("sahih", "Saheeh International", "Saheeh International", NetworkUtil.STATUS_DOWNLOADING, 40),
        translation("pickthall", "Pickthall", "Mohammed Marmaduke William Pickthall", NetworkUtil.STATUS_NOT_DOWNLOADED),
        translation("yusufali", "Yusuf Ali", "Abdullah Yusuf Ali", NetworkUtil.STATUS_DOWNLOADED, 100),
    ),
)

private val ArabicBooks = TranslationsUiState(
    loading = false,
    selectedBookId = "muyassar",
    translations = listOf(
        translation("muyassar", "التفسير الميسر", "مجمع الملك فهد", NetworkUtil.STATUS_DOWNLOADED, 100),
        translation("jalalayn", "تفسير الجلالين", "جلال الدين المحلي والسيوطي", NetworkUtil.STATUS_DOWNLOADING, 65),
        translation("saadi", "تفسير السعدي", "عبد الرحمن السعدي", NetworkUtil.STATUS_NOT_DOWNLOADED),
    ),
)

private fun TranslationsUiState.waiting() = copy(
    translations = translations.map {
        if (it.downloadStatus == NetworkUtil.STATUS_DOWNLOADING) it.copy(downloadStatus = NetworkUtil.STATUS_WAITING) else it
    }
)

class MushafTranslationsSnapshotTest {
    @get:Rule
    val paparazzi = snapshotPaparazzi()

    @Test
    fun `translations library`() = paparazzi.library(Books)

    @Test
    fun `translations library loading`() = paparazzi.library(TranslationsUiState())

    @Test
    fun `translations library filtered`() = paparazzi.library(Books.copy(query = "ali"))

    @Test
    fun `translations library waiting for a connection`() = paparazzi.library(Books.waiting())

    @Test
    fun `translations dialog`() = paparazzi.dialog(Books)

    @Test
    fun `translations dialog loading`() = paparazzi.dialog(TranslationsUiState())
}

class MushafTranslationsArabicSnapshotTest {
    @get:Rule
    val paparazzi = snapshotPaparazzi(ArabicRtl)

    @Test
    fun `translations library in Arabic`() = paparazzi.library(ArabicBooks, rtl = true)

    @Test
    fun `translations library waiting for a connection in Arabic`() = paparazzi.library(ArabicBooks.waiting(), rtl = true)

    @Test
    fun `translations dialog in Arabic`() = paparazzi.dialog(ArabicBooks, rtl = true)
}

private fun Paparazzi.library(state: TranslationsUiState, rtl: Boolean = false) = themed(rtl) {
    TranslationsLibraryScreen(state, {}, {}, {}, {})
}

/** The 80% x 60% window StandardDialogSize gives the dialog. */
private fun Paparazzi.dialog(state: TranslationsUiState, rtl: Boolean = false) = themed(rtl) {
    Box(Modifier.fillMaxSize().background(Color.Gray), contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxWidth(0.8f).fillMaxHeight(0.6f)) { TranslationsDialogContent(state, {}, {}) }
    }
}

private fun Paparazzi.themed(rtl: Boolean, content: @Composable () -> Unit) = snapshot {
    val themed = @Composable { QuranhubTheme(content = content) }
    if (rtl) RightToLeft(themed) else themed()
}
