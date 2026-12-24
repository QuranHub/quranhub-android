package app.quranhub.feature.mushaf.interactor

import android.content.Context
import app.quranhub.core.data.local.db.UserDatabase
import app.quranhub.core.data.local.entity.TranslationBook
import kotlinx.coroutines.flow.Flow

class TranslationsInteractorImp(context: Context) : TranslationsInteractor {

    private val userDatabase: UserDatabase = UserDatabase.getInstance(context.applicationContext)

    override fun getBooksForLanguage(langCode: String?): Flow<List<TranslationBook>> {
        return userDatabase.translationBookDao.getByLanguage(langCode)
    }
}
