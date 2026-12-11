package app.quranhub.feature.mushaf.model

/** The search screen's juz, sura, hizb and quarter filters; 0 means all. */
data class SearchFilters(
    val juz: Int = 0,
    val sura: Int = 0,
    val hizb: Int = 0,
    val quarter: Int = 0,
) {
    val canPickHizb: Boolean get() = juz != 0
    val canPickQuarter: Boolean get() = hizb != 0

    fun pickJuz(juz: Int): SearchFilters =
        if (juz == 0) SearchFilters() else copy(juz = juz, sura = 0)

    /** With a juz picked, the sura options list only that juz's suras, with no "all" entry. */
    fun pickSura(optionIndex: Int, juzSuras: List<Int>?): SearchFilters =
        copy(sura = if (juz == 0) optionIndex else juzSuras!![optionIndex])

    fun pickHizb(hizb: Int): SearchFilters =
        copy(hizb = hizb, quarter = if (hizb == 0) 0 else quarter)

    fun pickQuarter(quarter: Int): SearchFilters = copy(quarter = quarter)
}
