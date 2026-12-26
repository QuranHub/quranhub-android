package app.quranhub.feature.mushaf.ui

import androidx.compose.foundation.layout.Column
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import app.quranhub.core.data.model.SearchModel
import app.quranhub.feature.mushaf.model.SearchFilters
import app.quranhub.feature.mushaf.viewmodel.SearchViewModel.SearchUiState
import app.quranhub.testutil.ArabicRtl
import app.quranhub.testutil.screen
import app.quranhub.testutil.snapshotPaparazzi
import com.android.resources.ScreenOrientation
import org.junit.Rule
import org.junit.Test

private val Ayas = listOf(
    SearchModel(1, 1, "بسم الله الرحمن الرحيم", "بسم الله الرحمن الرحيم", 1, 1, 1, 1, 1),
    SearchModel(14, 2, "ختم الله على قلوبهم وعلى سمعهم", "ختم الله على قلوبهم وعلى سمعهم وعلى أبصارهم غشاوة", 3, 7, 1, 1, 1),
    SearchModel(82, 2, "أفتطمعون أن يؤمنوا لكم", "أفتطمعون أن يؤمنوا لكم وقد كان فريق منهم يسمعون كلام الله", 11, 75, 1, 2, 1),
)

private val Results = SearchUiState(results = Ayas)

private val Landscape = DeviceConfig.PIXEL_5.copy(
    screenWidth = DeviceConfig.PIXEL_5.screenHeight,
    screenHeight = DeviceConfig.PIXEL_5.screenWidth,
    orientation = ScreenOrientation.LANDSCAPE,
)

class SearchSnapshotTest {
    @get:Rule
    val paparazzi = snapshotPaparazzi()

    @Test
    fun `search empty`() = paparazzi.search(SearchUiState(results = emptyList()))

    @Test
    fun `search results`() = paparazzi.search(Results, query = "الله")

    @Test
    fun `search with filters`() =
        paparazzi.search(Results, query = "الله", filters = SearchFilters(juz = 1, sura = 2, hizb = 2), filtersShown = true)

    @Test
    fun `search loading`() = paparazzi.search(SearchUiState(loading = true), query = "الله")

    @Test
    fun `search result counts`() = paparazzi.resultCounts(1, 3, 25)
}

class SearchLandscapeSnapshotTest {
    @get:Rule
    val paparazzi = snapshotPaparazzi(Landscape)

    @Test
    fun `search with filters in landscape`() =
        paparazzi.search(Results, query = "الله", filters = SearchFilters(juz = 1), filtersShown = true)
}

class SearchArabicSnapshotTest {
    @get:Rule
    val paparazzi = snapshotPaparazzi(ArabicRtl)

    @Test
    fun `search with filters in Arabic`() =
        paparazzi.search(Results, query = "الله", filtersShown = true, rtl = true)

    @Test
    fun `search empty in Arabic`() = paparazzi.search(SearchUiState(results = emptyList()), rtl = true)

    /** One count per Arabic plural form: one, two, few, many and other. */
    @Test
    fun `search result counts in Arabic`() = paparazzi.resultCounts(1, 2, 3, 11, 100, rtl = true)
}

private fun Paparazzi.search(
    state: SearchUiState,
    query: String = "",
    filters: SearchFilters = SearchFilters(),
    filtersShown: Boolean = false,
    rtl: Boolean = false,
) = screen(rtl) {
    SearchScreen(state, query, filters, filtersShown, {}, {}, {}, {}, {})
}

private fun Paparazzi.resultCounts(vararg counts: Int, rtl: Boolean = false) = screen(rtl) {
    Column { counts.forEach { SearchResultCount(it) } }
}
