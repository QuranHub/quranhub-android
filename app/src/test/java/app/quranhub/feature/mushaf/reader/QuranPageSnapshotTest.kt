package app.quranhub.feature.mushaf.reader

import android.graphics.BitmapFactory
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.BitmapPainter
import app.quranhub.core.common.util.QuranPageZoom
import app.quranhub.core.data.Constants.Quran.NUM_OF_PAGES
import app.quranhub.core.data.Constants.Recitation
import app.quranhub.core.ui.theme.QuranhubTheme
import app.quranhub.testutil.screen
import app.quranhub.testutil.snapshotPaparazzi
import org.junit.Rule
import org.junit.Test

private const val PAGE = 224

// Aya end markers of page 224 (x, y, xw, yw) from mushaf_metadata.db.
private val Page224Ayas = listOf(
    intArrayOf(362, 233, 254, 160),
    intArrayOf(229, 303, 156, 220),
    intArrayOf(387, 375, 247, 282),
    intArrayOf(494, 515, 360, 408),
    intArrayOf(85, 585, 539, 531),
    intArrayOf(85, 655, 46, 533),
    intArrayOf(85, 725, 539, 654),
    intArrayOf(84, 936, 539, 838),
    intArrayOf(85, 1076, 45, 907),
)

class QuranPageSnapshotTest {
    @get:Rule
    val paparazzi = snapshotPaparazzi()

    private fun pageImage(name: String) =
        BitmapPainter(javaClass.getResourceAsStream("/mushaf/$name")!!.use(BitmapFactory::decodeStream).asImageBitmap())

    /** Page 224 at the largest zoom, between a red page 223 and a blue page 225. */
    private fun zoomedPager(offsetFraction: Float) {
        val image = pageImage("hafs-224.jpg")
        paparazzi.screen {
            MushafPager(rememberPagerState(PAGE - 1, offsetFraction) { NUM_OF_PAGES }) { page ->
                QuranPage(
                    geometry = MushafPageGeometry(page, Recitation.HAFS_ID),
                    painter = when (page) {
                        PAGE -> image
                        PAGE - 1 -> ColorPainter(Color.Red)
                        else -> ColorPainter(Color.Blue)
                    },
                    status = PageImageStatus.Loaded,
                    ayaPoints = emptyList(),
                    selectedIndex = null,
                    nightMode = false,
                    zoom = QuranPageZoom.MAX_SCALE,
                    busy = false,
                    onTap = {},
                    onLongPress = { _, _ -> },
                )
            }
        }
    }

    private fun page(recitationId: Int, image: String, nightMode: Boolean) {
        val painter = pageImage(image)
        val geometry = MushafPageGeometry(PAGE, recitationId)
        val points: List<AyaPoint> = Page224Ayas.map { (x, y, xw, yw) -> geometry.ayaPoint(x, y, xw, yw) }
        paparazzi.snapshot {
            QuranhubTheme {
                QuranPage(
                    geometry = geometry,
                    painter = painter,
                    status = PageImageStatus.Loaded,
                    ayaPoints = points,
                    selectedIndex = 3,
                    nightMode = nightMode,
                    zoom = 1f,
                    busy = false,
                    onTap = {},
                    onLongPress = { _, _ -> },
                )
            }
        }
    }

    @Test
    fun `hafs page with a highlighted aya`() = page(Recitation.HAFS_ID, "hafs-224.jpg", nightMode = false)

    @Test
    fun `hafs page with a highlighted aya at night`() = page(Recitation.HAFS_ID, "hafs-224.jpg", nightMode = true)

    @Test
    fun `warsh page with a highlighted aya`() = page(Recitation.WARSH_ID, "warsh-224.png", nightMode = false)

    @Test
    fun `warsh page with a highlighted aya at night`() = page(Recitation.WARSH_ID, "warsh-224.png", nightMode = true)

    @Test
    fun `next page stays off a zoomed page`() = zoomedPager(offsetFraction = 0f)

    @Test
    fun `zoomed page stays off the previous page while swiping`() = zoomedPager(offsetFraction = -0.3f)

    @Test
    fun `page that failed to load shows the no internet message`() {
        paparazzi.snapshot {
            QuranhubTheme {
                QuranPage(
                    geometry = MushafPageGeometry(PAGE, Recitation.WARSH_ID),
                    painter = ColorPainter(Color.Transparent),
                    status = PageImageStatus.Failed,
                    ayaPoints = emptyList(),
                    selectedIndex = null,
                    nightMode = false,
                    zoom = 1f,
                    busy = false,
                    onTap = {},
                    onLongPress = { _, _ -> },
                )
            }
        }
    }
}
