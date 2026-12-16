package com.kir3e.pdfreader.domain.model

data class PdfBook(
    val id: Long,
    val title: String,
    val filePath: String,
    val thumbnailPath: String?,
    val totalPages: Int,
    val currentPageIndex: Int,
    val scrollOffset: Int,
    val readingMode: ReadingMode,
    val lastOpenedAt: Long,
    val createdAt: Long,
    val folderId: Long? = null
) {
    val displayPageNumber: Int
        get() = if (totalPages <= 0) 0 else (currentPageIndex + 1).coerceIn(1, totalPages)

    val progressFraction: Float
        get() = if (totalPages <= 0) 0f else (displayPageNumber.toFloat() / totalPages.toFloat()).coerceIn(0f, 1f)
}
