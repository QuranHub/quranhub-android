package app.quranhub.feature.mushaf.interactor

import app.quranhub.core.data.model.HizbQuarterDataModel
import kotlinx.coroutines.flow.Flow

interface JuzIndexInteractor {
    val allHizbQuarterDataModel: Flow<List<HizbQuarterDataModel>>
}
