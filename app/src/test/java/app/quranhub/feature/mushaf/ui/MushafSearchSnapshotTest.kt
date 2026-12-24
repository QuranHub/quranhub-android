package app.quranhub.feature.mushaf.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import app.quranhub.core.data.model.SearchModel
import app.quranhub.core.data.model.TafseerModel
import app.quranhub.core.data.model.TopicCategory
import app.quranhub.core.ui.theme.QuranhubTheme
import app.quranhub.feature.mushaf.model.SearchFilters
import app.quranhub.feature.mushaf.model.TopicModel
import app.quranhub.feature.mushaf.viewmodel.SearchViewModel.SearchUiState
import app.quranhub.feature.mushaf.viewmodel.SubjectsViewModel.SubjectsUiState
import app.quranhub.feature.mushaf.viewmodel.TafseerViewModel.TafseerUiState
import app.quranhub.feature.mushaf.viewmodel.TopicViewModel.TopicAyasUiState
import app.quranhub.testutil.ArabicRtl
import app.quranhub.testutil.RightToLeft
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

private val Topics = SubjectsUiState(
    loading = false,
    subjects = listOf(
        TopicModel("Islam Provisions", listOf(TopicCategory("Prayer", 12, 1))),
        TopicModel("Human being", listOf(TopicCategory("Mind", 3, 2), TopicCategory("Description", 9, 3))),
        TopicModel("Belief and Believers", listOf(TopicCategory("Faith", 7, 4))),
    ),
)

private val ArabicTopics = SubjectsUiState(
    loading = false,
    subjects = listOf(
        TopicModel("أحكام الإسلام", listOf(TopicCategory("الصلاة", 12, 1))),
        TopicModel("الإنسان", listOf(TopicCategory("العقل", 3, 2))),
    ),
)

private val LongTafseer = "If you are on a journey and cannot find a scribe, pledge your goods (against the Loan); " +
    "and if one trusts the other, then let him who is trusted deliver the thing entrusted, and let him fear God, " +
    "his Lord. And do not conceal testimony, for he who conceals it has a sinful heart. God knows what you do."

private val Tafseers = TafseerUiState(
    loading = false,
    tafseerItems = listOf(
        TafseerModel("بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ", "In the name of Allah, most benevolent, ever-merciful.", "a"),
        TafseerModel("وَإِن كُنتُمْ عَلَىٰ سَفَرٍ وَلَمْ تَجِدُوا كَاتِبًا فَرِهَانٌ مَّقْبُوضَةٌ", LongTafseer, "b"),
        TafseerModel("الرَّحْمَٰنِ الرَّحِيمِ", "Most beneficent, ever-merciful,", "c"),
    ),
)

private val ArabicTafseers = TafseerUiState(
    loading = false,
    tafseerItems = listOf(
        TafseerModel("بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ", "أي أبتدئ قراءة القرآن باسم الله مستعينا به.", "a"),
        TafseerModel("الْحَمْدُ لِلَّهِ رَبِّ الْعَالَمِينَ", "الثناء على الله بصفاته التي كلُّها أوصاف كمال.", "b"),
    ),
)

private val Landscape = DeviceConfig.PIXEL_5.copy(
    screenWidth = DeviceConfig.PIXEL_5.screenHeight,
    screenHeight = DeviceConfig.PIXEL_5.screenWidth,
    orientation = ScreenOrientation.LANDSCAPE,
)

class MushafSearchSnapshotTest {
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

    @Test
    fun `topics`() = paparazzi.topics(Topics)

    @Test
    fun `topics loading`() = paparazzi.topics(SubjectsUiState())

    @Test
    fun `topic ayas`() = paparazzi.topicAyas(TopicAyasUiState(loading = false, ayahs = Ayas))

    @Test
    fun `topic ayas loading`() = paparazzi.topicAyas(TopicAyasUiState())

    @Test
    fun `tafsir`() = paparazzi.tafseer(Tafseers)

    @Test
    fun `tafsir loading`() = paparazzi.tafseer(TafseerUiState())
}

class MushafSearchLandscapeSnapshotTest {
    @get:Rule
    val paparazzi = snapshotPaparazzi(Landscape)

    @Test
    fun `search with filters in landscape`() =
        paparazzi.search(Results, query = "الله", filters = SearchFilters(juz = 1), filtersShown = true)
}

class MushafSearchArabicSnapshotTest {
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

    @Test
    fun `topics in Arabic`() = paparazzi.topics(ArabicTopics, rtl = true)

    @Test
    fun `topic ayas in Arabic`() =
        paparazzi.topicAyas(TopicAyasUiState(loading = false, ayahs = Ayas), title = "العقل", rtl = true)

    @Test
    fun `tafsir in Arabic`() = paparazzi.tafseer(
        ArabicTafseers,
        languageName = "العربية",
        suraName = "الفاتحة",
        bookName = "التفسير الميسر",
        rowsLeftToRight = false,
        rtl = true,
    )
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

private fun Paparazzi.topics(state: SubjectsUiState, rtl: Boolean = false) = screen(rtl) {
    TopicsScreen(state, {}, {}, {})
}

private fun Paparazzi.topicAyas(state: TopicAyasUiState, title: String = "Mind", rtl: Boolean = false) =
    screen(rtl) { TopicAyasScreen(state, title, {}, {}, {}) }

private fun Paparazzi.tafseer(
    state: TafseerUiState,
    languageName: String = "English",
    suraName: String = "Al-Baqarah",
    bookName: String = "English translation",
    rowsLeftToRight: Boolean = true,
    rtl: Boolean = false,
) = screen(rtl) {
    val language = if (rowsLeftToRight) "en" else "ar"
    TafseerScreen(
        state.copy(suraName = suraName, appLanguage = language, translationLanguage = language),
        languageName,
        bookName,
        {}, {}, {}, {}, {},
    )
}

private fun Paparazzi.screen(rtl: Boolean, content: @Composable () -> Unit) = snapshot {
    val themed = @Composable { QuranhubTheme(content = content) }
    if (rtl) RightToLeft(themed) else themed()
}
