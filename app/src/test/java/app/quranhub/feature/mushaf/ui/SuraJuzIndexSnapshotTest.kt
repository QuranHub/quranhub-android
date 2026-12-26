package app.quranhub.feature.mushaf.ui

import app.cash.paparazzi.Paparazzi
import app.quranhub.core.data.model.HizbQuarterDataModel
import app.quranhub.feature.mushaf.model.SuraIndexModelMapper
import app.quranhub.feature.mushaf.viewmodel.JuzIndexViewModel.Companion.ALL_JUZ
import app.quranhub.feature.mushaf.viewmodel.JuzIndexViewModel.JuzIndexUiState
import app.quranhub.feature.mushaf.viewmodel.SuraIndexViewModel.SuraIndexUiState
import app.quranhub.testutil.ArabicRtl
import app.quranhub.testutil.screen
import app.quranhub.testutil.snapshotPaparazzi
import org.junit.Rule
import org.junit.Test

private val Suras = SuraIndexUiState(
    loading = false,
    items = listOf(
        SuraIndexModelMapper("1", "Al-Fatihah", "1", "1", "Makki", "7"),
        SuraIndexModelMapper("2", "Al-Baqarah", "1", "2", "Madani", "286"),
        SuraIndexModelMapper("3", "Al 'Imran", "3", "50", "Madani", "200"),
    ),
)

private val ArabicSuras = SuraIndexUiState(
    loading = false,
    items = listOf(
        SuraIndexModelMapper("١", "الفاتحة", "١", "١", "مكية", "٧"),
        SuraIndexModelMapper("٢", "البقرة", "١", "٢", "مدنية", "٢٨٦"),
    ),
)

private val Quarters = JuzIndexUiState(
    loading = false,
    items = listOf(
        HizbQuarterDataModel(1, 1, "بسم الله الرحمن الرحيم", 1, 5, 1, 1, 1),
        HizbQuarterDataModel(2, 26, "إن الله لا يستحيي أن يضرب مثلا ما بعوضة فما فوقها", 5, 7, 1, 1, 2),
        HizbQuarterDataModel(2, 44, "أتأمرون الناس بالبر وتنسون أنفسكم وأنتم تتلون الكتاب", 7, 9, 1, 1, 3),
        HizbQuarterDataModel(2, 60, "وإذ استسقى موسى لقومه فقلنا اضرب بعصاك الحجر", 9, 11, 1, 1, 4),
        HizbQuarterDataModel(2, 75, "أفتطمعون أن يؤمنوا لكم وقد كان فريق منهم", 11, 14, 1, 2, 1),
    ),
)

class SuraJuzIndexSnapshotTest {
    @get:Rule
    val paparazzi = snapshotPaparazzi()

    @Test
    fun `sura index`() = paparazzi.index(SURA_INDEX_TAB, Suras)

    @Test
    fun `sura index with no search match`() = paparazzi.index(SURA_INDEX_TAB, Suras, query = "xyz")

    @Test
    fun `juz index`() = paparazzi.index(JUZ_INDEX_TAB, Suras)
}

class SuraJuzIndexArabicSnapshotTest {
    @get:Rule
    val paparazzi = snapshotPaparazzi(ArabicRtl)

    @Test
    fun `sura index in Arabic`() = paparazzi.index(SURA_INDEX_TAB, ArabicSuras, rtl = true)

    @Test
    fun `juz index in Arabic`() = paparazzi.index(JUZ_INDEX_TAB, ArabicSuras, rtl = true)
}

private fun Paparazzi.index(tab: Int, suras: SuraIndexUiState, query: String = "", rtl: Boolean = false) =
    screen(rtl) {
        SuraJuzIndexScreen(
            selectedTab = tab,
            query = query,
            suraState = suras,
            juzState = Quarters,
            juzFilter = ALL_JUZ,
            onMenuClick = {},
            onTabSelected = {},
            onQueryChange = {},
            onFilterClick = {},
            onSuraClick = {},
            onQuarterClick = {},
        )
    }
