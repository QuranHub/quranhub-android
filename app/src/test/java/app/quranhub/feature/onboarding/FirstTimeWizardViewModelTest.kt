package app.quranhub.feature.onboarding

import android.content.Context
import app.cash.turbine.test
import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.prefs.AppPreferencesManager
import app.quranhub.feature.onboarding.FirstTimeWizardViewModel.WizardEvent
import app.quranhub.feature.onboarding.FirstTimeWizardViewModel.WizardUiState
import app.quranhub.testutil.InMemoryPreferencesApplication
import app.quranhub.testutil.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.util.Locale

@OptIn(ExperimentalCoroutinesApi::class)
class FirstTimeWizardViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(StandardTestDispatcher())

    private lateinit var originalLocale: Locale
    private val application = InMemoryPreferencesApplication()
    private val initializedWith = mutableListOf<Context>()

    private val english = Constants.Language.CODES.indexOf("en")
    private val arabic = Constants.Language.CODES.indexOf("ar")
    private val french = Constants.Language.CODES.indexOf("fr")

    @Before
    fun setUp() {
        originalLocale = Locale.getDefault()
        Locale.setDefault(Locale.ENGLISH)
    }

    @After
    fun tearDown() {
        Locale.setDefault(originalLocale)
    }

    private fun createViewModel() = FirstTimeWizardViewModel(application) { initializedWith += it }

    private suspend fun FirstTimeWizardViewModel.assertNoEvents(testScope: TestScope) {
        events.test {
            testScope.runCurrent()
            expectNoEvents()
        }
    }

    // region initial state

    @Test
    fun `the Mushaf database is initialised once with the application`() =
        runTest(mainDispatcherRule.dispatcher) {
            createViewModel()

            assertEquals(1, initializedWith.size)
            assertSame(application, initializedWith.single())
        }

    @Test
    fun `initial state reflects the defaults`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()

            assertEquals(
                WizardUiState(appLangIndex = english, translationLangIndex = english, recitationIndex = 0),
                viewModel.uiState.value
            )
        }

    @Test
    fun `initial state reflects the stored selections`() =
        runTest(mainDispatcherRule.dispatcher) {
            AppPreferencesManager.persistAppLangSetting(application, "fr")
            AppPreferencesManager.persistQuranTranslationLanguage(application, "ar")
            AppPreferencesManager.persistRecitationSetting(application, 1)

            val viewModel = createViewModel()

            assertEquals(
                WizardUiState(appLangIndex = french, translationLangIndex = arabic, recitationIndex = 1),
                viewModel.uiState.value
            )
        }

    @Test
    fun `the translation language starts as the app language when none is stored`() =
        runTest(mainDispatcherRule.dispatcher) {
            AppPreferencesManager.persistAppLangSetting(application, "fr")

            val viewModel = createViewModel()

            assertEquals(french, viewModel.uiState.value.translationLangIndex)
        }

    @Test
    fun `an unsupported stored app language gives index -1`() =
        runTest(mainDispatcherRule.dispatcher) {
            AppPreferencesManager.persistAppLangSetting(application, "xx")

            val viewModel = createViewModel()

            assertEquals(-1, viewModel.uiState.value.appLangIndex)
        }

    @Test
    fun `the wizard starts on the first step with an empty search`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()

            assertEquals(FirstTimeWizardViewModel.FIRST_STEP, viewModel.currentStep.value)
            assertEquals("", viewModel.searchQuery.value)
        }

    // endregion

    // region app language

    @Test
    fun `choosing another app language persists it and emits AppLanguageChanged`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()

            viewModel.events.test {
                viewModel.onAppLanguageSelected(arabic)
                runCurrent()

                assertEquals(WizardEvent.AppLanguageChanged("ar"), awaitItem())
                expectNoEvents()
            }
            assertEquals("ar", AppPreferencesManager.getAppLangSetting(application))
            assertEquals(arabic, viewModel.uiState.value.appLangIndex)
        }

    @Test
    fun `choosing another app language clears the selected translation book`() =
        runTest(mainDispatcherRule.dispatcher) {
            AppPreferencesManager.persistQuranTranslationBook(application, "book-1")
            val viewModel = createViewModel()

            viewModel.onAppLanguageSelected(arabic)

            assertEquals(null, AppPreferencesManager.getQuranTranslationBook(application))
        }

    @Test
    fun `choosing the already stored app language only mirrors the selection`() =
        runTest(mainDispatcherRule.dispatcher) {
            AppPreferencesManager.persistAppLangSetting(application, "fr")
            AppPreferencesManager.persistQuranTranslationBook(application, "book-1")
            val viewModel = createViewModel()

            viewModel.onAppLanguageSelected(french)

            assertEquals(french, viewModel.uiState.value.appLangIndex)
            assertEquals("book-1", AppPreferencesManager.getQuranTranslationBook(application))
            viewModel.assertNoEvents(this)
        }

    @Test
    fun `the UI index is mirrored even when the language did not change`() =
        runTest(mainDispatcherRule.dispatcher) {
            AppPreferencesManager.persistAppLangSetting(application, "fr")
            val viewModel = createViewModel()
            viewModel.onAppLanguageSelected(arabic)

            viewModel.onAppLanguageSelected(arabic)

            assertEquals(arabic, viewModel.uiState.value.appLangIndex)
        }

    @Test
    fun `selecting another language leaves the other selections untouched`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()
            viewModel.onRecitationSelected(1)

            viewModel.onAppLanguageSelected(french)

            assertEquals(1, viewModel.uiState.value.recitationIndex)
            assertEquals(english, viewModel.uiState.value.translationLangIndex)
        }

    @Test
    fun `KNOWN ISSUE choosing the language that is only the system default does not persist it`() =
        runTest(mainDispatcherRule.dispatcher) {
            // With no stored language getAppLangSetting() already returns the system language (English),
            // so selecting English looks like "no change": nothing is stored, and a later system
            // language change flips the app language although the user chose English explicitly.
            val viewModel = createViewModel()

            viewModel.onAppLanguageSelected(english)
            Locale.setDefault(Locale.forLanguageTag("ar"))

            assertEquals("ar", AppPreferencesManager.getAppLangSetting(application))
            viewModel.assertNoEvents(this)
        }

    // endregion

    // region translation language and recitation

    @Test
    fun `choosing a translation language persists it and updates the state`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()

            viewModel.onTranslationLanguageSelected(french)

            assertEquals("fr", AppPreferencesManager.getQuranTranslationLanguage(application))
            assertEquals(french, viewModel.uiState.value.translationLangIndex)
        }

    @Test
    fun `choosing a translation language clears the selected translation book`() =
        runTest(mainDispatcherRule.dispatcher) {
            AppPreferencesManager.persistQuranTranslationBook(application, "book-1")
            val viewModel = createViewModel()

            viewModel.onTranslationLanguageSelected(french)

            assertEquals(null, AppPreferencesManager.getQuranTranslationBook(application))
        }

    @Test
    fun `choosing a translation language does not change the app language`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()

            viewModel.onTranslationLanguageSelected(french)

            assertEquals(english, viewModel.uiState.value.appLangIndex)
            assertEquals("en", AppPreferencesManager.getAppLangSetting(application))
            viewModel.assertNoEvents(this)
        }

    @Test
    fun `choosing a recitation persists it and updates the state`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()

            viewModel.onRecitationSelected(1)

            assertEquals(1, AppPreferencesManager.getRecitationSetting(application))
            assertEquals(1, viewModel.uiState.value.recitationIndex)
        }

    @Test
    fun `choosing another recitation resets the stored reciter`() =
        runTest(mainDispatcherRule.dispatcher) {
            AppPreferencesManager.persistReciterSheikhSetting(application, "sheikh-1")
            val viewModel = createViewModel()

            viewModel.onRecitationSelected(1)

            assertEquals(null, AppPreferencesManager.getReciterSheikhSetting(application))
        }

    // endregion

    // region navigation

    @Test
    fun `next moves through the steps in order`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()

            viewModel.onNextClicked()
            assertEquals(FirstTimeWizardViewModel.TRANSLATIONS_STEP, viewModel.currentStep.value)

            viewModel.onNextClicked()
            assertEquals(FirstTimeWizardViewModel.LAST_STEP, viewModel.currentStep.value)
        }

    @Test
    fun `step constants are consecutive from zero`() {
        assertEquals(0, FirstTimeWizardViewModel.FIRST_STEP)
        assertEquals(1, FirstTimeWizardViewModel.TRANSLATIONS_STEP)
        assertEquals(2, FirstTimeWizardViewModel.LAST_STEP)
    }

    @Test
    fun `back on the first step does nothing`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()

            viewModel.onBackClicked()

            assertEquals(FirstTimeWizardViewModel.FIRST_STEP, viewModel.currentStep.value)
        }

    @Test
    fun `back returns to the previous step`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()
            viewModel.onStepSelected(FirstTimeWizardViewModel.LAST_STEP)

            viewModel.onBackClicked()

            assertEquals(FirstTimeWizardViewModel.TRANSLATIONS_STEP, viewModel.currentStep.value)
        }

    @Test
    fun `next before the last step does not finish the wizard`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()

            viewModel.onNextClicked()

            assertFalse(AppPreferencesManager.isFirstTimeWizardDone(application))
            viewModel.assertNoEvents(this)
        }

    @Test
    fun `next on the last step marks the wizard done and emits WizardFinished`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()
            viewModel.onStepSelected(FirstTimeWizardViewModel.LAST_STEP)

            viewModel.events.test {
                viewModel.onNextClicked()
                runCurrent()

                assertEquals(WizardEvent.WizardFinished, awaitItem())
                expectNoEvents()
            }
            assertTrue(AppPreferencesManager.isFirstTimeWizardDone(application))
        }

    @Test
    fun `finishing stays on the last step`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()
            viewModel.onStepSelected(FirstTimeWizardViewModel.LAST_STEP)

            viewModel.onNextClicked()

            assertEquals(FirstTimeWizardViewModel.LAST_STEP, viewModel.currentStep.value)
        }

    @Test
    fun `selecting a different step clears the search query`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()
            viewModel.onSearchQueryChanged("fre")

            viewModel.onStepSelected(FirstTimeWizardViewModel.TRANSLATIONS_STEP)

            assertEquals("", viewModel.searchQuery.value)
        }

    @Test
    fun `selecting the current step keeps the search query`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()
            viewModel.onSearchQueryChanged("fre")

            viewModel.onStepSelected(FirstTimeWizardViewModel.FIRST_STEP)

            assertEquals("fre", viewModel.searchQuery.value)
        }

    @Test
    fun `next and back clear the search query`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()
            viewModel.onSearchQueryChanged("ar")
            viewModel.onNextClicked()
            assertEquals("", viewModel.searchQuery.value)

            viewModel.onSearchQueryChanged("ur")
            viewModel.onBackClicked()

            assertEquals("", viewModel.searchQuery.value)
        }

    @Test
    fun `the search query is stored as typed`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()

            viewModel.onSearchQueryChanged("Spa")

            assertEquals("Spa", viewModel.searchQuery.value)
        }

    // endregion
}
