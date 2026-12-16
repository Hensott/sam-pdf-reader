package com.kir3e.pdfreader.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PdfBookDao {

    @Query("SELECT * FROM pdf_books ORDER BY last_opened_at DESC, created_at DESC")
    fun observeAllSortedByLastOpened(): Flow<List<PdfBookEntity>>

    @Query("SELECT * FROM pdf_books WHERE id = :bookId")
    fun observeById(bookId: Long): Flow<PdfBookEntity?>

    @Query("SELECT * FROM pdf_books WHERE id = :bookId")
    suspend fun getById(bookId: Long): PdfBookEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(book: PdfBookEntity): Long

    @Query("DELETE FROM pdf_books WHERE id = :bookId")
    suspend fun deleteById(bookId: Long)

    @Query("UPDATE pdf_books SET title = :newTitle WHERE id = :bookId")
    suspend fun rename(bookId: Long, newTitle: String)

    @Query(
        """
        UPDATE pdf_books
        SET current_page_index = :pageIndex,
            scroll_offset = :scrollOffset,
            last_opened_at = :lastOpenedAt
        WHERE id = :bookId
        """
    )
    suspend fun updateReadingPosition(
        bookId: Long,
        pageIndex: Int,
        scrollOffset: Int,
        lastOpenedAt: Long
    )

    @Query("UPDATE pdf_books SET reading_mode = :readingMode WHERE id = :bookId")
    suspend fun updateReadingMode(bookId: Long, readingMode: String)

    @Query("UPDATE pdf_books SET last_opened_at = :lastOpenedAt WHERE id = :bookId")
    suspend fun updateLastOpenedAt(bookId: Long, lastOpenedAt: Long)

    @Query("UPDATE pdf_books SET folder_id = :folderId WHERE id = :bookId")
    suspend fun updateFolder(bookId: Long, folderId: Long?)
}
