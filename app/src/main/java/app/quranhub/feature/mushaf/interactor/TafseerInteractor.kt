package app.quranhub.feature.mushaf.interactor

import app.quranhub.core.data.local.entity.Translation
import app.quranhub.core.data.model.TafseerModel

interface TafseerInteractor : AutoCloseable {
    /** The sura's ayas with the default tafsir. */
    suspend fun getSuraTafseers(suraNumber: Int): List<TafseerModel>

    suspend fun getSuraBookTafseers(bookDbName: String, suraNumber: Int): List<Translation>
}
