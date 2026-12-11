package app.quranhub.feature.main

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import app.quranhub.core.data.local.prefs.AppPreferencesManager
import app.quranhub.core.data.util.SharedPrefsUtils.getBoolean
import app.quranhub.core.data.util.SharedPrefsUtils.getInteger
import app.quranhub.feature.main.Destination.Reader
import app.quranhub.feature.mushaf.audio_manager.AyaAudioService
import app.quranhub.feature.mushaf.ui.JUZ_INDEX_TAB
import app.quranhub.feature.mushaf.ui.SURA_INDEX_TAB
import kotlinx.coroutines.flow.StateFlow

/**
 * Owns the app's back stack and the drawer selection. Side screens replace the stack, so Back
 * from any of them opens the reader at the last read page; only a search result keeps the
 * search screen beneath its reader.
 */
class MainViewModel @JvmOverloads constructor(
    application: Application,
    private val savedStateHandle: SavedStateHandle = SavedStateHandle(),
) : AndroidViewModel(application) {

    private val context get() = getApplication<Application>()

    val backStack: StateFlow<List<Destination>> =
        savedStateHandle.getStateFlow(KEY_BACK_STACK, emptyList())

    val selectedDrawerItem: StateFlow<DrawerItem> =
        savedStateHandle.getStateFlow(KEY_DRAWER_ITEM, DrawerItem.Mushaf)

    private val top: Destination? get() = backStack.value.lastOrNull()

    /** Builds the launch stack unless one is already restored. */
    fun start(fromNotification: Boolean, reopenSettings: Boolean = false) {
        if (backStack.value.isNotEmpty()) return
        setStack(
            when {
                !AppPreferencesManager.isFirstTimeWizardDone(context) -> Destination.Onboarding
                reopenSettings -> Destination.Settings
                else -> launchReader(fromNotification)
            }
        )
    }

    /** A notification tap while running reopens the playing aya. */
    fun onNewIntent(fromNotification: Boolean) {
        if (top == Destination.Onboarding) return
        if (fromNotification || audioServiceRunning()) setStack(notificationReader())
    }

    fun onOnboardingFinished() {
        selectDrawerItem(DrawerItem.Mushaf)
        setStack(launchReader(fromNotification = false))
    }

    fun onDrawerItemClick(item: DrawerItem) {
        when (item) {
            DrawerItem.Mushaf -> if (top !is Reader) goToPage(lastReadPage())
            DrawerItem.Index -> openIndex(SURA_INDEX_TAB)
            DrawerItem.Topics -> setStack(Destination.Topics)
            DrawerItem.Library -> setStack(Destination.Library)
            DrawerItem.Bookmarks -> setStack(Destination.Bookmarks)
            DrawerItem.Notes -> setStack(Destination.Notes)
            DrawerItem.Settings -> setStack(Destination.Settings)
            DrawerItem.Downloads -> setStack(Destination.Downloads)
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

    /** With [keepCurrent], Back from the reader returns to the current screen. */
    fun goToAya(page: Int, ayaId: Int, keepCurrent: Boolean) {
        selectDrawerItem(DrawerItem.Mushaf)
        val destination = reader(page = page, ayaId = ayaId)
        setStack(if (keepCurrent) backStack.value + destination else listOf(destination))
    }

    /** Returns false when Back should leave the app. */
    fun back(): Boolean {
        val stack = backStack.value
        return when {
            stack.size > 1 -> {
                setStack(stack.dropLast(1))
                true
            }
            top is Reader || top == Destination.Onboarding || top == null -> false
            else -> {
                goToPage(lastReadPage())
                true
            }
        }
    }

    private fun launchReader(fromNotification: Boolean): Reader = when {
        fromNotification || audioServiceRunning() -> notificationReader()
        AppPreferencesManager.getLastReadPageSetting(context) -> reader(page = lastReadPage())
        else -> reader()
    }

    private fun notificationReader() = reader(
        ayaId = getInteger(context, AyaAudioService.AYA_ID_KEY, 1),
        fromNotification = true,
    )

    private fun reader(page: Int? = null, ayaId: Int? = null, fromNotification: Boolean = false): Reader {
        val visit = savedStateHandle[KEY_NEXT_VISIT] ?: 0
        savedStateHandle[KEY_NEXT_VISIT] = visit + 1
        return Reader(page, ayaId, fromNotification, visit)
    }

    private fun audioServiceRunning() = getBoolean(context, AyaAudioService.SERVICE_RUNNING, false)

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
        const val KEY_BACK_STACK = "back_stack"
        const val KEY_DRAWER_ITEM = "drawer_item"
        const val KEY_NEXT_VISIT = "next_visit"
    }
}
