package app.quranhub.core.data.download

import app.cash.turbine.test
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Test

class QuranAudioQueueTest {

    @Test
    fun `a queue that was idle from the start doesn't end`() = runTest {
        flowOf(false, false).ends().test { awaitComplete() }
    }

    @Test
    fun `a queue ends once when its last download does`() = runTest {
        flowOf(false, true, true, false, false).ends().test {
            awaitItem()
            awaitComplete()
        }
    }

    @Test
    fun `a queue that runs again ends again`() = runTest {
        flowOf(true, false, true, false).ends().test {
            awaitItem()
            awaitItem()
            awaitComplete()
        }
    }
}
