package com.kir3e.pdfreader.domain.repository

import android.net.Uri
import com.kir3e.pdfreader.domain.model.Folder
import com.kir3e.pdfreader.domain.model.PdfBook
import com.kir3e.pdfreader.domain.model.ReadingMode
import kotlinx.coroutines.flow.Flow

interface PdfRepository {
    fun observeBooks(): Flow<List<PdfBook>>
    fun observeBook(bookId: Long): Flow<PdfBook?>
    suspend fun getBookById(bookId: Long): PdfBook?
    suspend fun importPdf(uri: Uri): Result<PdfBook>
    suspend fun deleteBook(bookId: Long)
    suspend fun renameBook(bookId: Long, newTitle: String)
    suspend fun updateReadingPosition(bookId: Long, pageIndex: Int, scrollOffset: Int)
    suspend fun updateReadingMode(bookId: Long, readingMode: ReadingMode)
    suspend fun markBookOpened(bookId: Long)
    suspend fun getLastOpenedBookId(): Long?
    suspend fun setLastOpenedBookId(bookId: Long?)
    fun observeDefaultReadingMode(): Flow<ReadingMode>

    fun observeFolders(): Flow<List<Folder>>
    suspend fun createFolder(name: String): Long?
    suspend fun renameFolder(folderId: Long, newName: String)
    suspend fun deleteFolder(folderId: Long)
    suspend fun moveBookToFolder(bookId: Long, folderId: Long?)

    fun observeLibraryOnboardingCompleted(): Flow<Boolean>
    suspend fun setLibraryOnboardingCompleted(completed: Boolean)
    fun observeReaderOnboardingCompleted(): Flow<Boolean>
    suspend fun setReaderOnboardingCompleted(completed: Boolean)
}
