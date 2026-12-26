package app.quranhub.feature.mushaf.audio_manager

import app.quranhub.core.data.Constants
import app.quranhub.feature.mushaf.model.RepeatModel

/** Decides which aya follows the one that ended, counting the rounds of a repeat. */
class AyaRepeatPolicy {

    /** Play [ayaId] after [delaySeconds] of silence. */
    data class Next(val ayaId: Int, val delaySeconds: Int)

    private var repeat: RepeatModel? = null
    private var ayaRound = 1
    private var groupRound = 1

    /** The user started [repeat]. */
    fun start(repeat: RepeatModel) {
        this.repeat = repeat
        ayaRound = 1
        groupRound = 1
    }

    /** The user picked [ayaId]; a repeat goes on only from one of its own ayas. */
    fun onAyaPicked(ayaId: Int) {
        ayaRound = 1
        repeat?.let { if (ayaId !in it.fromAyaId..it.toAyaId) repeat = null }
    }

    /** The aya to play now that [ayaId] ended, or null after the Quran's last aya. */
    fun next(ayaId: Int): Next? {
        val repeat = repeat
        val delay = repeat?.delayTime ?: 0
        if (repeat != null && ayaRound < repeat.ayaRepeatNum) {
            ayaRound++
            return Next(ayaId, delay)
        }
        ayaRound = 1
        if (repeat != null && ayaId == repeat.toAyaId) {
            if (groupRound < repeat.groupRepeatNum) {
                groupRound++
                return Next(repeat.fromAyaId, delay)
            }
            this.repeat = null
        }
        return if (ayaId == Constants.Quran.NUM_OF_VERSES) null else Next(ayaId + 1, delay)
    }
}
