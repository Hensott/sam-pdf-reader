package com.kir3e.pdfreader.ui.library

import com.kir3e.pdfreader.domain.model.Folder
import com.kir3e.pdfreader.domain.model.PdfBook

enum class LibrarySortOrder {
    RECENTLY_OPENED,
    TITLE,
    PROGRESS
}

sealed interface FolderFilter {
    data object All : FolderFilter
    data object Uncategorized : FolderFilter
    data class ByFolder(val folderId: Long) : FolderFilter
}

data class LibraryFolderUi(
    val folder: Folder,
    val bookCount: Int
)

data class LibraryUiState(
    val books: List<PdfBook> = emptyList(),
    val folders: List<LibraryFolderUi> = emptyList(),
    val totalBooksCount: Int = 0,
    val uncategorizedBooksCount: Int = 0,
    val selectedFolderFilter: FolderFilter = FolderFilter.All,
    val searchQuery: String = "",
    val isSearchActive: Boolean = false,
    val sortOrder: LibrarySortOrder = LibrarySortOrder.RECENTLY_OPENED,
    val isImporting: Boolean = false,
    val isInitialLoading: Boolean = true,
    val showLibraryOnboarding: Boolean = false
)

sealed interface LibraryMessage {
    data object ImportFailed : LibraryMessage
    data object BookDeleted : LibraryMessage
    data object FolderDeleted : LibraryMessage
}
