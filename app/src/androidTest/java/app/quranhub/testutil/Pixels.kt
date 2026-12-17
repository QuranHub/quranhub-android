package app.quranhub.testutil

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import kotlin.math.abs

/** How many pixels are within [tolerance] of [color] on each RGB channel. */
fun ImageBitmap.count(color: Color, tolerance: Float = 4 / 255f): Int {
    val pixels = toPixelMap()
    var count = 0
    for (x in 0 until width) for (y in 0 until height) {
        val p = pixels[x, y]
        if (abs(p.red - color.red) <= tolerance && abs(p.green - color.green) <= tolerance && abs(p.blue - color.blue) <= tolerance) count++
    }
    return count
}
