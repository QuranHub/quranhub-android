package app.quranhub.feature.mushaf.ui

import app.cash.paparazzi.Paparazzi
import app.quranhub.core.data.model.SearchModel
import app.quranhub.core.data.model.TopicCategory
import app.quranhub.feature.mushaf.model.TopicModel
import app.quranhub.feature.mushaf.viewmodel.SubjectsViewModel.SubjectsUiState
import app.quranhub.feature.mushaf.viewmodel.TopicViewModel.TopicAyasUiState
import app.quranhub.testutil.ArabicRtl
import app.quranhub.testutil.screen
import app.quranhub.testutil.snapshotPaparazzi
import org.junit.Rule
import org.junit.Test

private val Topics = SubjectsUiState(
    loading = false,
    subjects = listOf(
        TopicModel("Islam Provisions", listOf(TopicCategory("Prayer", 12, 1))),
        TopicModel("Human being", listOf(TopicCategory("Mind", 3, 2), TopicCategory("Description", 9, 3))),
        TopicModel("Belief and Believers", listOf(TopicCategory("Faith", 7, 4))),
    ),
)

private val ArabicTopics = SubjectsUiState(
    loading = false,
    subjects = listOf(
        TopicModel("أحكام الإسلام", listOf(TopicCategory("الصلاة", 12, 1))),
        TopicModel("الإنسان", listOf(TopicCategory("العقل", 3, 2))),
    ),
)

private val Ayas = listOf(
    SearchModel(1, 1, "بسم الله الرحمن الرحيم", "بسم الله الرحمن الرحيم", 1, 1, 1, 1, 1),
    SearchModel(14, 2, "ختم الله على قلوبهم وعلى سمعهم", "ختم الله على قلوبهم وعلى سمعهم وعلى أبصارهم غشاوة", 3, 7, 1, 1, 1),
    SearchModel(82, 2, "أفتطمعون أن يؤمنوا لكم", "أفتطمعون أن يؤمنوا لكم وقد كان فريق منهم يسمعون كلام الله", 11, 75, 1, 2, 1),
)

class TopicsSnapshotTest {
    @get:Rule
    val paparazzi = snapshotPaparazzi()

    @Test
    fun `topics`() = paparazzi.topics(Topics)

    @Test
    fun `topics loading`() = paparazzi.topics(SubjectsUiState())

    @Test
    fun `topic ayas`() = paparazzi.topicAyas(TopicAyasUiState(loading = false, ayahs = Ayas))

    @Test
    fun `topic ayas loading`() = paparazzi.topicAyas(TopicAyasUiState())
}

class TopicsArabicSnapshotTest {
    @get:Rule
    val paparazzi = snapshotPaparazzi(ArabicRtl)

    @Test
    fun `topics in Arabic`() = paparazzi.topics(ArabicTopics, rtl = true)

    @Test
    fun `topic ayas in Arabic`() =
        paparazzi.topicAyas(TopicAyasUiState(loading = false, ayahs = Ayas), title = "العقل", rtl = true)
}

private fun Paparazzi.topics(state: SubjectsUiState, rtl: Boolean = false) = screen(rtl) {
    TopicsScreen(state, {}, {}, {})
}

private fun Paparazzi.topicAyas(state: TopicAyasUiState, title: String = "Mind", rtl: Boolean = false) =
    screen(rtl) { TopicAyasScreen(state, title, {}, {}, {}) }
