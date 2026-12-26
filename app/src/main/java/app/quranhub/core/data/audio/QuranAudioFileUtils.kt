package app.quranhub.core.data.audio

import android.content.Context
import app.quranhub.core.data.Constants
import java.io.File

object QuranAudioFileUtils {

    /** The name of an aya's audio file, for example `002255.mp3`, or `null` if a number can't be in it. */
    fun getFileName(sura: Int, aya: Int): String? {
        if (sura !in 1..999 || aya !in 1..999) return null
        return sura.toString().padStart(3, '0') + aya.toString().padStart(3, '0') + ".mp3"
    }

    /**
     * Generates & returns the relative path of the directory for the Quran audio files for the
     * given `recitationId` & `sheikhId`.
     *
     * @param recitationId Recitation ID as in [Constants.Recitation].
     * @param sheikhId     Reciter sheikh ID.
     * @return Directory relative path as a String, or `null` if the given
     * `recitationId` or `sheikhId` args is incorrect
     */
    fun getLocalRelativeDirPath(recitationId: Int, sheikhId: String?): String? {
        if (sheikhId.isNullOrEmpty()) return null
        val recitationDirPath = getLocalRelativeDirPath(recitationId)
        return if (recitationDirPath != null) {
            recitationDirPath + sheikhId + File.separator
        } else {
            null
        }
    }

    /**
     * Generates & returns the relative path of the directory for the Quran audio files for the
     * given `recitationId`.
     *
     * @param recitationId Recitation ID as in [Constants.Recitation].
     * @return Directory relative path as a String, or `null` if the given
     * `recitationId` or `sheikhId` args is incorrect
     */
    fun getLocalRelativeDirPath(recitationId: Int): String? {
        val recitationKey: String =
            if (recitationId == Constants.Recitation.HAFS_ID) Constants.Recitation.HAFS_KEY else if (recitationId == Constants.Recitation.WARSH_ID) Constants.Recitation.WARSH_KEY else return null
        return (File.separator + Constants.Directory.QURAN_AUDIO + File.separator
                + recitationKey + File.separator)
    }

    /**
     * Generates & returns the, absolute, path of the directory for the Quran audio files for the
     * given `recitationId` & `sheikhId`.
     *
     * @param context      A valid Context.
     * @param recitationId Recitation ID as in [Constants.Recitation].
     * @param sheikhId     Reciter sheikh ID.
     * @return Directory, absolute, path as a String, or `null` if external storage
     * is currently unavailable or the given
     * `recitationId` or `sheikhId` args is incorrect.
     */
    fun getLocalDirPath(context: Context, recitationId: Int, sheikhId: String?): String? {
        val relativeDirPath = getLocalRelativeDirPath(recitationId, sheikhId)
        return getAbsolutePath(context, relativeDirPath)
    }

    /**
     * Generates & returns the, absolute, path of the directory for the Quran audio files for the
     * given `recitationId`.
     *
     * @param context      A valid Context.
     * @param recitationId Recitation ID as in [Constants.Recitation].
     * @return Directory, absolute, path as a String, or `null` if external storage
     * is currently unavailable or the given
     * `recitationId` or `sheikhId` args is incorrect.
     */
    fun getLocalDirPath(context: Context, recitationId: Int): String? {
        val relativeDirPath = getLocalRelativeDirPath(recitationId)
        return getAbsolutePath(context, relativeDirPath)
    }

    /**
     * Resolves a path relative to the app's external files dir (the format stored in the
     * `quran_audio` table and returned by [getLocalRelativeDirPath]).
     *
     * @return The absolute path, or `null` if `relativePath` is `null` or external storage is
     * currently unavailable ([Context.getExternalFilesDir] returns `null` while shared storage
     * is not mounted).
     */
    fun getAbsolutePath(context: Context, relativePath: String?): String? =
        resolve(context.getExternalFilesDir(null), relativePath)

    internal fun resolve(baseDir: File?, relativePath: String?): String? {
        if (baseDir == null || relativePath == null) return null
        return baseDir.path + relativePath
    }
}
