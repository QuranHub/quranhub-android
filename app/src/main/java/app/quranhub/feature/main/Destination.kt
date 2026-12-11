package app.quranhub.feature.main

import android.os.Parcelable
import app.quranhub.core.data.model.TopicCategory
import kotlinx.parcelize.Parcelize

/** A screen on the app's back stack. */
sealed interface Destination : Parcelable {

    /** [visit] is unique per opening, so reopening the same page or aya gets a fresh reader. */
    @Parcelize
    data class Reader(
        val page: Int? = null,
        val ayaId: Int? = null,
        val fromNotification: Boolean = false,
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
    data class Tafseer(
        val suraName: String?,
        val sura: Int,
        val bookDbName: String?,
        val bookName: String?,
        val aya: Int,
    ) : Destination

    @Parcelize
    data object Settings : Destination

    @Parcelize
    data object Downloads : Destination

    @Parcelize
    data object Onboarding : Destination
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
