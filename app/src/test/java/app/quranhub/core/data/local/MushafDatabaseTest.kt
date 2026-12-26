package app.quranhub.core.data.local

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.quranhub.core.data.local.db.MushafDatabase
import app.quranhub.testutil.fakeApplication
import io.mockk.every
import java.io.File
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class MushafDatabaseTest {

    @get:Rule
    val folder = TemporaryFolder()

    // No migration fallback here, so opening fails if the asset's version or tables differ from the entities.
    @Test
    fun `the bundled database opens with the version and tables Room expects`() = runTest {
        val copy = File("src/main/assets/databases/mushaf_metadata.db").copyTo(folder.newFile(), overwrite = true)
        val app = fakeApplication().also { every { it.getDatabasePath(any()) } returns copy }
        val db = Room.databaseBuilder(app, MushafDatabase::class.java, copy.path)
            .setDriver(BundledSQLiteDriver())
            .allowMainThreadQueries()
            .build()

        val firstPage = db.ayaDao.getAllInPage(1)
        db.close()

        assertEquals((1..7).toList(), firstPage.map { it.id })
    }
}
