package app.quranhub.feature.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import app.quranhub.R
import app.quranhub.core.data.Constants
import app.quranhub.core.ui.dialogs.OptionsList
import app.quranhub.core.ui.theme.QuranhubColors
import app.quranhub.feature.onboarding.FirstTimeWizardViewModel.Companion.FIRST_STEP
import app.quranhub.feature.onboarding.FirstTimeWizardViewModel.Companion.LAST_STEP
import app.quranhub.feature.onboarding.FirstTimeWizardViewModel.Companion.TRANSLATIONS_STEP
import app.quranhub.feature.onboarding.FirstTimeWizardViewModel.WizardEvent
import app.quranhub.feature.onboarding.FirstTimeWizardViewModel.WizardUiState

private const val STEP_COUNT = 3

private val ControlHighlight = Color(0x33BDBDBD)
private val HintGrey = Color(0xFFB9C8C3)
private val StepHintColor = Color(0xFF49454F)
private val DisabledButton = Color(0xFFE4E4E4)
private val DropShadow = Color(0x40828282)

@Composable
fun FirstTimeWizardRoute(
    viewModel: FirstTimeWizardViewModel,
    onAppLanguageChanged: (langCode: String) -> Unit,
    onWizardFinished: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val step by viewModel.currentStep.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    var finishing by remember { mutableStateOf(false) }
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(viewModel, lifecycleOwner) {
        // STARTED only, so the restart never runs after onSaveInstanceState.
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.events.collect { event ->
                when (event) {
                    is WizardEvent.AppLanguageChanged -> onAppLanguageChanged(event.langCode)
                    WizardEvent.WizardFinished -> onWizardFinished()
                }
            }
        }
    }
    BackHandler(enabled = step != FIRST_STEP, onBack = viewModel::onBackClicked)
    FirstTimeWizardScreen(
        step = step,
        state = state,
        searchQuery = searchQuery,
        nextEnabled = !finishing,
        onStepSelected = viewModel::onStepSelected,
        onSearchQueryChange = viewModel::onSearchQueryChanged,
        onAppLanguageSelected = viewModel::onAppLanguageSelected,
        onTranslationLanguageSelected = viewModel::onTranslationLanguageSelected,
        onRecitationSelected = viewModel::onRecitationSelected,
        onBackClick = viewModel::onBackClicked,
        onNextClick = {
            if (step == LAST_STEP) finishing = true
            viewModel.onNextClicked()
        },
    )
}

@Composable
fun FirstTimeWizardScreen(
    step: Int,
    state: WizardUiState,
    searchQuery: String,
    nextEnabled: Boolean,
    onStepSelected: (Int) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onAppLanguageSelected: (Int) -> Unit,
    onTranslationLanguageSelected: (Int) -> Unit,
    onRecitationSelected: (Int) -> Unit,
    onBackClick: () -> Unit,
    onNextClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pagerState = rememberPagerState(initialPage = step) { STEP_COUNT }
    LaunchedEffect(step) {
        if (pagerState.settledPage != step) pagerState.animateScrollToPage(step)
    }
    val currentOnStepSelected by rememberUpdatedState(onStepSelected)
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect { currentOnStepSelected(it) }
    }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(step) { focusManager.clearFocus() }

    Column(modifier.fillMaxSize().background(Color.White)) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(QuranhubColors.Primary)
                .statusBarsPadding()
        ) {
            Box(Modifier.fillMaxWidth().height(64.dp), contentAlignment = Alignment.CenterStart) {
                Text(
                    text = stringResource(stepTitle(step)),
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = Color.White,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            SearchField(searchQuery, onSearchQueryChange)
        }
        StepProgress(step)
        Text(
            text = stringResource(stepHint(step)),
            modifier = Modifier.padding(start = 19.dp, top = 14.dp, end = 19.dp),
            color = StepHintColor,
            style = MaterialTheme.typography.bodyMedium,
        )
        Box(
            Modifier
                .weight(1f)
                .padding(top = 14.dp)
        ) {
            HorizontalPager(pagerState, Modifier.fillMaxSize()) { page ->
                when (page) {
                    FIRST_STEP -> StepOptions(
                        Constants.Language.NAMES_STR_IDS,
                        Constants.Language.FLAGS_DRAWABLE_IDS,
                        state.appLangIndex,
                        searchQuery,
                        onAppLanguageSelected,
                    )

                    TRANSLATIONS_STEP -> StepOptions(
                        Constants.Language.NAMES_STR_IDS,
                        Constants.Language.FLAGS_DRAWABLE_IDS,
                        state.translationLangIndex,
                        searchQuery,
                        onTranslationLanguageSelected,
                    )

                    else -> StepOptions(
                        Constants.Recitation.NAMES_STR_IDS,
                        null,
                        state.recitationIndex,
                        searchQuery,
                        onRecitationSelected,
                    )
                }
            }
            Spacer(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(5.dp)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, DropShadow)))
            )
        }
        Row(
            Modifier
                .fillMaxWidth()
                .background(Color.White)
                .navigationBarsPadding()
                .padding(horizontal = 10.dp, vertical = 10.dp)
        ) {
            WizardButton(stringResource(R.string.back), step != FIRST_STEP, onBackClick)
            WizardButton(
                stringResource(if (step == LAST_STEP) R.string.finish else R.string.next),
                nextEnabled,
                onNextClick,
            )
        }
    }
}

@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit) {
    val textStyle = MaterialTheme.typography.bodyMedium.copy(color = Color.Black)
    BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 14.dp, bottom = 7.dp),
        textStyle = textStyle,
        singleLine = true,
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
        cursorBrush = SolidColor(QuranhubColors.Accent),
        decorationBox = { innerTextField ->
            Row(
                Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(painterResource(R.drawable.advanced_search_grey_ic), contentDescription = null)
                Box(Modifier.padding(start = 16.dp).weight(1f)) {
                    if (query.isEmpty()) {
                        Text(stringResource(R.string.search), color = HintGrey, style = textStyle)
                    }
                    innerTextField()
                }
            }
        },
    )
}

@Composable
private fun StepProgress(step: Int) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 34.dp, top = 14.dp, end = 34.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (page in 0 until STEP_COUNT) {
            if (page > 0) {
                Spacer(
                    Modifier
                        .padding(horizontal = 10.dp)
                        .weight(1f)
                        .height(5.dp)
                        .background(if (page <= step) QuranhubColors.Primary else ControlHighlight)
                )
            }
            val done = page <= step
            Box(
                Modifier
                    .size(32.dp)
                    .background(if (done) QuranhubColors.Primary else ControlHighlight, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (done) Image(painterResource(R.drawable.check_gold_ic), contentDescription = null)
            }
        }
    }
}

@Composable
private fun StepOptions(
    namesStrIds: IntArray,
    thumbnails: IntArray?,
    selectedIndex: Int,
    searchQuery: String,
    onOptionClick: (Int) -> Unit,
) {
    val names = namesStrIds.map { stringResource(it) }
    val visible = matchingOptionIndices(names, searchQuery)
    OptionsList(
        options = visible.map { names[it] },
        thumbnails = thumbnails?.let { all -> IntArray(visible.size) { all[visible[it]] } },
        selectedIndex = visible.indexOf(selectedIndex),
        onOptionClick = { onOptionClick(visible[it]) },
        modifier = Modifier.fillMaxSize(),
        dividerAfterLast = true,
    )
}

@Composable
private fun RowScope.WizardButton(text: String, enabled: Boolean, onClick: () -> Unit) {
    Text(
        text = text,
        modifier = Modifier
            .weight(1f)
            .padding(horizontal = 9.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (enabled) QuranhubColors.Primary else DisabledButton)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 10.dp),
        color = Color.White,
        style = MaterialTheme.typography.labelLarge,
        textAlign = TextAlign.Center,
    )
}

/** Indices of [options] containing [query], ignoring case; all of them when [query] is empty. */
internal fun matchingOptionIndices(options: List<String>, query: String): List<Int> =
    options.indices.filter { options[it].contains(query, ignoreCase = true) }

private fun stepTitle(step: Int) = when (step) {
    FIRST_STEP -> R.string.first_wizard_title_app_language_step
    TRANSLATIONS_STEP -> R.string.first_wizard_title_translation_languages_step
    else -> R.string.first_wizard_title_recitations_step
}

private fun stepHint(step: Int) = when (step) {
    FIRST_STEP -> R.string.first_wizard_hint_app_langauge
    TRANSLATIONS_STEP -> R.string.first_wizard_hint_translation_languages
    else -> R.string.first_wizard_hint_recitations
}
