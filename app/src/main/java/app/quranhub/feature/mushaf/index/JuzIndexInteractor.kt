package app.quranhub.feature.mushaf.index

import app.quranhub.core.data.model.HizbQuarterDataModel
import kotlinx.coroutines.flow.Flow

interface JuzIndexInteractor {
    val allHizbQuarterDataModel: Flow<List<HizbQuarterDataModel>>
}
