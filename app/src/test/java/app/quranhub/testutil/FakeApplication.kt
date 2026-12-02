package app.quranhub.testutil

import android.app.Application
import android.content.res.Resources
import io.mockk.every
import io.mockk.mockk

/**
 * Builds a relaxed MockK [Application] for ViewModels that take an `Application` and read
 * resources (`getString(R.string.…)`, `resources.getStringArray(R.array.…)`).
 *
 * Lookups are deterministic so tests can assert on them:
 * - `getString(id)` returns `strings[id]`, or `"string_<id>"` when [strings] has no entry.
 * - `getString(id, args…)` formats the same text with `String.format`.
 * - `resources.getStringArray(id)` returns `stringArrays[id]`, or an empty array.
 * - `resources` and `applicationContext` return the same mocks, so `application.resources`
 *   and `application.applicationContext.getString(…)` behave consistently.
 *
 * Everything else (SharedPreferences, assets, system services, …) is relaxed and returns
 * defaults. Tests that need real behavior from those should inject a fake through the
 * ViewModel's constructor seam instead (see AGENTS.md → Testing).
 */
fun fakeApplication(
    strings: Map<Int, String> = emptyMap(),
    stringArrays: Map<Int, Array<String>> = emptyMap()
): Application {
    fun textFor(id: Int): String = strings[id] ?: "string_$id"

    // MockK passes varargs either flattened or as a single trailing array; accept both.
    fun format(template: String, rest: List<Any?>): String {
        val formatArgs = rest.singleOrNull().let { if (it is Array<*>) it.toList() else rest }
        return String.format(template, *formatArgs.toTypedArray())
    }

    val resources = mockk<Resources>(relaxed = true) {
        every { getString(any()) } answers { textFor(firstArg()) }
        every { getString(any(), *anyVararg()) } answers {
            format(textFor(firstArg()), args.drop(1))
        }
        every { getStringArray(any()) } answers { stringArrays[firstArg()] ?: emptyArray() }
    }

    val application = mockk<Application>(relaxed = true)
    every { application.resources } returns resources
    every { application.applicationContext } returns application
    every { application.getString(any()) } answers { textFor(firstArg()) }
    every { application.getString(any(), *anyVararg()) } answers {
        format(textFor(firstArg()), args.drop(1))
    }
    return application
}
