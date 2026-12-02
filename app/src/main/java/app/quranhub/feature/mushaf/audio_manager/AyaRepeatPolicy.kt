package app.quranhub.feature.mushaf.audio_manager

import app.quranhub.core.data.Constants

/**
 * The decision logic of [AyaAudioService] for what happens when an aya's audio completes, given
 * the shared repeat model and the aya/group repeat counters. It owns the two counters and applies
 * the [SharedRepeatModel] reset rules; the service only executes the returned [Decision]
 * (Handler delays, MediaPlayer, playback state updates). Plain Kotlin: no Android dependencies.
 */
class AyaRepeatPolicy {

    sealed interface Decision {
        /** The last aya of the Quran finished: nothing to do. */
        data object None : Decision

        /** Play the same aya again; wait [delaySeconds] first when it is positive. */
        data class RepeatAya(val delaySeconds: Int) : Decision

        /** The repeated group finished one more round; wait [delaySeconds] first when positive. */
        data class FinishGroup(val delaySeconds: Int) : Decision

        /** Move on to the next aya; wait [delaySeconds] first when positive. */
        data class PlayNext(val delaySeconds: Int) : Decision
    }

    var ayaRepeatNumber = 1
        private set
    var groupRepeatNumber = 1
        private set

    /** A new aya is being loaded, so its repeat count starts over. */
    fun resetAyaRepeatNumber() {
        ayaRepeatNumber = 1
    }

    /**
     * Applies the [SharedRepeatModel] reset rules for [currentAyaId]: a changed repeat model
     * resets both counters, and an aya outside the model's range clears the model and the counters.
     */
    fun checkSelectedAya(currentAyaId: Int) {
        if (SharedRepeatModel.isRepeatModelChanged) {
            ayaRepeatNumber = 1
            groupRepeatNumber = 1
            SharedRepeatModel.isRepeatModelChanged = false
        }
        val repeatModel = SharedRepeatModel.repeatModel
        if (repeatModel != null && (repeatModel.fromAyaId > currentAyaId || repeatModel.toAyaId < currentAyaId)) {
            groupRepeatNumber = 1
            ayaRepeatNumber = 1
            SharedRepeatModel.repeatModel = null
        }
    }

    /** Decides what to do now that the audio of [currentAyaId] completed, advancing the counters. */
    fun onCompletion(currentAyaId: Int): Decision {
        if (currentAyaId == Constants.Quran.NUM_OF_VERSES) return Decision.None
        checkSelectedAya(currentAyaId)
        val repeatModel = SharedRepeatModel.repeatModel
        return if (repeatModel != null && ayaRepeatNumber != repeatModel.ayaRepeatNum) {
            ++ayaRepeatNumber
            Decision.RepeatAya(repeatModel.delayTime)
        } else if (repeatModel != null && groupRepeatNumber != repeatModel.groupRepeatNum && currentAyaId == repeatModel.toAyaId) {
            ++groupRepeatNumber
            Decision.FinishGroup(repeatModel.delayTime)
        } else {
            Decision.PlayNext(repeatModel?.delayTime ?: 0)
        }
    }
}
