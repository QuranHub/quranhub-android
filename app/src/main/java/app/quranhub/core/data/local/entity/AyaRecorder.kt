package app.quranhub.core.data.local.entity

import androidx.room.Entity

@Entity(primaryKeys = ["ayaId", "recitation"])
data class AyaRecorder(
    var ayaId: Int = 0,
    var recitation: Int = 0,
    var recorderPath: String? = null
)