package app.quranhub.core.data.local.db

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.DeleteTable
import androidx.room.Room.databaseBuilder
import androidx.room.RoomDatabase
import androidx.room.migration.AutoMigrationSpec
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.dao.BookmarkDao
import app.quranhub.core.data.local.dao.NoteDao
import app.quranhub.core.data.local.dao.QuranAudioDao
import app.quranhub.core.data.local.dao.ReciterDao
import app.quranhub.core.data.local.dao.ReciterRecitationDao
import app.quranhub.core.data.local.dao.TranslationBookDao
import app.quranhub.core.data.local.entity.AyaBookmark
import app.quranhub.core.data.local.entity.AyaRecorder
import app.quranhub.core.data.local.entity.BookmarkType
import app.quranhub.core.data.local.entity.Note
import app.quranhub.core.data.local.entity.QuranAudio
import app.quranhub.core.data.local.entity.Recitation
import app.quranhub.core.data.local.entity.Reciter
import app.quranhub.core.data.local.entity.ReciterRecitation
import app.quranhub.core.data.local.entity.TranslationBook

@Database(
    entities = [AyaBookmark::class, BookmarkType::class, TranslationBook::class, Note::class, Recitation::class, Reciter::class, ReciterRecitation::class, QuranAudio::class, AyaRecorder::class],
    version = 6,
    autoMigrations = [
        AutoMigration(from = 3, to = 4),
        AutoMigration(from = 4, to = 5, spec = UserDatabase.Migration4To5Spec::class),
        AutoMigration(from = 5, to = 6)
    ],
    exportSchema = true
)
abstract class UserDatabase : RoomDatabase() {

    abstract val bookmarkDao: BookmarkDao

    abstract val translationBookDao: TranslationBookDao

    abstract val noteDao: NoteDao

    abstract val reciterDao: ReciterDao

    abstract val reciterRecitationDao: ReciterRecitationDao

    abstract val quranAudioDao: QuranAudioDao

    companion object {
        private const val DATABASE_NAME = "user.db"

        @Volatile
        private var instance: UserDatabase? = null

        @JvmStatic
        fun getInstance(context: Context): UserDatabase {
            return instance ?: synchronized(UserDatabase::class.java) {
                instance ?: databaseBuilder(
                    context.applicationContext,
                    UserDatabase::class.java, DATABASE_NAME
                )
                    // These versions predate the exported schemas, so nothing can migrate them.
                    .fallbackToDestructiveMigrationFrom(dropAllTables = true, 1, 2)
                    .addCallback(SeedCallback)
                    .build().also { instance = it }
            }
        }
    }

    /** Adds the rows that bookmarks and downloads refer to. Running it on every open repairs a database without them. */
    internal object SeedCallback : Callback() {
        override fun onOpen(connection: SQLiteConnection) {
            connection.execSQL(
                "INSERT OR IGNORE INTO BookmarkType(typeId, bookmarkTypeName, colorIndex) VALUES " +
                        "(${Constants.BookmarkType.FAVORITE}, 'Favorite', 0), " +
                        "(${Constants.BookmarkType.RECITING}, 'Reciting', 0), " +
                        "(${Constants.BookmarkType.NOTE}, 'Note', 0), " +
                        "(${Constants.BookmarkType.MEMORIZE}, 'Memorize', 0)"
            )
            connection.execSQL(
                "INSERT OR IGNORE INTO Recitation(id, name) VALUES " +
                        "(${Constants.Recitation.HAFS_ID}, 'حفص عن عاصم'), " +
                        "(${Constants.Recitation.WARSH_ID}, 'ورش عن نافع')"
            )
        }
    }

    @DeleteTable.Entries(
        DeleteTable(
            tableName = "Book"
        )
    )
    class Migration4To5Spec : AutoMigrationSpec
}