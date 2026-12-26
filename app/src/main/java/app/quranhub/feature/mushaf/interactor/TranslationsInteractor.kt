package app.quranhub.feature.mushaf.interactor

import app.quranhub.core.data.local.entity.TranslationBook
import kotlinx.coroutines.flow.Flow

interface TranslationsInteractor {

    fun getBooksForLanguage(langCode: String?): Flow<List<TranslationBook>>
}
