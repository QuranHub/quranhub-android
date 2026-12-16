package app.quranhub.testutil

import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.rules.ExternalResource

/** Writes app state before the activity starts; order it outside the compose rule with `RuleChain`. */
class SeedRule(private val seed: (Context) -> Unit) : ExternalResource() {

    override fun before() {
        seed(InstrumentationRegistry.getInstrumentation().targetContext)
    }
}
