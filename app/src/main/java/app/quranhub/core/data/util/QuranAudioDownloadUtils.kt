package app.quranhub.core.data.util

import android.content.Context
import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.db.UserDatabase
import app.quranhub.core.data.local.entity.ReciterRecitation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object QuranAudioDownloadUtils {

    /**
     * Registers the [ReciterRecitation] row for the given recitation & reciter
     * in the local database, if it does not exist yet.
     */
    suspend fun registerReciterRecitation(context: Context, recitationId: Int, reciterId: String) {
        withContext(Dispatchers.IO) {
            val userDatabase = UserDatabase.getInstance(context)
            if (userDatabase.reciterRecitationDao[recitationId, reciterId] == null) {
                userDatabase.reciterRecitationDao.insert(
                    ReciterRecitation(
                        recitationId = recitationId,
                        reciterId = reciterId
                    )
                )
            }
        }
    }

    /**
     * Generates & returns the Quran audio file download URL relative path for the given args.
     *
     * @param recitationId Recitation ID as in [Constants.Recitation].
     * @param sheikhId     Sheikh ID.
     * @param sura         Sura number (one-based index).
     * @param aya          Aya number in sura (one-based index).
     * @return the path in the format `/{repo_name}/verses/{file_name}`, or `null` if the
     * recitation & sheikh pair is not supported or the sura/aya is invalid.
     */
    fun getDownloadUrlPath(recitationId: Int, sheikhId: String, sura: Int, aya: Int): String? {
        val repo = REPOS[recitationId to sheikhId] ?: return null
        val fileName = QuranAudioFileUtils.getFileName(sura, aya) ?: return null
        return "/$repo/verses/$fileName"
    }

    private val REPOS = mapOf(
        (Constants.Recitation.HAFS_ID to "husary") to "quran-audio-hafs-husary",
        (Constants.Recitation.HAFS_ID to "sudais") to "quran-audio-hafs-sudais",
        (Constants.Recitation.HAFS_ID to "alafasy") to "quran-audio-hafs-alafasy",
        (Constants.Recitation.HAFS_ID to "almuaiqly") to "quran-audio-hafs-almuaiqly",
        (Constants.Recitation.WARSH_ID to "yassin_aljazaery") to "quran-audio-warsh-aljazaery",
        (Constants.Recitation.WARSH_ID to "ibrahim_aldosary") to "quran-audio-warsh-ibrahim-aldosary"
    )
}