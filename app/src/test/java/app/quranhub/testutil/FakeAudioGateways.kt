package app.quranhub.testutil

import android.app.Application
import app.quranhub.core.data.download.QuranAudioDownloads
import app.quranhub.core.data.local.entity.Reciter
import app.quranhub.core.data.model.ReciterModel
import app.quranhub.core.data.repository.RemoteReciters
import app.quranhub.core.data.util.AudioDownloadsStore
import app.quranhub.core.data.util.QuranAudioDeletion
import io.mockk.every
import kotlinx.coroutines.flow.MutableSharedFlow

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

/** In-memory [AudioDownloadsStore] with failure hooks. */
class FakeAudioDownloadsStore : AudioDownloadsStore {
    /** Reciters returned by [recitersForRecitation], per recitation id. */
    val recitersByRecitation = mutableMapOf<Int, List<Reciter>>()

    val savedReciters = mutableListOf<Reciter>()

    /** Completely downloaded sura ids per (recitation id, reciter id). */
    val downloadedSuras = mutableMapOf<Pair<Int, String>, List<Int>>()

    /** Ids of suras that miss some ayas, per (recitation id, reciter id). */
    val partialSuras = mutableMapOf<Pair<Int, String>, List<Int>>()
    val downloadedRecitersCounts = mutableMapOf<Int, Int>()

    var failOnCounts: Exception? = null

    override suspend fun recitersForRecitation(recitationId: Int): List<Reciter> =
        recitersByRecitation[recitationId].orEmpty()

    override suspend fun saveReciters(reciters: List<Reciter>) {
        savedReciters += reciters
    }

    override suspend fun downloadedSuras(recitationId: Int, reciterId: String): Map<Int, Boolean> {
        val key = recitationId to reciterId
        return downloadedSuras[key].orEmpty().associateWith { true } + partialSuras[key].orEmpty().associateWith { false }
    }

    override suspend fun downloadedRecitersCount(recitationId: Int): Int {
        failOnCounts?.let { throw it }
        return downloadedRecitersCounts[recitationId] ?: 0
    }
}

/** Records the downloads in order, unless [failure] is set. */
class FakeQuranAudioDownloads : QuranAudioDownloads {
    /** `sura:<recitation>:<reciter>:<sura>` or `quran:<recitation>:<reciter>`. */
    val calls = mutableListOf<String>()
    var failure: Exception? = null

    override val finished = MutableSharedFlow<Unit>()

    override suspend fun download(recitationId: Int, reciterId: String, suraId: Int?) {
        failure?.let { throw it }
        calls += if (suraId == null) "quran:$recitationId:$reciterId" else "sura:$recitationId:$reciterId:$suraId"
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
