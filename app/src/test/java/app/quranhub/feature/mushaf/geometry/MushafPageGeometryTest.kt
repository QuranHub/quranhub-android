package app.quranhub.feature.mushaf.geometry

import app.quranhub.core.data.Constants.Recitation.HAFS_ID
import app.quranhub.core.data.Constants.Recitation.WARSH_ID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MushafPageGeometryTest {

    private data class Metrics(
        val lineHeight: Double, val top: Double, val start: Double, val end: Double, val margin: Int
    )

    private fun geometry(recitation: Int, page: Int) =
        MushafPageGeometry(page, recitation)

    // Container widths of twice the original image width give a scale factor of exactly 2.
    private fun hafsPage3() = geometry(HAFS_ID, 3).apply { measure(1614, 1000, isPortrait = false) }

    private fun MushafPageGeometry.metrics() = Metrics(lineHeight, top, start, end, margin)

    @Test
    fun `hafs page image is scaled to the container width`() {
        val size = geometry(HAFS_ID, 3).measure(1614, 1000, isPortrait = false)
        assertEquals(ImageSize(1614, 2410), size)
    }

    @Test
    fun `hafs regular page metrics scale with the image`() {
        assertEquals(Metrics(140.0, 150.0, 158.0, 1458.0, 10), hafsPage3().metrics())
    }

    @Test
    fun `hafs first two pages use their own image size and metrics`() {
        val geometry = geometry(HAFS_ID, 1)
        val size = geometry.measure(1686, 1000, isPortrait = false)
        assertEquals(ImageSize(1686, 2280), size)
        assertEquals(Metrics(100.0, 780.0, 436.0, 1256.0, 5), geometry.metrics())
    }

    @Test
    fun `hafs page 2 shares page 1 metrics`() {
        val geometry = geometry(HAFS_ID, 2).apply { measure(1686, 1000, isPortrait = false) }
        assertEquals(Metrics(100.0, 780.0, 436.0, 1256.0, 5), geometry.metrics())
    }

    @Test
    fun `warsh regular page metrics scale with the image`() {
        val geometry = geometry(WARSH_ID, 3)
        val size = geometry.measure(1240, 1000, isPortrait = false)
        assertEquals(ImageSize(1240, 2010), size)
        assertEquals(Metrics(126.0, 84.0, 82.0, 1160.0, 5), geometry.metrics())
    }

    @Test
    fun `warsh page 1 metrics`() {
        val geometry = geometry(WARSH_ID, 1).apply { measure(1240, 1000, isPortrait = false) }
        assertEquals(Metrics(74.0, 756.0, 340.0, 908.0, 8), geometry.metrics())
    }

    @Test
    fun `warsh page 2 starts its lines at a different x than page 1`() {
        val geometry = geometry(WARSH_ID, 2).apply { measure(1240, 1000, isPortrait = false) }
        assertEquals(Metrics(74.0, 756.0, 296.0, 908.0, 8), geometry.metrics())
    }

    @Test
    fun `scale factor is container width over original image width`() {
        val geometry = geometry(HAFS_ID, 3).apply { measure(1080, 2000, isPortrait = false) }
        assertEquals((1080f / 807).toDouble(), geometry.scaleFactor, 0.0)
    }

    @Test
    fun `container as wide as the image shows it unscaled`() {
        val geometry = geometry(HAFS_ID, 3)
        assertEquals(ImageSize(807, 1205), geometry.measure(807, 2000, isPortrait = true))
        assertEquals(1.0, geometry.scaleFactor, 0.0)
    }

    @Test
    fun `portrait page that fits its container keeps the width scale`() {
        val geometry = geometry(HAFS_ID, 3)
        val size = geometry.measure(1614, 3000, isPortrait = true)
        assertEquals(ImageSize(1614, 2410), size)
        assertEquals(2.0, geometry.scaleFactor, 0.0)
    }

    @Test
    fun `landscape page taller than its container is not shrunk`() {
        val size = geometry(HAFS_ID, 3).measure(1614, 1205, isPortrait = false)
        assertEquals(ImageSize(1614, 2410), size)
    }

    @Test
    fun `portrait page taller than its container shrinks the scale to fit the height`() {
        val geometry = geometry(HAFS_ID, 3)
        val size = geometry.measure(1614, 1205, isPortrait = true)
        assertEquals(1205, size.height)
        assertEquals(1.0, geometry.scaleFactor, 0.0)
    }

    @Test
    fun `portrait page taller than its container shrinks its width by the same ratio`() {
        val size = geometry(HAFS_ID, 3).measure(1614, 1205, isPortrait = true)
        assertEquals(ImageSize(807, 1205), size)
    }

    @Test
    fun `hafs uses the x and y coordinates`() {
        assertEquals(AyaPoint(1, 2), geometry(HAFS_ID, 3).ayaPoint(1, 2, 3, 4))
    }

    @Test
    fun `warsh uses the xw and yw coordinates`() {
        assertEquals(AyaPoint(3, 4), geometry(WARSH_ID, 3).ayaPoint(1, 2, 3, 4))
    }

    // Scaled to 2x: A ends on the line spanning y 180..320 at x 800, B on 320..460 at x 1200.
    private val ayaA = AyaPoint(400, 100)
    private val ayaB = AyaPoint(600, 170)

    @Test
    fun `touch right of an aya end marker on its line selects that aya`() {
        assertEquals(0, hafsPage3().hitTest(listOf(ayaA, ayaB), 900, 300))
    }

    @Test
    fun `touch left of an aya end marker on its line selects the next aya`() {
        assertEquals(1, hafsPage3().hitTest(listOf(ayaA, ayaB), 700, 300))
    }

    @Test
    fun `touch on a line above the end marker line selects that aya`() {
        assertEquals(0, hafsPage3().hitTest(listOf(ayaA, ayaB), 100, 150))
    }

    @Test
    fun `touch below every aya selects nothing`() {
        assertNull(hafsPage3().hitTest(listOf(ayaA, ayaB), 900, 1000))
    }

    @Test
    fun `highlight spans from the aya marker back to the previous aya marker`() {
        val lines = hafsPage3().highlightLines(ayaB, ayaA)
        assertEquals(
            listOf(LineRect(1200, 320, 258, 140), LineRect(158, 180, 642, 140)),
            lines
        )
    }

    @Test
    fun `highlight of the first aya runs from the page top line`() {
        assertEquals(listOf(LineRect(800, 180, 658, 140)), hafsPage3().highlightLines(ayaA, null))
    }

    @Test
    fun `warsh landscape highlight sits on the aya's lines of the width-fitted page`() {
        // Page 224 aya 23 ends at (360, 408) and aya 22 at (247, 282), from mushaf_metadata.db; scaled to 2x.
        val geometry = geometry(WARSH_ID, 224).apply { measure(1240, 600, isPortrait = false) }
        assertEquals(
            listOf(LineRect(720, 806, 440, 126), LineRect(82, 680, 1078, 126), LineRect(82, 554, 412, 126)),
            geometry.highlightLines(AyaPoint(360, 408), AyaPoint(247, 282))
        )
    }

    @Test
    fun `highlight is empty before the page is measured`() {
        assertEquals(emptyList<LineRect>(), geometry(HAFS_ID, 3).highlightLines(ayaB, ayaA))
    }

    @Test
    fun `actions menu sits a line and a fifth below the top of the aya line`() {
        assertEquals(488, hafsPage3().actionsMenuOffsetY(ayaB))
    }

    private val low = AyaPoint(400, 1000)
    private val beforeLow = AyaPoint(500, 860)
    private val linesOfLow = hafsPage3().highlightLines(low, beforeLow)
    private val topOfLow = linesOfLow.minOf { it.top }
    private val bottomOfLow = linesOfLow.maxOf { it.top + it.height }

    private fun MushafPageGeometry.scrollToLow(scroll: Int, zoom: Float = 1f) =
        scrollToShow(low, beforeLow, scroll, viewport = 1600, zoom)

    @Test
    fun `an aya that shows clear of the bars needs no scroll`() {
        assertNull(hafsPage3().scrollToLow(scroll = topOfLow - 400))
        assertNull(hafsPage3().scrollToLow(scroll = bottomOfLow - 1000))
    }

    @Test
    fun `an aya partly under the top bar is scrolled below it`() {
        assertEquals(topOfLow - 400, hafsPage3().scrollToLow(scroll = topOfLow - 399))
    }

    @Test
    fun `an aya partly under the bottom panel is scrolled below the top bar`() {
        assertEquals(topOfLow - 400, hafsPage3().scrollToLow(scroll = bottomOfLow - 1001))
    }

    @Test
    fun `an aya at the page's top is scrolled to the page's start`() {
        assertEquals(0, hafsPage3().scrollToShow(ayaA, null, scroll = 900, viewport = 1000, zoom = 1f))
    }

    @Test
    fun `a page zoomed around its centre is scrolled to where the aya moved`() {
        assertEquals(
            (1205 + (topOfLow - 1205) * 1.5f - 400).toInt(), hafsPage3().scrollToLow(scroll = 0, zoom = 1.5f),
        )
    }

    @Test
    fun `nothing is scrolled to before the page is measured`() {
        assertNull(geometry(HAFS_ID, 3).scrollToLow(scroll = 5000))
    }
}
