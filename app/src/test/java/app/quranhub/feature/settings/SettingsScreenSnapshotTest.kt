package app.quranhub.feature.settings

import app.quranhub.core.ui.theme.QuranhubTheme
import app.quranhub.feature.settings.SettingsViewModel.SettingsUiState
import app.quranhub.testutil.ArabicRtl
import app.quranhub.testutil.SnapshotTest
import app.quranhub.testutil.snapshotPaparazzi
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

@Category(SnapshotTest::class)
class SettingsScreenSnapshotTest {

    @get:Rule
    val paparazzi = snapshotPaparazzi()

    @Test
    fun `loaded settings`() = snapshot(
        SettingsUiState(
            appLangName = "English",
            translationLangName = "English",
            screenReadingBacklight = true,
            lastReadPage = false,
            recitationName = "Hafs from Asim",
            reciterName = "Mishary Alafasy",
        )
    )

    @Test
    fun `nothing loaded yet`() = snapshot(SettingsUiState())

    private fun snapshot(state: SettingsUiState) = paparazzi.snapshot {
        QuranhubTheme {
            SettingsScreen(state, {}, {}, {}, {}, {}, {}, {}, {})
        }
    }
}

@Category(SnapshotTest::class)
class SettingsScreenArabicSnapshotTest {

    @get:Rule
    val paparazzi = snapshotPaparazzi(ArabicRtl)

    @Test
    fun `loaded settings in Arabic`() = paparazzi.snapshot {
        QuranhubTheme {
            SettingsScreen(
                SettingsUiState(
                    appLangName = "العربية",
                    translationLangName = "العربية",
                    screenReadingBacklight = true,
                    lastReadPage = true,
                    recitationName = "حفص عن عاصم",
                    reciterName = "مشاري العفاسي",
                ),
                {}, {}, {}, {}, {}, {}, {}, {},
            )
        }
    }
}
