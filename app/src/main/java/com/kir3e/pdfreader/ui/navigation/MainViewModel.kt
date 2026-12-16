package com.kir3e.pdfreader.ui.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.kir3e.pdfreader.domain.repository.PdfRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

sealed interface MainDestination {
    data object Loading : MainDestination
    data object Library : MainDestination
    data class Reader(val bookId: Long) : MainDestination
}

class MainViewModel(
    private val repository: PdfRepository,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : ViewModel() {

    private val _destination = MutableStateFlow<MainDestination>(MainDestination.Loading)
    val destination: StateFlow<MainDestination> = _destination.asStateFlow()

    init {
        restoreLastOpenedBook()
    }

    private fun restoreLastOpenedBook() {
        viewModelScope.launch {
            val lastBookId = repository.getLastOpenedBookId()
            if (lastBookId == null) {
                _destination.value = MainDestination.Library
                return@launch
            }

            val book = repository.getBookById(lastBookId)
            val fileExists = book != null && withContext(ioDispatcher) {
                File(book.filePath).exists()
            }

            if (book != null && fileExists) {
                _destination.value = MainDestination.Reader(book.id)
            } else {
                repository.setLastOpenedBookId(null)
                _destination.value = MainDestination.Library
            }
        }
    }

    fun openBook(bookId: Long) {
        _destination.value = MainDestination.Reader(bookId)
    }

    fun openLibrary() {
        _destination.value = MainDestination.Library
    }

    companion object {
        fun factory(repository: PdfRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return MainViewModel(repository) as T
                }
            }
    }
}
