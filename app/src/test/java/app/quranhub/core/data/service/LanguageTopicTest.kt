package app.quranhub.core.data.service

import app.quranhub.core.data.local.prefs.AppPreferencesManager
import app.quranhub.testutil.InMemoryPreferencesApplication
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException

class LanguageTopicTest {

    private val application = InMemoryPreferencesApplication()
    private val calls = mutableListOf<String>()
    private var failing: String? = null

    private suspend fun update(language: String) {
        AppPreferencesManager.persistAppLangSetting(application, language)
        updateLanguageTopic(application, { call("subscribe $it") }, { call("unsubscribe $it") })
    }

    private fun call(call: String) {
        if (call == failing) throw IOException(call)
        calls += call
    }

    @Test
    fun `the first start subscribes to the app's language`() = runTest {
        update("ar")

        assertEquals(listOf("subscribe language_ar"), calls)
    }

    @Test
    fun `a start in the same language changes nothing`() = runTest {
        update("ar")
        calls.clear()

        update("ar")

        assertEquals(emptyList<String>(), calls)
    }

    @Test
    fun `a new language replaces the topic of the last one`() = runTest {
        update("ar")
        calls.clear()

        update("fr")

        assertEquals(listOf("subscribe language_fr", "unsubscribe language_ar"), calls)
    }

    @Test
    fun `a change that failed is made again at the next start`() = runTest {
        update("ar")
        failing = "unsubscribe language_ar"
        val _ = runCatching { update("fr") }
        failing = null
        calls.clear()

        update("fr")

        assertEquals(listOf("subscribe language_fr", "unsubscribe language_ar"), calls)
    }

    @Test
    fun `going back after a change that failed leaves the topic in between`() = runTest {
        update("ar")
        failing = "subscribe language_fr"
        val _ = runCatching { update("fr") }
        failing = null
        calls.clear()

        update("ar")

        assertEquals(listOf("subscribe language_ar", "unsubscribe language_fr"), calls)
    }
}
