package com.kir3e.pdfreader.data.local.storage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import androidx.core.graphics.createBitmap
import com.kir3e.pdfreader.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID

data class ImportedPdfFiles(
    val title: String,
    val filePath: String,
    val thumbnailPath: String?,
    val totalPages: Int
)

class PdfFileStorage(private val context: Context) {

    private val appContext = context.applicationContext
    private val pdfsDir: File by lazy {
        File(appContext.filesDir, PDFS_DIR).apply { mkdirs() }
    }
    private val thumbnailsDir: File by lazy {
        File(appContext.filesDir, THUMBNAILS_DIR).apply { mkdirs() }
    }

    suspend fun importFromUri(uri: Uri): ImportedPdfFiles = withContext(Dispatchers.IO) {
        val uniqueName = UUID.randomUUID().toString()
        val destPdfFile = File(pdfsDir, "$uniqueName.pdf")
        val destThumbFile = File(thumbnailsDir, "$uniqueName.jpg")

        try {
            copyUriToFile(uri, destPdfFile)
            val (pageCount, thumbnailPath) = extractMetadataAndThumbnail(destPdfFile, destThumbFile)
            val displayTitle = resolveDisplayTitle(uri)

            ImportedPdfFiles(
                title = displayTitle,
                filePath = destPdfFile.absolutePath,
                thumbnailPath = thumbnailPath,
                totalPages = pageCount
            )
        } catch (t: Throwable) {
            destPdfFile.delete()
            destThumbFile.delete()
            throw t
        }
    }

    suspend fun deleteBookFiles(filePath: String, thumbnailPath: String?) = withContext(Dispatchers.IO) {
        File(filePath).takeIf { it.exists() }?.delete()
        if (!thumbnailPath.isNullOrBlank()) {
            File(thumbnailPath).takeIf { it.exists() }?.delete()
        }
    }

    private fun copyUriToFile(uri: Uri, destination: File) {
        val inputStream = appContext.contentResolver.openInputStream(uri)
            ?: throw IOException("Unable to open input stream for URI: $uri")

        inputStream.use { input ->
            FileOutputStream(destination).use { output ->
                input.copyTo(output, BUFFER_SIZE)
                output.fd.sync()
            }
        }
    }

    private fun extractMetadataAndThumbnail(
        pdfFile: File,
        thumbnailFile: File
    ): Pair<Int, String?> {
        ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                val pageCount = renderer.pageCount
                if (pageCount <= 0) {
                    throw IOException("PDF document contains no pages")
                }

                val savedThumbPath = renderThumbnail(renderer, thumbnailFile)
                return pageCount to savedThumbPath
            }
        }
    }

    private fun renderThumbnail(renderer: PdfRenderer, thumbnailFile: File): String? {
        return runCatching {
            renderer.openPage(0).use { page ->
                val pageWidth = page.width.coerceAtLeast(1)
                val pageHeight = page.height.coerceAtLeast(1)
                val targetWidth = THUMBNAIL_WIDTH_PX
                val targetHeight = ((pageHeight.toFloat() / pageWidth.toFloat()) * targetWidth)
                    .toInt()
                    .coerceIn(1, MAX_THUMBNAIL_HEIGHT_PX)

                val bitmap = createBitmap(targetWidth, targetHeight)
                try {
                    // Fill white background so transparent PDFs remain readable
                    bitmap.eraseColor(Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                    FileOutputStream(thumbnailFile).use { out ->
                        bitmap.compress(Bitmap.CompressFormat.JPEG, THUMBNAIL_JPEG_QUALITY, out)
                    }
                    thumbnailFile.absolutePath
                } finally {
                    bitmap.recycle()
                }
            }
        }.getOrNull()
    }

    private fun resolveDisplayTitle(uri: Uri): String {
        val rawName = queryDisplayName(uri)
            ?: uri.lastPathSegment?.substringAfterLast('/')
        val cleanTitle = rawName
            ?.trim()
            ?.removeSuffixIgnoreCase(".pdf")
            ?.trim()
        return cleanTitle?.takeIf { it.isNotEmpty() }
            ?: appContext.getString(R.string.default_book_title)
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            appContext.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    private fun String.removeSuffixIgnoreCase(suffix: String): String {
        return if (endsWith(suffix, ignoreCase = true)) {
            substring(0, length - suffix.length)
        } else {
            this
        }
    }

    private companion object {
        const val PDFS_DIR = "pdfs"
        const val THUMBNAILS_DIR = "thumbnails"
        const val BUFFER_SIZE = 16 * 1024
        const val THUMBNAIL_WIDTH_PX = 320
        const val MAX_THUMBNAIL_HEIGHT_PX = 640
        const val THUMBNAIL_JPEG_QUALITY = 85
    }
}
