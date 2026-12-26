package app.quranhub.feature.mushaf.interactor

import app.quranhub.core.data.local.entity.Aya
import app.quranhub.core.data.local.entity.TranslationBook
import app.quranhub.core.data.model.QuranPageInfo
import app.quranhub.core.data.model.SuraVersesNumber

interface MushafInteractor : AutoCloseable {
    suspend fun getPageInfo(currentPage: Int): QuranPageInfo?
    suspend fun getAyaTafseer(bookDbName: String, ayaId: Int): String?
    suspend fun getTafseerBook(currentTafsserId: String): TranslationBook?
    suspend fun getPageSuras(): ArrayList<ArrayList<Int>>
    suspend fun checkAyaHasRecorder(id: Int): String?
    suspend fun saveRecorderPath(ayaId: Int, recorderPath: String)
    suspend fun deleteAyaVoiceRecorder(ayaId: Int)
    suspend fun getSuraNumofVerses(): ArrayList<SuraVersesNumber>
    suspend fun getAya(currentAyaId: Int): Aya?
}
