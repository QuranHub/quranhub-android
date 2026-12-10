package app.quranhub.testutil

import android.util.Log
import org.junit.Assert.assertEquals
import org.junit.Test

/** Guards the test-source `android.util.Log` shadow: ViewModels call `Log` and must not throw on the JVM. */
class UnitTestConfigTest {

    @Test
    fun `android util Log calls return defaults instead of throwing`() {
        assertEquals(0, Log.e("UnitTestConfigTest", "no framework available"))
    }
}
