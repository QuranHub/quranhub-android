package app.quranhub.feature.onboarding

import app.cash.paparazzi.Paparazzi
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import app.quranhub.core.ui.theme.QuranhubTheme
import app.quranhub.feature.onboarding.FirstTimeWizardViewModel.Companion.FIRST_STEP
import app.quranhub.feature.onboarding.FirstTimeWizardViewModel.Companion.LAST_STEP
import app.quranhub.feature.onboarding.FirstTimeWizardViewModel.Companion.TRANSLATIONS_STEP
import app.quranhub.feature.onboarding.FirstTimeWizardViewModel.WizardUiState
import app.quranhub.testutil.ArabicRtl
import app.quranhub.testutil.snapshotPaparazzi
import org.junit.Rule
import org.junit.Test

private val Selections = WizardUiState(appLangIndex = 0, translationLangIndex = 0, recitationIndex = 1)

// Paparazzi's RTL DeviceConfig doesn't reach Compose's LocalLayoutDirection, so set it explicitly.
private fun Paparazzi.snapshotStep(
    step: Int,
    layoutDirection: LayoutDirection = LayoutDirection.Ltr,
) = snapshot {
    CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
        QuranhubTheme {
            FirstTimeWizardScreen(
                step = step,
                state = Selections,
                searchQuery = "",
                nextEnabled = true,
                onStepSelected = {},
                onSearchQueryChange = {},
                onAppLanguageSelected = {},
                onTranslationLanguageSelected = {},
                onRecitationSelected = {},
                onBackClick = {},
                onNextClick = {},
            )
        }
    }
}

class FirstTimeWizardScreenSnapshotTest {

    @get:Rule
    val paparazzi = snapshotPaparazzi()

    @Test
    fun `app language step`() = paparazzi.snapshotStep(FIRST_STEP)

    @Test
    fun `translation language step`() = paparazzi.snapshotStep(TRANSLATIONS_STEP)

    @Test
    fun `recitation step`() = paparazzi.snapshotStep(LAST_STEP)
}

class FirstTimeWizardScreenArabicSnapshotTest {

    @get:Rule
    val paparazzi = snapshotPaparazzi(ArabicRtl)

    @Test
    fun `app language step in Arabic`() = paparazzi.snapshotStep(FIRST_STEP, LayoutDirection.Rtl)

    @Test
    fun `translation language step in Arabic`() =
        paparazzi.snapshotStep(TRANSLATIONS_STEP, LayoutDirection.Rtl)

    @Test
    fun `recitation step in Arabic`() = paparazzi.snapshotStep(LAST_STEP, LayoutDirection.Rtl)
}
