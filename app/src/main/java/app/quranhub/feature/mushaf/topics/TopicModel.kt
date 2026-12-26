package app.quranhub.feature.mushaf.topics

import app.quranhub.core.data.model.TopicCategory

data class TopicModel(
    var topicName: String,
    var topicCategories: List<TopicCategory>
)
