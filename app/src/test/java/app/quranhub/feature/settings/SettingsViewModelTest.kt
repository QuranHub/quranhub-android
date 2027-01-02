package app.quranhub.feature.settings

import android.app.Application
import app.cash.turbine.test
import app.quranhub.R
import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.prefs.AppPreferencesManager
import app.quranhub.core.data.model.ReciterModel
import app.quranhub.feature.settings.SettingsViewModel.SettingsEvent
import app.quranhub.testutil.InMemoryPreferencesApplication
import app.quranhub.testutil.MainDispatcherRule
import app.quranhub.testutil.fakeApplication
import io.mockk.every
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.util.Locale
import kotlin.coroutines.CoroutineContext

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(StandardTestDispatcher())

    private lateinit var originalLocale: Locale

    /** Backs the app's SharedPreferences with in-memory stores so `AppPreferencesManager` works. */
    private val preferences = InMemoryPreferencesApplication()
    private val application: Application = fakeApplication(
        strings = mapOf(
            R.string.english_language to "English",
            R.string.arabic_language to "Arabic",
            R.string.french_language to "French",
            R.string.hafs_recitation to "Hafs",
            R.string.warsh_recitation to "Warsh"
        )
    ).also { app ->
        every { app.getSharedPreferences(any(), any()) } answers {
            preferences.getSharedPreferences(firstArg(), secondArg())
        }
    }

    private val reciterNames = mutableMapOf<String, String>()
    private val lookedUpIds = mutableListOf<String>()
    private var lookupFailure: Exception? = null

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

    private fun TestScope.createViewModel(
        ioDispatcher: CoroutineDispatcher = mainDispatcherRule.dispatcher
    ): SettingsViewModel {
        val viewModel = SettingsViewModel(application, ioDispatcher) { id ->
            lookedUpIds += id
            lookupFailure?.let { throw it }
            reciterNames[id]
        }
        runCurrent()
        return viewModel
    }

    private fun reciter(id: String, names: Map<String, String>) = ReciterModel(id = id, name = names)

    private suspend fun SettingsViewModel.assertNoEvents(testScope: TestScope) {
        events.test {
            // events are sent from viewModelScope.launch, which only runs once the scheduler advances
            testScope.runCurrent()
            expectNoEvents()
        }
    }

    // region loading

    @Test
    fun `state is the empty default until the settings are loaded`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = SettingsViewModel(application, mainDispatcherRule.dispatcher) { null }

            assertEquals(SettingsViewModel.SettingsUiState(), viewModel.uiState.value)
        }

    @Test
    fun `loaded state reflects the default settings`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()

            assertEquals(
                SettingsViewModel.SettingsUiState(
                    appLangIndex = english,
                    appLangName = "English",
                    translationLangIndex = english,
                    translationLangName = "English",
                    screenReadingBacklight = true,
                    lastReadPage = true,
                    recitationIndex = 0,
                    recitationName = "Hafs",
                    reciterId = null,
                    reciterName = null,
                    shareUsageStatistics = true,
                ),
                viewModel.uiState.value
            )
        }

    @Test
    fun `loaded state reflects the stored settings`() =
        runTest(mainDispatcherRule.dispatcher) {
            AppPreferencesManager.persistAppLangSetting(application, "fr")
            AppPreferencesManager.persistQuranTranslationLanguage(application, "ar")
            AppPreferencesManager.persistScreenReadingBacklightSetting(application, false)
            AppPreferencesManager.persistLastReadPageSetting(application, false)
            AppPreferencesManager.persistRecitationSetting(application, 1)
            AppPreferencesManager.persistShareUsageStatisticsSetting(application, false)

            val state = createViewModel().uiState.value

            assertEquals(french, state.appLangIndex)
            assertEquals("French", state.appLangName)
            assertEquals(arabic, state.translationLangIndex)
            assertEquals("Arabic", state.translationLangName)
            assertFalse(state.screenReadingBacklight)
            assertFalse(state.lastReadPage)
            assertFalse(state.shareUsageStatistics)
            assertEquals(1, state.recitationIndex)
            assertEquals("Warsh", state.recitationName)
        }

    @Test
    fun `an unsupported stored app language gives index -1 and no name`() =
        runTest(mainDispatcherRule.dispatcher) {
            AppPreferencesManager.persistAppLangSetting(application, "xx")

            val state = createViewModel().uiState.value

            assertEquals(-1, state.appLangIndex)
            assertNull(state.appLangName)
        }

    @Test
    fun `the settings are read through the injected IO dispatcher`() =
        runTest(mainDispatcherRule.dispatcher) {
            val delegate = mainDispatcherRule.dispatcher
            val dispatched = mutableListOf<Unit>()
            val countingDispatcher = object : CoroutineDispatcher() {
                override fun dispatch(context: CoroutineContext, block: Runnable) {
                    dispatched += Unit
                    delegate.dispatch(context, block)
                }
            }

            createViewModel(ioDispatcher = countingDispatcher)

            assertTrue(dispatched.isNotEmpty())
        }

    // endregion

    // region reciter name

    @Test
    fun `the stored reciter name is looked up and shown`() =
        runTest(mainDispatcherRule.dispatcher) {
            AppPreferencesManager.persistReciterSheikhSetting(application, "sheikh-1")
            reciterNames["sheikh-1"] = "Sheikh One"

            val state = createViewModel().uiState.value

            assertEquals("sheikh-1", state.reciterId)
            assertEquals("Sheikh One", state.reciterName)
            assertEquals(listOf("sheikh-1"), lookedUpIds)
        }

    @Test
    fun `no reciter lookup happens when no reciter is stored`() =
        runTest(mainDispatcherRule.dispatcher) {
            createViewModel()

            assertTrue(lookedUpIds.isEmpty())
        }

    @Test
    fun `a stored reciter missing from the database keeps its id and has no name`() =
        runTest(mainDispatcherRule.dispatcher) {
            AppPreferencesManager.persistReciterSheikhSetting(application, "ghost")

            val state = createViewModel().uiState.value

            assertEquals("ghost", state.reciterId)
            assertNull(state.reciterName)
        }

    @Test
    fun `a failing reciter lookup leaves the name empty and keeps the other settings`() =
        runTest(mainDispatcherRule.dispatcher) {
            AppPreferencesManager.persistReciterSheikhSetting(application, "sheikh-1")
            lookupFailure = IllegalStateException("db closed")

            val state = createViewModel().uiState.value

            assertNull(state.reciterName)
            assertEquals("sheikh-1", state.reciterId)
            assertEquals("English", state.appLangName)
        }

    // endregion

    // region app language

    @Test
    fun `choosing another app language persists it updates the state and emits AppLanguageChanged`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()

            viewModel.events.test {
                viewModel.onAppLanguageSelected(arabic)
                runCurrent()

                assertEquals(SettingsEvent.AppLanguageChanged("ar"), awaitItem())
                expectNoEvents()
            }
            assertEquals("ar", AppPreferencesManager.getAppLangSetting(application))
            assertEquals(arabic, viewModel.uiState.value.appLangIndex)
            assertEquals("Arabic", viewModel.uiState.value.appLangName)
        }

    @Test
    fun `choosing another app language clears the selected translation book`() =
        runTest(mainDispatcherRule.dispatcher) {
            AppPreferencesManager.persistQuranTranslationBook(application, "book-1")
            val viewModel = createViewModel()

            viewModel.onAppLanguageSelected(arabic)

            assertNull(AppPreferencesManager.getQuranTranslationBook(application))
        }

    @Test
    fun `choosing the already stored app language changes nothing`() =
        runTest(mainDispatcherRule.dispatcher) {
            AppPreferencesManager.persistAppLangSetting(application, "fr")
            AppPreferencesManager.persistQuranTranslationBook(application, "book-1")
            val viewModel = createViewModel()
            val before = viewModel.uiState.value

            viewModel.onAppLanguageSelected(french)

            assertEquals(before, viewModel.uiState.value)
            assertEquals("book-1", AppPreferencesManager.getQuranTranslationBook(application))
            viewModel.assertNoEvents(this)
        }

    @Test
    fun `choosing the system language keeps it when the system language changes`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()

            viewModel.onAppLanguageSelected(english)
            Locale.setDefault(Locale.forLanguageTag("ar"))

            assertEquals("en", AppPreferencesManager.getAppLangSetting(application))
            viewModel.assertNoEvents(this)
        }

    // endregion

    // region translation language

    @Test
    fun `choosing a translation language persists it and updates the state`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()

            viewModel.onTranslationLanguageSelected(french)

            assertEquals("fr", AppPreferencesManager.getQuranTranslationLanguage(application))
            assertEquals(french, viewModel.uiState.value.translationLangIndex)
            assertEquals("French", viewModel.uiState.value.translationLangName)
        }

    @Test
    fun `choosing a translation language clears the selected translation book`() =
        runTest(mainDispatcherRule.dispatcher) {
            AppPreferencesManager.persistQuranTranslationBook(application, "book-1")
            val viewModel = createViewModel()

            viewModel.onTranslationLanguageSelected(french)

            assertNull(AppPreferencesManager.getQuranTranslationBook(application))
        }

    @Test
    fun `choosing a translation language leaves the app language alone`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()

            viewModel.onTranslationLanguageSelected(french)

            assertEquals(english, viewModel.uiState.value.appLangIndex)
            assertEquals("en", AppPreferencesManager.getAppLangSetting(application))
            viewModel.assertNoEvents(this)
        }

    // endregion

    // region toggles

    @Test
    fun `screen reading backlight toggle persists and updates the state`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()

            viewModel.onScreenReadingBacklightChanged(false)

            assertFalse(AppPreferencesManager.getScreenReadingBacklightSetting(application))
            assertFalse(viewModel.uiState.value.screenReadingBacklight)

            viewModel.onScreenReadingBacklightChanged(true)

            assertTrue(AppPreferencesManager.getScreenReadingBacklightSetting(application))
            assertTrue(viewModel.uiState.value.screenReadingBacklight)
        }

    @Test
    fun `last read page toggle persists and updates the state`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()

            viewModel.onLastReadPageChanged(false)

            assertFalse(AppPreferencesManager.getLastReadPageSetting(application))
            assertFalse(viewModel.uiState.value.lastReadPage)

            viewModel.onLastReadPageChanged(true)

            assertTrue(AppPreferencesManager.getLastReadPageSetting(application))
            assertTrue(viewModel.uiState.value.lastReadPage)
        }

    @Test
    fun `share usage statistics toggle persists and updates the state`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()

            viewModel.onShareUsageStatisticsChanged(false)

            assertFalse(AppPreferencesManager.getShareUsageStatisticsSetting(application))
            assertFalse(viewModel.uiState.value.shareUsageStatistics)

            viewModel.onShareUsageStatisticsChanged(true)

            assertTrue(AppPreferencesManager.getShareUsageStatisticsSetting(application))
            assertTrue(viewModel.uiState.value.shareUsageStatistics)
        }

    @Test
    fun `toggling one setting leaves the other untouched`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()

            viewModel.onLastReadPageChanged(false)

            assertTrue(viewModel.uiState.value.screenReadingBacklight)
        }

    // endregion

    // region recitation and reciter

    @Test
    fun `choosing another recitation updates the state and resets the reciter`() =
        runTest(mainDispatcherRule.dispatcher) {
            AppPreferencesManager.persistReciterSheikhSetting(application, "sheikh-1")
            reciterNames["sheikh-1"] = "Sheikh One"
            val viewModel = createViewModel()

            viewModel.onRecitationSelected(1)

            val state = viewModel.uiState.value
            assertEquals(1, state.recitationIndex)
            assertEquals("Warsh", state.recitationName)
            assertNull(state.reciterId)
            assertNull(state.reciterName)
            assertEquals(1, AppPreferencesManager.getRecitationSetting(application))
            assertNull(AppPreferencesManager.getReciterSheikhSetting(application))
        }

    @Test
    fun `choosing the current recitation keeps the reciter`() =
        runTest(mainDispatcherRule.dispatcher) {
            AppPreferencesManager.persistReciterSheikhSetting(application, "sheikh-1")
            reciterNames["sheikh-1"] = "Sheikh One"
            val viewModel = createViewModel()
            val before = viewModel.uiState.value

            viewModel.onRecitationSelected(0)

            assertEquals(before, viewModel.uiState.value)
            assertEquals("sheikh-1", AppPreferencesManager.getReciterSheikhSetting(application))
        }

    @Test
    fun `choosing a reciter persists its id and shows its localized name`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()

            viewModel.onReciterSelected(reciter("sheikh-2", mapOf("en" to "Sheikh Two", "ar" to "الشيخ")))

            assertEquals("sheikh-2", AppPreferencesManager.getReciterSheikhSetting(application))
            assertEquals("sheikh-2", viewModel.uiState.value.reciterId)
            assertEquals("Sheikh Two", viewModel.uiState.value.reciterName)
        }

    @Test
    fun `the reciter name uses the app language`() =
        runTest(mainDispatcherRule.dispatcher) {
            AppPreferencesManager.persistAppLangSetting(application, "ar")
            val viewModel = createViewModel()

            viewModel.onReciterSelected(reciter("sheikh-2", mapOf("en" to "Sheikh Two", "ar" to "الشيخ")))

            assertEquals("الشيخ", viewModel.uiState.value.reciterName)
        }

    @Test
    fun `the reciter name falls back to English when the app language has no name`() =
        runTest(mainDispatcherRule.dispatcher) {
            AppPreferencesManager.persistAppLangSetting(application, "fr")
            val viewModel = createViewModel()

            viewModel.onReciterSelected(reciter("sheikh-2", mapOf("en" to "Sheikh Two")))

            assertEquals("Sheikh Two", viewModel.uiState.value.reciterName)
        }

    @Test
    fun `choosing a reciter replaces the previously selected one`() =
        runTest(mainDispatcherRule.dispatcher) {
            AppPreferencesManager.persistReciterSheikhSetting(application, "sheikh-1")
            reciterNames["sheikh-1"] = "Sheikh One"
            val viewModel = createViewModel()

            viewModel.onReciterSelected(reciter("sheikh-2", mapOf("en" to "Sheikh Two")))

            assertEquals("sheikh-2", viewModel.uiState.value.reciterId)
            assertEquals("Sheikh Two", viewModel.uiState.value.reciterName)
        }

    // endregion
}
