package app.quranhub.core.data.repository

import app.quranhub.core.data.local.entity.TranslationBook
import app.quranhub.core.data.model.TranslationModel
import app.quranhub.core.data.util.NetworkUtil
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.dataObjects
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Source of the remote (available for download) translation books. */
interface RemoteTranslationBooks {
    fun getTranslationsForLanguage(languageCode: String): Flow<List<TranslationBook>>
}

class TranslationsRepository : RemoteTranslationBooks {

    private val db = FirebaseFirestore.getInstance()

    override fun getTranslationsForLanguage(languageCode: String): Flow<List<TranslationBook>> = db.collection("tafseers")
        .dataObjects<TranslationModel>()
        .map { translations ->
            translations.map {
                TranslationBook(
                    it.id,
                    it.name,
                    it.author,
                    it.language,
                    it.downloadUrl,
                    it.downloadUrl.substringAfterLast("/"),
                    NetworkUtil.STATUS_NOT_DOWNLOADED,
                    0
                )
            }.filter {
                it.language == languageCode
            }
        }
}
