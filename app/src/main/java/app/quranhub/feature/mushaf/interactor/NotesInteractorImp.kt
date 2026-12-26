package app.quranhub.feature.mushaf.interactor

import android.content.Context
import app.quranhub.core.data.local.dao.AyaDao
import app.quranhub.core.data.local.dao.NoteDao
import app.quranhub.core.data.local.db.MushafDatabase
import app.quranhub.core.data.local.db.UserDatabase
import app.quranhub.core.data.local.entity.Note
import app.quranhub.feature.mushaf.model.DisplayedNote
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.io.File

class NotesInteractorImp @JvmOverloads constructor(
    context: Context,
    private val noteDao: NoteDao = UserDatabase.getInstance(context.applicationContext).noteDao,
    private val ayaDao: AyaDao = MushafDatabase.getInstance(context.applicationContext).ayaDao
) : NotesInteractor {

    override suspend fun getNotes(): List<DisplayedNote> {
        val notes = noteDao.getAllNotes()
        if (notes.isEmpty()) {
            return emptyList()
        }
        val ayaIds = notes.map { it.ayaId }
        val noteDataById = ayaDao.getNoteData(ayaIds).associateBy { it.id }
        return notes.mapNotNull { note ->
            noteDataById[note.ayaId]?.let {
                DisplayedNote(
                    note.ayaId, note.noteType, note.noteText, note.noteRecorderPath,
                    it.sura, it.suraAya, it.pureText, it.text, it.page
                )
            }
        }
    }

    override suspend fun saveNote(note: Note) {
        noteDao.insertNote(note)
    }

    // Leaving the screen must not delete the note without its recording.
    override suspend fun deleteNote(ayaId: Int) = withContext(Dispatchers.IO + NonCancellable) {
        val recording = noteDao.getAyaNote(ayaId)?.noteRecorderPath
        noteDao.deleteNote(ayaId)
        if (!recording.isNullOrEmpty()) File(recording).delete()
    }
}
