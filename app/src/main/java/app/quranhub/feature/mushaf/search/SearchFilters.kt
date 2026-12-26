package app.quranhub.feature.mushaf.search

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
    fun pickSura(optionIndex: Int, juzSuras: List<Int>): SearchFilters =
        if (juz == 0) copy(sura = optionIndex) else juzSuras.getOrNull(optionIndex)?.let { copy(sura = it) } ?: this

    fun pickHizb(hizb: Int): SearchFilters =
        copy(hizb = hizb, quarter = if (hizb == 0) 0 else quarter)

    fun pickQuarter(quarter: Int): SearchFilters = copy(quarter = quarter)

    fun juzChoices(allJuz: String, juzNames: List<String>): FilterChoices =
        FilterChoices(listOf(allJuz) + juzNames, if (juz == 0) allJuz else juzNames[juz - 1])

    fun suraChoices(allSuras: String, suraNames: List<String>, juzSuras: List<Int>): FilterChoices =
        FilterChoices(
            if (juz == 0) listOf(allSuras) + suraNames else juzSuras.map { suraNames[it - 1] },
            if (sura == 0) allSuras else suraNames[sura - 1],
        )
}

/** A filter dialog's options and the one shown as selected. */
data class FilterChoices(val options: List<String>, val selected: String)

enum class SearchFilter { Juz, Sura, Hizb, Quarter }
