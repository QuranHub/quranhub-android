package app.quranhub.feature.onboarding

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.quranhub.core.common.base.BaseActivity
import app.quranhub.core.common.util.LocaleUtils.setAppLanguage
import app.quranhub.core.ui.theme.QuranhubTheme
import app.quranhub.feature.main.MainActivity

class FirstTimeWizardActivity : BaseActivity() {

    private val viewModel: FirstTimeWizardViewModel by viewModels {
        viewModelFactory {
            initializer {
                FirstTimeWizardViewModel(application)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            QuranhubTheme {
                FirstTimeWizardRoute(
                    viewModel = viewModel,
                    onAppLanguageChanged = { langCode ->
                        setAppLanguage(this, langCode)
                        restart()
                    },
                    onWizardFinished = {
                        startActivity(Intent(this, MainActivity::class.java))
                        finish()
                    },
                )
            }
        }
    }
}
