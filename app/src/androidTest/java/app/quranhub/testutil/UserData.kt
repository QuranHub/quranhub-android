package app.quranhub.testutil

import android.content.Context
import app.quranhub.core.data.local.db.MushafDatabase
import app.quranhub.core.data.local.db.UserDatabase
import app.quranhub.core.data.local.entity.Aya
import app.quranhub.core.data.local.entity.AyaBookmark
import app.quranhub.core.data.local.entity.Note
import kotlinx.coroutines.runBlocking

fun aya(context: Context, id: Int): Aya = runBlocking {
    checkNotNull(MushafDatabase.getInstance(context).ayaDao.findAyaById(id))
}

fun bookmark(context: Context, ayaId: Int, type: Int) = runBlocking {
    UserDatabase.getInstance(context).bookmarkDao.insertAyaBookmark(AyaBookmark(ayaId, type, aya(context, ayaId)))
}

fun note(context: Context, ayaId: Int) = runBlocking {
    UserDatabase.getInstance(context).noteDao.insertNote(Note(ayaId, noteType = 0, noteText = "note", noteRecorderPath = null))
}

/** The type of every saved bookmark. */
fun bookmarkTypes(context: Context): List<Int> =
    UserDatabase.getInstance(context).openHelper.readableDatabase.query("select bookmarkTypeId from AyaBookmark").use { cursor ->
        List(cursor.count) { cursor.moveToNext(); cursor.getInt(0) }
    }
