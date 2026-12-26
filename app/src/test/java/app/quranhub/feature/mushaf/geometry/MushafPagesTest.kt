package app.quranhub.feature.mushaf.geometry

import app.quranhub.core.data.Constants
import app.quranhub.testutil.bundledMushafDatabase
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Checks the geometry with the positions of every aya in the database the app ships. */
class MushafPagesTest {

    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `the center of every aya's main box is on that aya`() = runTest {
        val database = bundledMushafDatabase(folder.newFile())
        val pages = (1..Constants.Quran.NUM_OF_PAGES).associateWith { database.ayaDao.getAllInPage(it) }
        database.close()

        val wrong = pages.flatMap { (page, ayas) ->
            val geometry = MushafPageGeometry(page, Constants.Recitation.HAFS_ID).apply { measure(1280, 2400, isPortrait = true) }
            val points = ayas.map { geometry.ayaPoint(it.x, it.y, it.xw, it.yw) }
            ayas.filterIndexed { index, _ ->
                val box = geometry.mainBox(geometry.highlightLines(points[index], points.getOrNull(index - 1)))
                geometry.hitTest(points, box.left + box.width / 2, box.top + box.height / 2) != index
            }
        }

        assertEquals(emptyList<Any>(), wrong)
    }
}
