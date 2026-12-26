package app.quranhub.core.data.local

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.db.MushafDatabase
import app.quranhub.core.data.model.AyaPosition
import app.quranhub.testutil.fakeApplication
import io.mockk.every
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class MushafDatabaseTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val database by lazy {
        val copy = File("src/main/assets/databases/mushaf_metadata.db").copyTo(folder.newFile(), overwrite = true)
        val app = fakeApplication().also { every { it.getDatabasePath(any()) } returns copy }
        // No migration fallback, so opening fails if the asset's version or tables differ from the entities.
        Room.databaseBuilder(app, MushafDatabase::class.java, copy.path)
            .setDriver(BundledSQLiteDriver())
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun closeDatabase() = database.close()

    @Test
    fun `the bundled database opens with the version and tables Room expects`() = runTest {
        assertEquals((1..7).toList(), database.ayaDao.getAllInPage(1).map { it.id })
    }

    @Test
    fun `getPositions lists the ayas of a sura in order`() = runTest {
        val positions = database.ayaDao.getPositions(sura = 114)

        assertEquals((1..6).map { AyaPosition(6230 + it, sura = 114, suraAya = it, page = 604) }, positions)
    }

    @Test
    fun `getPositions without a sura lists the whole Quran`() = runTest {
        assertEquals((1..Constants.Quran.NUM_OF_VERSES).toList(), database.ayaDao.getPositions(sura = null).map { it.id })
    }

    @Test
    fun `the index numbers the hizbs from 1 to 60`() = runTest {
        val quarters = database.hizbQuarterDao.getAllHizbQuarterDataModel().first()

        assertEquals((1..60).toList(), quarters.map { it.hizb }.distinct())
    }

    @Test
    fun `the second juz starts with hizb 3`() = runTest {
        val firstAyaOfJuz2 = 149

        assertEquals(3, database.hizbQuarterDao.getHizbQuarterDataModelForAya(firstAyaOfJuz2)?.hizb)
    }
}
