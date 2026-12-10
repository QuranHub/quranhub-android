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
import app.quranhub.core.data.model.BookmarkModel
import app.quranhub.core.data.model.HizbQuarterDataModel
import app.quranhub.core.data.model.MyNoteModel
import app.quranhub.core.data.model.SearchModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import java.lang.reflect.Proxy

/**
 * In-memory DAO fakes for interactor tests. Each fake implements only the methods the
 * interactors call; any other DAO method throws, so a test can't silently rely on one.
 */

/** A [T] whose every method throws; fakes delegate to it and override what they support. */
inline fun <reified T : Any> unsupported(): T =
    Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { _, method, _ ->
        throw UnsupportedOperationException("${T::class.simpleName}.${method.name} is not faked")
    } as T

/** Mirrors the Room conflict strategies: types are insert-or-ignore, bookmarks insert-or-replace. */
class FakeBookmarkDao : BookmarkDao by unsupported() {
    val types = linkedMapOf<Int, BookmarkType>()
    val bookmarks = linkedMapOf<Int, AyaBookmark>()

    override fun insertBookmarkType(bookmarkType: BookmarkType) {
        types.putIfAbsent(bookmarkType.typeId, bookmarkType)
    }

    override fun insertAyaBookmark(ayaBookmark: AyaBookmark) {
        bookmarks[ayaBookmark.bookmarkId] = ayaBookmark
    }

    override suspend fun getAllBookmarks(): List<AyaBookmark> = bookmarks.values.toList()

    override suspend fun getBookmarkType(id: Int): BookmarkModel? {
        val bookmark = bookmarks[id] ?: return null
        val type = types[bookmark.bookmarkTypeId] ?: return null
        return BookmarkModel(type.typeId, type.colorIndex)
    }

    override fun deleteAyaBookmark(id: Int) {
        bookmarks.remove(id)
    }

    override fun changeAyaBookmarkType(bookmarkId: Int, bookmarkTypeId: Int) {
        bookmarks[bookmarkId]?.let { bookmarks[bookmarkId] = it.copy(bookmarkTypeId = bookmarkTypeId) }
    }

    override suspend fun getAllBookmarkTypes(): List<BookmarkType> = types.values.toList()
}

/** Notes keyed by aya id, insert-or-replace like the Room DAO. */
class FakeNoteDao : NoteDao by unsupported() {
    val notes = linkedMapOf<Int, Note>()

    override suspend fun getAllNotes(): List<Note> = notes.values.toList()

    override fun insertNote(note: Note) {
        notes[note.ayaId] = note
    }

    override suspend fun getAyaNote(ayaId: Int): Note? = notes[ayaId]

    override fun deleteNote(ayaId: Int) {
        notes.remove(ayaId)
    }
}

/**
 * Ayas for the page and note lookups. The search queries are not re-implemented: they return
 * [searchResults] and record which query ran, with its arguments, in [searchCalls].
 */
class FakeAyaDao(ayas: List<Aya> = emptyList()) : AyaDao by unsupported() {
    private val ayas = ayas.associateBy { it.id }
    var searchResults: List<SearchModel> = emptyList()
    val searchCalls = mutableListOf<List<Any?>>()
    val surasByJuz = mutableMapOf<Int, List<Int>>()

    override suspend fun getAllInPage(pageNum: Int): List<Aya> = ayas.values.filter { it.page == pageNum }

    override fun getPageAya(page: Int, ayaId: Int): Aya? = ayas[ayaId]?.takeIf { it.page == page }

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

    override suspend fun getJuzHezbSearchResult(
        inputSearch: String?,
        selectedJuz: Int,
        startHezbInterval: Int,
        endHezbInterval: Int
    ) = search("juzHezb", inputSearch, selectedJuz, startHezbInterval, endHezbInterval)

    override suspend fun getSuraJuzHezbSearchResult(
        inputSearch: String?,
        selectedSura: Int,
        selectedJuz: Int,
        startHezbInterval: Int,
        endHezbInterval: Int
    ) = search("suraJuzHezb", inputSearch, selectedSura, selectedJuz, startHezbInterval, endHezbInterval)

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
