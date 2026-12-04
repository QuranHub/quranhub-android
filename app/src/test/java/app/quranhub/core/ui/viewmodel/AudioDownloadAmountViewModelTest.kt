package app.quranhub.core.ui.viewmodel

import app.cash.turbine.test
import app.quranhub.core.ui.viewmodel.AudioDownloadAmountViewModel.AudioDownloadAmountEvent
import app.quranhub.testutil.FakeQuranAudioDownloads
import app.quranhub.testutil.MainDispatcherRule
import app.quranhub.testutil.fakeApplication
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AudioDownloadAmountViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(StandardTestDispatcher())

    private val downloads = FakeQuranAudioDownloads()
    private val viewModel = AudioDownloadAmountViewModel(
        fakeApplication(), recitationId = 1, reciterId = "sheikh-1", initialSuraId = 18,
        audioDownloads = downloads
    )

    private fun TestScope.startDownload() {
        viewModel.startDownload()
        runCurrent()
    }

    @Test
    fun `the initial sura is preselected with the download sura option`() {
        val initial = viewModel.uiState.value

        assertEquals(18, initial.suraId)
        // OPTION_DOWNLOAD_SURA is private, so compare with what the sura option itself selects
        // (not with the UiState default, which would only prove the default equals itself).
        viewModel.onSuraDownloadOptionSelected()
        assertEquals(viewModel.uiState.value.selectedOption, initial.selectedOption)
        viewModel.onDownloadAllOptionSelected()
        assertNotEquals(viewModel.uiState.value.selectedOption, initial.selectedOption)
    }

    @Test
    fun `by default the initial sura is downloaded`() =
        runTest(mainDispatcherRule.dispatcher) {
            startDownload()

            assertEquals(listOf("register:1:sheikh-1", "sura:1:sheikh-1:18"), downloads.calls)
        }

    @Test
    fun `selecting a sura changes the sura that is downloaded`() =
        runTest(mainDispatcherRule.dispatcher) {
            viewModel.onSuraSelected(36)
            startDownload()

            assertEquals(36, viewModel.uiState.value.suraId)
            assertEquals(listOf("register:1:sheikh-1", "sura:1:sheikh-1:36"), downloads.calls)
        }

    @Test
    fun `download all downloads the whole Quran`() =
        runTest(mainDispatcherRule.dispatcher) {
            viewModel.onDownloadAllOptionSelected()
            startDownload()

            assertEquals(listOf("register:1:sheikh-1", "quran:1:sheikh-1"), downloads.calls)
        }

    @Test
    fun `download all is a different option from download sura`() {
        val suraOption = viewModel.uiState.value.selectedOption

        viewModel.onDownloadAllOptionSelected()

        assertNotEquals(suraOption, viewModel.uiState.value.selectedOption)
    }

    @Test
    fun `selecting a sura after download all switches back to the sura option`() =
        runTest(mainDispatcherRule.dispatcher) {
            viewModel.onDownloadAllOptionSelected()

            viewModel.onSuraSelected(2)
            startDownload()

            assertEquals(listOf("register:1:sheikh-1", "sura:1:sheikh-1:2"), downloads.calls)
        }

    @Test
    fun `choosing the sura option again keeps the selected sura`() =
        runTest(mainDispatcherRule.dispatcher) {
            viewModel.onSuraSelected(55)
            viewModel.onDownloadAllOptionSelected()

            viewModel.onSuraDownloadOptionSelected()
            startDownload()

            assertEquals(55, viewModel.uiState.value.suraId)
            assertEquals(listOf("register:1:sheikh-1", "sura:1:sheikh-1:55"), downloads.calls)
        }

    @Test
    fun `starting a download emits DownloadStarted`() =
        runTest(mainDispatcherRule.dispatcher) {
            viewModel.events.test {
                viewModel.startDownload()
                runCurrent()

                assertEquals(AudioDownloadAmountEvent.DownloadStarted, awaitItem())
                expectNoEvents()
            }
        }

    @Test
    fun `starting a download for the whole Quran emits DownloadStarted`() =
        runTest(mainDispatcherRule.dispatcher) {
            viewModel.onDownloadAllOptionSelected()

            viewModel.events.test {
                viewModel.startDownload()
                runCurrent()

                assertEquals(AudioDownloadAmountEvent.DownloadStarted, awaitItem())
            }
        }

    @Test
    fun `a failing registration starts no download and emits no event`() =
        runTest(mainDispatcherRule.dispatcher) {
            downloads.failOnRegister = IllegalStateException("db closed")

            viewModel.events.test {
                viewModel.startDownload()
                runCurrent()

                expectNoEvents()
            }
            assertEquals(emptyList<String>(), downloads.calls)
        }

    @Test
    fun `a failing sura download is swallowed and emits no event`() =
        runTest(mainDispatcherRule.dispatcher) {
            downloads.failOnDownload = IllegalStateException("service unavailable")

            viewModel.events.test {
                viewModel.startDownload()
                runCurrent()

                expectNoEvents()
            }
            assertEquals(listOf("register:1:sheikh-1"), downloads.calls)
        }

    @Test
    fun `a failing whole Quran download is swallowed and emits no event`() =
        runTest(mainDispatcherRule.dispatcher) {
            viewModel.onDownloadAllOptionSelected()
            downloads.failOnDownload = IllegalStateException("service unavailable")

            viewModel.events.test {
                viewModel.startDownload()
                runCurrent()

                expectNoEvents()
            }
        }

    @Test
    fun `starting twice starts two downloads`() =
        runTest(mainDispatcherRule.dispatcher) {
            startDownload()
            startDownload()

            assertEquals(2, downloads.calls.count { it.startsWith("sura:") })
        }
}
