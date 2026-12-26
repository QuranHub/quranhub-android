package app.quranhub.feature.onboarding

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.prefs.AppPreferencesManager
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class FirstTimeWizardViewModel(
    application: Application,
    savedState: SavedStateHandle,
) : AndroidViewModel(application) {

    sealed interface WizardEvent {
        data class AppLanguageChanged(val langCode: String) : WizardEvent
        data object WizardFinished : WizardEvent
    }

    data class WizardUiState(
        val appLangIndex: Int = -1,
        val translationLangIndex: Int = -1,
        val recitationIndex: Int = 0,
    )

    private val context: Application = application

    private val _uiState = MutableStateFlow(WizardUiState())
    val uiState: StateFlow<WizardUiState> = _uiState.asStateFlow()

    /**
     * The logical step the wizard is currently showing
     * (0: app language, 1: translation languages, 2: recitations).
     */
    private val _currentStep = savedState.getMutableStateFlow(KEY_STEP, FIRST_STEP)
    val currentStep: StateFlow<Int> = _currentStep.asStateFlow()

    /** The current options-list search query. */
    private val _searchQuery = savedState.getMutableStateFlow(KEY_QUERY, "")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _events = Channel<WizardEvent>(Channel.BUFFERED)
    val events: Flow<WizardEvent> = _events.receiveAsFlow()

    init {
        loadSelectedOptions()
    }

    private fun loadSelectedOptions() {
        _uiState.value = WizardUiState(
            appLangIndex = Constants.Language.CODES.indexOf(
                AppPreferencesManager.getAppLangSetting(context)
            ),
            translationLangIndex = Constants.Language.CODES.indexOf(
                AppPreferencesManager.getQuranTranslationLanguage(context)
            ),
            recitationIndex = AppPreferencesManager.getRecitationSetting(context),
        )
    }

    fun onStepSelected(step: Int) {
        if (_currentStep.value != step) {
            // Navigating to a different step resets the search.
            _searchQuery.value = ""
            _currentStep.value = step
        }
    }

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
    }

    fun onNextClicked() {
        if (_currentStep.value < LAST_STEP) {
            onStepSelected(_currentStep.value + 1)
        } else {
            finishWizard()
        }
    }

    fun onBackClicked() {
        if (_currentStep.value > FIRST_STEP) {
            onStepSelected(_currentStep.value - 1)
        }
    }

    /**
     * Navigate to main activity and mark wizard as done.
     */
    private fun finishWizard() {
        AppPreferencesManager.markFirstTimeWizardDone(context)
        viewModelScope.launch {
            _events.send(WizardEvent.WizardFinished)
        }
    }

    fun onAppLanguageSelected(itemIndex: Int) {
        val selectedLangCode = Constants.Language.CODES[itemIndex]
        // always mirror the UI selection, even when the language didn't change,
        // so the selection survives configuration changes
        _uiState.update { it.copy(appLangIndex = itemIndex) }
        val isChanged = selectedLangCode != AppPreferencesManager.getAppLangSetting(context)
        AppPreferencesManager.persistAppLangSetting(context, selectedLangCode)
        if (isChanged) {
            viewModelScope.launch {
                _events.send(WizardEvent.AppLanguageChanged(selectedLangCode))
            }
        }
    }

    fun onTranslationLanguageSelected(itemIndex: Int) {
        AppPreferencesManager.persistQuranTranslationLanguage(
            context, Constants.Language.CODES[itemIndex]
        )
        _uiState.update { it.copy(translationLangIndex = itemIndex) }
    }

    fun onRecitationSelected(itemIndex: Int) {
        AppPreferencesManager.persistRecitationSetting(context, itemIndex)
        _uiState.update { it.copy(recitationIndex = itemIndex) }
    }

    companion object {
        const val FIRST_STEP = 0 // app language step
        const val TRANSLATIONS_STEP = 1 // translation languages step
        const val LAST_STEP = 2 // recitations step
        private const val KEY_STEP = "step"
        private const val KEY_QUERY = "query"
    }
}
