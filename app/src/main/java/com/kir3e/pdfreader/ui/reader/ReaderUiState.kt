package com.kir3e.pdfreader.ui.reader

import com.kir3e.pdfreader.domain.model.PdfBook
import com.kir3e.pdfreader.domain.model.ReadingMode

data class ReaderUiState(
    val book: PdfBook? = null,
    val currentPageIndex: Int = 0,
    val scrollOffset: Int = 0,
    val totalPages: Int = 0,
    val readingMode: ReadingMode = ReadingMode.PAGED,
    val isHudVisible: Boolean = true,
    val showReaderOnboarding: Boolean = false,
    val isLoading: Boolean = true,
    val hasError: Boolean = false
) {
    val displayPageNumber: Int
        get() = if (totalPages <= 0) 0 else (currentPageIndex + 1).coerceIn(1, totalPages)
}
