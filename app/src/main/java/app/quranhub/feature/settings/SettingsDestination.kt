package app.quranhub.feature.settings

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.quranhub.BuildConfig
import app.quranhub.R
import app.quranhub.core.common.util.LocaleUtils.setAppLanguage
import app.quranhub.core.data.Constants
import app.quranhub.core.ui.dialogs.OptionsListDialog
import app.quranhub.core.ui.dialogs.QuranRecitersDialog
import app.quranhub.core.ui.theme.QuranhubColors
import app.quranhub.core.ui.util.appViewModel

private enum class SettingsPicker { AppLanguage, TranslationLanguage, Recitation, Reciter }

/** The settings screen; [onAppLanguageChanged] must restart the app in the new language. */
@Composable
fun SettingsDestination(onNavigateUp: () -> Unit, onAppLanguageChanged: () -> Unit) {
    val viewModel = appViewModel { SettingsViewModel(it) }
    val context = LocalContext.current
    var picker by rememberSaveable { mutableStateOf<SettingsPicker?>(null) }
    Column(Modifier.fillMaxSize().background(Color.White)) {
        SettingsTopBar(onNavigateUp)
        Column(Modifier.weight(1f).navigationBarsPadding()) {
            SettingsRoute(
                viewModel = viewModel,
                onAppLanguageChanged = { langCode ->
                    setAppLanguage(context, langCode)
                    onAppLanguageChanged()
                },
                onAppLanguageClick = { picker = SettingsPicker.AppLanguage },
                onTranslationLanguageClick = { picker = SettingsPicker.TranslationLanguage },
                onRecitationClick = { picker = SettingsPicker.Recitation },
                onReciterClick = { picker = SettingsPicker.Reciter },
                onAppVersionClick = {
                    Toast.makeText(context, "v" + BuildConfig.VERSION_NAME, Toast.LENGTH_SHORT).show()
                },
                onShareAppClick = {
                    val shareIntent = Intent(Intent.ACTION_SEND)
                        .setType("text/plain")
                        .putExtra(Intent.EXTRA_TEXT, "https://play.google.com/store/apps/details?id=app.quranhub")
                    context.startActivity(
                        Intent.createChooser(shareIntent, context.getString(R.string.share_app_title))
                    )
                },
            )
        }
    }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val close = { picker = null }
    when (picker) {
        SettingsPicker.AppLanguage -> OptionsListDialog(
            title = stringResource(R.string.app_lang_setting_dialog_title),
            options = Constants.Language.NAMES_STR_IDS.map { stringResource(it) },
            thumbnails = Constants.Language.FLAGS_DRAWABLE_IDS,
            selectedIndex = state.appLangIndex,
            onPick = {
                close()
                viewModel.onAppLanguageSelected(it)
            },
            onDismiss = close,
        )
        SettingsPicker.TranslationLanguage -> OptionsListDialog(
            title = stringResource(R.string.translation_lang_setting_dialog_title),
            options = Constants.Language.NAMES_STR_IDS.map { stringResource(it) },
            thumbnails = Constants.Language.FLAGS_DRAWABLE_IDS,
            selectedIndex = state.translationLangIndex,
            onPick = {
                close()
                viewModel.onTranslationLanguageSelected(it)
            },
            onDismiss = close,
        )
        SettingsPicker.Recitation -> OptionsListDialog(
            title = stringResource(R.string.recitation_setting_dialog_title),
            options = Constants.Recitation.NAMES_STR_IDS.map { stringResource(it) },
            selectedIndex = state.recitationIndex,
            onPick = {
                close()
                viewModel.onRecitationSelected(it)
            },
            onDismiss = close,
        )
        SettingsPicker.Reciter -> QuranRecitersDialog(
            recitationId = state.recitationIndex,
            selectedReciterId = state.reciterId,
            onReciterSelected = { _, reciter ->
                close()
                viewModel.onReciterSelected(reciter)
            },
            onDismiss = close,
        )
        null -> Unit
    }
}

/** The settings app bar: an up arrow and the screen title on the primary colour. */
@Composable
fun SettingsTopBar(onNavigateUp: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(QuranhubColors.Primary)
            .statusBarsPadding()
            .height(56.dp)
            .padding(start = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onNavigateUp) {
            Icon(
                painterResource(androidx.appcompat.R.drawable.abc_ic_ab_back_material),
                contentDescription = stringResource(androidx.appcompat.R.string.abc_action_bar_up_description),
                tint = Color.White,
            )
        }
        Text(
            text = stringResource(R.string.title_activity_settings),
            modifier = Modifier.weight(1f).padding(start = 20.dp),
            color = Color.White,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
