package app.quranhub.core.ui.util

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.compose.viewModel

/** The current owner's [VM], built by [create] from the application on first use. */
@Composable
inline fun <reified VM : ViewModel> appViewModel(
    key: String? = null,
    noinline create: CreationExtras.(Application) -> VM,
): VM {
    val application = LocalContext.current.applicationContext as Application
    return viewModel(key = key) { create(application) }
}
