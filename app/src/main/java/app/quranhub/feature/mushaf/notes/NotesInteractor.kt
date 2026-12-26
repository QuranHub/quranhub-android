package app.quranhub.feature.mushaf.notes

import app.quranhub.core.data.local.entity.Note

interface NotesInteractor {
    suspend fun getNotes(): List<DisplayedNote>
    suspend fun saveNote(note: Note)
    suspend fun deleteNote(ayaId: Int)
}
