package com.kir3e.pdfreader.ui.reader

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.kir3e.pdfreader.data.pdf.PdfRendererManager
import com.kir3e.pdfreader.domain.model.ReadingMode
import com.kir3e.pdfreader.domain.repository.PdfRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ReaderViewModel(
    private val repository: PdfRepository,
    private val pdfRendererManager: PdfRendererManager,
    private val applicationScope: CoroutineScope
) : ViewModel() {

    private val _uiState = MutableStateFlow(ReaderUiState())
    val uiState: StateFlow<ReaderUiState> = _uiState.asStateFlow()

    private var activeBookId: Long? = null
    private var loadJob: Job? = null
    private var prewarmJob: Job? = null

    fun openBook(bookId: Long) {
        val currentState = _uiState.value
        if (activeBookId == bookId && currentState.book != null && !currentState.hasError) {
            return
        }

        activeBookId = bookId
        loadJob?.cancel()
        prewarmJob?.cancel()
        _uiState.value = ReaderUiState(isLoading = true)

        loadJob = viewModelScope.launch {
            val book = repository.getBookById(bookId)
            if (book == null) {
                _uiState.update { it.copy(isLoading = false, hasError = true) }
                return@launch
            }

            val pageCountResult = runCatching {
                pdfRendererManager.openDocument(book.id, book.filePath)
            }
            if (pageCountResult.isFailure) {
                _uiState.update { it.copy(isLoading = false, hasError = true) }
                return@launch
            }

            val totalPages = pageCountResult.getOrThrow().coerceAtLeast(1)
            val safePage = book.currentPageIndex.coerceIn(0, totalPages - 1)
            val safeOffset = book.scrollOffset.coerceAtLeast(0)
            val onboardingCompleted = repository.observeReaderOnboardingCompleted().first()

            repository.markBookOpened(book.id)

            _uiState.value = ReaderUiState(
                book = book.copy(totalPages = totalPages),
                currentPageIndex = safePage,
                scrollOffset = safeOffset,
                totalPages = totalPages,
                readingMode = book.readingMode,
                isHudVisible = true,
                showReaderOnboarding = !onboardingCompleted,
                isLoading = false,
                hasError = false
            )
        }
    }

    fun closeBook(bookId: Long) {
        if (activeBookId == bookId) {
            loadJob?.cancel()
            prewarmJob?.cancel()
            activeBookId = null
            _uiState.value = ReaderUiState(isLoading = true)
            applicationScope.launch(NonCancellable) {
                pdfRendererManager.closeDocumentIfBook(bookId)
            }
        }
    }

    fun toggleHud() {
        _uiState.update { it.copy(isHudVisible = !it.isHudVisible) }
    }

    fun hideHud() {
        _uiState.update { it.copy(isHudVisible = false) }
    }

    fun completeReaderOnboarding() {
        _uiState.update { it.copy(showReaderOnboarding = false) }
        applicationScope.launch(NonCancellable) {
            repository.setReaderOnboardingCompleted(true)
        }
    }

    fun setReadingMode(mode: ReadingMode) {
        val current = _uiState.value
        val bookId = current.book?.id ?: return
        if (current.readingMode == mode) return

        val normalizedOffset = if (mode == ReadingMode.PAGED) 0 else current.scrollOffset
        _uiState.update {
            it.copy(
                readingMode = mode,
                scrollOffset = normalizedOffset
            )
        }
        applicationScope.launch(NonCancellable) {
            repository.updateReadingMode(bookId, mode)
            repository.updateReadingPosition(bookId, current.currentPageIndex, normalizedOffset)
        }
    }

    fun onPageChanged(pageIndex: Int, scrollOffset: Int = 0) {
        val current = _uiState.value
        val bookId = current.book?.id ?: return
        val total = current.totalPages
        if (total <= 0) return

        val safePage = pageIndex.coerceIn(0, total - 1)
        val safeOffset = scrollOffset.coerceAtLeast(0)
        if (current.currentPageIndex == safePage && current.scrollOffset == safeOffset) return

        _uiState.update {
            it.copy(
                currentPageIndex = safePage,
                scrollOffset = safeOffset
            )
        }
        persistPositionAsync(bookId, safePage, safeOffset)
    }

    fun savePositionNow(pageIndex: Int, scrollOffset: Int) {
        val current = _uiState.value
        val bookId = current.book?.id ?: return
        val total = current.totalPages
        if (total <= 0) return

        val safePage = pageIndex.coerceIn(0, total - 1)
        val safeOffset = scrollOffset.coerceAtLeast(0)
        _uiState.update {
            it.copy(
                currentPageIndex = safePage,
                scrollOffset = safeOffset
            )
        }
        persistPositionAsync(bookId, safePage, safeOffset)
    }

    fun onExitingToLibrary(bookId: Long, pageIndex: Int, scrollOffset: Int) {
        val total = _uiState.value.totalPages
        prewarmJob?.cancel()
        applicationScope.launch(NonCancellable) {
            if (total > 0) {
                repository.updateReadingPosition(
                    bookId = bookId,
                    pageIndex = pageIndex.coerceIn(0, total - 1),
                    scrollOffset = scrollOffset.coerceAtLeast(0)
                )
            }
            repository.setLastOpenedBookId(null)
        }
    }

    suspend fun getPageAspectRatio(pageIndex: Int): Float {
        val book = _uiState.value.book ?: return DEFAULT_PAGE_ASPECT_RATIO
        return runCatching {
            pdfRendererManager.getPageAspectRatio(book.id, book.filePath, pageIndex)
        }.getOrDefault(DEFAULT_PAGE_ASPECT_RATIO)
    }

    suspend fun renderPage(pageIndex: Int, targetWidthPx: Int): Bitmap? {
        val state = _uiState.value
        val book = state.book ?: return null
        val bitmap = runCatching {
            pdfRendererManager.renderPage(book.id, book.filePath, pageIndex, targetWidthPx)
        }.getOrNull()

        if (pageIndex == state.currentPageIndex) {
            prewarmAdjacentPages(book.id, book.filePath, pageIndex, state.totalPages, targetWidthPx)
        }
        return bitmap
    }

    fun getCachedPage(pageIndex: Int, targetWidthPx: Int): Bitmap? {
        val book = _uiState.value.book ?: return null
        return pdfRendererManager.getCachedPage(book.id, pageIndex, targetWidthPx)
    }

    private fun prewarmAdjacentPages(
        id: Long,
        filePath: String,
        currentPage: Int,
        totalPages: Int,
        targetWidthPx: Int
    ) {
        prewarmJob?.cancel()
        prewarmJob = viewModelScope.launch {
            val nextPage = currentPage + 1
            if (nextPage in 0 until totalPages &&
                pdfRendererManager.getCachedPage(id, nextPage, targetWidthPx) == null
            ) {
                runCatching { pdfRendererManager.renderPage(id, filePath, nextPage, targetWidthPx) }
            }
            val prevPage = currentPage - 1
            if (prevPage in 0 until totalPages &&
                pdfRendererManager.getCachedPage(id, prevPage, targetWidthPx) == null
            ) {
                runCatching { pdfRendererManager.renderPage(id, filePath, prevPage, targetWidthPx) }
            }
        }
    }

    private fun persistPositionAsync(bookId: Long, pageIndex: Int, scrollOffset: Int) {
        applicationScope.launch {
            withContext(NonCancellable) {
                repository.updateReadingPosition(bookId, pageIndex, scrollOffset)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        val id = activeBookId
        activeBookId = null
        applicationScope.launch(NonCancellable) {
            if (id != null) {
                pdfRendererManager.closeDocumentIfBook(id)
            } else {
                pdfRendererManager.closeDocument()
            }
        }
    }

    companion object {
        private const val DEFAULT_PAGE_ASPECT_RATIO = 0.707f

        fun factory(
            repository: PdfRepository,
            pdfRendererManager: PdfRendererManager,
            applicationScope: CoroutineScope
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return ReaderViewModel(
                        repository = repository,
                        pdfRendererManager = pdfRendererManager,
                        applicationScope = applicationScope
                    ) as T
                }
            }
    }
}
