package app.quranhub.feature.mushaf.viewmodel

import androidx.lifecycle.SavedStateHandle
import app.quranhub.core.data.model.TopicCategory
import app.quranhub.feature.mushaf.interactor.SubjectInteractor
import app.quranhub.feature.mushaf.model.TopicModel
import app.quranhub.feature.mushaf.viewmodel.SubjectsViewModel.SubjectsUiState
import app.quranhub.testutil.MainDispatcherRule
import app.quranhub.testutil.fakeApplication
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SubjectsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val topics = listOf(
        TopicModel("Islam Provisions", listOf(TopicCategory("Prayer", 12, 1))),
        TopicModel("Human being", emptyList()),
    )
    private val interactor = object : SubjectInteractor {
        override suspend fun getSubjects(subjects: List<String>, subjectsCategory: List<String>) = topics
    }
    private val savedState = SavedStateHandle()
    private val viewModel = SubjectsViewModel(fakeApplication(), savedState, interactor)

    @Test
    fun `changing the query publishes it`() {
        viewModel.onQueryChange("human")

        assertEquals("human", viewModel.uiState.value.query)
    }

    @Test
    fun `the query is restored from the saved state`() {
        viewModel.onQueryChange("human")

        val restoredState = SavedStateHandle(mapOf("query" to savedState["query"]))
        val restored = SubjectsViewModel(fakeApplication(), restoredState, interactor)

        assertEquals("human", restored.uiState.value.query)
    }

    @Test
    fun `loading the subjects keeps the query`() {
        viewModel.onQueryChange("human")

        viewModel.getSubjects(emptyList(), emptyList())

        assertEquals(SubjectsUiState(loading = false, subjects = topics, query = "human"), viewModel.uiState.value)
    }

    @Test
    fun `only topics whose name contains the query are visible, ignoring case`() {
        val state = SubjectsUiState(loading = false, subjects = topics, query = "HUMAN")

        assertEquals(listOf(topics[1]), state.visibleSubjects)
    }

    @Test
    fun `every topic is visible with an empty query`() {
        assertEquals(topics, SubjectsUiState(loading = false, subjects = topics).visibleSubjects)
    }
}
