package app.quranhub.feature.onboarding

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.createSavedStateHandle
import app.quranhub.core.common.util.LocaleUtils.setAppLanguage
import app.quranhub.core.ui.util.appViewModel

/** The first-run wizard; [onAppLanguageChanged] must restart the app in the new language. */
@Composable
fun FirstTimeWizardDestination(onAppLanguageChanged: () -> Unit, onWizardFinished: () -> Unit) {
    val context = LocalContext.current
    FirstTimeWizardRoute(
        viewModel = appViewModel { FirstTimeWizardViewModel(it, createSavedStateHandle()) },
        onAppLanguageChanged = { langCode ->
            setAppLanguage(context, langCode)
            onAppLanguageChanged()
        },
        onWizardFinished = onWizardFinished,
    )
}
