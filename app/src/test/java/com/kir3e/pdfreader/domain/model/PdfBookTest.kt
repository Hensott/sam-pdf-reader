package com.kir3e.pdfreader.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class PdfBookTest {

    @Test
    fun `displayPageNumber and progressFraction clamp within page bounds`() {
        val book = PdfBook(
            id = 1L,
            title = "Grokking Algorithms",
            filePath = "/tmp/book.pdf",
            thumbnailPath = null,
            totalPages = 256,
            currentPageIndex = 41,
            scrollOffset = 0,
            readingMode = ReadingMode.PAGED,
            lastOpenedAt = 100L,
            createdAt = 50L
        )

        assertEquals(42, book.displayPageNumber)
        assertEquals(42f / 256f, book.progressFraction, 0.0001f)
    }

    @Test
    fun `ReadingMode fromStorage falls back to PAGED on unknown value`() {
        assertEquals(ReadingMode.VERTICAL_SCROLL, ReadingMode.fromStorage("VERTICAL_SCROLL"))
        assertEquals(ReadingMode.PAGED, ReadingMode.fromStorage("PAGED"))
        assertEquals(ReadingMode.PAGED, ReadingMode.fromStorage(null))
        assertEquals(ReadingMode.PAGED, ReadingMode.fromStorage("UNKNOWN"))
    }
}
