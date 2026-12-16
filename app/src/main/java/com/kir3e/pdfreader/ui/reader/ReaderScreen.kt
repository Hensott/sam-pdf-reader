package com.kir3e.pdfreader.ui.reader

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kir3e.pdfreader.R
import com.kir3e.pdfreader.domain.model.PdfBook
import com.kir3e.pdfreader.domain.model.ReadingMode
import com.kir3e.pdfreader.ui.reader.components.PdfPageSurface
import com.kir3e.pdfreader.ui.reader.components.ReaderBottomOverlayCard
import com.kir3e.pdfreader.ui.reader.components.ReaderSpotlightOverlay
import com.kir3e.pdfreader.ui.reader.components.ReaderTopOverlayBar
import com.kir3e.pdfreader.ui.reader.components.TapZone
import com.kir3e.pdfreader.ui.reader.components.ZoomableTapBox
import com.kir3e.pdfreader.ui.reader.components.rememberReaderZoomState
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun ReaderScreen(
    bookId: Long,
    viewModel: ReaderViewModel,
    onNavigateBackToLibrary: () -> Unit,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(bookId) {
        viewModel.openBook(bookId)
    }

    DisposableEffect(bookId) {
        onDispose {
            viewModel.closeBook(bookId)
        }
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val book = uiState.book

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        when {
            uiState.isLoading -> {
                BackHandler {
                    viewModel.onExitingToLibrary(bookId, 0, 0)
                    onNavigateBackToLibrary()
                }
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = MaterialTheme.colorScheme.primary
                )
            }

            uiState.hasError || book == null -> {
                BackHandler {
                    viewModel.onExitingToLibrary(bookId, 0, 0)
                    onNavigateBackToLibrary()
                }
                ReaderErrorState(
                    onBackClick = {
                        viewModel.onExitingToLibrary(bookId, 0, 0)
                        onNavigateBackToLibrary()
                    },
                    modifier = Modifier
                        .align(Alignment.Center)
                        .systemBarsPadding()
                )
            }

            else -> {
                ReaderContent(
                    book = book,
                    uiState = uiState,
                    viewModel = viewModel,
                    onNavigateBackToLibrary = onNavigateBackToLibrary
                )
            }
        }
    }
}

@Composable
private fun ReaderContent(
    book: PdfBook,
    uiState: ReaderUiState,
    viewModel: ReaderViewModel,
    onNavigateBackToLibrary: () -> Unit
) {
    val totalPages = uiState.totalPages
    val pagerState = rememberPagerState(
        initialPage = uiState.currentPageIndex,
        pageCount = { totalPages }
    )
    val lazyListState = rememberLazyListState(
        initialFirstVisibleItemIndex = uiState.currentPageIndex,
        initialFirstVisibleItemScrollOffset = uiState.scrollOffset
    )
    val zoomState = rememberReaderZoomState()
    val coroutineScope = rememberCoroutineScope()

    val currentModeState by rememberUpdatedState(uiState.readingMode)
    val currentPageState by rememberUpdatedState(uiState.currentPageIndex)
    val currentScrollOffsetState by rememberUpdatedState(uiState.scrollOffset)

    var readingModeBounds by remember { mutableStateOf<Rect?>(null) }
    var hideHudBounds by remember { mutableStateOf<Rect?>(null) }
    var onboardingStepIndex by remember(book.id) { mutableIntStateOf(0) }

    LaunchedEffect(uiState.showReaderOnboarding) {
        if (uiState.showReaderOnboarding) {
            onboardingStepIndex = 0
        }
    }

    // Immersive fullscreen control synchronized with unified isHudVisible state.
    val view = LocalView.current
    val activity = remember(view) { view.context.findActivity() }
    LaunchedEffect(uiState.isHudVisible, uiState.showReaderOnboarding, activity) {
        val window = activity?.window ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(window, view)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (uiState.isHudVisible || uiState.showReaderOnboarding) {
            controller.show(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    DisposableEffect(activity, view) {
        onDispose {
            val window = activity?.window ?: return@onDispose
            WindowCompat.getInsetsController(window, view)
                .show(WindowInsetsCompat.Type.systemBars())
        }
    }

    val readLivePosition: () -> Pair<Int, Int> = {
        when (currentModeState) {
            ReadingMode.PAGED -> pagerState.currentPage to 0
            ReadingMode.VERTICAL_SCROLL ->
                lazyListState.firstVisibleItemIndex to lazyListState.firstVisibleItemScrollOffset
        }
    }

    val exitToLibrary: () -> Unit = {
        val (page, offset) = readLivePosition()
        viewModel.onExitingToLibrary(book.id, page, offset)
        onNavigateBackToLibrary()
    }

    BackHandler(onBack = exitToLibrary)

    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        val (page, offset) = readLivePosition()
        viewModel.savePositionNow(page, offset)
    }

    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        val (page, offset) = readLivePosition()
        viewModel.savePositionNow(page, offset)
    }

    // Sync active scroll state when switching between Paged and Vertical Scroll modes.
    LaunchedEffect(uiState.readingMode) {
        zoomState.reset()
        when (uiState.readingMode) {
            ReadingMode.PAGED -> {
                if (pagerState.currentPage != currentPageState) {
                    pagerState.scrollToPage(currentPageState)
                }
            }

            ReadingMode.VERTICAL_SCROLL -> {
                if (lazyListState.firstVisibleItemIndex != currentPageState ||
                    lazyListState.firstVisibleItemScrollOffset != currentScrollOffsetState
                ) {
                    lazyListState.scrollToItem(
                        index = currentPageState,
                        scrollOffset = currentScrollOffsetState
                    )
                }
            }
        }
    }

    // Track settled pages in PAGED mode.
    LaunchedEffect(uiState.readingMode) {
        if (uiState.readingMode != ReadingMode.PAGED) return@LaunchedEffect
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .drop(1)
            .collect { settled ->
                zoomState.reset()
                viewModel.onPageChanged(settled, 0)
            }
    }

    // Track active page while scrolling and save exact scrollOffset when scroll stops.
    LaunchedEffect(uiState.readingMode) {
        if (uiState.readingMode != ReadingMode.VERTICAL_SCROLL) return@LaunchedEffect

        launch {
            snapshotFlow { lazyListState.firstVisibleItemIndex }
                .distinctUntilChanged()
                .drop(1)
                .collect { visibleIndex ->
                    viewModel.onPageChanged(
                        pageIndex = visibleIndex,
                        scrollOffset = lazyListState.firstVisibleItemScrollOffset
                    )
                }
        }

        snapshotFlow { lazyListState.isScrollInProgress }
            .distinctUntilChanged()
            .filter { inProgress -> !inProgress }
            .drop(1)
            .collect {
                viewModel.savePositionNow(
                    pageIndex = lazyListState.firstVisibleItemIndex,
                    scrollOffset = lazyListState.firstVisibleItemScrollOffset
                )
            }
    }

    val jumpToPage: (Int) -> Unit = { targetIndex ->
        if (totalPages > 0) {
            val safeTarget = targetIndex.coerceIn(0, totalPages - 1)
            zoomState.reset()
            viewModel.onPageChanged(safeTarget, 0)
            coroutineScope.launch {
                when (currentModeState) {
                    ReadingMode.PAGED -> {
                        if (abs(safeTarget - pagerState.currentPage) <= 3) {
                            pagerState.animateScrollToPage(
                                page = safeTarget,
                                animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing)
                            )
                        } else {
                            pagerState.scrollToPage(safeTarget)
                        }
                    }

                    ReadingMode.VERTICAL_SCROLL -> {
                        if (abs(safeTarget - lazyListState.firstVisibleItemIndex) <= 3) {
                            lazyListState.animateScrollToItem(safeTarget, 0)
                        } else {
                            lazyListState.scrollToItem(safeTarget, 0)
                        }
                    }
                }
            }
        }
    }

    val livePageIndex: () -> Int = {
        when (currentModeState) {
            ReadingMode.PAGED -> pagerState.targetPage
            ReadingMode.VERTICAL_SCROLL -> currentPageState
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .displayCutoutPadding()
        ) {
            val density = LocalDensity.current
            val baseWidthPx = with(density) { maxWidth.toPx() }.roundToInt()
            val renderWidthPx = if (zoomState.isHighResTier) {
                (baseWidthPx * 2f).roundToInt().coerceAtMost(2400)
            } else {
                (baseWidthPx * 1.25f).roundToInt().coerceAtMost(2000)
            }

            ZoomableTapBox(
                zoomState = zoomState,
                onTapZone = { zone ->
                    when (zone) {
                        TapZone.LEFT_PREVIOUS -> {
                            val current = livePageIndex()
                            if (current > 0) {
                                jumpToPage(current - 1)
                            }
                        }

                        TapZone.CENTER_TOGGLE -> viewModel.toggleHud()

                        TapZone.RIGHT_NEXT -> {
                            val current = livePageIndex()
                            if (current < totalPages - 1) {
                                jumpToPage(current + 1)
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxSize()
            ) {
                AnimatedContent(
                    targetState = uiState.readingMode,
                    transitionSpec = {
                        fadeIn(tween(260, easing = FastOutSlowInEasing)) togetherWith
                            fadeOut(tween(200, easing = FastOutSlowInEasing))
                    },
                    label = "reading_mode_content"
                ) { mode ->
                    when (mode) {
                        ReadingMode.PAGED -> {
                            HorizontalPager(
                                state = pagerState,
                                userScrollEnabled = !zoomState.isZoomed,
                                beyondViewportPageCount = 1,
                                modifier = Modifier.fillMaxSize()
                            ) { pageIndex ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 8.dp, vertical = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    PdfPageSurface(
                                        bookId = book.id,
                                        pageIndex = pageIndex,
                                        renderWidthPx = renderWidthPx,
                                        getCachedPage = viewModel::getCachedPage,
                                        getPageAspectRatio = viewModel::getPageAspectRatio,
                                        renderPage = viewModel::renderPage
                                    )
                                }
                            }
                        }

                        ReadingMode.VERTICAL_SCROLL -> {
                            LazyColumn(
                                state = lazyListState,
                                userScrollEnabled = !zoomState.isZoomed,
                                contentPadding = PaddingValues(
                                    horizontal = 8.dp,
                                    vertical = 16.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(
                                    count = totalPages,
                                    key = { pageIndex -> pageIndex }
                                ) { pageIndex ->
                                    PdfPageSurface(
                                        bookId = book.id,
                                        pageIndex = pageIndex,
                                        renderWidthPx = renderWidthPx,
                                        getCachedPage = viewModel::getCachedPage,
                                        getPageAspectRatio = viewModel::getPageAspectRatio,
                                        renderPage = viewModel::renderPage
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        ReaderTopOverlayBar(
            visible = uiState.isHudVisible,
            title = book.title,
            readingMode = uiState.readingMode,
            onBackClick = exitToLibrary,
            onReadingModeChange = viewModel::setReadingMode,
            onHideHudClick = viewModel::hideHud,
            onReadingModeBoundsChanged = { readingModeBounds = it },
            onHideHudBoundsChanged = { hideHudBounds = it }
        )

        ReaderBottomOverlayCard(
            visible = uiState.isHudVisible,
            currentPageIndex = uiState.currentPageIndex,
            totalPages = totalPages,
            onJumpToPage = jumpToPage,
            onPreviousPage = {
                val current = livePageIndex()
                if (current > 0) {
                    jumpToPage(current - 1)
                }
            },
            onNextPage = {
                val current = livePageIndex()
                if (current < totalPages - 1) {
                    jumpToPage(current + 1)
                }
            }
        )

        AnimatedVisibility(
            visible = uiState.showReaderOnboarding,
            enter = fadeIn(tween(240)),
            exit = fadeOut(tween(200))
        ) {
            ReaderSpotlightOverlay(
                stepIndex = onboardingStepIndex,
                readingModeBounds = readingModeBounds,
                hideHudBounds = hideHudBounds,
                onNext = {
                    if (onboardingStepIndex < 2) {
                        onboardingStepIndex += 1
                    } else {
                        viewModel.completeReaderOnboarding()
                    }
                },
                onSkip = { viewModel.completeReaderOnboarding() }
            )
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
private fun ReaderErrorState(
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Outlined.ErrorOutline,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(48.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.error_open_pdf),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = onBackClick) {
            Text(text = stringResource(R.string.action_back))
        }
    }
}
