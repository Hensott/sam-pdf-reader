package com.kir3e.pdfreader.ui.library

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.kir3e.pdfreader.domain.model.Folder
import com.kir3e.pdfreader.domain.model.PdfBook
import com.kir3e.pdfreader.domain.repository.PdfRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class LibraryViewModel(
    private val repository: PdfRepository
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val isSearchActive = MutableStateFlow(false)
    private val sortOrder = MutableStateFlow(LibrarySortOrder.RECENTLY_OPENED)
    private val selectedFolderFilter = MutableStateFlow<FolderFilter>(FolderFilter.All)
    private val isImporting = MutableStateFlow(false)

    private val _messages = MutableSharedFlow<LibraryMessage>()
    val messages: SharedFlow<LibraryMessage> = _messages.asSharedFlow()

    private val filterParams = combine(
        searchQuery,
        isSearchActive,
        sortOrder,
        selectedFolderFilter,
        isImporting
    ) { query, searchOpen, sort, folderFilter, importing ->
        FilterParams(query, searchOpen, sort, folderFilter, importing)
    }

    val uiState: StateFlow<LibraryUiState> = combine(
        repository.observeBooks(),
        repository.observeFolders(),
        repository.observeLibraryOnboardingCompleted(),
        filterParams
    ) { books, folders, onboardingDone, params ->
        val effectiveFilter = resolveEffectiveFilter(params.folderFilter, folders)
        val countsByFolder = books.groupingBy { it.folderId }.eachCount()
        val folderUiList = folders.map { folder ->
            LibraryFolderUi(
                folder = folder,
                bookCount = countsByFolder[folder.id] ?: 0
            )
        }
        val filtered = filterAndSortBooks(
            books = books,
            folderFilter = effectiveFilter,
            query = params.query,
            sortOrder = params.sortOrder
        )

        LibraryUiState(
            books = filtered,
            folders = folderUiList,
            totalBooksCount = books.size,
            uncategorizedBooksCount = countsByFolder[null] ?: 0,
            selectedFolderFilter = effectiveFilter,
            searchQuery = params.query,
            isSearchActive = params.searchOpen,
            sortOrder = params.sortOrder,
            isImporting = params.importing,
            isInitialLoading = false,
            showLibraryOnboarding = !onboardingDone
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LibraryUiState()
    )

    fun onSearchToggle(active: Boolean) {
        isSearchActive.value = active
        if (!active) {
            searchQuery.value = ""
        }
    }

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun onSortOrderChange(order: LibrarySortOrder) {
        sortOrder.value = order
    }

    fun onFolderFilterSelect(filter: FolderFilter) {
        selectedFolderFilter.value = filter
    }

    fun importPdf(uri: Uri) {
        if (isImporting.value) return
        viewModelScope.launch {
            isImporting.value = true
            try {
                val result = repository.importPdf(uri)
                if (result.isFailure) {
                    _messages.emit(LibraryMessage.ImportFailed)
                } else {
                    val activeFilter = selectedFolderFilter.value
                    if (activeFilter is FolderFilter.ByFolder) {
                        result.getOrNull()?.let { importedBook ->
                            repository.moveBookToFolder(importedBook.id, activeFilter.folderId)
                        }
                    }
                }
            } finally {
                isImporting.value = false
            }
        }
    }

    fun renameBook(bookId: Long, newTitle: String) {
        viewModelScope.launch {
            repository.renameBook(bookId, newTitle)
        }
    }

    fun deleteBook(bookId: Long) {
        viewModelScope.launch {
            repository.deleteBook(bookId)
            _messages.emit(LibraryMessage.BookDeleted)
        }
    }

    fun createFolder(name: String, assignToBookId: Long? = null) {
        viewModelScope.launch {
            val folderId = repository.createFolder(name)
            if (folderId != null && assignToBookId != null) {
                repository.moveBookToFolder(assignToBookId, folderId)
            }
        }
    }

    fun renameFolder(folderId: Long, newName: String) {
        viewModelScope.launch {
            repository.renameFolder(folderId, newName)
        }
    }

    fun deleteFolder(folderId: Long) {
        viewModelScope.launch {
            val currentFilter = selectedFolderFilter.value
            if (currentFilter is FolderFilter.ByFolder && currentFilter.folderId == folderId) {
                selectedFolderFilter.value = FolderFilter.All
            }
            repository.deleteFolder(folderId)
            _messages.emit(LibraryMessage.FolderDeleted)
        }
    }

    fun moveBookToFolder(bookId: Long, folderId: Long?) {
        viewModelScope.launch {
            repository.moveBookToFolder(bookId, folderId)
        }
    }

    fun completeLibraryOnboarding() {
        viewModelScope.launch {
            repository.setLibraryOnboardingCompleted(true)
        }
    }

    fun restartOnboarding() {
        viewModelScope.launch {
            repository.setLibraryOnboardingCompleted(false)
            repository.setReaderOnboardingCompleted(false)
        }
    }

    private fun resolveEffectiveFilter(
        current: FolderFilter,
        folders: List<Folder>
    ): FolderFilter {
        if (current is FolderFilter.ByFolder && folders.none { it.id == current.folderId }) {
            return FolderFilter.All
        }
        return current
    }

    private fun filterAndSortBooks(
        books: List<PdfBook>,
        folderFilter: FolderFilter,
        query: String,
        sortOrder: LibrarySortOrder
    ): List<PdfBook> {
        val byFolder = when (folderFilter) {
            FolderFilter.All -> books
            FolderFilter.Uncategorized -> books.filter { it.folderId == null }
            is FolderFilter.ByFolder -> books.filter { it.folderId == folderFilter.folderId }
        }

        val trimmedQuery = query.trim()
        val filtered = if (trimmedQuery.isEmpty()) {
            byFolder
        } else {
            byFolder.filter { it.title.contains(trimmedQuery, ignoreCase = true) }
        }

        return when (sortOrder) {
            LibrarySortOrder.RECENTLY_OPENED ->
                filtered.sortedWith(
                    compareByDescending<PdfBook> { it.lastOpenedAt }
                        .thenByDescending { it.createdAt }
                )

            LibrarySortOrder.TITLE ->
                filtered.sortedBy { it.title.lowercase() }

            LibrarySortOrder.PROGRESS ->
                filtered.sortedByDescending { it.progressFraction }
        }
    }

    private data class FilterParams(
        val query: String,
        val searchOpen: Boolean,
        val sortOrder: LibrarySortOrder,
        val folderFilter: FolderFilter,
        val importing: Boolean
    )

    companion object {
        fun factory(repository: PdfRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return LibraryViewModel(repository) as T
                }
            }
    }
}
