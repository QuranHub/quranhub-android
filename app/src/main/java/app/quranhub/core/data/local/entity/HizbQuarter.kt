package app.quranhub.core.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    indices = [Index("aya_from"), Index("aya_to")],
    foreignKeys = [ForeignKey(
        entity = Aya::class,
        parentColumns = ["id"],
        childColumns = ["aya_from"]
    ), ForeignKey(entity = Aya::class, parentColumns = ["id"], childColumns = ["aya_to"])]
)
data class HizbQuarter(
    @PrimaryKey var id: Int,
    @ColumnInfo(name = "aya_from") var ayaFrom: Int,
    @ColumnInfo(
        name = "aya_to"
    ) var ayaTo: Int
)