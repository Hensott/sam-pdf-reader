package com.kir3e.pdfreader.ui.reader.components

import android.graphics.Bitmap
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp

@Composable
fun PdfPageSurface(
    bookId: Long,
    pageIndex: Int,
    renderWidthPx: Int,
    getCachedPage: (pageIndex: Int, targetWidthPx: Int) -> Bitmap?,
    getPageAspectRatio: suspend (pageIndex: Int) -> Float,
    renderPage: suspend (pageIndex: Int, targetWidthPx: Int) -> Bitmap?,
    modifier: Modifier = Modifier
) {
    val initialCached = remember(bookId, pageIndex) {
        getCachedPage(pageIndex, renderWidthPx)
    }
    var aspectRatio by remember(bookId, pageIndex) { mutableFloatStateOf(0.707f) }
    var bitmap by remember(bookId, pageIndex) { mutableStateOf(initialCached) }
    val shouldAnimateFadeIn = remember(bookId, pageIndex) { initialCached == null }

    LaunchedEffect(bookId, pageIndex) {
        aspectRatio = getPageAspectRatio(pageIndex)
    }

    // Keep displaying existing bitmap while higher-resolution zoom tier renders to avoid flicker.
    LaunchedEffect(bookId, pageIndex, renderWidthPx) {
        val cached = getCachedPage(pageIndex, renderWidthPx)
        if (cached != null) {
            bitmap = cached
        } else {
            val rendered = renderPage(pageIndex, renderWidthPx)
            if (rendered != null) {
                bitmap = rendered
            }
        }
    }

    val imageAlpha by animateFloatAsState(
        targetValue = if (bitmap != null) 1f else 0f,
        animationSpec = tween(durationMillis = if (shouldAnimateFadeIn) 220 else 0),
        label = "page_fade_in"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(aspectRatio)
            .background(Color.White),
        contentAlignment = Alignment.Center
    ) {
        val rendered = bitmap
        if (rendered != null) {
            Image(
                bitmap = rendered.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = imageAlpha }
            )
        } else {
            CircularProgressIndicator(
                modifier = Modifier.size(28.dp),
                strokeWidth = 2.5.dp,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}
