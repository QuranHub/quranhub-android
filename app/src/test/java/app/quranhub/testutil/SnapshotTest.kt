package app.quranhub.testutil

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection as ComposeLayoutDirection
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import app.cash.paparazzi.detectEnvironment
import com.android.resources.LayoutDirection

val ArabicRtl: DeviceConfig =
    DeviceConfig.PIXEL_5.copy(locale = "ar", layoutDirection = LayoutDirection.RTL)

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
