package com.kir3e.pdfreader

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.kir3e.pdfreader.ui.library.LibraryScreen
import com.kir3e.pdfreader.ui.library.LibraryViewModel
import com.kir3e.pdfreader.ui.navigation.MainDestination
import com.kir3e.pdfreader.ui.navigation.MainViewModel
import com.kir3e.pdfreader.ui.reader.ReaderScreen
import com.kir3e.pdfreader.ui.reader.ReaderViewModel
import com.kir3e.pdfreader.ui.theme.PdfReaderTheme

private const val ROUTE_LIBRARY = "library"
private const val ARG_BOOK_ID = "bookId"
private const val ROUTE_READER = "reader/{$ARG_BOOK_ID}"
private const val NAV_ENTER_MS = 300
private const val NAV_EXIT_MS = 280

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appContainer = (application as PdfReaderApp).container

        setContent {
            PdfReaderTheme {
                val mainViewModel: MainViewModel = viewModel(
                    factory = MainViewModel.factory(appContainer.pdfRepository)
                )
                val readerViewModel: ReaderViewModel = viewModel(
                    factory = ReaderViewModel.factory(
                        repository = appContainer.pdfRepository,
                        pdfRendererManager = appContainer.pdfRendererManager,
                        applicationScope = appContainer.applicationScope
                    )
                )
                val libraryViewModel: LibraryViewModel = viewModel(
                    factory = LibraryViewModel.factory(appContainer.pdfRepository)
                )
                val initialDestination by mainViewModel.destination.collectAsStateWithLifecycle()
                var resolvedStartRoute by rememberSaveable { mutableStateOf<String?>(null) }

                if (resolvedStartRoute == null) {
                    when (val resolved = initialDestination) {
                        MainDestination.Loading -> Unit
                        MainDestination.Library -> resolvedStartRoute = ROUTE_LIBRARY
                        is MainDestination.Reader -> resolvedStartRoute = "reader/${resolved.bookId}"
                    }
                }

                val startRoute = resolvedStartRoute
                if (startRoute == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background)
                    )
                } else {
                    val navController = rememberNavController()
                    val easing = FastOutSlowInEasing

                    NavHost(
                        navController = navController,
                        startDestination = startRoute,
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background)
                    ) {
                        composable(
                            route = ROUTE_LIBRARY,
                            enterTransition = {
                                if (initialState.destination.route?.startsWith("reader") == true) {
                                    slideInHorizontally(tween(NAV_ENTER_MS, easing = easing)) { -it / 3 } +
                                        fadeIn(tween(NAV_ENTER_MS, easing = easing))
                                } else {
                                    null
                                }
                            },
                            exitTransition = {
                                slideOutHorizontally(tween(NAV_EXIT_MS, easing = easing)) { -it / 3 } +
                                    fadeOut(tween(NAV_EXIT_MS, easing = easing))
                            },
                            popEnterTransition = {
                                slideInHorizontally(tween(NAV_ENTER_MS, easing = easing)) { -it / 3 } +
                                    fadeIn(tween(NAV_ENTER_MS, easing = easing))
                            }
                        ) {
                            LibraryScreen(
                                viewModel = libraryViewModel,
                                onBookClick = { book ->
                                    navController.navigate("reader/${book.id}") {
                                        launchSingleTop = true
                                    }
                                }
                            )
                        }

                        composable(
                            route = ROUTE_READER,
                            arguments = listOf(
                                navArgument(ARG_BOOK_ID) { type = NavType.LongType }
                            ),
                            enterTransition = {
                                slideInHorizontally(tween(NAV_ENTER_MS, easing = easing)) { it } +
                                    fadeIn(tween(NAV_ENTER_MS, easing = easing))
                            },
                            exitTransition = {
                                slideOutHorizontally(tween(NAV_EXIT_MS, easing = easing)) { it } +
                                    fadeOut(tween(NAV_EXIT_MS, easing = easing))
                            },
                            popExitTransition = {
                                slideOutHorizontally(tween(NAV_EXIT_MS, easing = easing)) { it } +
                                    fadeOut(tween(NAV_EXIT_MS, easing = easing))
                            }
                        ) { backStackEntry ->
                            val bookId = backStackEntry.arguments?.getLong(ARG_BOOK_ID) ?: return@composable
                            ReaderScreen(
                                bookId = bookId,
                                viewModel = readerViewModel,
                                onNavigateBackToLibrary = {
                                    if (!navController.popBackStack()) {
                                        navController.navigate(ROUTE_LIBRARY) {
                                            popUpTo(navController.graph.id) { inclusive = true }
                                            launchSingleTop = true
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
