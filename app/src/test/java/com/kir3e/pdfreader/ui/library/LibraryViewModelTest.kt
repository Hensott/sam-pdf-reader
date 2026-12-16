package com.kir3e.pdfreader.ui.library

import android.net.Uri
import com.kir3e.pdfreader.domain.model.Folder
import com.kir3e.pdfreader.domain.model.PdfBook
import com.kir3e.pdfreader.domain.model.ReadingMode
import com.kir3e.pdfreader.domain.repository.PdfRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `books default to recently opened and support search and sort switching`() = runTest {
        val repo = FakePdfRepository(
            listOf(
                book(id = 1, title = "Clean Architecture", totalPages = 300, page = 100, lastOpenedAt = 10L),
                book(id = 2, title = "Algorithms", totalPages = 200, page = 10, lastOpenedAt = 30L),
                book(id = 3, title = "Distributed Systems", totalPages = 100, page = 90, lastOpenedAt = 20L)
            )
        )
        val vm = LibraryViewModel(repo)
        val collectJob = launch { vm.uiState.collect {} }
        advanceUntilIdle()

        assertEquals(listOf(2L, 3L, 1L), vm.uiState.value.books.map { it.id })

        vm.onSortOrderChange(LibrarySortOrder.TITLE)
        advanceUntilIdle()
        assertEquals(listOf(2L, 1L, 3L), vm.uiState.value.books.map { it.id })

        vm.onSortOrderChange(LibrarySortOrder.PROGRESS)
        advanceUntilIdle()
        assertEquals(listOf(3L, 1L, 2L), vm.uiState.value.books.map { it.id })

        vm.onSearchToggle(true)
        vm.onSearchQueryChange("clean")
        advanceUntilIdle()
        assertEquals(listOf(1L), vm.uiState.value.books.map { it.id })

        vm.onSearchToggle(false)
        advanceUntilIdle()
        assertEquals(3, vm.uiState.value.books.size)

        collectJob.cancel()
    }

    @Test
    fun `folders filter books and deleting a folder keeps books in uncategorized`() = runTest {
        val repo = FakePdfRepository(
            listOf(
                book(id = 1, title = "Book A", totalPages = 50, page = 0, lastOpenedAt = 20L),
                book(id = 2, title = "Book B", totalPages = 50, page = 0, lastOpenedAt = 10L)
            )
        )
        val vm = LibraryViewModel(repo)
        val collectJob = launch { vm.uiState.collect {} }
        advanceUntilIdle()

        vm.createFolder("Architecture", assignToBookId = 1L)
        advanceUntilIdle()

        val folderId = vm.uiState.value.folders.single().folder.id
        assertEquals(1, vm.uiState.value.folders.single().bookCount)
        assertEquals(1, vm.uiState.value.uncategorizedBooksCount)

        vm.onFolderFilterSelect(FolderFilter.ByFolder(folderId))
        advanceUntilIdle()
        assertEquals(listOf(1L), vm.uiState.value.books.map { it.id })

        vm.onFolderFilterSelect(FolderFilter.Uncategorized)
        advanceUntilIdle()
        assertEquals(listOf(2L), vm.uiState.value.books.map { it.id })

        vm.onFolderFilterSelect(FolderFilter.ByFolder(folderId))
        advanceUntilIdle()
        vm.deleteFolder(folderId)
        advanceUntilIdle()

        assertEquals(FolderFilter.All, vm.uiState.value.selectedFolderFilter)
        assertEquals(2, vm.uiState.value.books.size)
        assertNull(vm.uiState.value.books.first { it.id == 1L }.folderId)

        collectJob.cancel()
    }

    @Test
    fun `onboarding completion and restart update flags cleanly`() = runTest {
        val repo = FakePdfRepository(emptyList())
        val vm = LibraryViewModel(repo)
        val collectJob = launch { vm.uiState.collect {} }
        advanceUntilIdle()

        assertTrue(vm.uiState.value.showLibraryOnboarding)

        vm.completeLibraryOnboarding()
        advanceUntilIdle()
        assertFalse(vm.uiState.value.showLibraryOnboarding)

        vm.restartOnboarding()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.showLibraryOnboarding)

        collectJob.cancel()
    }

    @Test
    fun `rename and delete update repository state`() = runTest {
        val repo = FakePdfRepository(
            listOf(book(id = 1, title = "Old Title", totalPages = 50, page = 0, lastOpenedAt = 10L))
        )
        val vm = LibraryViewModel(repo)
        val collectJob = launch { vm.uiState.collect {} }
        advanceUntilIdle()

        vm.renameBook(1L, "New Title")
        advanceUntilIdle()
        assertEquals("New Title", vm.uiState.value.books.single().title)

        vm.deleteBook(1L)
        advanceUntilIdle()
        assertEquals(emptyList<PdfBook>(), vm.uiState.value.books)

        collectJob.cancel()
    }

    private fun book(
        id: Long,
        title: String,
        totalPages: Int,
        page: Int,
        lastOpenedAt: Long
    ) = PdfBook(
        id = id,
        title = title,
        filePath = "/tmp/$id.pdf",
        thumbnailPath = null,
        totalPages = totalPages,
        currentPageIndex = page,
        scrollOffset = 0,
        readingMode = ReadingMode.PAGED,
        lastOpenedAt = lastOpenedAt,
        createdAt = lastOpenedAt
    )

    private class FakePdfRepository(initial: List<PdfBook>) : PdfRepository {
        private val booksFlow = MutableStateFlow(initial)
        private val foldersFlow = MutableStateFlow<List<Folder>>(emptyList())
        private val defaultModeFlow = MutableStateFlow(ReadingMode.PAGED)
        private val libOnboardingFlow = MutableStateFlow(false)
        private val readerOnboardingFlow = MutableStateFlow(false)
        private var nextFolderId = 1L
        private var lastOpenedId: Long? = null

        override fun observeBooks(): Flow<List<PdfBook>> = booksFlow

        override fun observeBook(bookId: Long): Flow<PdfBook?> =
            booksFlow.map { list -> list.firstOrNull { it.id == bookId } }

        override suspend fun getBookById(bookId: Long): PdfBook? =
            booksFlow.value.firstOrNull { it.id == bookId }

        override suspend fun importPdf(uri: Uri): Result<PdfBook> =
            Result.failure(UnsupportedOperationException("Not used in test"))

        override suspend fun deleteBook(bookId: Long) {
            booksFlow.value = booksFlow.value.filterNot { it.id == bookId }
        }

        override suspend fun renameBook(bookId: Long, newTitle: String) {
            booksFlow.value = booksFlow.value.map {
                if (it.id == bookId) it.copy(title = newTitle.trim()) else it
            }
        }

        override suspend fun updateReadingPosition(bookId: Long, pageIndex: Int, scrollOffset: Int) {}
        override suspend fun updateReadingMode(bookId: Long, readingMode: ReadingMode) {}
        override suspend fun markBookOpened(bookId: Long) {}
        override suspend fun getLastOpenedBookId(): Long? = lastOpenedId
        override suspend fun setLastOpenedBookId(bookId: Long?) {
            lastOpenedId = bookId
        }

        override fun observeDefaultReadingMode(): Flow<ReadingMode> = defaultModeFlow

        override fun observeFolders(): Flow<List<Folder>> = foldersFlow

        override suspend fun createFolder(name: String): Long? {
            val trimmed = name.trim()
            if (trimmed.isEmpty()) return null
            val id = nextFolderId++
            foldersFlow.value = foldersFlow.value + Folder(id, trimmed, 100L)
            return id
        }

        override suspend fun renameFolder(folderId: Long, newName: String) {
            foldersFlow.value = foldersFlow.value.map {
                if (it.id == folderId) it.copy(name = newName.trim()) else it
            }
        }

        override suspend fun deleteFolder(folderId: Long) {
            foldersFlow.value = foldersFlow.value.filterNot { it.id == folderId }
            booksFlow.value = booksFlow.value.map {
                if (it.folderId == folderId) it.copy(folderId = null) else it
            }
        }

        override suspend fun moveBookToFolder(bookId: Long, folderId: Long?) {
            booksFlow.value = booksFlow.value.map {
                if (it.id == bookId) it.copy(folderId = folderId) else it
            }
        }

        override fun observeLibraryOnboardingCompleted(): Flow<Boolean> = libOnboardingFlow
        override suspend fun setLibraryOnboardingCompleted(completed: Boolean) {
            libOnboardingFlow.value = completed
        }

        override fun observeReaderOnboardingCompleted(): Flow<Boolean> = readerOnboardingFlow
        override suspend fun setReaderOnboardingCompleted(completed: Boolean) {
            readerOnboardingFlow.value = completed
        }
    }
}
