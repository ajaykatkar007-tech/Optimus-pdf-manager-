package com.example.data.repository

import android.app.Activity
import android.content.Context
import android.net.Uri
import com.example.data.local.AppPrefs
import com.example.data.local.FolioDatabase
import com.example.data.local.UserPreferences
import com.example.data.model.AnnotationEntity
import com.example.data.model.AnnotationType
import com.example.data.model.BookmarkEntity
import com.example.data.model.DocumentSource
import com.example.data.model.PageOperation
import com.example.data.model.PaperSize
import com.example.data.model.PaperStyle
import com.example.data.model.PdfDocumentEntity
import com.example.data.model.ReadingTheme
import com.example.data.model.ScanFilter
import com.example.data.model.SignatureEntity
import com.example.data.model.SortOption
import com.example.data.model.ThemeMode
import com.example.data.model.ViewLayout
import com.example.data.pdf.PdfEngine
import com.example.data.pdf.SamplePdfGenerator
import com.example.util.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class FolioRepository(
    private val context: Context,
    private val database: FolioDatabase,
    val preferences: UserPreferences,
    val pdfEngine: PdfEngine
) {
    private val documentDao = database.documentDao()
    private val bookmarkDao = database.bookmarkDao()
    private val annotationDao = database.annotationDao()
    private val signatureDao = database.signatureDao()

    val documents: Flow<List<PdfDocumentEntity>> = documentDao.observeAll()
    val signatures: Flow<List<SignatureEntity>> = signatureDao.observeAll()
    val appPrefs: Flow<AppPrefs> = preferences.prefs

    fun observeDocument(id: Long): Flow<PdfDocumentEntity?> = documentDao.observeById(id)
    fun observeBookmarks(documentId: Long): Flow<List<BookmarkEntity>> = bookmarkDao.observeForDocument(documentId)
    fun observeAnnotations(documentId: Long): Flow<List<AnnotationEntity>> = annotationDao.observeForDocument(documentId)

    suspend fun ensureStarterDocumentsSeeded() = withContext(Dispatchers.IO) {
        val prefs = preferences.prefs.first()
        if (!prefs.seededSamples && documentDao.count() == 0) {
            val now = System.currentTimeMillis()
            val seeded = SamplePdfGenerator.generateStarterPdfs(pdfEngine)
            seeded.forEachIndexed { idx, info ->
                documentDao.insert(
                    PdfDocumentEntity(
                        title = info.title,
                        filePath = info.file.absolutePath,
                        pageCount = info.pageCount,
                        fileSizeBytes = info.file.length(),
                        source = DocumentSource.SAMPLE.name,
                        folderName = info.folder,
                        isStarred = info.isStarred,
                        lastOpenedAt = now - idx * 3_600_000L,
                        createdAt = now - idx * 3_600_000L
                    )
                )
            }
            preferences.markSamplesSeeded()
        }
    }

    suspend fun importPdf(uri: Uri, preferredName: String? = null): PdfDocumentEntity {
        val (file, pageCount) = pdfEngine.importFromUri(uri, preferredName)
        val now = System.currentTimeMillis()
        val entity = PdfDocumentEntity(
            title = Formatters.ensurePdfDisplayTitle(file.nameWithoutExtension),
            filePath = file.absolutePath,
            pageCount = pageCount,
            fileSizeBytes = file.length(),
            source = DocumentSource.IMPORTED.name,
            lastOpenedAt = now,
            createdAt = now
        )
        val id = documentDao.insert(entity)
        return entity.copy(id = id)
    }

    suspend fun createNotePdf(
        title: String,
        body: String,
        paperSize: PaperSize,
        paperStyle: PaperStyle
    ): PdfDocumentEntity {
        val (file, pageCount) = pdfEngine.createNotePdf(title, body, paperSize, paperStyle)
        val now = System.currentTimeMillis()
        val entity = PdfDocumentEntity(
            title = file.nameWithoutExtension,
            filePath = file.absolutePath,
            pageCount = pageCount,
            fileSizeBytes = file.length(),
            source = DocumentSource.CREATED.name,
            folderName = "Created",
            lastOpenedAt = now,
            createdAt = now
        )
        return entity.copy(id = documentDao.insert(entity))
    }

    suspend fun createPdfFromImages(
        uris: List<Uri>,
        title: String,
        filter: ScanFilter,
        isScan: Boolean
    ): PdfDocumentEntity {
        val (file, pageCount) = pdfEngine.createPdfFromImages(uris, title, filter)
        val now = System.currentTimeMillis()
        val entity = PdfDocumentEntity(
            title = file.nameWithoutExtension,
            filePath = file.absolutePath,
            pageCount = pageCount,
            fileSizeBytes = file.length(),
            source = if (isScan) DocumentSource.SCANNED.name else DocumentSource.CREATED.name,
            folderName = if (isScan) "Scans" else "Created",
            lastOpenedAt = now,
            createdAt = now
        )
        return entity.copy(id = documentDao.insert(entity))
    }

    suspend fun mergeDocuments(docs: List<PdfDocumentEntity>, outputTitle: String): PdfDocumentEntity {
        val files = docs.map { File(it.filePath) }
        val (file, pageCount) = pdfEngine.mergePdfs(files, outputTitle)
        val now = System.currentTimeMillis()
        val entity = PdfDocumentEntity(
            title = file.nameWithoutExtension,
            filePath = file.absolutePath,
            pageCount = pageCount,
            fileSizeBytes = file.length(),
            source = DocumentSource.EXPORTED.name,
            folderName = "Combined",
            lastOpenedAt = now,
            createdAt = now
        )
        return entity.copy(id = documentDao.insert(entity))
    }

    suspend fun organizeDocument(
        source: PdfDocumentEntity,
        operations: List<PageOperation>,
        outputTitle: String
    ): PdfDocumentEntity {
        val (file, pageCount) = pdfEngine.organizePdf(File(source.filePath), operations, outputTitle)
        val now = System.currentTimeMillis()
        val entity = PdfDocumentEntity(
            title = file.nameWithoutExtension,
            filePath = file.absolutePath,
            pageCount = pageCount,
            fileSizeBytes = file.length(),
            source = DocumentSource.EXPORTED.name,
            folderName = "Organized",
            lastOpenedAt = now,
            createdAt = now
        )
        return entity.copy(id = documentDao.insert(entity))
    }

    suspend fun compressDocument(
        source: PdfDocumentEntity,
        jpegQuality: Int,
        scaleFactor: Float,
        outputTitle: String
    ): PdfDocumentEntity {
        val (file, pageCount) = pdfEngine.compressPdf(File(source.filePath), jpegQuality, scaleFactor, outputTitle)
        val now = System.currentTimeMillis()
        val entity = PdfDocumentEntity(
            title = file.nameWithoutExtension,
            filePath = file.absolutePath,
            pageCount = pageCount,
            fileSizeBytes = file.length(),
            source = DocumentSource.EXPORTED.name,
            folderName = "Compressed",
            lastOpenedAt = now,
            createdAt = now
        )
        return entity.copy(id = documentDao.insert(entity))
    }

    suspend fun replaceTextInDocument(
        source: PdfDocumentEntity,
        find: String,
        replace: String,
        outputTitle: String
    ): PdfDocumentEntity {
        val (file, pageCount) = pdfEngine.replaceText(File(source.filePath), find, replace, outputTitle)
        val now = System.currentTimeMillis()
        val entity = PdfDocumentEntity(
            title = file.nameWithoutExtension,
            filePath = file.absolutePath,
            pageCount = pageCount,
            fileSizeBytes = file.length(),
            source = DocumentSource.EXPORTED.name,
            folderName = "Edited",
            lastOpenedAt = now,
            createdAt = now
        )
        return entity.copy(id = documentDao.insert(entity))
    }

    suspend fun exportAnnotatedDocument(source: PdfDocumentEntity): PdfDocumentEntity {
        val annotations = annotationDao.getForDocument(source.id)
        val allSigs = signatureDao.observeAll().first()
        val (file, pageCount) = pdfEngine.exportAnnotatedPdf(
            sourceFile = File(source.filePath),
            annotations = annotations,
            signatures = allSigs,
            outputTitle = "${source.title} (Annotated)"
        )
        val now = System.currentTimeMillis()
        val entity = PdfDocumentEntity(
            title = file.nameWithoutExtension,
            filePath = file.absolutePath,
            pageCount = pageCount,
            fileSizeBytes = file.length(),
            source = DocumentSource.EXPORTED.name,
            folderName = "Exported",
            isSigned = source.isSigned,
            lastOpenedAt = now,
            createdAt = now
        )
        return entity.copy(id = documentDao.insert(entity))
    }

    suspend fun duplicateDocument(source: PdfDocumentEntity): PdfDocumentEntity = withContext(Dispatchers.IO) {
        val srcFile = File(source.filePath)
        val target = pdfEngine.createTargetFile("${source.title} Copy")
        FileInputStream(srcFile).use { input ->
            FileOutputStream(target).use { output -> input.copyTo(output) }
        }
        val now = System.currentTimeMillis()
        val copy = source.copy(
            id = 0,
            title = target.nameWithoutExtension,
            filePath = target.absolutePath,
            fileSizeBytes = target.length(),
            lastOpenedAt = now,
            createdAt = now,
            annotationCount = 0,
            isSigned = false
        )
        copy.copy(id = documentDao.insert(copy))
    }

    suspend fun toggleStar(doc: PdfDocumentEntity) {
        documentDao.setStarred(doc.id, !doc.isStarred)
    }

    suspend fun renameDocument(doc: PdfDocumentEntity, newTitle: String) {
        val clean = Formatters.sanitizeFileName(newTitle)
        documentDao.rename(doc.id, clean)
    }

    suspend fun updateReadingProgress(docId: Long, pageIndex: Int) {
        documentDao.updateReadingProgress(docId, pageIndex, System.currentTimeMillis())
    }

    suspend fun deleteDocument(doc: PdfDocumentEntity) = withContext(Dispatchers.IO) {
        pdfEngine.clearCacheForFile(doc.filePath)
        File(doc.filePath).delete()
        documentDao.deleteById(doc.id)
    }

    suspend fun toggleBookmark(docId: Long, pageIndex: Int, label: String = "Page ${pageIndex + 1}"): Boolean {
        val existing = bookmarkDao.find(docId, pageIndex)
        return if (existing != null) {
            bookmarkDao.delete(docId, pageIndex)
            false
        } else {
            bookmarkDao.insert(BookmarkEntity(documentId = docId, pageIndex = pageIndex, label = label))
            true
        }
    }

    suspend fun addAnnotation(annotation: AnnotationEntity): Long {
        val id = annotationDao.insert(annotation)
        refreshAnnotationStats(annotation.documentId)
        return id
    }

    suspend fun updateAnnotation(annotation: AnnotationEntity) {
        annotationDao.update(annotation)
    }

    suspend fun deleteAnnotation(docId: Long, annotationId: Long) {
        annotationDao.deleteById(annotationId)
        refreshAnnotationStats(docId)
    }

    private suspend fun refreshAnnotationStats(docId: Long) {
        val list = annotationDao.getForDocument(docId)
        val hasSig = list.any { it.type == AnnotationType.SIGNATURE.name }
        documentDao.updateAnnotationStats(docId, list.size, hasSig)
    }

    suspend fun saveSignature(signature: SignatureEntity): Long = signatureDao.insert(signature)
    suspend fun deleteSignature(id: Long) = signatureDao.deleteById(id)

    suspend fun setThemeMode(mode: ThemeMode) = preferences.setThemeMode(mode)
    suspend fun setDefaultViewLayout(layout: ViewLayout) = preferences.setDefaultViewLayout(layout)
    suspend fun setDefaultReadingTheme(theme: ReadingTheme) = preferences.setDefaultReadingTheme(theme)
    suspend fun setKeepScreenOn(enabled: Boolean) = preferences.setKeepScreenOn(enabled)
    suspend fun setGridView(isGrid: Boolean) = preferences.setGridView(isGrid)
    suspend fun setSortOption(option: SortOption) = preferences.setSortOption(option)

    fun shareDocument(ctx: Context, doc: PdfDocumentEntity) {
        pdfEngine.sharePdf(ctx, File(doc.filePath), doc.title)
    }

    fun printDocument(activity: Activity, doc: PdfDocumentEntity) {
        pdfEngine.printPdf(activity, File(doc.filePath), doc.title)
    }

    suspend fun extractEditableTextBlocks(
        doc: PdfDocumentEntity,
        pageIndex: Int
    ): List<com.example.data.pdf.EditableTextBlock> {
        return com.example.data.pdf.PdfTextEditor.extractEditableBlocks(
            file = File(doc.filePath),
            pageIndex = pageIndex,
            pdfEngine = pdfEngine
        )
    }

    suspend fun saveEditedPdf(
        source: PdfDocumentEntity,
        editsByPage: Map<Int, List<com.example.data.pdf.EditableTextBlock>>,
        overwriteOriginal: Boolean,
        newCopyTitle: String = "${source.title} (Edited)"
    ): PdfDocumentEntity {
        val srcFile = File(source.filePath)
        // Overwriting the original cannot be undone, so keep a copy the user can
        // open again if an edit turns out wrong.
        val backupFile = if (overwriteOriginal && srcFile.exists()) {
            val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
            val backup = File(
                srcFile.parentFile,
                "${srcFile.nameWithoutExtension} (backup $stamp).pdf"
            )
            runCatching { srcFile.copyTo(backup, overwrite = false) }.getOrNull()
        } else {
            null
        }
        val targetFile = if (overwriteOriginal) srcFile else pdfEngine.createTargetFile(newCopyTitle)
        val (savedFile, pageCount) = com.example.data.pdf.PdfTextEditor.applyTextEdits(
            sourceFile = srcFile,
            editsByPage = editsByPage,
            targetFile = targetFile,
            overwriteSource = overwriteOriginal
        )
        pdfEngine.clearCacheForFile(savedFile.absolutePath)
        val now = System.currentTimeMillis()
        return if (overwriteOriginal) {
            val updated = source.copy(
                pageCount = pageCount,
                fileSizeBytes = savedFile.length(),
                lastOpenedAt = now
            )
            documentDao.update(updated)
            if (backupFile != null && backupFile.exists()) {
                val backup = PdfDocumentEntity(
                    title = backupFile.nameWithoutExtension,
                    filePath = backupFile.absolutePath,
                    pageCount = pageCount,
                    fileSizeBytes = backupFile.length(),
                    source = DocumentSource.EXPORTED.name,
                    folderName = "Backups",
                    lastOpenedAt = now,
                    createdAt = now
                )
                documentDao.insert(backup)
            }
            updated
        } else {
            val entity = PdfDocumentEntity(
                title = savedFile.nameWithoutExtension,
                filePath = savedFile.absolutePath,
                pageCount = pageCount,
                fileSizeBytes = savedFile.length(),
                source = DocumentSource.EXPORTED.name,
                folderName = "Edited",
                lastOpenedAt = now,
                createdAt = now
            )
            entity.copy(id = documentDao.insert(entity))
        }
    }

    suspend fun clearThumbCache() = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "thumbs")
        dir.listFiles()?.forEach { it.delete() }
    }
}
