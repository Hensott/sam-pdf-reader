package com.kir3e.pdfreader.ui.library

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kir3e.pdfreader.R
import com.kir3e.pdfreader.domain.model.Folder
import com.kir3e.pdfreader.domain.model.PdfBook
import com.kir3e.pdfreader.ui.library.components.BookListItem
import com.kir3e.pdfreader.ui.library.components.DeleteBookDialog
import com.kir3e.pdfreader.ui.library.components.DeleteFolderDialog
import com.kir3e.pdfreader.ui.library.components.FolderChipsRow
import com.kir3e.pdfreader.ui.library.components.FolderNameDialog
import com.kir3e.pdfreader.ui.library.components.MoveToFolderBottomSheet
import com.kir3e.pdfreader.ui.library.components.RenameBookDialog
import com.kir3e.pdfreader.ui.onboarding.SpotlightOverlay
import com.kir3e.pdfreader.ui.onboarding.SpotlightStep
import kotlinx.coroutines.flow.collectLatest

@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    onBookClick: (PdfBook) -> Unit,
    modifier: Modifier = Modifier,
    externalSnackbarHostState: SnackbarHostState? = null
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = externalSnackbarHostState ?: remember { SnackbarHostState() }
    val importFailedMessage by rememberUpdatedState(stringResource(R.string.error_import_pdf))
    val bookDeletedMessage by rememberUpdatedState(stringResource(R.string.book_deleted))
    val folderDeletedMessage by rememberUpdatedState(stringResource(R.string.folder_deleted))
    val importingDescription = stringResource(R.string.importing_pdf)

    var bookToRename by remember { mutableStateOf<PdfBook?>(null) }
    var bookToDelete by remember { mutableStateOf<PdfBook?>(null) }
    var bookToMove by remember { mutableStateOf<PdfBook?>(null) }

    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var createFolderForBookId by remember { mutableStateOf<Long?>(null) }
    var folderToRename by remember { mutableStateOf<Folder?>(null) }
    var folderToDelete by remember { mutableStateOf<Folder?>(null) }

    // Spotlight bounds in root coordinates
    var fabBounds by remember { mutableStateOf<Rect?>(null) }
    var folderBarBounds by remember { mutableStateOf<Rect?>(null) }
    var bookListAreaBounds by remember { mutableStateOf<Rect?>(null) }
    var firstBookMenuBounds by remember { mutableStateOf<Rect?>(null) }
    var onboardingStepIndex by remember { mutableIntStateOf(0) }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.importPdf(uri)
        }
    }

    LaunchedEffect(uiState.showLibraryOnboarding) {
        if (uiState.showLibraryOnboarding) {
            onboardingStepIndex = 0
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.messages.collectLatest { message ->
            val text = when (message) {
                LibraryMessage.ImportFailed -> importFailedMessage
                LibraryMessage.BookDeleted -> bookDeletedMessage
                LibraryMessage.FolderDeleted -> folderDeletedMessage
            }
            snackbarHostState.showSnackbar(text)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding(),
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    LibraryTopBar(
                        isSearchActive = uiState.isSearchActive,
                        searchQuery = uiState.searchQuery,
                        sortOrder = uiState.sortOrder,
                        onSearchToggle = viewModel::onSearchToggle,
                        onSearchQueryChange = viewModel::onSearchQueryChange,
                        onSortOrderChange = viewModel::onSortOrderChange,
                        onHelpClick = {
                            onboardingStepIndex = 0
                            viewModel.restartOnboarding()
                        }
                    )

                    FolderChipsRow(
                        folders = uiState.folders,
                        totalBooksCount = uiState.totalBooksCount,
                        uncategorizedCount = uiState.uncategorizedBooksCount,
                        selectedFilter = uiState.selectedFolderFilter,
                        onSelectFilter = viewModel::onFolderFilterSelect,
                        onCreateFolderClick = {
                            createFolderForBookId = null
                            showCreateFolderDialog = true
                        },
                        onRenameFolderClick = { folderToRename = it },
                        onDeleteFolderClick = { folderToDelete = it },
                        modifier = Modifier.onGloballyPositioned { coords ->
                            folderBarBounds = coords.boundsInRoot()
                        }
                    )

                    AnimatedVisibility(visible = uiState.isImporting) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                                .semantics { contentDescription = importingDescription },
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    }
                }
            },
            floatingActionButton = {
                FloatingActionButton(
                    onClick = { openDocumentLauncher.launch(arrayOf("application/pdf")) },
                    shape = RoundedCornerShape(16.dp),
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier
                        .size(56.dp)
                        .onGloballyPositioned { coords ->
                            fabBounds = coords.boundsInRoot()
                        }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.action_add_pdf)
                    )
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .onGloballyPositioned { coords ->
                        bookListAreaBounds = coords.boundsInRoot()
                    }
            ) {
                when {
                    !uiState.isInitialLoading && uiState.books.isEmpty() -> {
                        EmptyLibraryState(
                            isFiltered = uiState.searchQuery.isNotBlank(),
                            isFolderSelected = uiState.selectedFolderFilter !is FolderFilter.All,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 8.dp,
                                bottom = 96.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            itemsIndexed(
                                items = uiState.books,
                                key = { _, book -> book.id }
                            ) { index, book ->
                                BookListItem(
                                    book = book,
                                    onClick = { onBookClick(book) },
                                    onMoveToFolderClick = { bookToMove = book },
                                    onRenameClick = { bookToRename = book },
                                    onDeleteClick = { bookToDelete = book },
                                    modifier = Modifier.animateItem(),
                                    onMenuBoundsChanged = if (index == 0) {
                                        { rect -> firstBookMenuBounds = rect }
                                    } else {
                                        null
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Interactive Spotlight Onboarding for Library (outside Scaffold for exact root coordinates)
        AnimatedVisibility(
            visible = !uiState.isInitialLoading && uiState.showLibraryOnboarding,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            val step3Bounds = if (uiState.books.isNotEmpty() && firstBookMenuBounds != null) {
                firstBookMenuBounds
            } else {
                bookListAreaBounds?.let { area ->
                    Rect(
                        left = area.left + 32f,
                        top = area.top + 32f,
                        right = area.right - 32f,
                        bottom = (area.top + area.height * 0.35f).coerceAtMost(area.bottom - 32f)
                    )
                }
            }

            val steps = listOf(
                SpotlightStep(
                    targetBoundsInRoot = fabBounds,
                    cornerRadius = 18.dp,
                    description = stringResource(R.string.onboarding_lib_fab)
                ),
                SpotlightStep(
                    targetBoundsInRoot = folderBarBounds,
                    cornerRadius = 14.dp,
                    cutoutPadding = 4.dp,
                    description = stringResource(R.string.onboarding_lib_folders)
                ),
                SpotlightStep(
                    targetBoundsInRoot = step3Bounds,
                    cornerRadius = if (uiState.books.isNotEmpty()) 18.dp else 16.dp,
                    description = stringResource(R.string.onboarding_lib_books)
                )
            )

            SpotlightOverlay(
                steps = steps,
                currentStepIndex = onboardingStepIndex,
                onNext = {
                    if (onboardingStepIndex < steps.lastIndex) {
                        onboardingStepIndex += 1
                    } else {
                        viewModel.completeLibraryOnboarding()
                    }
                },
                onSkip = { viewModel.completeLibraryOnboarding() }
            )
        }
    }

    bookToRename?.let { target ->
        RenameBookDialog(
            book = target,
            onDismiss = { bookToRename = null },
            onConfirm = { newTitle ->
                viewModel.renameBook(target.id, newTitle)
                bookToRename = null
            }
        )
    }

    bookToDelete?.let { target ->
        DeleteBookDialog(
            book = target,
            onDismiss = { bookToDelete = null },
            onConfirm = {
                viewModel.deleteBook(target.id)
                bookToDelete = null
            }
        )
    }

    bookToMove?.let { target ->
        MoveToFolderBottomSheet(
            book = target,
            folders = uiState.folders,
            onDismiss = { bookToMove = null },
            onSelectFolder = { folderId ->
                viewModel.moveBookToFolder(target.id, folderId)
                bookToMove = null
            },
            onCreateNewFolderClick = {
                createFolderForBookId = target.id
                bookToMove = null
                showCreateFolderDialog = true
            }
        )
    }

    if (showCreateFolderDialog) {
        FolderNameDialog(
            title = stringResource(R.string.dialog_create_folder_title),
            confirmText = stringResource(R.string.action_create),
            onDismiss = {
                showCreateFolderDialog = false
                createFolderForBookId = null
            },
            onConfirm = { folderName ->
                viewModel.createFolder(folderName, createFolderForBookId)
                showCreateFolderDialog = false
                createFolderForBookId = null
            }
        )
    }

    folderToRename?.let { target ->
        FolderNameDialog(
            title = stringResource(R.string.dialog_rename_folder_title),
            confirmText = stringResource(R.string.action_save),
            initialName = target.name,
            onDismiss = { folderToRename = null },
            onConfirm = { newName ->
                viewModel.renameFolder(target.id, newName)
                folderToRename = null
            }
        )
    }

    folderToDelete?.let { target ->
        DeleteFolderDialog(
            folder = target,
            onDismiss = { folderToDelete = null },
            onConfirm = {
                viewModel.deleteFolder(target.id)
                folderToDelete = null
            }
        )
    }
}

@Composable
private fun LibraryTopBar(
    isSearchActive: Boolean,
    searchQuery: String,
    sortOrder: LibrarySortOrder,
    onSearchToggle: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSortOrderChange: (LibrarySortOrder) -> Unit,
    onHelpClick: () -> Unit
) {
    var sortMenuExpanded by remember { mutableStateOf(false) }

    if (isSearchActive) {
        val focusRequester = remember { FocusRequester() }
        LaunchedEffect(Unit) {
            focusRequester.requestFocus()
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { onSearchToggle(false) }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.action_close_search),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = stringResource(R.string.search_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                    )
                }

                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchQueryChange("") }) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_clear_search),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .padding(start = 20.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.library_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f)
            )

            IconButton(onClick = onHelpClick) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
                    contentDescription = stringResource(R.string.action_help),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(onClick = { onSearchToggle(true) }) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = stringResource(R.string.action_search),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Box {
                IconButton(onClick = { sortMenuExpanded = true }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Sort,
                        contentDescription = stringResource(R.string.action_sort),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                DropdownMenu(
                    expanded = sortMenuExpanded,
                    onDismissRequest = { sortMenuExpanded = false }
                ) {
                    SortMenuItem(
                        label = stringResource(R.string.sort_recent),
                        selected = sortOrder == LibrarySortOrder.RECENTLY_OPENED,
                        onClick = {
                            sortMenuExpanded = false
                            onSortOrderChange(LibrarySortOrder.RECENTLY_OPENED)
                        }
                    )
                    SortMenuItem(
                        label = stringResource(R.string.sort_title),
                        selected = sortOrder == LibrarySortOrder.TITLE,
                        onClick = {
                            sortMenuExpanded = false
                            onSortOrderChange(LibrarySortOrder.TITLE)
                        }
                    )
                    SortMenuItem(
                        label = stringResource(R.string.sort_progress),
                        selected = sortOrder == LibrarySortOrder.PROGRESS,
                        onClick = {
                            sortMenuExpanded = false
                            onSortOrderChange(LibrarySortOrder.PROGRESS)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SortMenuItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    DropdownMenuItem(
        text = { Text(text = label) },
        trailingIcon = if (selected) {
            {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        } else {
            null
        },
        onClick = onClick
    )
}

@Composable
private fun EmptyLibraryState(
    isFiltered: Boolean,
    isFolderSelected: Boolean,
    modifier: Modifier = Modifier
) {
    val titleRes = when {
        isFiltered -> R.string.empty_search_title
        isFolderSelected -> R.string.empty_folder_title
        else -> R.string.empty_library_title
    }
    val subtitleRes = when {
        isFiltered -> R.string.empty_search_subtitle
        isFolderSelected -> R.string.empty_folder_subtitle
        else -> R.string.empty_library_subtitle
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.MenuBook,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(52.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(titleRes),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(subtitleRes),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}
