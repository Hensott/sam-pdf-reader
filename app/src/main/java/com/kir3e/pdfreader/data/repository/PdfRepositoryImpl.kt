package com.kir3e.pdfreader.data.repository

import android.net.Uri
import com.kir3e.pdfreader.data.local.db.FolderDao
import com.kir3e.pdfreader.data.local.db.FolderEntity
import com.kir3e.pdfreader.data.local.db.PdfBookDao
import com.kir3e.pdfreader.data.local.db.PdfBookEntity
import com.kir3e.pdfreader.data.local.preferences.ReaderPreferences
import com.kir3e.pdfreader.data.local.storage.PdfFileStorage
import com.kir3e.pdfreader.data.pdf.PdfRendererManager
import com.kir3e.pdfreader.domain.model.Folder
import com.kir3e.pdfreader.domain.model.PdfBook
import com.kir3e.pdfreader.domain.model.ReadingMode
import com.kir3e.pdfreader.domain.repository.PdfRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class PdfRepositoryImpl(
    private val pdfBookDao: PdfBookDao,
    private val folderDao: FolderDao,
    private val fileStorage: PdfFileStorage,
    private val readerPreferences: ReaderPreferences,
    private val pdfRendererManager: PdfRendererManager
) : PdfRepository {

    override fun observeBooks(): Flow<List<PdfBook>> =
        pdfBookDao.observeAllSortedByLastOpened().map { entities ->
            entities.map { it.toDomain() }
        }

    override fun observeBook(bookId: Long): Flow<PdfBook?> =
        pdfBookDao.observeById(bookId).map { it?.toDomain() }

    override suspend fun getBookById(bookId: Long): PdfBook? =
        pdfBookDao.getById(bookId)?.toDomain()

    override suspend fun importPdf(uri: Uri): Result<PdfBook> = runCatching {
        val imported = fileStorage.importFromUri(uri)
        val now = System.currentTimeMillis()
        val defaultMode = readerPreferences.getDefaultReadingMode()

        val entity = PdfBookEntity(
            title = imported.title,
            filePath = imported.filePath,
            thumbnailPath = imported.thumbnailPath,
            totalPages = imported.totalPages,
            currentPageIndex = 0,
            scrollOffset = 0,
            readingMode = defaultMode.name,
            lastOpenedAt = now,
            createdAt = now,
            folderId = null
        )
        val generatedId = pdfBookDao.insert(entity)
        entity.copy(id = generatedId).toDomain()
    }

    override suspend fun deleteBook(bookId: Long) {
        val book = pdfBookDao.getById(bookId) ?: return
        pdfRendererManager.evictBook(bookId)
        pdfBookDao.deleteById(bookId)
        fileStorage.deleteBookFiles(book.filePath, book.thumbnailPath)
        if (readerPreferences.getLastOpenedBookId() == bookId) {
            readerPreferences.setLastOpenedBookId(null)
        }
    }

    override suspend fun renameBook(bookId: Long, newTitle: String) {
        val trimmed = newTitle.trim()
        if (trimmed.isNotEmpty()) {
            pdfBookDao.rename(bookId, trimmed)
        }
    }

    override suspend fun updateReadingPosition(bookId: Long, pageIndex: Int, scrollOffset: Int) {
        pdfBookDao.updateReadingPosition(
            bookId = bookId,
            pageIndex = pageIndex.coerceAtLeast(0),
            scrollOffset = scrollOffset.coerceAtLeast(0),
            lastOpenedAt = System.currentTimeMillis()
        )
    }

    override suspend fun updateReadingMode(bookId: Long, readingMode: ReadingMode) {
        pdfBookDao.updateReadingMode(bookId, readingMode.name)
        readerPreferences.setDefaultReadingMode(readingMode)
    }

    override suspend fun markBookOpened(bookId: Long) {
        val now = System.currentTimeMillis()
        pdfBookDao.updateLastOpenedAt(bookId, now)
        readerPreferences.setLastOpenedBookId(bookId)
    }

    override suspend fun getLastOpenedBookId(): Long? =
        readerPreferences.getLastOpenedBookId()

    override suspend fun setLastOpenedBookId(bookId: Long?) {
        readerPreferences.setLastOpenedBookId(bookId)
    }

    override fun observeDefaultReadingMode(): Flow<ReadingMode> =
        readerPreferences.observeDefaultReadingMode()

    override fun observeFolders(): Flow<List<Folder>> =
        folderDao.observeAll().map { entities ->
            entities.map { it.toDomain() }
        }

    override suspend fun createFolder(name: String): Long? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return null
        return folderDao.insert(
            FolderEntity(
                name = trimmed,
                createdAt = System.currentTimeMillis()
            )
        )
    }

    override suspend fun renameFolder(folderId: Long, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isNotEmpty()) {
            folderDao.rename(folderId, trimmed)
        }
    }

    override suspend fun deleteFolder(folderId: Long) {
        folderDao.deleteById(folderId)
    }

    override suspend fun moveBookToFolder(bookId: Long, folderId: Long?) {
        pdfBookDao.updateFolder(bookId, folderId)
    }

    override fun observeLibraryOnboardingCompleted(): Flow<Boolean> =
        readerPreferences.observeLibraryOnboardingCompleted()

    override suspend fun setLibraryOnboardingCompleted(completed: Boolean) {
        readerPreferences.setLibraryOnboardingCompleted(completed)
    }

    override fun observeReaderOnboardingCompleted(): Flow<Boolean> =
        readerPreferences.observeReaderOnboardingCompleted()

    override suspend fun setReaderOnboardingCompleted(completed: Boolean) {
        readerPreferences.setReaderOnboardingCompleted(completed)
    }
}
