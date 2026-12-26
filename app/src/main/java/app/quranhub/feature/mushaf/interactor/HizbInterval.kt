package app.quranhub.feature.mushaf.interactor

/**
 * Pure maths mapping a (juz, hizb, quarter) selection onto the 1..240 hizb-quarter ids stored in
 * the Mushaf database. Each juz holds 8 hizb-quarters; its first hizb covers the first 4 and
 * its second hizb the last 4.
 */
internal object HizbInterval {

    /** First hizb-quarter id of [selectedHizb] (1 or 2) in [selectedJuz]. */
    fun start(selectedJuz: Int, selectedHizb: Int): Int {
        var startHizbInterval = (selectedJuz - 1) * 8 + 1
        if (selectedHizb == 2) {
            startHizbInterval += 4
        }
        return startHizbInterval
    }

    /** The 4 hizb-quarter ids covered by the whole of [selectedHizb] in [selectedJuz]. */
    fun hizbRange(selectedJuz: Int, selectedHizb: Int): IntRange {
        val startHizbInterval = start(selectedJuz, selectedHizb)
        return startHizbInterval..startHizbInterval + 3
    }

    /** The single hizb-quarter id of [selectedQuarter] (1..4) of [selectedHizb] in [selectedJuz]. */
    fun quarterId(selectedJuz: Int, selectedHizb: Int, selectedQuarter: Int): Int =
        start(selectedJuz, selectedHizb) + (selectedQuarter - 1)
}
