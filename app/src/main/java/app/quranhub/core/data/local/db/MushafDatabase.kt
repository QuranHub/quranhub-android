package app.quranhub.core.data.local.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import app.quranhub.core.data.local.dao.AyaDao
import app.quranhub.core.data.local.dao.AyaQuranSubjectDao
import app.quranhub.core.data.local.dao.HizbQuarterDao
import app.quranhub.core.data.local.dao.JuzDao
import app.quranhub.core.data.local.dao.QuranSubjectCategoryDao
import app.quranhub.core.data.local.dao.QuranSubjectDao
import app.quranhub.core.data.local.dao.SuraDao
import app.quranhub.core.data.local.entity.Aya
import app.quranhub.core.data.local.entity.AyaQuranSubject
import app.quranhub.core.data.local.entity.HizbQuarter
import app.quranhub.core.data.local.entity.Juz
import app.quranhub.core.data.local.entity.QuranSubject
import app.quranhub.core.data.local.entity.QuranSubjectCategory
import app.quranhub.core.data.local.entity.Sura

/**
 * Read-only Quran metadata, shipped as an asset. To change it, edit the asset, then raise both `version` here
 * and the asset's `PRAGMA user_version` to the same number: if they differ, Room opens an empty database.
 */
@Database(
    entities = [Sura::class, Aya::class, HizbQuarter::class, Juz::class, QuranSubjectCategory::class, QuranSubject::class, AyaQuranSubject::class],
    version = 3,
    exportSchema = false
)
abstract class MushafDatabase : RoomDatabase() {

    abstract val ayaDao: AyaDao

    abstract val hizbQuarterDao: HizbQuarterDao

    abstract val juzDao: JuzDao

    abstract val suraDao: SuraDao

    abstract val quranSubjectCategoryDao: QuranSubjectCategoryDao

    abstract val quranSubjectDao: QuranSubjectDao

    abstract val ayaQuranSubjectDao: AyaQuranSubjectDao

    companion object {

        private const val DATABASE_NAME = "mushaf_metadata.db"

        @Volatile
        private var instance: MushafDatabase? = null

        @JvmStatic
        fun getInstance(context: Context): MushafDatabase {
            val appContext = context.applicationContext
            return instance ?: synchronized(MushafDatabase::class.java) {
                instance ?: Room.databaseBuilder(
                    appContext,
                    MushafDatabase::class.java, DATABASE_NAME
                )
                    .createFromAsset("databases/$DATABASE_NAME")
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .addCallback(object : Callback() {
                        // Runs only if the asset couldn't be copied. Room would never retry over the empty file.
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            appContext.deleteDatabase(DATABASE_NAME)
                            error("Could not copy $DATABASE_NAME from the assets")
                        }
                    })
                    .build().also { instance = it }
            }
        }
    }
}