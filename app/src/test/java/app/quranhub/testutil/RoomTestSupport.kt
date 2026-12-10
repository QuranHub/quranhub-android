package app.quranhub.testutil

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.quranhub.core.data.local.db.UserDatabase
import app.quranhub.core.data.local.entity.Aya
import org.junit.rules.ExternalResource

/**
 * An in-memory [UserDatabase] on the bundled SQLite driver, with main-thread queries allowed.
 *
 * It is built with the same entities, DAOs and foreign keys as production but WITHOUT the
 * `getInstance` callbacks, so it starts empty (no seed data). Runs on the plain JVM.
 */
class InMemoryUserDatabaseRule : ExternalResource() {
    lateinit var db: UserDatabase
        private set

    override fun before() {
        db = Room.inMemoryDatabaseBuilder(fakeApplication(), UserDatabase::class.java)
            .setDriver(BundledSQLiteDriver())
            // The main looper is a null stub on the JVM, so Room's main-thread check would throw.
            .allowMainThreadQueries()
            .build()
    }

    override fun after() {
        db.close()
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
