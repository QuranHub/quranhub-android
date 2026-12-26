package app.quranhub.feature.mushaf.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.Paparazzi
import app.quranhub.core.data.Constants.Recitation
import app.quranhub.core.data.model.QuranPageInfo
import app.quranhub.core.ui.theme.QuranhubTheme
import app.quranhub.feature.mushaf.geometry.MushafPageGeometry
import app.quranhub.feature.mushaf.viewmodel.MushafViewModel.AudioPopup
import app.quranhub.feature.mushaf.viewmodel.MushafViewModel.MushafUiState
import app.quranhub.feature.mushaf.viewmodel.MushafViewModel.ShowcaseStep
import app.quranhub.feature.mushaf.viewmodel.MushafViewModel.TranslationPanel
import app.quranhub.testutil.ArabicRtl
import app.quranhub.testutil.RightToLeft
import app.quranhub.testutil.snapshotPaparazzi
import org.junit.Rule
import org.junit.Test

private val Reader = MushafUiState(
    page = 224,
    zoom = 1f,
    nightMode = false,
    pageInfo = QuranPageInfo(juz = 11, sura = 10),
    pageSuras = ArrayList((0..224).map { arrayListOf(10) }),
)

private val Tafseer = TranslationPanel(
    open = true,
    text = "إِنَّ الَّذِينَ لَا يَرْجُونَ لِقَاءَنَا وَرَضُوا بِالْحَيَاةِ الدُّنْيَا وَاطْمَأَنُّوا بِهَا " +
        "إن الذين لا يطمعون في لقائنا في الآخرة للحساب، ورضوا بالحياة الدنيا عوضًا عن الآخرة.",
    bookName = "Al-Muyassar",
    canStep = true,
)

private val ArabicTafseer = Tafseer.copy(bookName = "المُيسّر")

class MushafReaderSnapshotTest {
    @get:Rule
    val paparazzi = snapshotPaparazzi()

    @Test
    fun `reader with the bars shown`() = paparazzi.reader(Reader)

    @Test
    fun `reader with the bars shown at night`() = paparazzi.reader(Reader.copy(nightMode = true))

    @Test
    fun `reader with the bars hidden`() = paparazzi.reader(Reader.copy(barsVisible = false))

    @Test
    fun `reader with the bars hidden while seeking`() =
        paparazzi.reader(Reader.copy(barsVisible = false, seekPage = 224))

    @Test
    fun `reader with the translation panel open`() = paparazzi.reader(Reader.copy(translation = Tafseer))

    @Test
    fun `reader with the translation panel loading`() =
        paparazzi.reader(Reader.copy(translation = TranslationPanel(open = true, loading = true, bookName = "Al-Muyassar")))

    @Test
    fun `showcase on the sura name`() = paparazzi.reader(Reader.copy(showcase = ShowcaseStep.SuraName))

    @Test
    fun `showcase on the page`() = paparazzi.reader(Reader.copy(showcase = ShowcaseStep.Page))

    @Test
    fun `aya audio popup`() = paparazzi.audioPopup(AudioPopup(open = true))

    @Test
    fun `aya audio popup playing an aya with a recording`() =
        paparazzi.audioPopup(AudioPopup(open = true, playing = true, hasRecorder = true))
}

class MushafReaderArabicSnapshotTest {
    @get:Rule
    val paparazzi = snapshotPaparazzi(ArabicRtl)

    @Test
    fun `reader with the bars shown in Arabic`() = paparazzi.reader(Reader, rtl = true)

    @Test
    fun `reader with the bars hidden in Arabic`() = paparazzi.reader(Reader.copy(barsVisible = false), rtl = true)

    @Test
    fun `reader with the translation panel open in Arabic`() =
        paparazzi.reader(Reader.copy(translation = ArabicTafseer), rtl = true)

    @Test
    fun `showcase on the sura name in Arabic`() =
        paparazzi.reader(Reader.copy(showcase = ShowcaseStep.SuraName), rtl = true)

    @Test
    fun `showcase on the page in Arabic`() = paparazzi.reader(Reader.copy(showcase = ShowcaseStep.Page), rtl = true)

    @Test
    fun `aya audio popup in Arabic`() = paparazzi.audioPopup(AudioPopup(open = true), rtl = true)
}

private fun Paparazzi.reader(state: MushafUiState, rtl: Boolean = false) = themed(rtl) {
    val bitmap = javaClass.getResourceAsStream("/mushaf/hafs-224.jpg")!!.use(BitmapFactory::decodeStream)
    MushafReaderScreen(state, showAudioPopup = false, showSeekbar = true, onAction = {}) {
        QuranPage(
            geometry = MushafPageGeometry(224, Recitation.HAFS_ID),
            painter = BitmapPainter(bitmap.asImageBitmap()),
            status = PageImageStatus.Loaded,
            ayaPoints = emptyList(),
            selectedIndex = null,
            nightMode = false,
            zoom = 1f,
            busy = false,
            onTap = {},
            onLongPress = { _, _ -> },
        )
    }
}

/** The popup's content; Paparazzi doesn't render a `Popup` window. */
private fun Paparazzi.audioPopup(popup: AudioPopup, rtl: Boolean = false) = themed(rtl) {
    Box(Modifier.background(Color.White).padding(16.dp)) { AyaAudioBar(popup) {} }
}

private fun Paparazzi.themed(rtl: Boolean, content: @Composable () -> Unit) = snapshot {
    val themed = @Composable { QuranhubTheme(content = content) }
    if (rtl) RightToLeft(themed) else themed()
}
