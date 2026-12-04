package app.quranhub.testutil

import app.cash.turbine.test
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Proves the [MainDispatcherRule] + `runTest` + Turbine combination works for ViewModel-style code. */
@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRuleTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `coroutines launched on Main run eagerly with the default unconfined dispatcher`() = runTest {
        var ran = false

        CoroutineScope(Dispatchers.Main).launch { ran = true }

        assertEquals(true, ran)
    }

    @Test
    fun `state exposed from a Main-scoped stateIn is observable with Turbine`() = runTest {
        val upstream = MutableStateFlow(1)
        val exposed = upstream
            .map { "value $it" }
            .stateIn(CoroutineScope(Dispatchers.Main), SharingStarted.Eagerly, "initial")

        exposed.test {
            assertEquals("value 1", awaitItem())
            upstream.value = 2
            assertEquals("value 2", awaitItem())
        }
    }
}

/** A [StandardTestDispatcher] makes Main coroutines wait until the test advances the scheduler. */
@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRuleStandardDispatcherTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(StandardTestDispatcher())

    @Test
    fun `coroutines launched on Main are deferred until the scheduler advances`() =
        runTest(mainDispatcherRule.dispatcher) {
            var ran = false

            CoroutineScope(Dispatchers.Main).launch { ran = true }
            assertEquals(false, ran)

            advanceUntilIdle()
            assertEquals(true, ran)
        }
}
