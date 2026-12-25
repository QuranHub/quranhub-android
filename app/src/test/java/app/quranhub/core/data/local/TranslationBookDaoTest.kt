package app.quranhub.core.data.local

import app.quranhub.core.data.local.entity.TranslationBook
import app.quranhub.core.data.util.NetworkUtil
import app.quranhub.testutil.InMemoryUserDatabaseRule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class TranslationBookDaoTest {

    @get:Rule
    val database = InMemoryUserDatabaseRule()

    private val dao get() = database.db.translationBookDao

    private fun book(id: String, language: String = "en", status: Int = NetworkUtil.STATUS_DOWNLOADED) =
        TranslationBook(id, "Name", "Author", language, "/files/$id", "$id.db", status, 100)

    @Test
    fun `getByLanguage lists the downloaded books of that language`() = runTest {
        dao.insert(book("en1"))
        dao.insert(book("fr1", language = "fr"))
        dao.insert(book("en2", status = NetworkUtil.STATUS_DOWNLOADING))

        assertEquals(listOf("en1"), dao.getByLanguage("en").first().map { it.id })
    }
}
