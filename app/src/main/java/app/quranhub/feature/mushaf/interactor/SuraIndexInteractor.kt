package app.quranhub.feature.mushaf.interactor

import app.quranhub.core.data.model.SuraIndexModel

interface SuraIndexInteractor {
    suspend fun getSuraIndex(): List<SuraIndexModel>
}
