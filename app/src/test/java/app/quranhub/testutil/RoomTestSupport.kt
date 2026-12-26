package app.quranhub.testutil

import androidx.room.Room
import androidx.room.execSQL
import androidx.room.useWriterConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.quranhub.core.data.local.db.MushafDatabase
import app.quranhub.core.data.local.db.UserDatabase
import app.quranhub.core.data.local.entity.Aya
import app.quranhub.core.data.local.entity.BookmarkType
import io.mockk.every
import java.io.File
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

    /** Production seeds these rows in raw SQL, so no DAO inserts them. */
    suspend fun insertRecitations() = db.useWriterConnection {
        it.execSQL("INSERT INTO Recitation VALUES (1, 'Hafs'), (2, 'Warsh')")
    }

    /** Production seeds the types whose id matters in raw SQL too. */
    suspend fun insertBookmarkType(type: BookmarkType) = db.useWriterConnection {
        it.execSQL("INSERT INTO BookmarkType VALUES (${type.typeId}, '${type.bookmarkTypeName}', ${type.colorIndex})")
    }
}

/** The database the app ships, opened from [copy], a file it is copied to. */
fun bundledMushafDatabase(copy: File): MushafDatabase {
    File("src/main/assets/databases/mushaf_metadata.db").copyTo(copy, overwrite = true)
    val app = fakeApplication().also { every { it.getDatabasePath(any()) } returns copy }
    // No migration fallback, so opening fails if the asset's version or tables differ from the entities.
    return Room.databaseBuilder(app, MushafDatabase::class.java, copy.path)
        .setDriver(BundledSQLiteDriver())
        .allowMainThreadQueries()
        .build()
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
