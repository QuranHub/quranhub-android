package app.quranhub.feature.mushaf.interactor

/**
 * Pure maths mapping a (juz, hezb, quarter) selection onto the 1..240 hizb-quarter ids stored in
 * the Mushaf database. Each juz holds 8 hizb-quarters; its first hezb covers the first 4 and
 * its second hezb the last 4.
 */
internal object HezbInterval {

    /** First hizb-quarter id of [selectedHezb] (1 or 2) in [selectedJuz]. */
    fun start(selectedJuz: Int, selectedHezb: Int): Int {
        var startHezbInterval = (selectedJuz - 1) * 8 + 1
        if (selectedHezb == 2) {
            startHezbInterval += 4
        }
        return startHezbInterval
    }

    /** The 4 hizb-quarter ids covered by the whole of [selectedHezb] in [selectedJuz]. */
    fun hezbRange(selectedJuz: Int, selectedHezb: Int): IntRange {
        val startHezbInterval = start(selectedJuz, selectedHezb)
        return startHezbInterval..startHezbInterval + 3
    }

    /** The single hizb-quarter id of [selectedQuarter] (1..4) of [selectedHezb] in [selectedJuz]. */
    fun quarterId(selectedJuz: Int, selectedHezb: Int, selectedQuarter: Int): Int =
        start(selectedJuz, selectedHezb) + (selectedQuarter - 1)
}
