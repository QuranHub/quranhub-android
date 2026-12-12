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
import app.quranhub.feature.downloads.viewmodel.BaseDownloadsViewModel.DownloadsUiState
import app.quranhub.feature.downloads.viewmodel.DownloadsQuranImagesViewModel.QuranImagesUiState
import app.quranhub.testutil.ArabicRtl
import app.quranhub.testutil.RightToLeft
import app.quranhub.testutil.snapshotPaparazzi
import org.junit.Rule
import org.junit.Test

private val Recitations = DownloadsUiState(
    loading = false,
    downloads = listOf(
        DisplayableDownload("Hafs from Asim", "1 reciters", true, true),
        DisplayableDownload("Warsh from Nafi'", "0 reciters", true, false),
    ),
)

private val Reciters = DownloadsUiState(
    loading = false,
    downloads = listOf(
        DisplayableDownload("Mishary bin Rashid Alafasy", "2 suras", true, true),
        DisplayableDownload("Maher Al Muaiqly", "0 suras", true, false),
        DisplayableDownload("Mahmoud Khalil Al-Husary", "114 suras", false, true),
    ),
)

private val Suras = DownloadsUiState(
    loading = false,
    downloads = listOf(
        DisplayableDownload("Al-Fatihah", null, false, true),
        DisplayableDownload("Al-Baqarah", null, true, false),
        DisplayableDownload("Al 'Imran", null, true, false),
    ),
)

private val Loading = DownloadsUiState()
private val Empty = DownloadsUiState(loading = false)

private fun Paparazzi.snapshotList(
    state: DownloadsUiState,
    description: Int,
    editable: Boolean = false,
    rtl: Boolean = false,
) = snapshot {
    Manager(TAB_AUDIO, editable, rtl) {
        DownloadsListScreen(
            state = state,
            description = stringResource(description),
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
        Recitations, R.string.description_manage_recitations_downloads, rtl = true
    )

    @Test
    fun `reciters content in edit mode in Arabic`() = paparazzi.snapshotList(
        Reciters, R.string.description_manage_reciters_downloads, editable = true, rtl = true
    )

    @Test
    fun `suras loading in Arabic`() = paparazzi.snapshotList(
        Loading, R.string.description_manage_suras_downloads, rtl = true
    )
}
