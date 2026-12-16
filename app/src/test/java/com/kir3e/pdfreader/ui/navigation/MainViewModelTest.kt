package com.kir3e.pdfreader.ui.navigation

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
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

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
    fun `cold start without lastOpenedBookId opens Library`() = runTest {
        val repo = StubPdfRepository(books = emptyList(), initialLastBookId = null)
        val vm = MainViewModel(repo, testDispatcher)
        advanceUntilIdle()

        assertEquals(MainDestination.Library, vm.destination.value)
    }

    @Test
    fun `cold start with valid lastOpenedBookId restores Reader`() = runTest {
        val pdfFile = tempFolder.newFile("book.pdf")
        val book = PdfBook(
            id = 42L,
            title = "Grokking Algorithms",
            filePath = pdfFile.absolutePath,
            thumbnailPath = null,
            totalPages = 256,
            currentPageIndex = 41,
            scrollOffset = 120,
            readingMode = ReadingMode.VERTICAL_SCROLL,
            lastOpenedAt = 100L,
            createdAt = 50L
        )
        val repo = StubPdfRepository(books = listOf(book), initialLastBookId = 42L)
        val vm = MainViewModel(repo, testDispatcher)
        advanceUntilIdle()

        assertEquals(MainDestination.Reader(42L), vm.destination.value)

        vm.openLibrary()
        assertEquals(MainDestination.Library, vm.destination.value)

        vm.openBook(42L)
        assertEquals(MainDestination.Reader(42L), vm.destination.value)
    }

    @Test
    fun `cold start with missing file falls back to Library and clears preference`() = runTest {
        val book = PdfBook(
            id = 7L,
            title = "Missing Book",
            filePath = tempFolder.root.resolve("nonexistent.pdf").absolutePath,
            thumbnailPath = null,
            totalPages = 10,
            currentPageIndex = 2,
            scrollOffset = 0,
            readingMode = ReadingMode.PAGED,
            lastOpenedAt = 100L,
            createdAt = 50L
        )
        val repo = StubPdfRepository(books = listOf(book), initialLastBookId = 7L)
        val vm = MainViewModel(repo, testDispatcher)
        advanceUntilIdle()

        assertEquals(MainDestination.Library, vm.destination.value)
        assertNull(repo.getLastOpenedBookId())
    }

    private class StubPdfRepository(
        books: List<PdfBook>,
        initialLastBookId: Long?
    ) : PdfRepository {
        private val booksFlow = MutableStateFlow(books)
        private var lastBookId: Long? = initialLastBookId

        override fun observeBooks(): Flow<List<PdfBook>> = booksFlow
        override fun observeBook(bookId: Long): Flow<PdfBook?> =
            booksFlow.map { list -> list.firstOrNull { it.id == bookId } }

        override suspend fun getBookById(bookId: Long): PdfBook? =
            booksFlow.value.firstOrNull { it.id == bookId }

        override suspend fun importPdf(uri: Uri): Result<PdfBook> =
            Result.failure(UnsupportedOperationException())

        override suspend fun deleteBook(bookId: Long) {}
        override suspend fun renameBook(bookId: Long, newTitle: String) {}
        override suspend fun updateReadingPosition(bookId: Long, pageIndex: Int, scrollOffset: Int) {}
        override suspend fun updateReadingMode(bookId: Long, readingMode: ReadingMode) {}
        override suspend fun markBookOpened(bookId: Long) {}
        override suspend fun getLastOpenedBookId(): Long? = lastBookId
        override suspend fun setLastOpenedBookId(bookId: Long?) {
            lastBookId = bookId
        }

        override fun observeDefaultReadingMode(): Flow<ReadingMode> =
            MutableStateFlow(ReadingMode.PAGED)

        override fun observeFolders(): Flow<List<Folder>> = MutableStateFlow(emptyList())
        override suspend fun createFolder(name: String): Long? = null
        override suspend fun renameFolder(folderId: Long, newName: String) {}
        override suspend fun deleteFolder(folderId: Long) {}
        override suspend fun moveBookToFolder(bookId: Long, folderId: Long?) {}
        override fun observeLibraryOnboardingCompleted(): Flow<Boolean> = MutableStateFlow(true)
        override suspend fun setLibraryOnboardingCompleted(completed: Boolean) {}
        override fun observeReaderOnboardingCompleted(): Flow<Boolean> = MutableStateFlow(true)
        override suspend fun setReaderOnboardingCompleted(completed: Boolean) {}
    }
}
