package app.quranhub.feature.downloads

import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.quranhub.R
import app.quranhub.core.common.base.BaseActivity
import app.quranhub.core.common.flowholder.DownloadFinishedHolder
import app.quranhub.core.data.model.ReciterModel
import app.quranhub.core.ui.dialogs.AudioDownloadAmountDialogFragment
import app.quranhub.core.ui.dialogs.AudioDownloadAmountDialogFragment.AudioDownloadListener
import app.quranhub.core.ui.dialogs.DeleteConfirmationDialog
import app.quranhub.core.ui.dialogs.QuranRecitersDialogFragment
import app.quranhub.core.ui.dialogs.QuranRecitersDialogFragment.ReciterSelectionListener
import app.quranhub.core.ui.theme.QuranhubTheme
import app.quranhub.feature.downloads.DownloadsNavState.Companion.TAB_QURAN_IMAGES
import app.quranhub.feature.downloads.viewmodel.BaseDownloadsViewModel
import app.quranhub.feature.downloads.viewmodel.BaseDownloadsViewModel.DownloadsEvent
import app.quranhub.feature.downloads.viewmodel.DownloadsQuranImagesViewModel
import app.quranhub.feature.downloads.viewmodel.DownloadsQuranImagesViewModel.QuranImagesEvent
import app.quranhub.feature.downloads.viewmodel.DownloadsRecitationsViewModel
import app.quranhub.feature.downloads.viewmodel.DownloadsRecitersViewModel
import app.quranhub.feature.downloads.viewmodel.DownloadsSurasViewModel
import kotlinx.coroutines.launch

class DownloadsManagerActivity : BaseActivity(), ReciterSelectionListener, AudioDownloadListener {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            QuranhubTheme {
                var nav by rememberSaveable { mutableStateOf(DownloadsNavState()) }
                BackHandler(enabled = nav.canGoBack) { nav = nav.back() }
                DownloadsManagerScreen(
                    selectedTab = nav.tab,
                    editable = nav.editable,
                    onTabSelected = { nav = nav.selectTab(it) },
                    onEditClick = { nav = nav.toggleEdit() },
                    onNavigateUp = { onSupportNavigateUp() },
                ) {
                    if (nav.tab == TAB_QURAN_IMAGES) {
                        QuranImagesRoute(
                            remember {
                                viewModel(QURAN_IMAGES_KEY) {
                                    DownloadsQuranImagesViewModel(application)
                                }
                            }
                        )
                    } else {
                        val entry = nav.currentAudio
                        key(entry.id) { AudioRoute(entry) { nav = nav.open(it) } }
                    }
                }
            }
        }
    }

    @Composable
    private fun AudioRoute(entry: AudioEntry, open: (AudioScreen) -> Unit) {
        // ViewModels of popped entries stay in the activity store until it finishes.
        val key = "downloads-${entry.id}"
        when (val screen = entry.screen) {
            AudioScreen.Recitations -> {
                val viewModel = remember { viewModel(key) { DownloadsRecitationsViewModel(application) } }
                DownloadsListRoute(
                    viewModel = viewModel,
                    description = stringResource(R.string.description_manage_recitations_downloads),
                    deleteDescription = stringResource(R.string.confirm_delete_description_recitations),
                    editable = entry.editable,
                    onItemClick = { open(AudioScreen.Reciters(it)) },
                    onDownloadClick = ::openRecitersDialog,
                    onDeleteConfirmed = viewModel::deleteRecitation,
                )
            }
            is AudioScreen.Reciters -> {
                val viewModel = remember {
                    viewModel(key) { DownloadsRecitersViewModel(application, screen.recitationId) }
                }
                DownloadsListRoute(
                    viewModel = viewModel,
                    description = stringResource(R.string.description_manage_reciters_downloads),
                    deleteDescription = stringResource(R.string.confirm_delete_description_reciters),
                    editable = entry.editable,
                    onItemClick = {
                        open(AudioScreen.Suras(screen.recitationId, viewModel.reciterAt(it).id))
                    },
                    onDownloadClick = viewModel::onDownloadItem,
                    onDeleteConfirmed = viewModel::deleteReciter,
                    onEvent = { event ->
                        if (event is DownloadsEvent.OpenAudioDownloadAmountDialog) {
                            openAudioDownloadAmountDialog(event.recitationId, event.reciterId)
                        }
                    },
                )
            }
            is AudioScreen.Suras -> {
                val viewModel = remember {
                    viewModel(key) {
                        DownloadsSurasViewModel(application, screen.recitationId, screen.reciterId)
                    }
                }
                DownloadsListRoute(
                    viewModel = viewModel,
                    description = stringResource(R.string.description_manage_suras_downloads),
                    deleteDescription = stringResource(R.string.confirm_delete_description_suras),
                    editable = entry.editable,
                    onItemClick = {},
                    onDownloadClick = viewModel::downloadSura,
                    onDeleteConfirmed = viewModel::deleteSura,
                    onEvent = { event ->
                        if (event is DownloadsEvent.DownloadStarted) {
                            Toast.makeText(
                                this, R.string.msg_quran_audio_download_started, Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                )
            }
        }
    }

    private inline fun <reified VM : ViewModel> viewModel(key: String, noinline create: () -> VM): VM =
        ViewModelProvider(this, viewModelFactory { initializer { create() } })[key, VM::class.java]

    private fun openRecitersDialog(recitationId: Int) {
        QuranRecitersDialogFragment.newInstance(recitationId)
            .show(supportFragmentManager, "QuranRecitersDialogFragment")
    }

    private fun openAudioDownloadAmountDialog(recitationId: Int, reciterId: String) {
        AudioDownloadAmountDialogFragment.newInstance(recitationId, reciterId)
            .show(supportFragmentManager, "AudioDownloadAmountDialogFragment")
    }

    override fun onReciterSelected(recitationId: Int, reciterModel: ReciterModel) {
        openAudioDownloadAmountDialog(recitationId, reciterModel.id)
    }

    override fun onClickDownload() {}

    private companion object {
        const val QURAN_IMAGES_KEY = "downloads-quran-images"
    }
}

@Composable
private fun DownloadsListRoute(
    viewModel: BaseDownloadsViewModel,
    description: String,
    deleteDescription: String,
    editable: Boolean,
    onItemClick: (position: Int) -> Unit,
    onDownloadClick: (position: Int) -> Unit,
    onDeleteConfirmed: (position: Int) -> Unit,
    onEvent: (DownloadsEvent) -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var pendingDelete by rememberSaveable { mutableStateOf<Int?>(null) }
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnEvent by rememberUpdatedState(onEvent)
    LaunchedEffect(viewModel, lifecycleOwner) {
        // STARTED only, so dialogs are never shown after onSaveInstanceState.
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            launch { viewModel.events.collect { currentOnEvent(it) } }
            launch { DownloadFinishedHolder.finished.collect { viewModel.refresh() } }
        }
    }
    DownloadsListScreen(
        state = state,
        description = description,
        editable = editable,
        onItemClick = onItemClick,
        onActionClick = { if (editable) pendingDelete = it else onDownloadClick(it) },
    )
    pendingDelete?.let { position ->
        DeleteConfirmationDialog(
            description = deleteDescription,
            onDismiss = { pendingDelete = null },
            onConfirm = {
                pendingDelete = null
                onDeleteConfirmed(position)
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
                }
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            }
        }
    }
    if (state.downloading) KeepScreenOn()
    DownloadsQuranImagesScreen(
        state = state,
        onRecitationSelected = viewModel::onRecitationSelected,
        onDownloadClick = viewModel::startDownload,
    )
}

@Composable
private fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}
