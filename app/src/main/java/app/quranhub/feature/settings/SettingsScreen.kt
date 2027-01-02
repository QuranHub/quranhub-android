package app.quranhub.feature.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import app.quranhub.R
import app.quranhub.core.ui.theme.QuranhubColors
import app.quranhub.feature.settings.SettingsViewModel.SettingsEvent
import app.quranhub.feature.settings.SettingsViewModel.SettingsUiState

@Composable
fun SettingsRoute(
    viewModel: SettingsViewModel,
    onAppLanguageChanged: (langCode: String) -> Unit,
    onAppLanguageClick: () -> Unit,
    onTranslationLanguageClick: () -> Unit,
    onRecitationClick: () -> Unit,
    onReciterClick: () -> Unit,
    onAppVersionClick: () -> Unit,
    onShareAppClick: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(viewModel, lifecycleOwner) {
        // STARTED only, so the restart never runs after onSaveInstanceState.
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.events.collect { event ->
                when (event) {
                    is SettingsEvent.AppLanguageChanged -> onAppLanguageChanged(event.langCode)
                }
            }
        }
    }
    SettingsScreen(
        state = state,
        onAppLanguageClick = onAppLanguageClick,
        onTranslationLanguageClick = onTranslationLanguageClick,
        onScreenReadingBacklightChange = viewModel::onScreenReadingBacklightChanged,
        onLastReadPageChange = viewModel::onLastReadPageChanged,
        onRecitationClick = onRecitationClick,
        onReciterClick = onReciterClick,
        onAppVersionClick = onAppVersionClick,
        onShareAppClick = onShareAppClick,
        onShareUsageStatisticsChange = viewModel::onShareUsageStatisticsChanged,
    )
}

@Composable
fun SettingsScreen(
    state: SettingsUiState,
    onAppLanguageClick: () -> Unit,
    onTranslationLanguageClick: () -> Unit,
    onScreenReadingBacklightChange: (Boolean) -> Unit,
    onLastReadPageChange: (Boolean) -> Unit,
    onRecitationClick: () -> Unit,
    onReciterClick: () -> Unit,
    onAppVersionClick: () -> Unit,
    onShareAppClick: () -> Unit,
    onShareUsageStatisticsChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxSize()
            .background(Color.White)
            .verticalScroll(rememberScrollState())
            .padding(top = 4.dp)
    ) {
        SettingsCategory(stringResource(R.string.settings_category_language)) {
            SettingItem(
                stringResource(R.string.setting_app_lang), state.appLangName, onAppLanguageClick
            )
            SettingDivider()
            SettingItem(
                stringResource(R.string.setting_quran_translation_lang),
                state.translationLangName,
                onTranslationLanguageClick,
            )
        }
        SettingsCategory(stringResource(R.string.settings_category_recitation)) {
            SettingSwitch(
                stringResource(R.string.setting_screen_reading_backlight),
                state.screenReadingBacklight,
                onScreenReadingBacklightChange,
            )
            SettingDivider()
            SettingSwitch(
                stringResource(R.string.setting_last_read_page),
                state.lastReadPage,
                onLastReadPageChange,
            )
            SettingDivider()
            SettingItem(
                stringResource(R.string.setting_quran_recitation),
                state.recitationName,
                onRecitationClick,
            )
        }
        SettingsCategory(stringResource(R.string.settings_category_sound)) {
            SettingItem(
                stringResource(R.string.setting_quran_reader), state.reciterName, onReciterClick
            )
        }
        SettingsCategory(stringResource(R.string.settings_category_aboutapp)) {
            SettingItem(
                stringResource(R.string.setting_about_app_version), null, onAppVersionClick
            )
            SettingDivider()
            SettingItem(stringResource(R.string.setting_share_app), null, onShareAppClick)
            SettingDivider()
            SettingSwitch(
                stringResource(R.string.setting_share_usage_statistics),
                state.shareUsageStatistics,
                onShareUsageStatisticsChange,
                description = stringResource(R.string.setting_share_usage_statistics_description),
            )
        }
    }
}

@Composable
private fun SettingsCategory(title: String, content: @Composable ColumnScope.() -> Unit) {
    Text(
        text = title,
        modifier = Modifier
            .fillMaxWidth()
            .background(QuranhubColors.LightGrey)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        color = QuranhubColors.Primary,
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
    )
    Column(content = content)
}

@Composable
private fun SettingDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 12.dp),
        thickness = Dp.Hairline,
        color = QuranhubColors.DarkGrey,
    )
}

@Composable
private fun SettingItem(name: String, currentValue: String?, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SettingName(name, Modifier.weight(1f))
        Text(
            text = currentValue.orEmpty(),
            modifier = Modifier.padding(end = 14.dp),
            color = QuranhubColors.PrimaryLight,
            fontSize = 14.sp,
        )
        val arrow = if (LocalLayoutDirection.current == LayoutDirection.Rtl) {
            R.drawable.arrow_backward_gray_ic
        } else {
            R.drawable.arrow_forward_gray_ic
        }
        Image(
            painter = painterResource(arrow),
            contentDescription = null,
            modifier = Modifier.padding(end = 19.dp),
        )
    }
}

@Composable
private fun SettingSwitch(
    name: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    description: String? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            SettingName(name, Modifier)
            if (description != null) {
                Text(
                    text = description,
                    modifier = Modifier.padding(horizontal = 19.dp),
                    color = QuranhubColors.PrimaryLight,
                    fontSize = 12.sp,
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            modifier = Modifier.padding(end = 19.dp),
            colors = SwitchDefaults.colors(
                checkedTrackColor = QuranhubColors.Accent,
                uncheckedThumbColor = QuranhubColors.DarkGrey,
                uncheckedTrackColor = Color.White,
                uncheckedBorderColor = QuranhubColors.DarkGrey,
            ),
        )
    }
}

@Composable
private fun SettingName(name: String, modifier: Modifier) {
    Text(
        text = name,
        modifier = modifier.padding(start = 19.dp, end = 19.dp),
        color = QuranhubColors.Primary,
        fontSize = 14.sp,
    )
}
