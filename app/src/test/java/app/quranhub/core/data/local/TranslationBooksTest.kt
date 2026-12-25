package app.quranhub.core.data.local

import androidx.room.Room
import androidx.room.execSQL
import androidx.room.useWriterConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.quranhub.core.data.local.db.TranslationBooks
import app.quranhub.core.data.local.db.TranslationDatabase
import app.quranhub.testutil.fakeApplication
import io.mockk.spyk
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TranslationBooksTest {

    private val opened = mutableListOf<Pair<String, TranslationDatabase>>()

    private val books = TranslationBooks { name ->
        spyk(
            Room.inMemoryDatabaseBuilder(fakeApplication(), TranslationDatabase::class.java)
                .setDriver(BundledSQLiteDriver())
                .allowMainThreadQueries()
                .build()
        ).also { opened += name to it }
    }

    @After
    fun closeBooks() = books.close()

    @Test
    fun `it reads the named book`() = runTest {
        books.read("en.db") { it.findByIndex(1) }
        opened.single().second.useWriterConnection {
            it.execSQL("INSERT INTO translation VALUES (1, 1, 1, 'In the name of God')")
        }

        assertEquals("In the name of God", books.read("en.db") { it.findByIndex(1) })
    }

    @Test
    fun `reading the same book again doesn't open it again`() = runTest {
        repeat(3) { books.read("en.db") { it.findByIndex(1) } }

        assertEquals(listOf("en.db"), opened.map { it.first })
    }

    @Test
    fun `reading another book closes the last one`() = runTest {
        books.read("en.db") { it.findByIndex(1) }

        books.read("fr.db") { it.findByIndex(1) }

        assertEquals(listOf("en.db", "fr.db"), opened.map { it.first })
        verify(exactly = 1) { opened.first().second.close() }
    }

    @Test
    fun `a book stays open until its running read is done`() = runTest {
        val slow = CompletableDeferred<Unit>()
        launch { books.read("en.db") { slow.await() } }
        runCurrent()

        launch { books.read("fr.db") { it.findByIndex(1) } }
        runCurrent()

        verify(exactly = 0) { opened.single().second.close() }
        slow.complete(Unit)
    }

    @Test
    fun `closing closes the open book`() = runTest {
        books.read("en.db") { it.findByIndex(1) }

        books.close()

        verify(exactly = 1) { opened.single().second.close() }
    }
}
