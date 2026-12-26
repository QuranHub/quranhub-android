package app.quranhub.feature.mushaf.interactor

import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.entity.HizbQuarter
import app.quranhub.core.data.model.SearchModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal object HizbQuarterSearchMapper {

    suspend fun attachHizbQuarters(
        searchModels: List<SearchModel>,
        hizbQuarters: List<HizbQuarter>
    ): List<SearchModel> = withContext(Dispatchers.Default) {
        val ayaHizbQuarterIndex = IntArray(Constants.Quran.NUM_OF_VERSES + 1)
        for (hizbQuarter in hizbQuarters) {
            for (i in hizbQuarter.ayaFrom..hizbQuarter.ayaTo) {
                ayaHizbQuarterIndex[i] = hizbQuarter.id
            }
        }
        for (searchModel in searchModels) {
            val hizbQuarterData = ayaHizbQuarterIndex[searchModel.id]
            searchModel.hizb = (hizbQuarterData - 1) / 4 + 1
            searchModel.quarter = (hizbQuarterData - 1) % 4 + 1
        }
        searchModels
    }
}
