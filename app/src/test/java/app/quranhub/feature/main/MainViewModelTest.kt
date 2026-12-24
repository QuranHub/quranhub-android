package app.quranhub.feature.main

import android.content.Intent
import android.os.Build
import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import app.quranhub.core.common.flowholder.AudioPlaybackStateHolder
import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.prefs.AppPreferencesManager
import app.quranhub.core.data.model.TopicCategory
import app.quranhub.core.data.util.SharedPrefsUtils
import app.quranhub.feature.main.Destination.Reader
import app.quranhub.feature.mushaf.audio_manager.AyaAudioService
import app.quranhub.feature.mushaf.ui.JUZ_INDEX_TAB
import app.quranhub.feature.mushaf.ui.SURA_INDEX_TAB
import app.quranhub.testutil.InMemoryPreferencesApplication
import app.quranhub.testutil.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class MainViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val application = InMemoryPreferencesApplication()
    private val viewModel by lazy { MainViewModel(application, SavedStateHandle()) }

    @Before
    fun finishOnboarding() = AppPreferencesManager.markFirstTimeWizardDone(application)

    @Before
    fun resetAudioService() = AudioPlaybackStateHolder.reset()

    private fun storeLastReadPage(page: Int) =
        AppPreferencesManager.persistLastReadPage(application, page)

    private fun storeNotificationAya(ayaId: Int) =
        SharedPrefsUtils.saveInteger(application, AyaAudioService.AYA_ID_KEY, ayaId)

    private fun setServiceRunning(running: Boolean) {
        AudioPlaybackStateHolder.serviceRunning = running
    }

    private fun setLastReadPageSetting(enabled: Boolean) =
        AppPreferencesManager.persistLastReadPageSetting(application, enabled)

    /** The back stack with reader visit ids zeroed, so tests compare what is shown. */
    private fun stack(): List<Destination> =
        viewModel.backStack.value.map { if (it is Reader) it.copy(visit = 0) else it }

    private fun launch(fromNotification: Boolean = false): Destination {
        viewModel.start(fromNotification)
        return stack().single()
    }

    private fun onboarding(): MainViewModel =
        MainViewModel(InMemoryPreferencesApplication(), SavedStateHandle()).apply { start(fromNotification = false) }

    private fun notificationReader(ayaId: Int) = Reader(ayaId = ayaId, fromNotification = true)

    // region launch: onboarding

    @Test
    fun `the first launch shows onboarding`() {
        val firstLaunch = MainViewModel(InMemoryPreferencesApplication(), SavedStateHandle())

        firstLaunch.start(fromNotification = false)

        assertEquals(listOf(Destination.Onboarding), firstLaunch.backStack.value)
    }

    @Test
    fun `finishing onboarding opens the launch reader`() {
        storeLastReadPage(42)

        viewModel.onOnboardingFinished()

        assertEquals(listOf(Reader(page = 42)), stack())
    }

    // endregion

    // region launch: notification

    @Test
    fun `launching from a notification opens the stored aya`() {
        storeNotificationAya(1234)

        assertEquals(notificationReader(1234), launch(fromNotification = true))
    }

    @Test
    fun `launching from a notification without a stored aya defaults to aya 1`() {
        assertEquals(notificationReader(1), launch(fromNotification = true))
    }

    @Test
    fun `a running audio service opens the stored aya even without a notification`() {
        setServiceRunning(true)
        storeNotificationAya(77)

        assertEquals(notificationReader(77), launch())
    }

    @Test
    fun `a stopped audio service does not open the stored aya`() {
        setServiceRunning(false)
        storeNotificationAya(77)
        setLastReadPageSetting(false)

        assertEquals(Reader(), launch())
    }

    @Test
    fun `a service running flag left in prefs by a dead process opens the last read page`() {
        SharedPrefsUtils.saveBoolean(application, "SERVICE_RUNNING", true)
        storeNotificationAya(77)
        setLastReadPageSetting(true)
        storeLastReadPage(224)

        assertEquals(Reader(page = 224), launch())
    }

    @Test
    fun `a notification launch wins over the last read page setting`() {
        setLastReadPageSetting(true)
        storeLastReadPage(594)
        storeNotificationAya(5)

        assertEquals(notificationReader(5), launch(fromNotification = true))
    }

    @Test
    fun `a running audio service wins over the last read page setting`() {
        setLastReadPageSetting(true)
        storeLastReadPage(594)
        setServiceRunning(true)

        assertEquals(notificationReader(1), launch())
    }

    // endregion

    // region launch: last read page

    @Test
    fun `last read page opens page one when no page was stored yet`() {
        assertEquals(Reader(page = 1), launch())
    }

    @Test
    fun `last read page is enabled by default`() {
        storeLastReadPage(504)

        assertEquals(Reader(page = 504), launch())
    }

    @Test
    fun `the last page can be the last read page`() {
        storeLastReadPage(Constants.Quran.NUM_OF_PAGES)

        assertEquals(Reader(page = Constants.Quran.NUM_OF_PAGES), launch())
    }

    @Test
    fun `a stored legacy pager index opens its page`() {
        SharedPrefsUtils.saveInteger(application, "last_open_page", 300)

        assertEquals(Reader(page = 304), launch())
    }

    @Test
    fun `with the last read page setting off the mushaf opens from the start`() {
        setLastReadPageSetting(false)
        storeLastReadPage(304)

        assertEquals(Reader(), launch())
    }

    @Test
    fun `finishing onboarding with the last read page setting off opens the start`() {
        setLastReadPageSetting(false)

        viewModel.onOnboardingFinished()

        assertEquals(listOf(Reader()), stack())
    }

    // endregion

    // region launch: restore and restart

    @Test
    fun `a restored back stack is kept`() {
        viewModel.onDrawerItemClick(DrawerItem.Bookmarks)

        viewModel.start(fromNotification = true)

        assertEquals(listOf(Destination.Bookmarks), stack())
    }

    @Test
    fun `a language restart from settings reopens settings`() {
        viewModel.start(fromNotification = false, reopenSettings = true)

        assertEquals(listOf(Destination.Settings), stack())
    }

    @Test
    fun `a relaunch from recents after a language restart opens the reader`() {
        storeLastReadPage(8)

        viewModel.start(
            fromNotification = false,
            reopenSettings = true,
            intentFlags = Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY,
        )

        assertEquals(listOf(Reader(page = 8)), stack())
    }

    @Test
    fun `a language restart before onboarding finished reopens onboarding`() {
        val firstLaunch = MainViewModel(InMemoryPreferencesApplication(), SavedStateHandle())

        firstLaunch.start(fromNotification = false, reopenSettings = true)

        assertEquals(listOf(Destination.Onboarding), firstLaunch.backStack.value)
    }

    // endregion

    // region new intents

    @Test
    fun `a notification tap while running opens the playing aya`() {
        launch()
        viewModel.onDrawerItemClick(DrawerItem.Notes)
        storeNotificationAya(9)

        viewModel.onNewIntent(fromNotification = true)

        assertEquals(listOf(notificationReader(9)), stack())
    }

    @Test
    fun `a new intent with the audio service running opens the playing aya`() {
        launch()
        setServiceRunning(true)
        storeNotificationAya(9)

        viewModel.onNewIntent(fromNotification = false)

        assertEquals(listOf(notificationReader(9)), stack())
    }

    @Test
    fun `a plain new intent keeps the current screen`() {
        launch()
        viewModel.onDrawerItemClick(DrawerItem.Notes)

        viewModel.onNewIntent(fromNotification = false)

        assertEquals(listOf(Destination.Notes), stack())
    }

    @Test
    fun `an intent clearing the top closes settings into the launch reader`() {
        storeLastReadPage(12)
        viewModel.onDrawerItemClick(DrawerItem.Settings)

        viewModel.onNewIntent(fromNotification = false, intentFlags = Intent.FLAG_ACTIVITY_CLEAR_TOP)

        assertEquals(listOf(Reader(page = 12)), stack())
    }

    @Test
    fun `an intent clearing the top closes downloads over the reader`() {
        launch()
        val reader = viewModel.backStack.value
        viewModel.onDrawerItemClick(DrawerItem.Downloads)

        viewModel.onNewIntent(fromNotification = false, intentFlags = Intent.FLAG_ACTIVITY_CLEAR_TOP)

        assertEquals(reader, viewModel.backStack.value)
    }

    @Test
    fun `an intent clearing the top keeps other screens`() {
        viewModel.onDrawerItemClick(DrawerItem.Notes)

        viewModel.onNewIntent(fromNotification = false, intentFlags = Intent.FLAG_ACTIVITY_CLEAR_TOP)

        assertEquals(listOf(Destination.Notes), stack())
    }

    @Test
    fun `an intent without clearing the top keeps settings`() {
        viewModel.onDrawerItemClick(DrawerItem.Settings)

        viewModel.onNewIntent(fromNotification = false)

        assertEquals(listOf(Destination.Settings), stack())
    }

    @Test
    fun `a new intent during onboarding keeps onboarding`() {
        val firstLaunch = MainViewModel(InMemoryPreferencesApplication(), SavedStateHandle())
        firstLaunch.start(fromNotification = false)

        firstLaunch.onNewIntent(fromNotification = true)

        assertEquals(listOf(Destination.Onboarding), firstLaunch.backStack.value)
    }

    @Test
    fun `tapping the notification again opens a fresh reader`() {
        launch(fromNotification = true)
        val first = viewModel.backStack.value.single()

        viewModel.onNewIntent(fromNotification = true)

        assertNotEquals(first, viewModel.backStack.value.single())
    }

    // endregion

    // region drawer

    @Test
    fun `the index item opens the sura index`() {
        launch()

        viewModel.onDrawerItemClick(DrawerItem.Index)

        assertEquals(listOf(Destination.Index(SURA_INDEX_TAB)), stack())
    }

    @Test
    fun `the topics item opens topics`() {
        launch()

        viewModel.onDrawerItemClick(DrawerItem.Topics)

        assertEquals(listOf(Destination.Topics), stack())
    }

    @Test
    fun `the library item opens library`() {
        launch()

        viewModel.onDrawerItemClick(DrawerItem.Library)

        assertEquals(listOf(Destination.Library), stack())
    }

    @Test
    fun `the bookmarks item opens bookmarks`() {
        launch()

        viewModel.onDrawerItemClick(DrawerItem.Bookmarks)

        assertEquals(listOf(Destination.Bookmarks), stack())
    }

    @Test
    fun `the notes item opens notes`() {
        launch()

        viewModel.onDrawerItemClick(DrawerItem.Notes)

        assertEquals(listOf(Destination.Notes), stack())
    }

    @Test
    fun `the settings item opens settings`() {
        launch()

        viewModel.onDrawerItemClick(DrawerItem.Settings)

        assertEquals(listOf(Destination.Settings), stack())
    }

    @Test
    fun `the downloads item opens downloads over the current screen`() {
        launch()

        viewModel.onDrawerItemClick(DrawerItem.Downloads)

        assertEquals(listOf(Reader(page = 1), Destination.Downloads), stack())
    }

    @Test
    fun `the mushaf item opens the reader at the last read page`() {
        storeLastReadPage(77)
        launch()
        viewModel.onDrawerItemClick(DrawerItem.Topics)

        viewModel.onDrawerItemClick(DrawerItem.Mushaf)

        assertEquals(listOf(Reader(page = 77)), stack())
    }

    @Test
    fun `the mushaf item keeps an open reader`() {
        launch()
        val reader = viewModel.backStack.value

        viewModel.onDrawerItemClick(DrawerItem.Mushaf)

        assertEquals(reader, viewModel.backStack.value)
    }

    @Test
    fun `a selectable drawer item becomes selected`() {
        viewModel.onDrawerItemClick(DrawerItem.Library)

        assertEquals(DrawerItem.Library, viewModel.selectedDrawerItem.value)
    }

    @Test
    fun `settings and downloads keep the selected drawer item`() {
        viewModel.onDrawerItemClick(DrawerItem.Notes)

        viewModel.onDrawerItemClick(DrawerItem.Settings)
        viewModel.onDrawerItemClick(DrawerItem.Downloads)

        assertEquals(DrawerItem.Notes, viewModel.selectedDrawerItem.value)
    }

    @Test
    fun `the mushaf is selected at launch`() {
        launch()

        assertEquals(DrawerItem.Mushaf, viewModel.selectedDrawerItem.value)
    }

    @Test
    fun `the reader's sura title selects the index`() {
        viewModel.openSuraIndex()

        assertEquals(DrawerItem.Index, viewModel.selectedDrawerItem.value)
    }

    @Test
    fun `the reader's juz title opens the juz tab`() {
        viewModel.openJuzIndex()

        assertEquals(listOf(Destination.Index(JUZ_INDEX_TAB)), stack())
    }

    @Test
    fun `going to a page selects the mushaf`() {
        viewModel.onDrawerItemClick(DrawerItem.Bookmarks)

        viewModel.goToAya(page = 3, ayaId = 20)

        assertEquals(DrawerItem.Mushaf, viewModel.selectedDrawerItem.value)
    }

    @Test
    fun `screens opened from other screens keep the selected drawer item`() {
        viewModel.onDrawerItemClick(DrawerItem.Topics)

        viewModel.openTopicAyas(Destination.TopicAyas(TopicCategory("Faith", 3, 1)))

        assertEquals(DrawerItem.Topics, viewModel.selectedDrawerItem.value)
    }

    // endregion

    // region back

    @Test
    fun `back from a side screen opens the reader at the last read page`() {
        launch()
        viewModel.onDrawerItemClick(DrawerItem.Bookmarks)
        storeLastReadPage(250)

        viewModel.back()

        assertEquals(listOf(Reader(page = 250)), stack())
    }

    @Test
    fun `back from a side screen selects the mushaf`() {
        viewModel.onDrawerItemClick(DrawerItem.Bookmarks)

        viewModel.back()

        assertEquals(DrawerItem.Mushaf, viewModel.selectedDrawerItem.value)
    }

    @Test
    fun `back from settings opens the reader`() {
        storeLastReadPage(8)
        viewModel.start(fromNotification = false, reopenSettings = true)

        viewModel.back()

        assertEquals(listOf(Reader(page = 8)), stack())
    }

    @Test
    fun `back from topic ayas opens the reader`() {
        storeLastReadPage(8)
        viewModel.onDrawerItemClick(DrawerItem.Topics)
        viewModel.openTopicAyas(Destination.TopicAyas(TopicCategory("Faith", 3, 1)))

        viewModel.back()

        assertEquals(listOf(Reader(page = 8)), stack())
    }

    @Test
    fun `back from the reader leaves the app`() {
        launch()

        assertFalse(viewModel.canGoBack.value)
    }

    @Test
    fun `back from onboarding leaves the app`() {
        assertFalse(onboarding().canGoBack.value)
    }

    @Test
    fun `back from a side screen stays in the app`() {
        viewModel.onDrawerItemClick(DrawerItem.Bookmarks)

        assertTrue(viewModel.canGoBack.value)
    }

    @Test
    fun `back from settings with the audio service running opens the playing aya`() {
        viewModel.onDrawerItemClick(DrawerItem.Settings)
        setServiceRunning(true)
        storeNotificationAya(9)

        viewModel.back()

        assertEquals(listOf(notificationReader(9)), stack())
    }

    @Test
    fun `back from settings with the last read page setting off opens the start`() {
        viewModel.onDrawerItemClick(DrawerItem.Settings)
        setLastReadPageSetting(false)

        viewModel.back()

        assertEquals(listOf(Reader()), stack())
    }

    @Test
    fun `back from settings selects the mushaf`() {
        viewModel.onDrawerItemClick(DrawerItem.Notes)
        viewModel.onDrawerItemClick(DrawerItem.Settings)

        viewModel.back()

        assertEquals(DrawerItem.Mushaf, viewModel.selectedDrawerItem.value)
    }

    @Test
    fun `back from downloads returns to the same reader beneath it`() {
        launch()
        val reader = viewModel.backStack.value
        viewModel.onDrawerItemClick(DrawerItem.Downloads)

        viewModel.back()

        assertEquals(reader, viewModel.backStack.value)
    }

    @Test
    fun `back from a topic aya's reader returns to the topic ayas`() {
        val topicAyas = Destination.TopicAyas(TopicCategory("Faith", 3, 1))
        viewModel.openTopicAyas(topicAyas)
        viewModel.goToAya(page = 50, ayaId = 300)

        viewModel.back()

        assertEquals(listOf(topicAyas), stack())
    }

    @Test
    fun `the drawer is available on the reader`() {
        launch()

        assertTrue(viewModel.drawerAvailable.value)
    }

    @Test
    fun `the drawer is not available on settings`() {
        viewModel.onDrawerItemClick(DrawerItem.Settings)

        assertFalse(viewModel.drawerAvailable.value)
    }

    @Test
    fun `the drawer is not available on downloads`() {
        launch()
        viewModel.onDrawerItemClick(DrawerItem.Downloads)

        assertFalse(viewModel.drawerAvailable.value)
    }

    @Test
    fun `the drawer is not available during onboarding`() {
        assertFalse(onboarding().drawerAvailable.value)
    }

    @Test
    fun `back from a search result returns to the search`() {
        viewModel.openSearch()
        viewModel.goToAya(page = 50, ayaId = 300)

        viewModel.back()

        assertEquals(listOf(Destination.Search), stack())
    }

    @Test
    fun `a search result opens the reader on top of the search`() {
        viewModel.openSearch()

        viewModel.goToAya(page = 50, ayaId = 300)

        assertEquals(listOf(Destination.Search, Reader(page = 50, ayaId = 300)), stack())
    }

    @Test
    fun `a bookmark opens the reader in place of the list`() {
        viewModel.onDrawerItemClick(DrawerItem.Bookmarks)

        viewModel.goToAya(page = 50, ayaId = 300)

        assertEquals(listOf(Reader(page = 50, ayaId = 300)), stack())
    }

    // endregion

    // region notification permission

    @Test
    fun `notification permission is requested on Android 13 when not granted`() {
        assertTrue(viewModel.shouldRequestNotificationPermission(Build.VERSION_CODES.TIRAMISU, granted = false))
    }

    @Test
    fun `notification permission is not requested once granted`() {
        assertFalse(viewModel.shouldRequestNotificationPermission(Build.VERSION_CODES.TIRAMISU, granted = true))
    }

    @Test
    fun `notification permission is not requested before Android 13`() {
        assertFalse(viewModel.shouldRequestNotificationPermission(Build.VERSION_CODES.S_V2, granted = false))
    }

    @Test
    fun `denied notification permission shows the settings message`() = runTest {
        viewModel.notificationPermissionDenied.test {
            viewModel.onNotificationPermissionResult(granted = false)
            awaitItem()
        }
    }

    @Test
    fun `granted notification permission shows no message`() = runTest {
        viewModel.notificationPermissionDenied.test {
            viewModel.onNotificationPermissionResult(granted = true)
            expectNoEvents()
        }
    }

    // endregion
}
