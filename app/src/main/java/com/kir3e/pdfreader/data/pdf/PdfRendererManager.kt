package com.kir3e.pdfreader.data.pdf

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import androidx.core.graphics.createBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

data class PageCacheKey(
    val bookId: Long,
    val pageIndex: Int,
    val targetWidthPx: Int
)

/**
 * Manages Android [PdfRenderer] lifecycle with strict single-threaded mutex locking
 * and memory-bounded [LruCache] for rendered page bitmaps.
 */
class PdfRendererManager {

    private val renderMutex = Mutex()

    private var activeBookId: Long? = null
    private var activeFilePath: String? = null
    private var fileDescriptor: ParcelFileDescriptor? = null
    private var pdfRenderer: PdfRenderer? = null

    private val aspectRatioCache = HashMap<Pair<Long, Int>, Float>()

    private val pageCache: LruCache<PageCacheKey, Bitmap> = createBitmapCache()

    fun getCachedPage(bookId: Long, pageIndex: Int, targetWidthPx: Int): Bitmap? {
        val safeWidth = clampRenderWidth(targetWidthPx)
        return pageCache.get(PageCacheKey(bookId, pageIndex, safeWidth))
    }

    suspend fun openDocument(bookId: Long, filePath: String): Int = withContext(Dispatchers.IO) {
        renderMutex.withLock {
            val renderer = ensureRendererOpenLocked(bookId, filePath)
            renderer.pageCount
        }
    }

    suspend fun getPageAspectRatio(
        bookId: Long,
        filePath: String,
        pageIndex: Int
    ): Float = withContext(Dispatchers.IO) {
        val cacheKey = bookId to pageIndex
        renderMutex.withLock {
            currentCoroutineContext().ensureActive()
            aspectRatioCache[cacheKey]?.let { return@withLock it }

            val renderer = ensureRendererOpenLocked(bookId, filePath)
            if (pageIndex !in 0 until renderer.pageCount) {
                return@withLock DEFAULT_ASPECT_RATIO
            }

            renderer.openPage(pageIndex).use { page ->
                val width = page.width.coerceAtLeast(1)
                val height = page.height.coerceAtLeast(1)
                val ratio = (width.toFloat() / height.toFloat()).coerceIn(0.25f, 4f)
                aspectRatioCache[cacheKey] = ratio
                ratio
            }
        }
    }

    suspend fun renderPage(
        bookId: Long,
        filePath: String,
        pageIndex: Int,
        targetWidthPx: Int
    ): Bitmap? = withContext(Dispatchers.IO) {
        val safeWidth = clampRenderWidth(targetWidthPx)
        val cacheKey = PageCacheKey(bookId, pageIndex, safeWidth)

        pageCache.get(cacheKey)?.let { return@withContext it }

        renderMutex.withLock {
            currentCoroutineContext().ensureActive()
            pageCache.get(cacheKey)?.let { return@withLock it }

            val renderer = ensureRendererOpenLocked(bookId, filePath)
            if (pageIndex !in 0 until renderer.pageCount) {
                return@withLock null
            }

            renderer.openPage(pageIndex).use { page ->
                currentCoroutineContext().ensureActive()

                val pageWidth = page.width.coerceAtLeast(1)
                val pageHeight = page.height.coerceAtLeast(1)
                val ratio = (pageWidth.toFloat() / pageHeight.toFloat()).coerceIn(0.25f, 4f)
                aspectRatioCache[bookId to pageIndex] = ratio

                val (renderWidth, renderHeight) = computeBoundedDimensions(
                    pageWidth = pageWidth,
                    pageHeight = pageHeight,
                    requestedWidth = safeWidth
                )

                val bitmap = createBitmap(renderWidth, renderHeight)
                // Always paint white paper background so transparent PDFs stay readable in dark theme.
                bitmap.eraseColor(Color.WHITE)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                pageCache.put(cacheKey, bitmap)
                bitmap
            }
        }
    }

    suspend fun closeDocumentIfBook(bookId: Long) = withContext(Dispatchers.IO) {
        renderMutex.withLock {
            if (activeBookId == bookId) {
                closeDocumentLocked()
            }
        }
    }

    suspend fun closeDocument() = withContext(Dispatchers.IO) {
        renderMutex.withLock {
            closeDocumentLocked()
        }
    }

    suspend fun evictBook(bookId: Long) = withContext(Dispatchers.IO) {
        renderMutex.withLock {
            if (activeBookId == bookId) {
                closeDocumentLocked()
            }
            aspectRatioCache.keys.removeAll { it.first == bookId }
            val keysToRemove = pageCache.snapshot().keys.filter { it.bookId == bookId }
            keysToRemove.forEach { pageCache.remove(it) }
        }
    }

    fun clearCache() {
        pageCache.evictAll()
    }

    private fun ensureRendererOpenLocked(bookId: Long, filePath: String): PdfRenderer {
        val existingRenderer = pdfRenderer
        if (existingRenderer != null && activeBookId == bookId && activeFilePath == filePath) {
            return existingRenderer
        }

        closeDocumentLocked()

        val file = File(filePath)
        if (!file.exists()) {
            throw IOException("PDF file does not exist: $filePath")
        }

        val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        return try {
            val renderer = PdfRenderer(pfd)
            fileDescriptor = pfd
            pdfRenderer = renderer
            activeBookId = bookId
            activeFilePath = filePath
            renderer
        } catch (t: Throwable) {
            runCatching { pfd.close() }
            throw t
        }
    }

    private fun closeDocumentLocked() {
        runCatching { pdfRenderer?.close() }
        runCatching { fileDescriptor?.close() }
        pdfRenderer = null
        fileDescriptor = null
        activeBookId = null
        activeFilePath = null
    }

    private fun clampRenderWidth(widthPx: Int): Int =
        widthPx.coerceIn(MIN_RENDER_WIDTH_PX, MAX_RENDER_WIDTH_PX)

    private fun computeBoundedDimensions(
        pageWidth: Int,
        pageHeight: Int,
        requestedWidth: Int
    ): Pair<Int, Int> {
        val aspect = pageHeight.toDouble() / pageWidth.toDouble()
        var width = requestedWidth
        var height = (width * aspect).toInt().coerceAtLeast(1)

        val totalPixels = width.toLong() * height.toLong()
        if (totalPixels > MAX_BITMAP_PIXELS) {
            val scale = kotlin.math.sqrt(MAX_BITMAP_PIXELS.toDouble() / totalPixels.toDouble())
            width = (width * scale).toInt().coerceAtLeast(1)
            height = (height * scale).toInt().coerceAtLeast(1)
        }
        return width to height
    }

    private fun createBitmapCache(): LruCache<PageCacheKey, Bitmap> {
        val maxMemoryKb = (Runtime.getRuntime().maxMemory() / 1024L).toInt()
        val cacheSizeKb = (maxMemoryKb / 8).coerceIn(MIN_CACHE_SIZE_KB, MAX_CACHE_SIZE_KB)
        return object : LruCache<PageCacheKey, Bitmap>(cacheSizeKb) {
            override fun sizeOf(key: PageCacheKey, value: Bitmap): Int =
                (value.allocationByteCount / 1024).coerceAtLeast(1)
        }
    }

    private companion object {
        const val MIN_RENDER_WIDTH_PX = 160
        const val MAX_RENDER_WIDTH_PX = 2400
        const val MAX_BITMAP_PIXELS = 4_500_000L
        const val MIN_CACHE_SIZE_KB = 8 * 1024
        const val MAX_CACHE_SIZE_KB = 64 * 1024
        const val DEFAULT_ASPECT_RATIO = 0.707f
    }
}
