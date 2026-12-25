package app.quranhub.core.data.local.db

import android.content.Context
import app.quranhub.core.data.local.dao.TranslationDao
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Reads the downloaded translation books and keeps the last one open. */
class TranslationBooks(private val open: (dbName: String) -> TranslationDatabase) : AutoCloseable {

    constructor(context: Context) : this({ TranslationDatabase.newInstance(context, it) })

    private val mutex = Mutex()
    private var openName: String? = null
    private var database: TranslationDatabase? = null

    suspend fun <T> read(dbName: String, query: suspend (TranslationDao) -> T): T = mutex.withLock {
        if (openName != dbName) {
            close()
            database = open(dbName)
            openName = dbName
        }
        query(checkNotNull(database).translationDao)
    }

    override fun close() {
        database?.close()
        database = null
        openName = null
    }
}
