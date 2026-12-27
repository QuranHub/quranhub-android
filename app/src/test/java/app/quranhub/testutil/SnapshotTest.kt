package app.quranhub.testutil

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection as ComposeLayoutDirection
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import app.cash.paparazzi.detectEnvironment
import app.quranhub.core.ui.theme.QuranhubTheme
import com.android.resources.LayoutDirection
import com.android.resources.ScreenOrientation

val ArabicRtl: DeviceConfig =
    DeviceConfig.PIXEL_5.copy(locale = "ar", layoutDirection = LayoutDirection.RTL)

val Landscape: DeviceConfig = DeviceConfig.PIXEL_5.copy(
    screenWidth = DeviceConfig.PIXEL_5.screenHeight,
    screenHeight = DeviceConfig.PIXEL_5.screenWidth,
    orientation = ScreenOrientation.LANDSCAPE,
)

/** Paparazzi pinned to render at SDK 36; AGP rejects `testOptions.targetSdk` on app modules. */
fun snapshotPaparazzi(deviceConfig: DeviceConfig = DeviceConfig.PIXEL_5): Paparazzi = Paparazzi(
    deviceConfig = deviceConfig,
    environment = detectEnvironment().copy(compileSdkVersion = 36),
)

/** Paparazzi's RTL [DeviceConfig] doesn't reach Compose, so RTL snapshots wrap their content in this. */
@Composable
fun RightToLeft(content: @Composable () -> Unit) =
    CompositionLocalProvider(
        LocalLayoutDirection provides ComposeLayoutDirection.Rtl,
        content = content,
    )

/** A snapshot of [content] in the app's theme. */
fun Paparazzi.screen(rtl: Boolean = false, content: @Composable () -> Unit) = snapshot {
    val themed = @Composable { QuranhubTheme(content = content) }
    if (rtl) RightToLeft(themed) else themed()
}

/** A dialog's content over a grey backdrop, sized as its window; null ratios wrap the content. */
fun Paparazzi.dialog(
    widthRatio: Float? = 0.8f,
    heightRatio: Float? = null,
    rtl: Boolean = false,
    content: @Composable () -> Unit,
) = screen(rtl) {
    Box(Modifier.fillMaxSize().background(Color.Gray), contentAlignment = Alignment.Center) {
        var modifier: Modifier = Modifier
        if (widthRatio != null) modifier = modifier.fillMaxWidth(widthRatio)
        if (heightRatio != null) modifier = modifier.fillMaxHeight(heightRatio)
        Box(modifier) { content() }
    }
}
