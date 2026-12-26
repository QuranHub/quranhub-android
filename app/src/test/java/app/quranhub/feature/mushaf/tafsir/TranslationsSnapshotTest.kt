package app.quranhub.feature.mushaf.tafsir

import app.cash.paparazzi.Paparazzi
import app.quranhub.core.data.local.entity.TranslationBook
import app.quranhub.core.data.util.NetworkUtil
import app.quranhub.feature.mushaf.tafsir.TranslationsViewModel.TranslationsUiState
import app.quranhub.testutil.ArabicRtl
import app.quranhub.testutil.dialog
import app.quranhub.testutil.screen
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

class TranslationsSnapshotTest {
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

class TranslationsArabicSnapshotTest {
    @get:Rule
    val paparazzi = snapshotPaparazzi(ArabicRtl)

    @Test
    fun `translations library in Arabic`() = paparazzi.library(ArabicBooks, rtl = true)

    @Test
    fun `translations library waiting for a connection in Arabic`() = paparazzi.library(ArabicBooks.waiting(), rtl = true)

    @Test
    fun `translations dialog in Arabic`() = paparazzi.dialog(ArabicBooks, rtl = true)
}

private fun Paparazzi.library(state: TranslationsUiState, rtl: Boolean = false) = screen(rtl) {
    TranslationsLibraryScreen(state, {}, {}, {}, {})
}

/** The 80% x 60% window StandardDialogSize gives the dialog. */
private fun Paparazzi.dialog(state: TranslationsUiState, rtl: Boolean = false) = dialog(heightRatio = 0.6f, rtl = rtl) {
    TranslationsDialogContent(state, {}, {})
}
