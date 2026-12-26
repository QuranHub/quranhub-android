package app.quranhub.feature.mushaf.index

import app.quranhub.core.data.model.SuraIndexModel

interface SuraIndexInteractor {
    suspend fun getSuraIndex(): List<SuraIndexModel>
}
