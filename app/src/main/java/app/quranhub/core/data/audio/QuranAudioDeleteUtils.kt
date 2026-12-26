package app.quranhub.core.data.audio

import android.content.Context
import app.quranhub.core.data.local.db.UserDatabase
import app.quranhub.core.data.local.prefs.AppPreferencesManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.io.File

object QuranAudioDeleteUtils {

    // Leaving the screen must not stop a delete between removing the files and their rows.
    private val filesAndRows = Dispatchers.IO + NonCancellable

    suspend fun deleteRecitationAudio(context: Context, recitationId: Int) {
        withContext(filesAndRows) {

            // 1. delete from file system recitation folder with all of its contents
            val recitationDirPath = QuranAudioFileUtils.getLocalDirPath(context, recitationId)
            if (recitationDirPath != null) {
                val dir = File(recitationDirPath)
                if (dir.exists()) {
                    dir.deleteRecursively()
                }
            }

            // 2. delete from DB
            UserDatabase.getInstance(context).reciterRecitationDao.deleteForRecitation(recitationId)

            // 3. delete reciter preference if same recitation
            val recitationIdPreference = AppPreferencesManager.getRecitationSetting(context)
            if (recitationIdPreference == recitationId) {
                AppPreferencesManager.resetReciterSheikhSetting(context)
            }
        }
    }

    suspend fun deleteReciterAudio(
        context: Context,
        recitationId: Int,
        reciterId: String
    ) {
        withContext(filesAndRows) {

            // 1. delete from file system the reciter folder for this recitation with all of its contents
            val reciterDirPath = QuranAudioFileUtils.getLocalDirPath(
                context, recitationId, reciterId
            )
            if (reciterDirPath != null) {
                val dir = File(reciterDirPath)
                if (dir.exists()) {
                    dir.deleteRecursively()
                }
            }

            // 2. delete from DB
            val userDatabase = UserDatabase.getInstance(context)
            userDatabase.reciterRecitationDao.delete(recitationId, reciterId)
            // TODO delete also the reciter if he has no suras in any recitation
        }
    }

    suspend fun deleteSuraAudio(
        context: Context,
        recitationId: Int,
        reciterId: String,
        suraId: Int
    ) {
        withContext(filesAndRows) {
            val userDatabase = UserDatabase.getInstance(context)

            // 1. delete from file system the reciter folder for this recitation with all of its contents
            val quranAudios = userDatabase.quranAudioDao
                .getForSura(recitationId, reciterId, suraId)
            for (q in quranAudios) {
                // Same behaviour as the recitation/reciter deletes: if storage is
                // unavailable the files can't be reached, so only the DB rows are removed.
                val audioFilePath = QuranAudioFileUtils.getAbsolutePath(context, q.filePath)
                if (audioFilePath != null) {
                    File(audioFilePath).delete()
                }
            }

            // 2. delete from DB
            userDatabase.quranAudioDao.deleteForSura(
                recitationId, reciterId, suraId
            )
        }
    }
}
