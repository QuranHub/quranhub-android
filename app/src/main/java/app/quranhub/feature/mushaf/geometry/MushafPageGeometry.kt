package app.quranhub.feature.mushaf.geometry

import app.quranhub.core.data.Constants
import kotlin.math.abs

/** An aya's end marker in unscaled page-image pixels, for the active recitation. */
data class AyaPoint(val x: Int, val y: Int)

data class ImageSize(val width: Int, val height: Int)

/** One highlight line, in scaled pixels relative to the page container. */
data class LineRect(val left: Int, val top: Int, val width: Int, val height: Int)

class MushafPageGeometry(private val pageNum: Int, private val recitationId: Int) {

    var scaleFactor = 0.0
        private set
    var lineHeight = 0.0
        private set
    var top = 0.0
        private set
    var start = 0.0
        private set
    var end = 0.0
        private set
    var margin = 0
        private set
    private var imageHeight = 0

    val hasMetrics: Boolean
        get() = lineHeight > 0.0 && lineHeight.isFinite()

    fun ayaPoint(x: Int, y: Int, xw: Int, yw: Int): AyaPoint = when (recitationId) {
        Constants.Recitation.HAFS_ID -> AyaPoint(x, y)
        Constants.Recitation.WARSH_ID -> AyaPoint(xw, yw)
        else -> throw RuntimeException("Cannot identify recitation")
    }

    /** Scales the page image to the container and computes the line metrics. */
    fun measure(containerWidth: Int, containerHeight: Int, isPortrait: Boolean): ImageSize {
        val size = scaleImage(containerWidth, containerHeight, isPortrait)
        imageHeight = size.height
        calculateMetrics()
        return size
    }

    private fun scaleImage(containerWidth: Int, containerHeight: Int, isPortrait: Boolean): ImageSize {
        val originalWidth: Int
        val originalHeight: Int
        when (recitationId) {
            Constants.Recitation.HAFS_ID -> {
                if (pageNum in 1..2) {
                    originalWidth = Constants.Quran.HAFS_PAGE_IMG_FIRST_TWO_ORIGINAL_WIDTH
                    originalHeight = Constants.Quran.HAFS_PAGE_IMG_FIRST_TWO_ORIGINAL_HEIGHT
                } else {
                    originalWidth = Constants.Quran.HAFS_PAGE_IMG_ORIGINAL_WIDTH
                    originalHeight = Constants.Quran.HAFS_PAGE_IMG_ORIGINAL_HEIGHT
                }
            }

            Constants.Recitation.WARSH_ID -> {
                originalWidth = Constants.Quran.WARSH_PAGE_IMG_ORIGINAL_WIDTH
                originalHeight = Constants.Quran.WARSH_PAGE_IMG_ORIGINAL_HEIGHT
            }

            else -> error("Cannot identify recitation")
        }

        scaleFactor = (containerWidth.toFloat() / originalWidth).toDouble()
        var width = containerWidth
        var height = (originalHeight * scaleFactor).toInt()

        if (isPortrait && height > containerHeight) {
            val ratioEdit = containerHeight.toFloat() / height
            scaleFactor *= ratioEdit.toDouble()
            height = containerHeight
            width = (width * ratioEdit).toInt()
        }
        return ImageSize(width, height)
    }

    private fun calculateMetrics() {
        when (recitationId) {
            Constants.Recitation.HAFS_ID -> {
                lineHeight = (if (pageNum in 1..2) 50 else 70) * scaleFactor
                end = (if (pageNum in 1..2) 628 else 729) * scaleFactor
                start = (if (pageNum in 1..2) 218 else 79) * scaleFactor
                top = (if (pageNum in 1..2) 390 else 75) * scaleFactor
                margin = if (pageNum in 1..2) 5 else 10
            }

            Constants.Recitation.WARSH_ID -> {
                lineHeight = (if (pageNum in 1..2) 37 else 63) * scaleFactor
                end = (if (pageNum in 1..2) 454 else 580) * scaleFactor
                start = (if (pageNum == 1) 170 else if (pageNum == 2) 148 else 41) * scaleFactor
                top = (if (pageNum in 1..2) 378 else 42) * scaleFactor
                margin = if (pageNum in 1..2) 8 else 5
            }

            else -> error("Cannot identify recitation")
        }
    }

    private fun scaledY(y: Int, withHeight: Boolean) =
        (y - margin) * scaleFactor + if (withHeight) lineHeight else 0.0

    private fun scaledX(x: Int) = x * scaleFactor

    /**
     * Index of the aya under a touch point, or null. A touch on an aya's last line but
     * left of its end marker belongs to the next aya, so that aya is skipped.
     */
    fun hitTest(ayas: List<AyaPoint>, touchX: Int, touchY: Int): Int? {
        for (i in ayas.indices) {
            val ayaX = scaledX(ayas[i].x)
            val ayaY = scaledY(ayas[i].y, true)
            if (touchY <= ayaY) {
                if (ayaY - touchY <= lineHeight && touchX < ayaX) continue
                return i
            }
        }
        return null
    }

    fun highlightLines(current: AyaPoint, previous: AyaPoint?): List<LineRect> {
        if (!hasMetrics) return emptyList()
        val prevAyaY: Double
        val prevAyaX: Double
        if (previous != null) {
            prevAyaY = scaledY(previous.y, false)
            prevAyaX = scaledX(previous.x)
        } else {
            prevAyaY = top
            prevAyaX = end
        }
        var currentAyaY = scaledY(current.y, false)
        var endWidth = end
        var startWidth = scaledX(current.x)
        var firstLine = true
        val lines = mutableListOf<LineRect>()
        while (currentAyaY >= prevAyaY - lineHeight * 0.66) {
            if (!firstLine) {
                startWidth = start.toInt().toDouble()
            }
            if (currentAyaY - prevAyaY < lineHeight * 0.66) {
                endWidth = prevAyaX
            }
            lines += LineRect(
                left = startWidth.toInt(),
                top = currentAyaY.toInt(),
                width = abs(endWidth - startWidth).toInt(),
                height = lineHeight.toInt()
            )
            currentAyaY -= lineHeight
            firstLine = false
        }
        return lines
    }

    /**
     * The widest of an aya's [lines] as one box. Ayas share lines, so a box around all of them would cover the
     * neighbors, and its center could be on one of those.
     */
    fun mainBox(lines: List<LineRect>): LineRect {
        val widest = lines.maxBy { it.width }
        val box = lines.filter { it.left == widest.left && it.width == widest.width }
        val top = box.minOf { it.top }
        return widest.copy(top = top, height = box.maxOf { it.top + it.height } - top)
    }

    /** Y offset of the aya actions menu below the image top. */
    fun actionsMenuOffsetY(aya: AyaPoint): Int = (scaledY(aya.y, false) + 1.2 * lineHeight).toInt()

    /**
     * Where a page zoomed around its centre has to scroll to show [aya], or null when it already shows.
     * The bars cover up to a quarter of the [viewport] at its top, the tafsir panel up to three eighths at its bottom.
     */
    fun scrollToShow(aya: AyaPoint, previous: AyaPoint?, scroll: Int, viewport: Int, zoom: Float): Int? {
        val lines = highlightLines(aya, previous)
        if (lines.isEmpty()) return null
        val centre = maxOf(imageHeight, viewport) / 2f
        fun shownY(y: Int) = centre + (y - imageHeight / 2f) * zoom
        val top = shownY(lines.minOf { it.top })
        val bottom = shownY(lines.maxOf { it.top + it.height })
        val coveredTop = viewport / 4
        val coveredBottom = viewport * 3 / 8
        if (top >= scroll + coveredTop && bottom <= scroll + viewport - coveredBottom) return null
        return (top - coveredTop).toInt().coerceAtLeast(0)
    }
}
