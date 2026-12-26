package app.quranhub.feature.mushaf.tafsir

import android.app.Application
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.quranhub.R
import app.quranhub.core.data.local.entity.TranslationBook
import app.quranhub.core.data.util.NetworkUtil
import app.quranhub.core.ui.dialogs.DialogFrame
import app.quranhub.core.ui.dialogs.ScreenFractionDialog
import app.quranhub.core.ui.dialogs.StandardDialogSize
import app.quranhub.core.ui.theme.QuranhubColors
import app.quranhub.feature.mushaf.common.SecondaryText
import app.quranhub.feature.mushaf.common.TitledSearchToolbar
import app.quranhub.feature.mushaf.common.listText
import app.quranhub.feature.mushaf.tafsir.TranslationsViewModel.TranslationsEvent
import app.quranhub.feature.mushaf.tafsir.TranslationsViewModel.TranslationsUiState
import java.util.UUID

private val ListDivider = Color(0xFFE0E0E0)

@Composable
fun TranslationsLibraryRoute(
    viewModel: TranslationsViewModel,
    onMenuClick: () -> Unit,
    onTranslationSelected: (TranslationBook) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    TranslationsEvents(viewModel, onTranslationSelected)
    TranslationsLibraryScreen(
        state,
        onMenuClick,
        viewModel::onQueryChange,
        viewModel::onTranslationClick,
        viewModel::onActionClick,
    )
}

@Composable
fun TranslationsLibraryScreen(
    state: TranslationsUiState,
    onMenuClick: () -> Unit,
    onQueryChange: (String) -> Unit,
    onTranslationClick: (TranslationBook) -> Unit,
    onActionClick: (TranslationBook) -> Unit,
) {
    Column(Modifier.fillMaxSize().background(Color.White)) {
        TitledSearchToolbar(stringResource(R.string.library_menu), state.query, onMenuClick, onQueryChange)
        TranslationsList(
            state,
            onTranslationClick,
            onActionClick,
            Modifier.weight(1f),
            WindowInsets.navigationBars.asPaddingValues(),
        )
    }
}

/** Lists [languageCode]'s translation books; [onTranslationSelected] fires on a downloaded one, then the dialog should close. */
@Composable
fun TranslationsDialog(
    languageCode: String?,
    onTranslationSelected: (TranslationBook) -> Unit,
    onDismiss: () -> Unit,
) {
    val application = LocalContext.current.applicationContext as Application
    // Keyed per opening: each opening starts fresh, and rotation keeps it.
    val opening = rememberSaveable { UUID.randomUUID().toString() }
    val viewModel = viewModel(key = "TranslationsDialog:$opening") {
        TranslationsViewModel(application, languageCode, createSavedStateHandle())
    }
    ScreenFractionDialog(onDismiss, StandardDialogSize) {
        TranslationsDialogRoute(viewModel, onTranslationSelected)
    }
}

@Composable
private fun TranslationsDialogRoute(viewModel: TranslationsViewModel, onTranslationSelected: (TranslationBook) -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    TranslationsEvents(viewModel, onTranslationSelected)
    TranslationsDialogContent(state, viewModel::onTranslationClick, viewModel::onActionClick)
}

@Composable
fun TranslationsDialogContent(
    state: TranslationsUiState,
    onTranslationClick: (TranslationBook) -> Unit,
    onActionClick: (TranslationBook) -> Unit,
) {
    DialogFrame(stringResource(R.string.translations_dialog_title)) {
        Spacer(Modifier.height(2.dp))
        TranslationsList(state, onTranslationClick, onActionClick, Modifier.weight(1f))
    }
}

@Composable
private fun TranslationsEvents(viewModel: TranslationsViewModel, onTranslationSelected: (TranslationBook) -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(viewModel, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.events.collect { event ->
                when (event) {
                    TranslationsEvent.FetchFailed -> Toast.makeText(
                        context, R.string.error_translations_web_service, Toast.LENGTH_LONG
                    ).show()
                    TranslationsEvent.NoInternet -> Toast.makeText(
                        context, R.string.no_internet, Toast.LENGTH_LONG
                    ).show()
                    TranslationsEvent.DownloadFailed -> Toast.makeText(
                        context, R.string.error_download_translation, Toast.LENGTH_SHORT
                    ).show()
                    is TranslationsEvent.Selected -> onTranslationSelected(event.book)
                }
            }
        }
    }
}

@Composable
fun TranslationsList(
    state: TranslationsUiState,
    onTranslationClick: (TranslationBook) -> Unit,
    onActionClick: (TranslationBook) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    Box(modifier.fillMaxWidth()) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPadding) {
            items(state.visibleTranslations, key = { it.id }) { translation ->
                TranslationRow(
                    translation,
                    isSelected = state.isSelected(translation),
                    onClick = { onTranslationClick(translation) },
                    onActionClick = { onActionClick(translation) },
                )
                HorizontalDivider(thickness = 1.dp, color = ListDivider)
            }
        }
        if (state.loading) {
            CircularProgressIndicator(
                Modifier.align(BiasAlignment(0f, 0.2f)).size(48.dp),
                color = QuranhubColors.Accent,
            )
        }
    }
}

@Composable
private fun TranslationRow(
    translation: TranslationBook,
    isSelected: Boolean,
    onClick: () -> Unit,
    onActionClick: () -> Unit,
) {
    Box(Modifier.fillMaxWidth().selectable(isSelected, onClick = onClick)) {
        Column(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(start = 14.dp, top = 7.dp, end = 60.dp, bottom = 2.dp)) {
                Text(translation.name, style = listText(14.sp, Color.Black))
                Text(translation.author, Modifier.padding(top = 2.dp), style = listText(14.sp, SecondaryText))
            }
            Box(Modifier.fillMaxWidth().heightIn(min = 16.dp).padding(horizontal = 14.dp), Alignment.Center) {
                when (translation.downloadStatus) {
                    NetworkUtil.STATUS_DOWNLOADING -> DownloadLevel(translation.downloadLevelPercentage)
                    NetworkUtil.STATUS_WAITING -> Text(
                        stringResource(R.string.download_notification_waiting),
                        Modifier.fillMaxWidth().padding(end = 46.dp, bottom = 4.dp),
                        style = listText(12.sp, SecondaryText),
                    )
                }
            }
        }
        Box(
            Modifier.align(Alignment.CenterEnd).padding(top = 7.dp, end = 14.dp, bottom = 8.dp).size(32.dp),
            Alignment.Center,
        ) {
            RowAction(translation, isSelected, onActionClick)
        }
    }
}

@Composable
private fun BoxScope.RowAction(translation: TranslationBook, isSelected: Boolean, onClick: () -> Unit) {
    when (translation.downloadStatus) {
        NetworkUtil.STATUS_DOWNLOADED ->
            if (isSelected) Image(painterResource(R.drawable.check_gold_ic), null)
        NetworkUtil.STATUS_DOWNLOADING, NetworkUtil.STATUS_WAITING -> {
            if (translation.downloadStatus == NetworkUtil.STATUS_DOWNLOADING) {
                CircularProgressIndicator(Modifier.matchParentSize(), color = QuranhubColors.Accent)
            }
            ActionIcon(R.drawable.ic_close, "${stringResource(R.string.cancel)} ${translation.name}", onClick)
        }
        else -> ActionIcon(R.drawable.ic_download, "${stringResource(R.string.download)} ${translation.name}", onClick)
    }
}

@Composable
private fun BoxScope.ActionIcon(icon: Int, contentDescription: String, onClick: () -> Unit) {
    Image(
        painterResource(icon),
        contentDescription,
        Modifier.matchParentSize().clickable(
            interactionSource = null,
            indication = ripple(bounded = false),
            role = Role.Button,
            onClick = onClick,
        ),
    )
}

/** A negative level means the size is unknown yet. */
@Composable
private fun DownloadLevel(percent: Int) {
    val modifier = Modifier.fillMaxWidth()
    if (percent < 0) {
        LinearProgressIndicator(modifier, color = QuranhubColors.Accent, trackColor = QuranhubColors.PrimaryLight)
    } else {
        LinearProgressIndicator(
            progress = { percent / 100f },
            modifier = modifier,
            color = QuranhubColors.Accent,
            trackColor = QuranhubColors.PrimaryLight,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
    }
}
