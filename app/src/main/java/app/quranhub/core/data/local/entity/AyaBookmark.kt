package app.quranhub.core.data.local.entity

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.RoomWarnings

@SuppressWarnings(RoomWarnings.INDEX_FROM_EMBEDDED_ENTITY_IS_DROPPED, RoomWarnings.PRIMARY_KEY_FROM_EMBEDDED_IS_DROPPED)
@Entity(
    foreignKeys = [ForeignKey(
        entity = BookmarkType::class,
        parentColumns = ["typeId"],
        childColumns = ["bookmarkTypeId"]
    )],
    indices = [Index("bookmarkTypeId")]
)
data class AyaBookmark(
    @PrimaryKey var bookmarkId: Int,
    var bookmarkTypeId: Int,
    @Embedded var aya: Aya
)