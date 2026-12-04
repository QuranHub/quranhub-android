package app.quranhub.core.data.local

import app.quranhub.core.data.local.entity.Note
import app.quranhub.testutil.InMemoryUserDatabaseRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NoteDaoTest {

    @get:Rule
    val database = InMemoryUserDatabaseRule()

    private val dao get() = database.db.noteDao

    @Test
    fun `an inserted note round-trips by aya id`() = runTest {
        val note = Note(ayaId = 5, noteType = 1, noteText = "remember", noteRecorderPath = "/rec/5.3gp")

        dao.insertNote(note)

        assertEquals(note, dao.getAyaNote(5))
    }

    @Test
    fun `nullable text and recorder path are preserved as null`() = runTest {
        val note = Note(ayaId = 5, noteType = 2, noteText = null, noteRecorderPath = null)

        dao.insertNote(note)

        assertEquals(note, dao.getAyaNote(5))
    }

    @Test
    fun `getAyaNote is null when the aya has no note`() = runTest {
        dao.insertNote(Note(5, 1, "x", null))

        assertNull(dao.getAyaNote(6))
    }

    @Test
    fun `inserting a note for the same aya replaces it`() = runTest {
        dao.insertNote(Note(5, 1, "old", null))

        dao.insertNote(Note(5, 2, "new", "/rec"))

        assertEquals(listOf(Note(5, 2, "new", "/rec")), dao.getAllNotes())
    }

    @Test
    fun `getAllNotes returns the notes of every aya`() = runTest {
        dao.insertNote(Note(5, 1, "a", null))
        dao.insertNote(Note(9, 1, "b", null))

        assertEquals(setOf(5, 9), dao.getAllNotes().map { it.ayaId }.toSet())
    }

    @Test
    fun `deleting a note removes only that aya's note`() = runTest {
        dao.insertNote(Note(5, 1, "a", null))
        dao.insertNote(Note(9, 1, "b", null))

        dao.deleteNote(5)

        assertEquals(listOf(9), dao.getAllNotes().map { it.ayaId })
    }

    @Test
    fun `deleting a note that does not exist changes nothing`() = runTest {
        dao.insertNote(Note(5, 1, "a", null))

        dao.deleteNote(404)

        assertEquals(1, dao.getAllNotes().size)
    }
}
