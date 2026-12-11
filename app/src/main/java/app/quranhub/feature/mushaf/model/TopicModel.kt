package app.quranhub.feature.mushaf.model

import app.quranhub.core.data.model.TopicCategory

data class TopicModel(
    var topicName: String,
    var topicCategories: List<TopicCategory>
)
