package app.quranhub.feature.mushaf.common

import androidx.compose.runtime.Composable
import app.quranhub.testutil.ArabicRtl
import app.quranhub.testutil.dialog
import app.quranhub.testutil.snapshotPaparazzi
import org.junit.Rule
import org.junit.Test

private val Suras = listOf("All suras", "Al-Fatiha", "Al-Baqara", "Al-Imran", "An-Nisa")

private val ArabicSuras = listOf("كل السور", "الفاتحة", "البقرة", "آل عمران", "النساء")

class OptionPickerSnapshotTest {
    @get:Rule
    val paparazzi = snapshotPaparazzi()

    @Test
    fun `option picker`() = paparazzi.dialog(heightRatio = 0.7f) { OptionPicker(Suras, "Suras") }
}

class OptionPickerArabicSnapshotTest {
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
