package app.quranhub.feature.mushaf.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import app.cash.paparazzi.Paparazzi
import app.quranhub.core.ui.theme.QuranhubTheme
import app.quranhub.testutil.ArabicRtl
import app.quranhub.testutil.RightToLeft
import app.quranhub.testutil.snapshotPaparazzi
import org.junit.Rule
import org.junit.Test

private val Suras = listOf("All suras", "Al-Fatiha", "Al-Baqara", "Al-Imran", "An-Nisa")
private val ArabicSuras = listOf("كل السور", "الفاتحة", "البقرة", "آل عمران", "النساء")

class MushafDialogsSnapshotTest {
    @get:Rule
    val paparazzi = snapshotPaparazzi()

    @Test
    fun `option picker`() = paparazzi.dialog(heightRatio = 0.7f) { OptionPicker(Suras, "Suras") }
}

class MushafDialogsArabicSnapshotTest {
    @get:Rule
    val paparazzi = snapshotPaparazzi(ArabicRtl)

    @Test
    fun `option picker in Arabic`() =
        paparazzi.dialog(heightRatio = 0.7f, rtl = true) { OptionPicker(ArabicSuras, "السور") }
}

@Composable
private fun OptionPicker(options: List<String>, title: String) {
    OptionPickerContent(title, filterOptions(options, ""), options[2], "", {}, {})
}

/** A dialog's content over a grey backdrop, sized as its window; null ratios wrap the content. */
private fun Paparazzi.dialog(
    widthRatio: Float? = 0.8f,
    heightRatio: Float? = null,
    rtl: Boolean = false,
    content: @Composable () -> Unit,
) = snapshot {
    val themed = @Composable {
        QuranhubTheme {
            Box(Modifier.fillMaxSize().background(Color.Gray), contentAlignment = Alignment.Center) {
                var modifier: Modifier = Modifier
                if (widthRatio != null) modifier = modifier.fillMaxWidth(widthRatio)
                if (heightRatio != null) modifier = modifier.fillMaxHeight(heightRatio)
                Box(modifier) { content() }
            }
        }
    }
    if (rtl) RightToLeft(themed) else themed()
}
