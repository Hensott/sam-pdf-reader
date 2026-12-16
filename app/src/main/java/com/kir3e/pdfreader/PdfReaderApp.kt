package com.kir3e.pdfreader

import android.app.Application
import android.content.Context
import com.kir3e.pdfreader.data.local.db.PdfDatabase
import com.kir3e.pdfreader.data.local.preferences.ReaderPreferences
import com.kir3e.pdfreader.data.local.storage.PdfFileStorage
import com.kir3e.pdfreader.data.pdf.PdfRendererManager
import com.kir3e.pdfreader.data.repository.PdfRepositoryImpl
import com.kir3e.pdfreader.domain.repository.PdfRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val applicationScope: CoroutineScope by lazy {
        CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }

    private val database: PdfDatabase by lazy {
        PdfDatabase.getInstance(appContext)
    }

    private val readerPreferences: ReaderPreferences by lazy {
        ReaderPreferences(appContext)
    }

    private val pdfFileStorage: PdfFileStorage by lazy {
        PdfFileStorage(appContext)
    }

    val pdfRendererManager: PdfRendererManager by lazy {
        PdfRendererManager()
    }

    val pdfRepository: PdfRepository by lazy {
        PdfRepositoryImpl(
            pdfBookDao = database.pdfBookDao(),
            folderDao = database.folderDao(),
            fileStorage = pdfFileStorage,
            readerPreferences = readerPreferences,
            pdfRendererManager = pdfRendererManager
        )
    }
}

class PdfReaderApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
