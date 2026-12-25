package app.quranhub.feature.downloads

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.cash.paparazzi.Paparazzi
import app.quranhub.R
import app.quranhub.core.data.Constants
import app.quranhub.core.ui.theme.QuranhubTheme
import app.quranhub.feature.downloads.DownloadsNavState.Companion.TAB_AUDIO
import app.quranhub.feature.downloads.DownloadsNavState.Companion.TAB_QURAN_IMAGES
import app.quranhub.feature.downloads.model.DisplayableDownload
import app.quranhub.feature.downloads.viewmodel.DownloadsUiState
import app.quranhub.feature.downloads.viewmodel.DownloadsQuranImagesViewModel.QuranImagesUiState
import app.quranhub.testutil.ArabicRtl
import app.quranhub.testutil.RightToLeft
import app.quranhub.testutil.snapshotPaparazzi
import org.junit.Rule
import org.junit.Test

private val Recitations = DownloadsUiState(
    loading = false,
    downloads = listOf(
        DisplayableDownload(0, "Hafs from Asim", 1, isDownloadable = true, isDeletable = true),
        DisplayableDownload(1, "Warsh from Nafi'", 0, isDownloadable = true, isDeletable = false),
    ),
)

private val Reciters = DownloadsUiState(
    loading = false,
    downloads = listOf(
        DisplayableDownload("a", "Mishary bin Rashid Alafasy", 2, isDownloadable = true, isDeletable = true),
        DisplayableDownload("b", "Maher Al Muaiqly", 0, isDownloadable = true, isDeletable = false),
        DisplayableDownload("c", "Mahmoud Khalil Al-Husary", 114, isDownloadable = false, isDeletable = true),
    ),
)

private val Suras = DownloadsUiState(
    loading = false,
    downloads = listOf(
        DisplayableDownload(1, "Al-Fatihah", null, isDownloadable = false, isDeletable = true),
        DisplayableDownload(2, "Al-Baqarah", null, isDownloadable = true, isDeletable = false),
        DisplayableDownload(3, "Al 'Imran", null, isDownloadable = true, isDeletable = false),
    ),
)

/** JDKs differ in the digits of Arabic numbers, and Arabic words the counts one and two without any. */
private fun <Id : Any> DownloadsUiState<Id>.withoutDigits() =
    copy(downloads = downloads.mapIndexed { index, download ->
        download.copy(downloadedCount = index % 2 + 1, isDeletable = true)
    })

private val Loading = DownloadsUiState<Int>()
private val Empty = DownloadsUiState<Int>(loading = false)

private fun <Id : Any> Paparazzi.snapshotList(
    state: DownloadsUiState<Id>,
    description: Int,
    editable: Boolean = false,
    rtl: Boolean = false,
) = snapshot {
    Manager(TAB_AUDIO, editable, rtl) {
        DownloadsListScreen(
            state = state,
            description = stringResource(description),
            downloadedAmount =
                if (description == R.string.description_manage_recitations_downloads) R.plurals.downloaded_reciters_num
                else R.plurals.downloaded_amount_suras,
            editable = editable,
            onItemClick = {},
            onActionClick = {},
        )
    }
}

private fun Paparazzi.snapshotImages(state: QuranImagesUiState, rtl: Boolean = false) = snapshot {
    Manager(TAB_QURAN_IMAGES, editable = false, rtl = rtl) {
        DownloadsQuranImagesScreen(state, onRecitationSelected = {}, onDownloadClick = {})
    }
}

@Composable
private fun Manager(tab: Int, editable: Boolean, rtl: Boolean, content: @Composable () -> Unit) {
    val screen = @Composable {
        QuranhubTheme {
            DownloadsManagerScreen(
                selectedTab = tab,
                editable = editable,
                onTabSelected = {},
                onEditClick = {},
                onNavigateUp = {},
                content = content,
            )
        }
    }
    if (rtl) RightToLeft(screen) else screen()
}

private val ImagesIdle = QuranImagesUiState(Constants.Recitation.HAFS_ID)
private val ImagesDownloading =
    QuranImagesUiState(Constants.Recitation.WARSH_ID, downloading = true, loadedPages = 200)
private val ImagesCompleted = QuranImagesUiState(
    Constants.Recitation.HAFS_ID, loadedPages = Constants.Quran.NUM_OF_PAGES, completed = true
)

class DownloadsScreenSnapshotTest {

    @get:Rule
    val paparazzi = snapshotPaparazzi()

    @Test
    fun `quran images idle`() = paparazzi.snapshotImages(ImagesIdle)

    @Test
    fun `quran images downloading`() = paparazzi.snapshotImages(ImagesDownloading)

    @Test
    fun `quran images completed`() = paparazzi.snapshotImages(ImagesCompleted)

    @Test
    fun `recitations loading`() =
        paparazzi.snapshotList(Loading, R.string.description_manage_recitations_downloads)

    @Test
    fun `recitations content`() =
        paparazzi.snapshotList(Recitations, R.string.description_manage_recitations_downloads)

    @Test
    fun `recitations empty`() =
        paparazzi.snapshotList(Empty, R.string.description_manage_recitations_downloads)

    @Test
    fun `reciters loading`() =
        paparazzi.snapshotList(Loading, R.string.description_manage_reciters_downloads)

    @Test
    fun `reciters content`() =
        paparazzi.snapshotList(Reciters, R.string.description_manage_reciters_downloads)

    @Test
    fun `reciters content in edit mode`() = paparazzi.snapshotList(
        Reciters, R.string.description_manage_reciters_downloads, editable = true
    )

    @Test
    fun `reciters empty`() =
        paparazzi.snapshotList(Empty, R.string.description_manage_reciters_downloads)

    @Test
    fun `suras loading`() =
        paparazzi.snapshotList(Loading, R.string.description_manage_suras_downloads)

    @Test
    fun `suras content`() =
        paparazzi.snapshotList(Suras, R.string.description_manage_suras_downloads)

    @Test
    fun `suras empty`() =
        paparazzi.snapshotList(Empty, R.string.description_manage_suras_downloads)
}

class DownloadsScreenArabicSnapshotTest {

    @get:Rule
    val paparazzi = snapshotPaparazzi(ArabicRtl)

    @Test
    fun `quran images downloading in Arabic`() =
        paparazzi.snapshotImages(ImagesDownloading, rtl = true)

    @Test
    fun `recitations content in Arabic`() = paparazzi.snapshotList(
        Recitations.withoutDigits(), R.string.description_manage_recitations_downloads, rtl = true
    )

    @Test
    fun `reciters content in edit mode in Arabic`() = paparazzi.snapshotList(
        Reciters.withoutDigits(), R.string.description_manage_reciters_downloads, editable = true, rtl = true
    )

    @Test
    fun `suras loading in Arabic`() = paparazzi.snapshotList(
        Loading, R.string.description_manage_suras_downloads, rtl = true
    )
}
