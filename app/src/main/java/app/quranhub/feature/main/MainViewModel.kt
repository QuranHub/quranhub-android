package app.quranhub.feature.main

import android.app.Application
import android.content.Intent
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import app.quranhub.core.common.flowholder.AudioPlaybackStateHolder
import app.quranhub.core.data.analytics.Analytics
import app.quranhub.core.data.analytics.AnalyticsEvent
import app.quranhub.core.data.analytics.FirebaseUsageAnalytics
import app.quranhub.core.data.local.prefs.AppPreferencesManager
import app.quranhub.feature.main.Destination.Reader
import app.quranhub.feature.mushaf.index.JUZ_INDEX_TAB
import app.quranhub.feature.mushaf.index.SURA_INDEX_TAB
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn

/**
 * Owns the app's back stack and the drawer selection. Side screens replace the stack, so Back
 * from any of them opens the reader at the last read page; Back from Settings reopens the launch
 * reader. Downloads opens over the current screen, and a reader opened from search or a topic
 * keeps that screen beneath it.
 */
class MainViewModel(
    application: Application,
    private val savedStateHandle: SavedStateHandle,
    private val analytics: Analytics = FirebaseUsageAnalytics(application),
) : AndroidViewModel(application) {

    private val context get() = getApplication<Application>()

    val backStack: StateFlow<List<Destination>> =
        savedStateHandle.getStateFlow(KEY_BACK_STACK, emptyList())

    val selectedDrawerItem: StateFlow<DrawerItem> =
        savedStateHandle.getStateFlow(KEY_DRAWER_ITEM, DrawerItem.Mushaf)

    /** Whether Back stays in the app; when false the system handles it. */
    val canGoBack: StateFlow<Boolean> = backStack.map { backAction(it) != BackAction.Exit }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val drawerAvailable: StateFlow<Boolean> = backStack.map { stack ->
        stack.lastOrNull().let { it != null && it !in screensWithoutDrawer }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val top: Destination? get() = backStack.value.lastOrNull()

    private var loggedScreen: Destination? = null

    /** Logs each screen that opens. Firebase drops screen views unless the activity is resumed. */
    suspend fun logScreenViews() {
        // A new collector, as after a rotation, starts with the screen that is already open.
        backStack.mapNotNull { it.lastOrNull() }.filter { it != loggedScreen }.collect {
            loggedScreen = it
            analytics.log(AnalyticsEvent.ScreenView(it.screen))
        }
    }

    private val notificationPermissionDeniedEvents = Channel<Unit>(Channel.BUFFERED)

    /** Fires when the notification permission is refused, to offer the app's notification settings. */
    val notificationPermissionDenied: Flow<Unit> = notificationPermissionDeniedEvents.receiveAsFlow()

    fun shouldRequestNotificationPermission(sdkInt: Int, granted: Boolean): Boolean =
        sdkInt >= Build.VERSION_CODES.TIRAMISU && !granted

    fun onNotificationPermissionResult(granted: Boolean) {
        if (!granted) notificationPermissionDeniedEvents.trySend(Unit)
    }

    /**
     * Builds the launch stack unless one is already restored. [reopenSettings] asks a language
     * restart to reopen Settings; a relaunch from Recents carries it too, so it is ignored there.
     */
    fun start(reopenSettings: Boolean = false, intentFlags: Int = 0) {
        if (backStack.value.isNotEmpty()) return
        val fromRecents = intentFlags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        setStack(
            when {
                !AppPreferencesManager.isFirstTimeWizardDone(context) -> Destination.Onboarding
                reopenSettings && !fromRecents -> Destination.Settings
                else -> launchReader()
            }
        )
    }

    /**
     * An intent while an aya plays, like a tap on its notification, reopens that aya. Any other that
     * clears the top, like a message notification's, closes Settings and Downloads as their own
     * activities did.
     */
    fun onNewIntent(intentFlags: Int = 0) {
        if (top == Destination.Onboarding) return
        when {
            audioServiceRunning() -> setStack(reader(playingAya = true))
            intentFlags and Intent.FLAG_ACTIVITY_CLEAR_TOP != 0 -> {
                val stack = backStack.value.dropLastWhile { it == Destination.Settings || it == Destination.Downloads }
                if (stack.isEmpty()) openLaunchReader() else setStack(stack)
            }
        }
    }

    fun onOnboardingFinished() = openLaunchReader()

    fun onDrawerItemClick(item: DrawerItem) {
        when (item) {
            DrawerItem.Mushaf -> if (top !is Reader) goToPage(lastReadPage())
            DrawerItem.Index -> openIndex(SURA_INDEX_TAB)
            DrawerItem.Topics -> setStack(Destination.Topics)
            DrawerItem.Library -> setStack(Destination.Library)
            DrawerItem.Bookmarks -> setStack(Destination.Bookmarks)
            DrawerItem.Notes -> setStack(Destination.Notes)
            DrawerItem.Settings -> setStack(Destination.Settings)
            DrawerItem.Downloads -> if (top != Destination.Downloads) setStack(backStack.value + Destination.Downloads)
        }
        if (item.selectable) selectDrawerItem(item)
    }

    fun openIndex(tab: Int) {
        selectDrawerItem(DrawerItem.Index)
        setStack(Destination.Index(tab))
    }

    fun openSuraIndex() = openIndex(SURA_INDEX_TAB)

    fun openJuzIndex() = openIndex(JUZ_INDEX_TAB)

    fun openSearch() = setStack(Destination.Search)

    fun openTopicAyas(destination: Destination.TopicAyas) = setStack(destination)

    fun openTafseer(destination: Destination.Tafseer) = setStack(destination)

    fun goToPage(page: Int) {
        selectDrawerItem(DrawerItem.Mushaf)
        setStack(reader(page = page))
    }

    /** Opens the reader on [ayaId]; Back from it returns to a search or topic list it came from. */
    fun goToAya(page: Int, ayaId: Int) {
        selectDrawerItem(DrawerItem.Mushaf)
        val destination = reader(page = page, ayaId = ayaId)
        val keepCurrent = top == Destination.Search || top is Destination.TopicAyas
        setStack(if (keepCurrent) backStack.value + destination else listOf(destination))
    }

    fun back() {
        when (backAction(backStack.value)) {
            BackAction.Exit -> Unit
            BackAction.Pop -> setStack(backStack.value.dropLast(1))
            BackAction.LaunchReader -> openLaunchReader()
            BackAction.LastReadPage -> goToPage(lastReadPage())
        }
    }

    private enum class BackAction { Exit, Pop, LaunchReader, LastReadPage }

    private fun backAction(stack: List<Destination>): BackAction {
        val top = stack.lastOrNull()
        return when {
            top == Destination.Settings -> BackAction.LaunchReader
            stack.size > 1 -> BackAction.Pop
            top == null || top is Reader || top == Destination.Onboarding -> BackAction.Exit
            else -> BackAction.LastReadPage
        }
    }

    private fun openLaunchReader() {
        selectDrawerItem(DrawerItem.Mushaf)
        setStack(launchReader())
    }

    private fun launchReader(): Reader = when {
        audioServiceRunning() -> reader(playingAya = true)
        AppPreferencesManager.getLastReadPageSetting(context) -> reader(page = lastReadPage())
        else -> reader()
    }

    private fun reader(page: Int? = null, ayaId: Int? = null, playingAya: Boolean = false): Reader {
        val visit = savedStateHandle[KEY_NEXT_VISIT] ?: 0
        savedStateHandle[KEY_NEXT_VISIT] = visit + 1
        return Reader(page, ayaId, playingAya, visit)
    }

    private fun audioServiceRunning() = AudioPlaybackStateHolder.playback.value != null

    private fun lastReadPage() = AppPreferencesManager.getLastReadPage(context)

    private fun setStack(destination: Destination) = setStack(listOf(destination))

    // An ArrayList so the saved state parcels each Parcelable destination.
    private fun setStack(stack: List<Destination>) {
        savedStateHandle[KEY_BACK_STACK] = ArrayList(stack)
    }

    private fun selectDrawerItem(item: DrawerItem) {
        savedStateHandle[KEY_DRAWER_ITEM] = item
    }

    private companion object {
        val screensWithoutDrawer = setOf(Destination.Settings, Destination.Downloads, Destination.Onboarding)

        const val KEY_BACK_STACK = "back_stack"
        const val KEY_DRAWER_ITEM = "drawer_item"
        const val KEY_NEXT_VISIT = "next_visit"
    }
}
