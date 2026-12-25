package app.quranhub.feature.mushaf.interactor

import android.content.Context
import app.quranhub.core.data.local.db.MushafDatabase
import app.quranhub.core.data.local.db.TranslationBooks
import app.quranhub.core.data.local.entity.Translation
import app.quranhub.core.data.model.TafseerModel

class TafseerInteractorImp(context: Context) : TafseerInteractor {

    private val mushafDatabase: MushafDatabase = MushafDatabase.getInstance(context.applicationContext)
    private val books = TranslationBooks(context)

    override suspend fun getSuraTafseers(suraNumber: Int): List<TafseerModel> =
        mushafDatabase.ayaDao.getPageTafseers(suraNumber)

    override suspend fun getSuraBookTafseers(bookDbName: String, suraNumber: Int): List<Translation> =
        books.read(bookDbName) { it.getAyasTafseer(suraNumber) }

    override fun close() = books.close()
}
