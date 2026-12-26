package app.quranhub.feature.mushaf.interactor

import android.content.Context
import android.os.Environment
import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.db.MushafDatabase
import app.quranhub.core.data.local.db.TranslationDatabase
import app.quranhub.core.data.local.db.UserDatabase
import app.quranhub.core.data.local.entity.Aya
import app.quranhub.core.data.local.entity.AyaRecorder
import app.quranhub.core.data.local.entity.TranslationBook
import app.quranhub.core.data.local.prefs.AppPreferencesManager
import app.quranhub.core.data.model.PageSuras
import app.quranhub.core.data.model.QuranPageInfo
import app.quranhub.core.data.model.SuraVersesNumber
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.io.File

class Mus7fInteractorImp(context: Context) : Mus7fInteractor {

    private val mushafDatabase: MushafDatabase = MushafDatabase.getInstance(context)
    private val userDatabase: UserDatabase = UserDatabase.getInstance(context)

    @Volatile
    private var translationDatabase: TranslationDatabase? = null

    private val context: Context = context

    override fun initTranslationDB(dbName: String) {
        translationDatabase = TranslationDatabase.newInstance(context, dbName)
    }

    override suspend fun getPageInfo(currentPage: Int): QuranPageInfo? =
        mushafDatabase.suraDao.getQuranPageInfo(currentPage)

    override suspend fun getAyaTafseer(ayaId: Int): String? =
        translationDatabase?.translationDao?.findByIndex(ayaId)

    override suspend fun getTafseerBook(currentTafsserId: String): TranslationBook? =
        userDatabase.translationBookDao.findById(currentTafsserId)

    override suspend fun getPageSuras(): ArrayList<ArrayList<Int>> =
        withContext(Dispatchers.IO) {
            val pageSuras: List<PageSuras> = mushafDatabase.ayaDao.getSuraPage()
            var surasInPage = ArrayList<Int>()
            val results = ArrayList<ArrayList<Int>>()
            for (i in pageSuras.indices) {
                if (i == 0) {
                    surasInPage.add(pageSuras[i].sura)
                    results.add(surasInPage)
                    surasInPage = ArrayList()
                }
                if (i == pageSuras.size - 1) {
                    surasInPage.add(pageSuras[i].sura)
                    results.add(surasInPage)
                } else if (pageSuras[i].page != pageSuras[i + 1].page) {
                    surasInPage.add(pageSuras[i].sura)
                    results.add(surasInPage)
                    surasInPage = ArrayList()
                } else {
                    surasInPage.add(pageSuras[i].sura)
                }
            }
            results.add(surasInPage)
            results
        }

    override suspend fun getSuraNumofVerses(): ArrayList<SuraVersesNumber> =
        ArrayList(mushafDatabase.suraDao.getSuraVersesNumber())

    override suspend fun getFromAyaPage(fromAya: Int): Int? =
        mushafDatabase.ayaDao.getAyaPage(fromAya)

    override suspend fun checkAyaHasRecorder(id: Int): String? {
        val recitation = AppPreferencesManager.getRecitationSetting(context)
        return userDatabase.quranAudioDao.getAyaRecorderPath(id, recitation)
    }

    override suspend fun saveRecorderPath(ayaId: Int, recorderPath: String) {
        val recitation = AppPreferencesManager.getRecitationSetting(context)
        userDatabase.quranAudioDao.insertAyaRecorder(AyaRecorder(ayaId, recitation, recorderPath))
    }

    override suspend fun deleteAyaVoiceRecorder(ayaId: Int) {
        // Leaving the reader must not delete the row without its file.
        withContext(Dispatchers.IO + NonCancellable) {
            val recitation = AppPreferencesManager.getRecitationSetting(context)
            userDatabase.quranAudioDao.deleteAyaVoiceRecorder(ayaId, recitation)
            deleteRecorderLocally(ayaId, recitation)
        }
    }

    override suspend fun getAya(currentAyaId: Int): Aya? =
        mushafDatabase.ayaDao.findAyaById(currentAyaId)

    private fun deleteRecorderLocally(ayaId: Int, recitation: Int) {
        val file = File(
            context.getExternalFilesDir(Environment.DIRECTORY_MUSIC),
            Constants.Directory.AYA_VOICE_RECORDER + File.separator + recitation + File.separator + ayaId + ".3gp"
        )
        if (file.exists()) {
            file.delete()
        }
    }
}
