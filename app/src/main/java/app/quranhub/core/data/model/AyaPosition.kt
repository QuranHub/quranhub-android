package app.quranhub.core.data.model

import androidx.room.ColumnInfo

data class AyaPosition(
    val id: Int,
    val sura: Int,
    @ColumnInfo(name = "sura_aya") val suraAya: Int,
    val page: Int,
)
