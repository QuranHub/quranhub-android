package app.quranhub.feature.mushaf.interactor

import android.content.Context
import app.quranhub.core.data.local.dao.AyaDao
import app.quranhub.core.data.local.dao.HizbQuarterDao
import app.quranhub.core.data.local.db.MushafDatabase
import app.quranhub.core.data.model.SearchModel
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow

class SearchInteractorImp @JvmOverloads constructor(
    context: Context,
    private val ayaDao: AyaDao = MushafDatabase.getInstance(context.applicationContext).ayaDao,
    private val hizbQuarterDao: HizbQuarterDao =
        MushafDatabase.getInstance(context.applicationContext).hizbQuarterDao
) : SearchInteractor {

    override suspend fun searchAya(inputQuery: String): List<SearchModel> =
        searchAndAttachHizbQuarters { ayaDao.getSimpleSearchResult(inputQuery) }

    override suspend fun searchAyaInGuz(inputQuery: String, guzNumber: Int): List<SearchModel> =
        searchAndAttachHizbQuarters { ayaDao.getJuzSearchResult(inputQuery, guzNumber) }

    override suspend fun searchAyaInSura(inputQuery: String, suraNumber: Int): List<SearchModel> =
        searchAndAttachHizbQuarters { ayaDao.getSuraSearchResult(inputQuery, suraNumber) }

    override fun getSurasInChapter(chapter: Int): Flow<List<Int>> =
        ayaDao.getSurasInChapter(chapter)

    override suspend fun searchWithSuraAndJuz(
        inputSearch: String,
        selectedSura: Int,
        selectedJuz: Int
    ): List<SearchModel> = searchAndAttachHizbQuarters {
        ayaDao.getSuraJuzSearchResult(inputSearch, selectedSura, selectedJuz)
    }

    override suspend fun searchWithSuraAndJuzAndHizb(
        inputSearch: String,
        selectedSura: Int,
        selectedJuz: Int,
        selectedHezb: Int
    ): List<SearchModel> {
        val hezbRange = HezbInterval.hezbRange(selectedJuz, selectedHezb)
        val startHezbInterval = hezbRange.first
        val endHezbInterval = hezbRange.last
        return searchAndAttachHizbQuarters {
            if (selectedSura == 0) {
                ayaDao.getJuzHezbSearchResult(
                    inputSearch,
                    selectedJuz,
                    startHezbInterval,
                    endHezbInterval
                )
            } else {
                ayaDao.getSuraJuzHezbSearchResult(
                    inputSearch,
                    selectedSura,
                    selectedJuz,
                    startHezbInterval,
                    endHezbInterval
                )
            }
        }
    }

    override suspend fun searchWithSuraAndJuzAndHizbQuarter(
        inputSearch: String,
        selectedSura: Int,
        selectedJuz: Int,
        selectedHezb: Int,
        selectedQuarter: Int
    ): List<SearchModel> {
        val startHezbInterval = HezbInterval.quarterId(selectedJuz, selectedHezb, selectedQuarter)
        return searchAndAttachHizbQuarters {
            if (selectedSura == 0) {
                ayaDao.getJuzHezbSearchResult(
                    inputSearch,
                    selectedJuz,
                    startHezbInterval,
                    startHezbInterval
                )
            } else {
                ayaDao.getSuraJuzHezbSearchResult(
                    inputSearch,
                    selectedSura,
                    selectedJuz,
                    startHezbInterval,
                    startHezbInterval
                )
            }
        }
    }

    private suspend fun searchAndAttachHizbQuarters(
        searchQuery: suspend () -> List<SearchModel>
    ): List<SearchModel> = coroutineScope {
        val searchResults = async { searchQuery() }
        val hizbQuarters = async { hizbQuarterDao.getAll() }
        HizbQuarterSearchMapper.attachHizbQuarters(searchResults.await(), hizbQuarters.await())
    }
}
