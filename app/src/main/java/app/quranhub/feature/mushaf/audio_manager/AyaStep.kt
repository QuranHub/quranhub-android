package app.quranhub.feature.mushaf.audio_manager

import app.quranhub.core.data.Constants

/** Where the reader moves from the aya at [index] on a page when audio or the user steps on. */
sealed interface AyaStep {
    data class ToAya(val index: Int) : AyaStep
    data class ToPage(val page: Int) : AyaStep
    data object None : AyaStep

    companion object {
        fun of(page: Int, index: Int, ayaCount: Int, forward: Boolean): AyaStep = when {
            ayaCount == 0 -> None
            forward && index < ayaCount - 1 -> ToAya(index + 1)
            !forward && index > 0 -> ToAya(index - 1)
            forward && page < Constants.Quran.NUM_OF_PAGES -> ToPage(page + 1)
            !forward && page > 1 -> ToPage(page - 1)
            else -> None
        }
    }
}
