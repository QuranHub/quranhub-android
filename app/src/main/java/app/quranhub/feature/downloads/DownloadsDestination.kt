package app.quranhub.feature.downloads

import android.os.Parcelable
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.annotation.PluralsRes
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import app.quranhub.R
import app.quranhub.core.ui.dialogs.AudioDownloadAmountDialog
import app.quranhub.core.ui.dialogs.DeleteConfirmationDialog
import app.quranhub.core.ui.dialogs.QuranRecitersDialog
import app.quranhub.core.ui.util.appViewModel
import app.quranhub.feature.downloads.DownloadsNavState.Companion.TAB_QURAN_IMAGES
import app.quranhub.feature.downloads.viewmodel.DownloadsQuranImagesViewModel
import app.quranhub.feature.downloads.viewmodel.DownloadsQuranImagesViewModel.QuranImagesEvent
import app.quranhub.feature.downloads.viewmodel.DownloadsRecitationsViewModel
import app.quranhub.feature.downloads.viewmodel.DownloadsRecitersViewModel
import app.quranhub.feature.downloads.viewmodel.DownloadsSurasViewModel
import app.quranhub.feature.downloads.viewmodel.DownloadsSurasViewModel.SuraDownloadEvent
import app.quranhub.feature.downloads.viewmodel.DownloadsUiState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.parcelize.Parcelize

/** A picker dialog the audio tab opens to start a download. */
private sealed interface DownloadPicker : Parcelable {
    @Parcelize
    data class Reciters(val recitationId: Int) : DownloadPicker

    @Parcelize
    data class Amount(val recitationId: Int, val reciterId: String) : DownloadPicker
}

@Composable
fun DownloadsDestination(onNavigateUp: () -> Unit) {
    var nav by rememberSaveable { mutableStateOf(DownloadsNavState()) }
    var picker by rememberSaveable { mutableStateOf<DownloadPicker?>(null) }
    BackHandler(enabled = nav.canGoBack) { nav = nav.back() }
    DownloadsManagerScreen(
        selectedTab = nav.tab,
        editable = nav.editable,
        onTabSelected = { nav = nav.selectTab(it) },
        onEditClick = { nav = nav.toggleEdit() },
        onNavigateUp = onNavigateUp,
    ) {
        if (nav.tab == TAB_QURAN_IMAGES) {
            QuranImagesRoute(appViewModel(QURAN_IMAGES_KEY) { DownloadsQuranImagesViewModel(it) })
        } else {
            val entry = nav.currentAudio
            key(entry.id) {
                AudioRoute(entry, open = { nav = nav.open(it) }, pick = { picker = it })
            }
        }
    }
    when (val open = picker) {
        is DownloadPicker.Reciters -> QuranRecitersDialog(
            recitationId = open.recitationId,
            onReciterSelected = { recitationId, reciter ->
                picker = DownloadPicker.Amount(recitationId, reciter.id)
            },
            onDismiss = { picker = null },
        )
        is DownloadPicker.Amount -> AudioDownloadAmountDialog(
            recitationId = open.recitationId,
            reciterId = open.reciterId,
            onDownloadStarted = { picker = null },
            onDismiss = { picker = null },
        )
        null -> Unit
    }
}

// ViewModels of popped entries stay in the destination's store until it leaves the back stack.
@Composable
private fun AudioRoute(entry: AudioEntry, open: (AudioScreen) -> Unit, pick: (DownloadPicker) -> Unit) {
    val key = "downloads-${entry.id}"
    when (val screen = entry.screen) {
        AudioScreen.Recitations -> {
            val viewModel = appViewModel(key) { DownloadsRecitationsViewModel(it) }
            DownloadsListRoute(
                uiState = viewModel.uiState,
                description = stringResource(R.string.description_manage_recitations_downloads),
                downloadedAmount = R.plurals.downloaded_reciters_num,
                deleteDescription = stringResource(R.string.confirm_delete_description_recitations),
                editable = entry.editable,
                onItemClick = { open(AudioScreen.Reciters(it)) },
                onDownloadClick = { pick(DownloadPicker.Reciters(it)) },
                onDeleteConfirmed = viewModel::deleteRecitation,
            )
        }
        is AudioScreen.Reciters -> {
            val viewModel = appViewModel(key) { DownloadsRecitersViewModel(it, screen.recitationId) }
            DownloadsListRoute(
                uiState = viewModel.uiState,
                description = stringResource(R.string.description_manage_reciters_downloads),
                downloadedAmount = R.plurals.downloaded_amount_suras,
                deleteDescription = stringResource(R.string.confirm_delete_description_reciters),
                editable = entry.editable,
                onItemClick = { open(AudioScreen.Suras(screen.recitationId, it)) },
                onDownloadClick = { pick(DownloadPicker.Amount(screen.recitationId, it)) },
                onDeleteConfirmed = viewModel::deleteReciter,
            )
        }
        is AudioScreen.Suras -> {
            val viewModel = appViewModel(key) {
                DownloadsSurasViewModel(it, screen.recitationId, screen.reciterId)
            }
            SuraDownloadMessages(viewModel.events)
            DownloadsListRoute(
                uiState = viewModel.uiState,
                description = stringResource(R.string.description_manage_suras_downloads),
                downloadedAmount = null,
                deleteDescription = stringResource(R.string.confirm_delete_description_suras),
                editable = entry.editable,
                onItemClick = null,
                onDownloadClick = viewModel::downloadSura,
                onDeleteConfirmed = viewModel::deleteSura,
            )
        }
    }
}

@Composable
private fun SuraDownloadMessages(events: Flow<SuraDownloadEvent>) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(events, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            events.collect { event ->
                val message = when (event) {
                    SuraDownloadEvent.Started -> R.string.msg_quran_audio_download_started
                    SuraDownloadEvent.NoInternet -> R.string.no_internet
                }
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            }
        }
    }
}

private const val QURAN_IMAGES_KEY = "downloads-quran-images"

@Composable
private fun <Id : Any> DownloadsListRoute(
    uiState: StateFlow<DownloadsUiState<Id>>,
    description: String,
    @PluralsRes downloadedAmount: Int?,
    deleteDescription: String,
    editable: Boolean,
    onItemClick: ((Id) -> Unit)?,
    onDownloadClick: (Id) -> Unit,
    onDeleteConfirmed: (Id) -> Unit,
) {
    val state by uiState.collectAsStateWithLifecycle()
    var pendingDelete by rememberSaveable { mutableStateOf<Id?>(null) }
    DownloadsListScreen(
        state = state,
        description = description,
        downloadedAmount = downloadedAmount,
        editable = editable,
        onItemClick = onItemClick,
        onActionClick = { if (editable) pendingDelete = it else onDownloadClick(it) },
    )
    pendingDelete?.let { id ->
        DeleteConfirmationDialog(
            description = deleteDescription,
            onDismiss = { pendingDelete = null },
            onConfirm = {
                pendingDelete = null
                onDeleteConfirmed(id)
            },
        )
    }
}

@Composable
private fun QuranImagesRoute(viewModel: DownloadsQuranImagesViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(viewModel, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.events.collect { event ->
                val message = when (event) {
                    QuranImagesEvent.NoInternet -> R.string.no_internet
                    QuranImagesEvent.DownloadComplete -> R.string.download_complete
                    QuranImagesEvent.PagesMissing -> R.string.msg_quran_pages_missing
                }
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            }
        }
    }
    if (state.downloading) Box(Modifier.keepScreenOn())
    DownloadsQuranImagesScreen(
        state = state,
        onRecitationSelected = viewModel::onRecitationSelected,
        onDownloadClick = viewModel::startDownload,
    )
}
