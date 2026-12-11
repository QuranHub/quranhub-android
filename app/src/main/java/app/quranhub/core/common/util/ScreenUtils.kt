package app.quranhub.core.common.util

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import android.graphics.Point
import android.os.Build
import android.util.Log
import android.view.View
import app.quranhub.core.data.model.ScreenSize

object ScreenUtils {

    private val TAG = ScreenUtils::class.java.simpleName

    const val PORTRAIT_STATE = "PORTRAIT"
    const val LANDSCAPE_STATE = "LANDSCAPE"

    @JvmStatic
    fun getOrientationState(context: Context): String {
        val orientation = context.resources.configuration.orientation
        return if (orientation == Configuration.ORIENTATION_PORTRAIT) {
            PORTRAIT_STATE
        } else {
            LANDSCAPE_STATE
        }
    }

    @JvmStatic
    fun isPortrait(context: Context): Boolean {
        return getOrientationState(context) == PORTRAIT_STATE
    }

    /**
     * Gets the available screen width & height. Ignores the bottom system navigation bar (if exists).
     * Example: In PORTRAIT width:720, height:1184. In LANDSCAPE width:1184, height: 720.
     *
     * @param activity current activity reference.
     * @return ScreenSize instance holding width & height information.
     */
    fun getScreenSize(activity: Activity): ScreenSize {
        val windowManager = activity.windowManager
        val screenSize = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.currentWindowMetrics.bounds
            ScreenSize(bounds.width(), bounds.height())
        } else {
            val size = Point()
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.getSize(size)
            ScreenSize(size.x, size.y)
        }
        Log.d(
            TAG, "getScreenSize(): width = " + screenSize.width
                    + ", height = " + screenSize.height
        )
        return screenSize
    }

    fun isLayoutRtl(view: View): Boolean {
        return view.layoutDirection == View.LAYOUT_DIRECTION_RTL
    }
}