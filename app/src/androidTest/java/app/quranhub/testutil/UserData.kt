package app.quranhub.testutil

import android.content.Context
import app.quranhub.core.data.local.db.MushafDatabase
import app.quranhub.core.data.local.db.UserDatabase
import app.quranhub.core.data.local.entity.Aya
import app.quranhub.core.data.local.entity.AyaBookmark
import app.quranhub.core.data.local.entity.Note
import app.quranhub.core.data.local.entity.QuranAudio
import app.quranhub.core.data.local.entity.Reciter
import app.quranhub.core.data.local.entity.ReciterRecitation
import app.quranhub.core.data.local.prefs.AppPreferencesManager
import app.quranhub.core.data.util.QuranAudioFileUtils
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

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

/** Downloads [ayaIds] from a reciter, who becomes the chosen one, as [seconds] of silence each. */
fun ayaAudio(context: Context, ayaIds: IntRange, seconds: Double) = runBlocking {
    val recitation = AppPreferencesManager.getRecitationSetting(context)
    val db = UserDatabase.getInstance(context)
    db.reciterDao.insert(Reciter(id = "reciter", name = "Reciter", nationality = "", audioBaseUrl = ""))
    db.reciterRecitationDao.insert(ReciterRecitation(recitationId = recitation, reciterId = "reciter"))
    AppPreferencesManager.persistReciterSheikhSetting(context, "reciter")

    val path = "/silence.wav"
    File(checkNotNull(QuranAudioFileUtils.getAbsolutePath(context, path))).writeBytes(silentWav(seconds))
    val reciterRecitationId = db.reciterRecitationDao.getSheikhRecitationId(recitation, "reciter")
    val audios = ayaIds.map { aya(context, it) }.map { aya ->
        QuranAudio(
            page = aya.page, sura = aya.sura, aya = aya.suraAya, ayaId = aya.id, filePath = path,
            sheikhRecitationId = reciterRecitationId,
        )
    }
    db.quranAudioDao.insert(*audios.toTypedArray())
}

/** 16-bit mono PCM at 8 kHz. */
private fun silentWav(seconds: Double): ByteArray {
    val rate = 8000
    val size = (rate * seconds).toInt() * 2
    return ByteBuffer.allocate(44 + size).order(ByteOrder.LITTLE_ENDIAN)
        .put("RIFF".toByteArray()).putInt(36 + size).put("WAVEfmt ".toByteArray())
        .putInt(16).putShort(1).putShort(1).putInt(rate).putInt(rate * 2).putShort(2).putShort(16)
        .put("data".toByteArray()).putInt(size)
        .array()
}
