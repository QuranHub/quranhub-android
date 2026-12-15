package app.quranhub.feature.mushaf.viewmodel

import androidx.lifecycle.SavedStateHandle
import app.quranhub.core.data.model.SearchModel
import app.quranhub.feature.mushaf.interactor.TopicInteractor
import app.quranhub.feature.mushaf.viewmodel.TopicViewModel.TopicAyasUiState
import app.quranhub.testutil.MainDispatcherRule
import app.quranhub.testutil.fakeApplication
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class TopicViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val ayas = listOf(
        SearchModel(id = 1, pureText = "بسم الله"),
        SearchModel(id = 2, pureText = "الحمد لله Rabb"),
        SearchModel(id = 3, pureText = null),
    )
    private val interactor = object : TopicInteractor {
        override suspend fun getAyas(categoryId: Int) = ayas
    }
    private val savedState = SavedStateHandle()
    private val viewModel = TopicViewModel(fakeApplication(), savedState, interactor)

    @Test
    fun `changing the query publishes it`() {
        viewModel.onQueryChange("الله")

        assertEquals("الله", viewModel.uiState.value.query)
    }

    @Test
    fun `the query is restored from the saved state`() {
        viewModel.onQueryChange("الله")

        val restoredState = SavedStateHandle(mapOf("query" to savedState["query"]))
        val restored = TopicViewModel(fakeApplication(), restoredState, interactor)

        assertEquals("الله", restored.uiState.value.query)
    }

    @Test
    fun `loading the ayas keeps the query`() {
        viewModel.onQueryChange("الله")

        viewModel.getAyas(4)

        assertEquals(TopicAyasUiState(loading = false, ayahs = ayas, query = "الله"), viewModel.uiState.value)
    }

    @Test
    fun `only ayas whose text contains the query are visible, ignoring case`() {
        val state = TopicAyasUiState(loading = false, ayahs = ayas, query = "rABB")

        assertEquals(listOf(ayas[1]), state.visibleAyahs)
    }

    @Test
    fun `an aya without text is visible only with an empty query`() {
        assertEquals(ayas, TopicAyasUiState(loading = false, ayahs = ayas).visibleAyahs)
    }
}
