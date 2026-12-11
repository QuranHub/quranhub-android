package app.quranhub.core.common.util

import android.content.Context
import android.content.res.Configuration

object ScreenUtils {

    @JvmStatic
    fun isPortrait(context: Context): Boolean =
        context.resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT
}
