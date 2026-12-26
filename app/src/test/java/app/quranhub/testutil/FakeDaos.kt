package app.quranhub.testutil

import app.quranhub.core.data.local.dao.AyaDao
import app.quranhub.core.data.local.dao.BookmarkDao
import app.quranhub.core.data.local.dao.HizbQuarterDao
import app.quranhub.core.data.local.dao.NoteDao
import app.quranhub.core.data.local.entity.Aya
import app.quranhub.core.data.local.entity.AyaBookmark
import app.quranhub.core.data.local.entity.BookmarkType
import app.quranhub.core.data.local.entity.HizbQuarter
import app.quranhub.core.data.local.entity.Note
import app.quranhub.core.data.model.AyaPosition
import app.quranhub.core.data.model.BookmarkModel
import app.quranhub.core.data.model.HizbQuarterDataModel
import app.quranhub.core.data.model.MyNoteModel
import app.quranhub.core.data.model.SearchModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import java.lang.reflect.Proxy

/** A [T] whose every method throws, so a fake that delegates to it can't silently miss a call. */
inline fun <reified T : Any> unsupported(): T =
    Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { _, method, _ ->
        throw UnsupportedOperationException("${T::class.simpleName}.${method.name} is not faked")
    } as T

/** Like the Room DAO, gives each new type the next id and replaces an aya's bookmark. */
class FakeBookmarkDao : BookmarkDao by unsupported() {
    val types = linkedMapOf<Int, BookmarkType>()
    val bookmarks = linkedMapOf<Int, AyaBookmark>()

    override suspend fun insertBookmarkType(name: String, colorIndex: Int): Long {
        val id = (types.keys.maxOrNull() ?: 0) + 1
        types[id] = BookmarkType(id, name, colorIndex)
        return id.toLong()
    }

    override suspend fun insertAyaBookmark(ayaBookmark: AyaBookmark) {
        bookmarks[ayaBookmark.bookmarkId] = ayaBookmark
    }

    override suspend fun getAllBookmarks(): List<AyaBookmark> = bookmarks.values.toList()

    override suspend fun getBookmarkType(id: Int): BookmarkModel? {
        val bookmark = bookmarks[id] ?: return null
        val type = types[bookmark.bookmarkTypeId] ?: return null
        return BookmarkModel(type.typeId, type.colorIndex)
    }

    override suspend fun deleteAyaBookmark(id: Int) {
        bookmarks.remove(id)
    }

    override suspend fun changeAyaBookmarkType(bookmarkId: Int, bookmarkTypeId: Int) {
        bookmarks[bookmarkId]?.let { bookmarks[bookmarkId] = it.copy(bookmarkTypeId = bookmarkTypeId) }
    }

    override suspend fun getAllBookmarkTypes(): List<BookmarkType> = types.values.toList()
}

/** Notes keyed by aya id, insert-or-replace like the Room DAO. */
class FakeNoteDao : NoteDao by unsupported() {
    val notes = linkedMapOf<Int, Note>()

    override suspend fun getAllNotes(): List<Note> = notes.values.toList()

    override suspend fun insertNote(note: Note) {
        notes[note.ayaId] = note
    }

    override suspend fun getAyaNote(ayaId: Int): Note? = notes[ayaId]

    override suspend fun deleteNote(ayaId: Int) {
        notes.remove(ayaId)
    }
}

/** Search queries aren't re-implemented: they return [searchResults] and log each call in [searchCalls]. */
class FakeAyaDao(ayas: List<Aya> = emptyList()) : AyaDao by unsupported() {
    private val ayas = ayas.associateBy { it.id }
    var searchResults: List<SearchModel> = emptyList()
    val searchCalls = mutableListOf<List<Any?>>()
    val surasByJuz = mutableMapOf<Int, List<Int>>()

    override suspend fun getAllInPage(pageNum: Int): List<Aya> = ayas.values.filter { it.page == pageNum }

    override suspend fun getPositions(sura: Int?): List<AyaPosition> =
        ayas.values.filter { sura == null || it.sura == sura }.map { AyaPosition(it.id, it.sura, it.suraAya, it.page) }

    override suspend fun getNoteData(ayaIds: List<Int>): List<MyNoteModel> =
        ayaIds.mapNotNull { ayas[it] }.map { aya ->
            MyNoteModel().apply {
                id = aya.id
                sura = aya.sura
                suraAya = aya.suraAya
                pureText = aya.pureText
                text = aya.text
                page = aya.page
            }
        }

    override fun getSurasInChapter(juz: Int): Flow<List<Int>> = flowOf(surasByJuz[juz].orEmpty())

    override suspend fun getSimpleSearchResult(input: String?) = search("simple", input)

    override suspend fun getSuraSearchResult(input: String?, suraNumber: Int) =
        search("sura", input, suraNumber)

    override suspend fun getJuzSearchResult(input: String?, juzNumber: Int) =
        search("juz", input, juzNumber)

    override suspend fun getSuraJuzSearchResult(inputSearch: String?, selectedSura: Int, selectedJuz: Int) =
        search("suraJuz", inputSearch, selectedSura, selectedJuz)

    override suspend fun getJuzHizbSearchResult(
        inputSearch: String?,
        selectedJuz: Int,
        startHizbInterval: Int,
        endHizbInterval: Int
    ) = search("juzHizb", inputSearch, selectedJuz, startHizbInterval, endHizbInterval)

    override suspend fun getSuraJuzHizbSearchResult(
        inputSearch: String?,
        selectedSura: Int,
        selectedJuz: Int,
        startHizbInterval: Int,
        endHizbInterval: Int
    ) = search("suraJuzHizb", inputSearch, selectedSura, selectedJuz, startHizbInterval, endHizbInterval)

    private fun search(vararg call: Any?): List<SearchModel> {
        searchCalls += call.toList()
        return searchResults.map { it.copy() }
    }
}

class FakeHizbQuarterDao(
    private val quarters: List<HizbQuarter> = emptyList(),
    private val dataByAya: Map<Int, HizbQuarterDataModel> = emptyMap()
) : HizbQuarterDao by unsupported() {
    override suspend fun getAll(): List<HizbQuarter> = quarters

    override suspend fun getHizbQuarterDataModelForAya(ayaId: Int): HizbQuarterDataModel? = dataByAya[ayaId]
}
