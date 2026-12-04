package app.quranhub.testutil

import android.app.Application
import androidx.room.Room
import app.quranhub.core.data.local.db.MushafDatabase
import app.quranhub.core.data.local.db.UserDatabase
import app.quranhub.core.data.local.entity.Aya
import org.junit.rules.ExternalResource
import org.robolectric.RuntimeEnvironment

/**
 * Support for Room tests that run on the JVM under Robolectric
 * (`@RunWith(RobolectricTestRunner::class)`; the SDK is pinned in `robolectric.properties`).
 */

/** The Robolectric application. Call it from a test or a rule running inside the Robolectric sandbox. */
fun robolectricApplication(): Application = RuntimeEnvironment.getApplication()

/**
 * An in-memory [UserDatabase] with main-thread queries allowed.
 *
 * It is built with the same entities, DAOs and foreign keys as production but WITHOUT the
 * `getInstance` callbacks, so it starts empty (no seed data).
 */
class InMemoryUserDatabaseRule : ExternalResource() {
    lateinit var db: UserDatabase
        private set

    override fun before() {
        db = Room.inMemoryDatabaseBuilder(robolectricApplication(), UserDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    override fun after() {
        db.close()
    }
}

/**
 * Drops the cached `getInstance` singletons of [UserDatabase] and [MushafDatabase].
 *
 * Robolectric gives each test a fresh application (and data directory), but the singletons are
 * static, so without this a test would keep talking to the previous test's closed database.
 * Closes the old instances first. Use as a rule in tests that go through `getInstance` (directly
 * or via an `*InteractorImp`).
 */
class DatabaseSingletonsRule : ExternalResource() {
    override fun before() = reset()

    override fun after() = reset()

    /** Closes and forgets the cached instances, as if the process had been restarted. */
    fun reset() {
        clear(UserDatabase::class.java) { (it as UserDatabase).close() }
        clear(MushafDatabase::class.java) { (it as MushafDatabase).close() }
    }

    // `instance` is `@Volatile private var` in the companion, i.e. a private static field of the
    // outer class.
    private fun clear(owner: Class<*>, close: (Any) -> Unit) {
        val field = owner.getDeclaredField("instance").apply { isAccessible = true }
        field.get(null)?.let(close)
        field.set(null, null)
    }
}

/** A minimal [Aya] for rows that only need identity and a page/juz. */
fun aya(
    id: Int,
    sura: Int = 1,
    suraAya: Int = id,
    page: Int = 1,
    juz: Int = 1,
    text: String = "text-$id",
    pureText: String = "pure-$id"
) = Aya(
    id = id, sura = sura, suraAya = suraAya, text = text, pureText = pureText, page = page,
    amount = 1.5, juz = juz, x = 1, y = 2, xw = 3, yw = 4, tafseer = "tafseer-$id"
)
