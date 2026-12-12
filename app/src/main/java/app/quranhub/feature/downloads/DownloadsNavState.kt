package app.quranhub.feature.downloads

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

/** A screen of the Quran audio tab. */
sealed interface AudioScreen : Parcelable {
    @Parcelize
    data object Recitations : AudioScreen

    @Parcelize
    data class Reciters(val recitationId: Int) : AudioScreen

    @Parcelize
    data class Suras(val recitationId: Int, val reciterId: String) : AudioScreen
}

/** A visit to an [AudioScreen]; [id] is unique per visit so each one gets its own ViewModel. */
@Parcelize
data class AudioEntry(val id: Int, val screen: AudioScreen, val editable: Boolean) : Parcelable

/**
 * Downloads manager navigation: the selected tab and the audio tab's back stack, where each
 * entry keeps its own edit mode.
 */
@Parcelize
data class DownloadsNavState(
    val tab: Int = TAB_QURAN_IMAGES,
    val audioStack: List<AudioEntry> = listOf(AudioEntry(0, AudioScreen.Recitations, false)),
    private val nextId: Int = 1,
) : Parcelable {

    val currentAudio: AudioEntry get() = audioStack.last()

    val editable: Boolean get() = tab == TAB_AUDIO && currentAudio.editable

    val canGoBack: Boolean get() = tab == TAB_AUDIO && audioStack.size > 1

    fun selectTab(tab: Int): DownloadsNavState = when {
        tab == this.tab -> this
        tab == TAB_AUDIO -> copy(tab = tab).reset()
        else -> copy(tab = tab)
    }

    fun toggleEdit(): DownloadsNavState =
        replaceTop(currentAudio.copy(editable = !currentAudio.editable))

    /** Reciters inherit the edit mode; suras always open out of it. */
    fun open(screen: AudioScreen): DownloadsNavState = copy(
        audioStack = audioStack + AudioEntry(
            nextId, screen, editable = screen is AudioScreen.Reciters && currentAudio.editable
        ),
        nextId = nextId + 1,
    )

    fun back(): DownloadsNavState = copy(audioStack = audioStack.dropLast(1))

    private fun reset() = copy(
        audioStack = listOf(AudioEntry(nextId, AudioScreen.Recitations, false)),
        nextId = nextId + 1,
    )

    private fun replaceTop(entry: AudioEntry) = copy(audioStack = audioStack.dropLast(1) + entry)

    companion object {
        const val TAB_QURAN_IMAGES = 0
        const val TAB_AUDIO = 1
    }
}
