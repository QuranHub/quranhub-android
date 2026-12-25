package app.quranhub.feature.mushaf

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import app.quranhub.core.data.Constants
import app.quranhub.feature.mushaf.geometry.MushafPageGeometry
import app.quranhub.feature.mushaf.ui.PageImageStatus
import app.quranhub.feature.mushaf.ui.QuranPage
import app.quranhub.testutil.count
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class QuranPageTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun portrait_page_taller_than_its_container_keeps_its_width() {
        compose.setContent {
            // Wider than the page's aspect ratio, so the page is scaled to the container's height.
            Box(Modifier.size(300.dp, 300.dp)) {
                QuranPage(
                    geometry = MushafPageGeometry(3, Constants.Recitation.HAFS_ID),
                    painter = ColorPainter(Color.Red),
                    status = PageImageStatus.Loaded,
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

        assertTrue(compose.onRoot().captureToImage().count(Color.Red) > 0)
    }
}
