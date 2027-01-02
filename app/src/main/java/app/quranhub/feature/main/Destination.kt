package app.quranhub.feature.main

import android.os.Parcelable
import app.quranhub.core.data.analytics.Screen
import app.quranhub.core.data.model.TopicCategory
import app.quranhub.feature.mushaf.tafsir.TafseerArgs
import kotlinx.parcelize.Parcelize

/** A screen on the app's back stack. */
sealed interface Destination : Parcelable {

    /**
     * [playingAya] opens the aya the audio service plays instead.
     * [visit] is unique per opening, so reopening the same page or aya gets a fresh reader.
     */
    @Parcelize
    data class Reader(
        val page: Int? = null,
        val ayaId: Int? = null,
        val playingAya: Boolean = false,
        val visit: Int = 0,
    ) : Destination

    @Parcelize
    data class Index(val tab: Int) : Destination

    @Parcelize
    data object Topics : Destination

    @Parcelize
    data class TopicAyas(val category: TopicCategory) : Destination

    @Parcelize
    data object Library : Destination

    @Parcelize
    data object Bookmarks : Destination

    @Parcelize
    data object Notes : Destination

    @Parcelize
    data object Search : Destination

    @Parcelize
    data class Tafseer(val args: TafseerArgs) : Destination

    @Parcelize
    data object Settings : Destination

    @Parcelize
    data object Downloads : Destination

    @Parcelize
    data object Onboarding : Destination
}

/** The name in usage reports. A class name won't do, as R8 renames classes in release builds. */
val Destination.screen: Screen
    get() = when (this) {
        is Destination.Reader -> Screen.Reader
        is Destination.Index -> Screen.Index
        Destination.Topics -> Screen.Topics
        is Destination.TopicAyas -> Screen.TopicAyas
        Destination.Library -> Screen.Library
        Destination.Bookmarks -> Screen.Bookmarks
        Destination.Notes -> Screen.Notes
        Destination.Search -> Screen.Search
        is Destination.Tafseer -> Screen.Tafsir
        Destination.Settings -> Screen.Settings
        Destination.Downloads -> Screen.Downloads
        Destination.Onboarding -> Screen.Onboarding
    }

/** The navigation drawer's items, in display order. */
enum class DrawerItem(val selectable: Boolean = true) {
    Mushaf,
    Index,
    Topics,
    Library,
    Bookmarks,
    Notes,
    Settings(selectable = false),
    Downloads(selectable = false),
}
