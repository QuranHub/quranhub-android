package app.quranhub.feature.mushaf.topics

import app.quranhub.core.data.model.SearchModel

interface TopicInteractor {
    suspend fun getAyas(categoryId: Int): List<SearchModel>
}
