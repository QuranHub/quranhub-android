package app.quranhub.testutil

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import app.cash.paparazzi.detectEnvironment
import com.android.resources.LayoutDirection

/** JUnit category for Paparazzi snapshot tests; they run only with `-Ppaparazzi`. */
interface SnapshotTest

val ArabicRtl: DeviceConfig =
    DeviceConfig.PIXEL_5.copy(locale = "ar", layoutDirection = LayoutDirection.RTL)

/** Paparazzi pinned to render at SDK 36; AGP rejects `testOptions.targetSdk` on app modules. */
fun snapshotPaparazzi(deviceConfig: DeviceConfig = DeviceConfig.PIXEL_5): Paparazzi = Paparazzi(
    deviceConfig = deviceConfig,
    environment = detectEnvironment().copy(compileSdkVersion = 36),
)
