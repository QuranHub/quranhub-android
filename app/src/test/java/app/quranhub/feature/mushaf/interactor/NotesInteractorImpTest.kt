package app.quranhub.feature.mushaf.interactor

import app.quranhub.core.data.local.entity.Note
import app.quranhub.testutil.FakeAyaDao
import app.quranhub.testutil.FakeNoteDao
import app.quranhub.testutil.aya
import app.quranhub.testutil.fakeApplication
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** `getNotes` joins the user's notes with the aya data of the mushaf. */
class NotesInteractorImpTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val interactor = NotesInteractorImp(
        fakeApplication(),
        FakeNoteDao(),
        FakeAyaDao(listOf(aya(2, sura = 1, suraAya = 2, page = 1), aya(3, sura = 1, suraAya = 3, page = 1)))
    )

    @Test
    fun `without notes the list is empty`() = runTest {
        assertEquals(emptyList<Any>(), interactor.getNotes())
    }

    @Test
    fun `a note is joined with the aya it belongs to`() = runTest {
        interactor.saveNote(Note(ayaId = 2, noteType = 1, noteText = "reflect", noteRecorderPath = "/rec/2.3gp"))

        val note = interactor.getNotes().single()

        assertEquals(2, note.ayaId)
        assertEquals(1, note.noteType)
        assertEquals("reflect", note.noteText)
        assertEquals("/rec/2.3gp", note.noteRecorderPath)
        assertEquals(1, note.sura)
        assertEquals(2, note.suraAya)
        assertEquals(1, note.page)
        assertEquals("pure-2", note.pureText)
        assertEquals("text-2", note.text)
    }

    @Test
    fun `a note whose aya does not exist in the mushaf is dropped from the list`() = runTest {
        interactor.saveNote(Note(ayaId = 2, noteType = 1, noteText = "real", noteRecorderPath = null))
        interactor.saveNote(Note(ayaId = 999_999, noteType = 1, noteText = "orphan", noteRecorderPath = null))

        assertEquals(listOf(2), interactor.getNotes().map { it.ayaId })
    }

    @Test
    fun `editing a note replaces its text`() = runTest {
        interactor.saveNote(Note(2, 1, "old", null))

        interactor.saveNote(Note(2, 1, "new", null))

        assertEquals(listOf("new"), interactor.getNotes().map { it.noteText })
    }

    @Test
    fun `deleting a note removes it from the list`() = runTest {
        interactor.saveNote(Note(2, 1, "a", null))
        interactor.saveNote(Note(3, 1, "b", null))

        interactor.deleteNote(2)

        assertEquals(listOf(3), interactor.getNotes().map { it.ayaId })
    }

    @Test
    fun `deleting a note deletes its recording`() = runTest {
        val recording = folder.newFile("2.3gp")
        interactor.saveNote(Note(2, 1, "a", recording.path))

        interactor.deleteNote(2)

        assertFalse(recording.exists())
    }

    @Test
    fun `leaving the screen during a delete still deletes the recording`() = runTest {
        val recording = folder.newFile("2.3gp")
        interactor.saveNote(Note(2, 1, "a", recording.path))

        launch(start = CoroutineStart.UNDISPATCHED) { interactor.deleteNote(2) }.cancelAndJoin()

        assertFalse(recording.exists())
    }
}
