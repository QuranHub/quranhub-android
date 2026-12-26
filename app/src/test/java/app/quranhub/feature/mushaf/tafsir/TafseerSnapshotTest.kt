package app.quranhub.feature.mushaf.tafsir

import app.cash.paparazzi.Paparazzi
import app.quranhub.core.data.model.TafseerModel
import app.quranhub.feature.mushaf.tafsir.TafseerViewModel.TafseerUiState
import app.quranhub.testutil.ArabicRtl
import app.quranhub.testutil.screen
import app.quranhub.testutil.snapshotPaparazzi
import org.junit.Rule
import org.junit.Test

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

class TafseerSnapshotTest {
    @get:Rule
    val paparazzi = snapshotPaparazzi()

    @Test
    fun `tafsir`() = paparazzi.tafseer(Tafseers)

    @Test
    fun `tafsir loading`() = paparazzi.tafseer(TafseerUiState())
}

class TafseerArabicSnapshotTest {
    @get:Rule
    val paparazzi = snapshotPaparazzi(ArabicRtl)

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
