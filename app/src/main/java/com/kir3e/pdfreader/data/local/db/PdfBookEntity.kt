package com.kir3e.pdfreader.data.local.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.kir3e.pdfreader.domain.model.PdfBook
import com.kir3e.pdfreader.domain.model.ReadingMode

@Entity(
    tableName = "pdf_books",
    foreignKeys = [
        ForeignKey(
            entity = FolderEntity::class,
            parentColumns = ["id"],
            childColumns = ["folder_id"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index(value = ["folder_id"])]
)
data class PdfBookEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    @ColumnInfo(name = "file_path")
    val filePath: String,
    @ColumnInfo(name = "thumbnail_path")
    val thumbnailPath: String?,
    @ColumnInfo(name = "total_pages")
    val totalPages: Int,
    @ColumnInfo(name = "current_page_index")
    val currentPageIndex: Int = 0,
    @ColumnInfo(name = "scroll_offset")
    val scrollOffset: Int = 0,
    @ColumnInfo(name = "reading_mode")
    val readingMode: String = ReadingMode.PAGED.name,
    @ColumnInfo(name = "last_opened_at")
    val lastOpenedAt: Long,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "folder_id")
    val folderId: Long? = null
) {
    fun toDomain(): PdfBook = PdfBook(
        id = id,
        title = title,
        filePath = filePath,
        thumbnailPath = thumbnailPath,
        totalPages = totalPages,
        currentPageIndex = currentPageIndex,
        scrollOffset = scrollOffset,
        readingMode = ReadingMode.fromStorage(readingMode),
        lastOpenedAt = lastOpenedAt,
        createdAt = createdAt,
        folderId = folderId
    )
}
