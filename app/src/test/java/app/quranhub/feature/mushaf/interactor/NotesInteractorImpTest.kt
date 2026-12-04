package app.quranhub.feature.mushaf.interactor

import app.quranhub.core.data.local.entity.Note
import app.quranhub.testutil.DatabaseSingletonsRule
import app.quranhub.testutil.robolectricApplication
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** `getNotes` joins the user's notes (UserDatabase) with aya data from the bundled mushaf asset. */
@RunWith(RobolectricTestRunner::class)
class NotesInteractorImpTest {

    @get:Rule
    val singletons = DatabaseSingletonsRule()

    private val interactor by lazy { NotesInteractorImp(robolectricApplication()) }

    @Test
    fun `without notes the list is empty`() = runTest {
        assertEquals(emptyList<Any>(), interactor.getNotes())
    }

    @Test
    fun `a note is joined with the aya it belongs to`() = runTest {
        interactor.editNote(Note(ayaId = 2, noteType = 1, noteText = "reflect", noteRecorderPath = "/rec/2.3gp"))

        val note = interactor.getNotes().single()

        assertEquals(2, note.ayaId)
        assertEquals(1, note.noteType)
        assertEquals("reflect", note.noteText)
        assertEquals("/rec/2.3gp", note.noteRecorderPath)
        assertEquals(1, note.sura)
        assertEquals(2, note.suraAya)
        assertEquals(1, note.page)
        assertEquals("الحمد لله رب العالمين", note.pureText)
    }

    @Test
    fun `a note whose aya does not exist in the mushaf is dropped from the list`() = runTest {
        interactor.editNote(Note(ayaId = 2, noteType = 1, noteText = "real", noteRecorderPath = null))
        interactor.editNote(Note(ayaId = 999_999, noteType = 1, noteText = "orphan", noteRecorderPath = null))

        assertEquals(listOf(2), interactor.getNotes().map { it.ayaId })
    }

    @Test
    fun `editing a note replaces its text`() = runTest {
        interactor.editNote(Note(2, 1, "old", null))

        interactor.editNote(Note(2, 1, "new", null))

        assertEquals(listOf("new"), interactor.getNotes().map { it.noteText })
    }

    @Test
    fun `deleting a note removes it from the list`() = runTest {
        interactor.editNote(Note(2, 1, "a", null))
        interactor.editNote(Note(3, 1, "b", null))

        interactor.deleteNote(2)

        assertEquals(listOf(3), interactor.getNotes().map { it.ayaId })
    }
}
