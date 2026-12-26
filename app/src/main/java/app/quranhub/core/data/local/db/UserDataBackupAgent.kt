package app.quranhub.core.data.local.db

import android.app.backup.BackupAgent
import android.app.backup.BackupDataInput
import android.app.backup.BackupDataOutput
import android.os.ParcelFileDescriptor
import app.quranhub.core.data.Constants
import kotlinx.coroutines.runBlocking
import java.io.File

/** Android's Auto Backup does the backup (`res/xml/data_extraction_rules.xml`); this only cleans up after a restore. */
class UserDataBackupAgent : BackupAgent() {

    override fun onBackup(oldState: ParcelFileDescriptor?, data: BackupDataOutput?, newState: ParcelFileDescriptor?) = Unit

    override fun onRestore(data: BackupDataInput?, appVersionCode: Int, newState: ParcelFileDescriptor?) = Unit

    override fun onRestoreFinished() = runBlocking {
        UserDatabase.getInstance(this@UserDataBackupAgent).forgetMissingDownloads(
            quranAudioDir = getExternalFilesDir(null)?.let { File(it, Constants.Directory.QURAN_AUDIO) },
            translationFile = ::getDatabasePath
        )
    }
}

/** Cloud backups leave the downloaded files out, so their rows would show downloads that aren't on the device. */
internal suspend fun UserDatabase.forgetMissingDownloads(quranAudioDir: File?, translationFile: (String) -> File) {
    if (quranAudioDir?.exists() == false) quranAudioDao.deleteAll()
    translationBookDao.getAll()
        .filterNot { translationFile(it.databaseName).exists() }
        .forEach { translationBookDao.delete(it) }
}
