package app.quranhub.feature.downloads.model

/** A row of a downloads list; [downloadedCount] is null in lists that show no count. */
data class DisplayableDownload<Id : Any>(
    val id: Id,
    val name: String,
    val downloadedCount: Int?,
    val isDownloadable: Boolean,
    val isDeletable: Boolean,
)
