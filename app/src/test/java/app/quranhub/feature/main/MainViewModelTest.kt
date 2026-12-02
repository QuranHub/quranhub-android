package app.quranhub.feature.main

import app.cash.turbine.test
import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.prefs.AppPreferencesManager
import app.quranhub.core.data.util.SharedPrefsUtils
import app.quranhub.feature.main.MainViewModel.LaunchDestination
import app.quranhub.feature.mushaf.audio_manager.AyaAudioService
import app.quranhub.testutil.InMemoryPreferencesApplication
import app.quranhub.testutil.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(StandardTestDispatcher())

    private val application = InMemoryPreferencesApplication()
    private val viewModel = MainViewModel(application)

    private fun storeLastOpenIndex(index: Int) =
        SharedPrefsUtils.saveInteger(application, "last_open_page", index)

    private fun storeNotificationAya(ayaId: Int) =
        SharedPrefsUtils.saveInteger(application, AyaAudioService.AYA_ID_KEY, ayaId)

    private fun storeServiceRunning(running: Boolean) =
        SharedPrefsUtils.saveBoolean(application, AyaAudioService.SERVICE_RUNNING, running)

    private fun setLastReadPageSetting(enabled: Boolean) =
        AppPreferencesManager.persistLastReadPageSetting(application, enabled)

    /** Computes the destination and returns the single event it emits. */
    private suspend fun TestScope.destinationFor(fromNotification: Boolean): LaunchDestination {
        var destination: LaunchDestination? = null
        viewModel.launchEvents.test {
            viewModel.computeLaunchDestination(fromNotification)
            runCurrent()
            destination = awaitItem()
            expectNoEvents()
        }
        return destination!!
    }

    // region notification

    @Test
    fun `launching from a notification opens the stored aya`() =
        runTest(mainDispatcherRule.dispatcher) {
            storeNotificationAya(1234)

            assertEquals(LaunchDestination.Notification(1234), destinationFor(fromNotification = true))
        }

    @Test
    fun `launching from a notification without a stored aya defaults to aya 1`() =
        runTest(mainDispatcherRule.dispatcher) {
            assertEquals(LaunchDestination.Notification(1), destinationFor(fromNotification = true))
        }

    @Test
    fun `a running audio service opens the stored aya even without a notification`() =
        runTest(mainDispatcherRule.dispatcher) {
            storeServiceRunning(true)
            storeNotificationAya(77)

            assertEquals(LaunchDestination.Notification(77), destinationFor(fromNotification = false))
        }

    @Test
    fun `a stopped audio service does not open the stored aya`() =
        runTest(mainDispatcherRule.dispatcher) {
            storeServiceRunning(false)
            storeNotificationAya(77)
            setLastReadPageSetting(false)

            assertEquals(LaunchDestination.Mushaf, destinationFor(fromNotification = false))
        }

    @Test
    fun `a notification launch wins over the last read page setting`() =
        runTest(mainDispatcherRule.dispatcher) {
            setLastReadPageSetting(true)
            storeLastOpenIndex(10)
            storeNotificationAya(5)

            assertEquals(LaunchDestination.Notification(5), destinationFor(fromNotification = true))
        }

    @Test
    fun `a running audio service wins over the last read page setting`() =
        runTest(mainDispatcherRule.dispatcher) {
            setLastReadPageSetting(true)
            storeLastOpenIndex(10)
            storeServiceRunning(true)

            assertEquals(LaunchDestination.Notification(1), destinationFor(fromNotification = false))
        }

    // endregion

    // region last read page

    @Test
    fun `last read page opens page one when no page was stored yet`() =
        runTest(mainDispatcherRule.dispatcher) {
            // The stored value is an inverted index; the default NUM_OF_PAGES - 1 maps to page 1.
            assertEquals(LaunchDestination.LastReadPage(1), destinationFor(fromNotification = false))
        }

    @Test
    fun `last read page is enabled by default`() =
        runTest(mainDispatcherRule.dispatcher) {
            storeLastOpenIndex(100)

            assertEquals(LaunchDestination.LastReadPage(504), destinationFor(fromNotification = false))
        }

    @Test
    fun `stored index 0 maps to the last page`() =
        runTest(mainDispatcherRule.dispatcher) {
            storeLastOpenIndex(0)

            assertEquals(
                LaunchDestination.LastReadPage(Constants.Quran.NUM_OF_PAGES),
                destinationFor(fromNotification = false)
            )
        }

    @Test
    fun `stored index of the last position maps to page one`() =
        runTest(mainDispatcherRule.dispatcher) {
            storeLastOpenIndex(Constants.Quran.NUM_OF_PAGES - 1)

            assertEquals(LaunchDestination.LastReadPage(1), destinationFor(fromNotification = false))
        }

    @Test
    fun `stored index maps to its inverted page number`() =
        runTest(mainDispatcherRule.dispatcher) {
            storeLastOpenIndex(300)

            assertEquals(LaunchDestination.LastReadPage(304), destinationFor(fromNotification = false))
        }

    @Test
    fun `with the last read page setting off the mushaf opens from the start`() =
        runTest(mainDispatcherRule.dispatcher) {
            setLastReadPageSetting(false)
            storeLastOpenIndex(300)

            assertEquals(LaunchDestination.Mushaf, destinationFor(fromNotification = false))
        }

    // endregion

    @Test
    fun `the destination is computed from the preferences at call time`() =
        runTest(mainDispatcherRule.dispatcher) {
            setLastReadPageSetting(false)
            assertEquals(LaunchDestination.Mushaf, destinationFor(fromNotification = false))

            setLastReadPageSetting(true)
            storeLastOpenIndex(200)

            assertEquals(LaunchDestination.LastReadPage(404), destinationFor(fromNotification = false))
        }

    @Test
    fun `no event is emitted until a destination is requested`() =
        runTest(mainDispatcherRule.dispatcher) {
            viewModel.launchEvents.test {
                runCurrent()
                expectNoEvents()
            }
        }
}
