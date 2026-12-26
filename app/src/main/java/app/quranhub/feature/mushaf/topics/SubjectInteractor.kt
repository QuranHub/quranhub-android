package app.quranhub.feature.mushaf.topics

interface SubjectInteractor {
    suspend fun getSubjects(subjects: List<String>, subjectsCategory: List<String>): List<TopicModel>
}
