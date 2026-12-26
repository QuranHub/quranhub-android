package app.quranhub.testutil

import android.app.Application
import app.quranhub.core.data.audio.AudioDownloadsStore
import app.quranhub.core.data.audio.QuranAudioDeletion
import app.quranhub.core.data.download.QuranAudioDownloads
import app.quranhub.core.data.local.entity.Reciter
import app.quranhub.core.data.model.ReciterModel
import app.quranhub.core.data.repository.RemoteReciters
import io.mockk.every
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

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

/** In-memory [AudioDownloadsStore]; its flows emit again after [setSuras]. */
class FakeAudioDownloadsStore : AudioDownloadsStore {
    /** Reciters returned by [recitersForRecitation], per recitation id. */
    val recitersByRecitation = mutableMapOf<Int, List<Reciter>>()

    val savedReciters = mutableListOf<Reciter>()

    /** Thrown by [downloadedSuras]. */
    var failure: Exception? = null

    /** Per recitation id: the reciters with audio, each with its suras and whether they are complete. */
    private val downloads = MutableStateFlow(emptyMap<Int, Map<String, Map<Int, Boolean>>>())

    /** Replaces the suras with audio of a reciter. */
    fun setSuras(
        recitationId: Int, reciterId: String, complete: Iterable<Int> = emptyList(), partial: Iterable<Int> = emptyList()
    ) {
        val suras = complete.associateWith { true } + partial.associateWith { false }
        downloads.update {
            val reciters = it[recitationId].orEmpty() - reciterId
            it + (recitationId to if (suras.isEmpty()) reciters else reciters + (reciterId to suras))
        }
    }

    override suspend fun recitersForRecitation(recitationId: Int): List<Reciter> =
        recitersByRecitation[recitationId].orEmpty()

    override suspend fun saveReciters(reciters: List<Reciter>) {
        savedReciters += reciters
    }

    override fun downloadedSuras(recitationId: Int): Flow<Map<String, Map<Int, Boolean>>> = downloads.map {
        failure?.let { e -> throw e }
        it[recitationId].orEmpty()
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

/** Records deletions in order. */
class FakeQuranAudioDeletion : QuranAudioDeletion {
    /** `recitation:<id>`, `reciter:<recitation>:<reciter>`, `sura:<recitation>:<reciter>:<sura>`. */
    val calls = mutableListOf<String>()
    var failure: Exception? = null

    private fun record(call: String) {
        failure?.let { throw it }
        calls += call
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
