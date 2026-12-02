package app.quranhub.testutil

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description

/**
 * Replaces [Dispatchers.Main] with [dispatcher] for the duration of each test, so code that
 * uses `viewModelScope` (which runs on `Dispatchers.Main.immediate`) works on the JVM.
 *
 * Defaults to [UnconfinedTestDispatcher]: launched coroutines start eagerly, which keeps
 * ViewModel tests free of manual `advanceUntilIdle()` calls. Pass a `StandardTestDispatcher()`
 * when a test needs to control exactly when queued coroutines run.
 *
 * Usage:
 * ```
 * @get:Rule val mainDispatcherRule = MainDispatcherRule()
 * ```
 * To share the scheduler with `runTest`, use `runTest(mainDispatcherRule.dispatcher)`.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(
    val dispatcher: TestDispatcher = UnconfinedTestDispatcher()
) : TestWatcher() {

    override fun starting(description: Description) {
        Dispatchers.setMain(dispatcher)
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}
