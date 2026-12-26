package app.quranhub.feature.mushaf.topics

import android.content.Context
import app.quranhub.core.data.local.db.MushafDatabase
import app.quranhub.core.data.model.SearchModel
import app.quranhub.feature.mushaf.search.HizbQuarterSearchMapper
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

class TopicInteractorImp(context: Context) : TopicInteractor {

    private val mushafDatabase: MushafDatabase =
        MushafDatabase.getInstance(context.applicationContext)

    override suspend fun getAyas(categoryId: Int): List<SearchModel> = coroutineScope {
        val topicAyas = async { mushafDatabase.ayaDao.getCategoryAyas(categoryId) }
        val hizbQuarters = async { mushafDatabase.hizbQuarterDao.getAll() }
        HizbQuarterSearchMapper.attachHizbQuarters(topicAyas.await(), hizbQuarters.await())
    }
}
