package app.quranhub.core.data.local.entity

import androidx.room.Entity

@Entity(tableName = "AyaRecorder", primaryKeys = ["ayaId", "recitation"])
data class RecordedAya(
    var ayaId: Int = 0,
    var recitation: Int = 0,
    var recorderPath: String? = null
)