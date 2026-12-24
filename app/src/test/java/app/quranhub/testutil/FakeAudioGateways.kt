package app.quranhub.testutil

import android.app.Application
import app.quranhub.core.data.local.entity.Reciter
import app.quranhub.core.data.model.ReciterModel
import app.quranhub.core.data.repository.RemoteReciters
import app.quranhub.core.data.util.AudioDownloadsStore
import app.quranhub.core.data.util.QuranAudioDeletion
import app.quranhub.core.data.util.QuranAudioDownloads
import io.mockk.every

/**
 * [fakeApplication] whose `getSharedPreferences` is backed by [preferences], so both resource
 * lookups and `AppPreferencesManager` work in one `Application`.
 */
fun fakeApplicationWithPreferences(
    preferences: InMemoryPreferencesApplication,
    strings: Map<Int, String> = emptyMap(),
    stringArrays: Map<Int, Array<String>> = emptyMap()
): Application = fakeApplication(strings, stringArrays).also { app ->
    every { app.getSharedPreferences(any(), any()) } answers {
        preferences.getSharedPreferences(firstArg(), secondArg())
    }
}

/** In-memory [AudioDownloadsStore] with call records and failure hooks. */
class FakeAudioDownloadsStore : AudioDownloadsStore {
    /** Reciters returned by [recitersForRecitation], per recitation id. */
    val recitersByRecitation = mutableMapOf<Int, List<Reciter>>()

    /** Reciters "stored" in the DB (looked up by [reciterById]). */
    val storedReciters = mutableMapOf<String, Reciter>()
    val insertedReciters = mutableListOf<Reciter>()

    /** Downloaded sura ids per (recitation id, reciter id). */
    val downloadedSuras = mutableMapOf<Pair<Int, String>, List<Int>>()
    val downloadedRecitersCounts = mutableMapOf<Int, Int>()

    var failOnRecitersForRecitation: Exception? = null
    var failOnInsert: Exception? = null
    var failOnCounts: Exception? = null

    override suspend fun recitersForRecitation(recitationId: Int): List<Reciter> {
        failOnRecitersForRecitation?.let { throw it }
        return recitersByRecitation[recitationId].orEmpty()
    }

    override suspend fun reciterById(reciterId: String): Reciter? = storedReciters[reciterId]

    override suspend fun insertReciter(reciter: Reciter) {
        failOnInsert?.let { throw it }
        insertedReciters += reciter
        storedReciters[reciter.id] = reciter
    }

    override suspend fun downloadedSuraIds(recitationId: Int, reciterId: String): List<Int> =
        downloadedSuras[recitationId to reciterId].orEmpty()

    override suspend fun downloadedRecitersCount(recitationId: Int): Int {
        failOnCounts?.let { throw it }
        return downloadedRecitersCounts[recitationId] ?: 0
    }

    override suspend fun hasDownloadedAudio(recitationId: Int, reciterId: String, suraId: Int): Boolean =
        suraId in downloadedSuras[recitationId to reciterId].orEmpty()
}

/** Records the calls in order; each can be made to fail. */
class FakeQuranAudioDownloads : QuranAudioDownloads {
    /** `register:<recitation>:<reciter>`, `sura:<recitation>:<reciter>:<sura>`, `quran:<recitation>:<reciter>`. */
    val calls = mutableListOf<String>()
    var failOnRegister: Exception? = null
    var failOnDownload: Exception? = null

    override suspend fun registerReciterRecitation(recitationId: Int, reciterId: String) {
        failOnRegister?.let { throw it }
        calls += "register:$recitationId:$reciterId"
    }

    override fun downloadSura(recitationId: Int, reciterId: String, suraId: Int) {
        failOnDownload?.let { throw it }
        calls += "sura:$recitationId:$reciterId:$suraId"
    }

    override fun downloadQuran(recitationId: Int, reciterId: String) {
        failOnDownload?.let { throw it }
        calls += "quran:$recitationId:$reciterId"
    }
}

/** Records deletions in order; [onDelete] lets a test change fake state like the real delete does. */
class FakeQuranAudioDeletion : QuranAudioDeletion {
    /** `recitation:<id>`, `reciter:<recitation>:<reciter>`, `sura:<recitation>:<reciter>:<sura>`. */
    val calls = mutableListOf<String>()
    var failure: Exception? = null
    var onDelete: (String) -> Unit = {}

    private fun record(call: String) {
        failure?.let { throw it }
        calls += call
        onDelete(call)
    }

    override suspend fun deleteRecitation(recitationId: Int) = record("recitation:$recitationId")

    override suspend fun deleteReciter(recitationId: Int, reciterId: String) =
        record("reciter:$recitationId:$reciterId")

    override suspend fun deleteSura(recitationId: Int, reciterId: String, suraId: Int) =
        record("sura:$recitationId:$reciterId:$suraId")
}

/** [RemoteReciters] returning [recitersByKey] (by recitation key) or throwing [failure]. */
class FakeRemoteReciters : RemoteReciters {
    val recitersByKey = mutableMapOf<String, List<ReciterModel>>()
    val requestedKeys = mutableListOf<String>()
    var failure: Exception? = null

    override suspend fun getRecitersForRecitation(recitationKey: String): List<ReciterModel> {
        requestedKeys += recitationKey
        failure?.let { throw it }
        return recitersByKey[recitationKey].orEmpty()
    }
}
