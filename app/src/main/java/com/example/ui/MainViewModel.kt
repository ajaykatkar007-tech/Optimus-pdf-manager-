package com.example.ui

import android.app.Activity
import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppPrefs
import com.example.data.model.AnnotationEntity
import com.example.data.model.AnnotationType
import com.example.data.model.BookmarkEntity
import com.example.data.model.DocumentSource
import com.example.data.model.LibraryFilter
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
import com.example.data.repository.FolioRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AppTab(val label: String) {
    HOME("Home"),
    FILES("Files"),
    TOOLS("Tools"),
    MORE("More")
}

sealed class ActiveScreen {
    data object Main : ActiveScreen()
    data class Viewer(val documentId: Long) : ActiveScreen()
    data class Organize(val documentId: Long) : ActiveScreen()
    data class EditPdf(val documentId: Long) : ActiveScreen()
    data object Signatures : ActiveScreen()
}

data class UiBannerMessage(val text: String, val isError: Boolean = false)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(val repository: FolioRepository) : ViewModel() {

    private val _activeTab = MutableStateFlow(AppTab.HOME)
    val activeTab: StateFlow<AppTab> = _activeTab.asStateFlow()

    private val _activeScreen = MutableStateFlow<ActiveScreen>(ActiveScreen.Main)
    val activeScreen: StateFlow<ActiveScreen> = _activeScreen.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _libraryFilter = MutableStateFlow(LibraryFilter.ALL)
    val libraryFilter: StateFlow<LibraryFilter> = _libraryFilter.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _busyLabel = MutableStateFlow("Working…")
    val busyLabel: StateFlow<String> = _busyLabel.asStateFlow()

    private val _messages = MutableSharedFlow<UiBannerMessage>(extraBufferCapacity = 8)
    val messages: SharedFlow<UiBannerMessage> = _messages.asSharedFlow()

    private val _openDocumentId = MutableStateFlow<Long?>(null)

    val appPrefs: StateFlow<AppPrefs> = repository.appPrefs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppPrefs())

    val allDocuments: StateFlow<List<PdfDocumentEntity>> = repository.documents
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val signatures: StateFlow<List<SignatureEntity>> = repository.signatures
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val currentDocument: StateFlow<PdfDocumentEntity?> = _openDocumentId
        .flatMapLatest { id -> if (id == null) flowOf(null) else repository.observeDocument(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val currentBookmarks: StateFlow<List<BookmarkEntity>> = _openDocumentId
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else repository.observeBookmarks(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val currentAnnotations: StateFlow<List<AnnotationEntity>> = _openDocumentId
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else repository.observeAnnotations(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredDocuments: StateFlow<List<PdfDocumentEntity>> = combine(
        allDocuments,
        searchQuery,
        libraryFilter,
        appPrefs
    ) { docs, query, filter, prefs ->
        val q = query.trim().lowercase()
        val afterFilter = docs.filter { doc ->
            when (filter) {
                LibraryFilter.ALL -> true
                LibraryFilter.STARRED -> doc.isStarred
                LibraryFilter.ANNOTATED -> doc.annotationCount > 0
                LibraryFilter.SIGNED -> doc.isSigned
                LibraryFilter.SCANNED -> doc.source == DocumentSource.SCANNED.name
                LibraryFilter.CREATED -> doc.source == DocumentSource.CREATED.name
            }
        }
        val afterSearch = if (q.isEmpty()) afterFilter else {
            afterFilter.filter {
                it.title.lowercase().contains(q) || it.folderName.lowercase().contains(q)
            }
        }
        when (prefs.sortOption) {
            SortOption.RECENT -> afterSearch.sortedByDescending { it.lastOpenedAt }
            SortOption.MODIFIED -> afterSearch.sortedByDescending { it.createdAt }
            SortOption.NAME_ASC -> afterSearch.sortedBy { it.title.lowercase() }
            SortOption.SIZE_DESC -> afterSearch.sortedByDescending { it.fileSizeBytes }
            SortOption.PAGES_DESC -> afterSearch.sortedByDescending { it.pageCount }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            runCatching { repository.ensureStarterDocumentsSeeded() }
        }
    }

    fun selectTab(tab: AppTab) {
        _activeTab.value = tab
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectLibraryFilter(filter: LibraryFilter) {
        _libraryFilter.value = filter
    }

    fun replaceTextInDocument(
        doc: PdfDocumentEntity,
        find: String,
        replace: String,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            val result = runCatching {
                repository.replaceTextInDocument(doc, find, replace, "${doc.title} (edited)")
            }
            result.onSuccess { openDocument(it.id) }
            result.onFailure { onError(it.message ?: "Could not edit this PDF.") }
        }
    }

    fun openDocument(docId: Long) {
        _openDocumentId.value = docId
        _activeScreen.value = ActiveScreen.Viewer(docId)
    }

    fun openOrganizeScreen(docId: Long) {
        _openDocumentId.value = docId
        _activeScreen.value = ActiveScreen.Organize(docId)
    }

    fun openEditPdfScreen(docId: Long) {
        _openDocumentId.value = docId
        _activeScreen.value = ActiveScreen.EditPdf(docId)
    }

    fun openSignaturesScreen() {
        _activeScreen.value = ActiveScreen.Signatures
    }

    fun navigateBackToMain() {
        val prev = _activeScreen.value
        _activeScreen.value = ActiveScreen.Main
        if (prev !is ActiveScreen.Viewer) {
            _openDocumentId.value = null
        }
    }

    fun backFromOrganizeToViewerOrMain(docId: Long, cameFromViewer: Boolean) {
        if (cameFromViewer) {
            _activeScreen.value = ActiveScreen.Viewer(docId)
        } else {
            _activeScreen.value = ActiveScreen.Main
            _openDocumentId.value = null
        }
    }

    fun backFromEditPdfToViewerOrMain(docId: Long, cameFromViewer: Boolean) {
        if (cameFromViewer) {
            _activeScreen.value = ActiveScreen.Viewer(docId)
        } else {
            _activeScreen.value = ActiveScreen.Main
            _openDocumentId.value = null
        }
    }

    fun savePdfTextEdits(
        source: PdfDocumentEntity,
        editsByPage: Map<Int, List<com.example.data.pdf.EditableTextBlock>>,
        overwriteOriginal: Boolean,
        newCopyTitle: String
    ) {
        runTask(if (overwriteOriginal) "Saving PDF edits…" else "Saving edited copy…") {
            val result = repository.saveEditedPdf(source, editsByPage, overwriteOriginal, newCopyTitle)
            emitInfo(
                if (overwriteOriginal) "Saved changes to \"${result.title}\""
                else "Created \"${result.title}\""
            )
            openDocument(result.id)
        }
    }

    fun importPdfFromUri(uri: Uri, openAfter: Boolean = true) {
        runTask("Opening PDF…") {
            val doc = repository.importPdf(uri)
            emitInfo("Added \"${doc.title}\"")
            if (openAfter) openDocument(doc.id)
        }
    }

    fun createNotePdf(title: String, body: String, paperSize: PaperSize, paperStyle: PaperStyle) {
        runTask("Creating PDF…") {
            val doc = repository.createNotePdf(title, body, paperSize, paperStyle)
            emitInfo("Created \"${doc.title}\"")
            openDocument(doc.id)
        }
    }

    fun createPdfFromImages(uris: List<Uri>, title: String, filter: ScanFilter, isScan: Boolean) {
        if (uris.isEmpty()) return
        runTask(if (isScan) "Processing scan…" else "Building PDF…") {
            val doc = repository.createPdfFromImages(uris, title, filter, isScan)
            emitInfo("Saved \"${doc.title}\" (${doc.pageCount} ${if (doc.pageCount == 1) "page" else "pages"})")
            openDocument(doc.id)
        }
    }

    fun mergeDocuments(docs: List<PdfDocumentEntity>, outputTitle: String) {
        if (docs.size < 2) {
            emitError("Select at least 2 documents to combine.")
            return
        }
        runTask("Combining PDFs…") {
            val merged = repository.mergeDocuments(docs, outputTitle)
            emitInfo("Combined into \"${merged.title}\" (${merged.pageCount} pages)")
            openDocument(merged.id)
        }
    }

    fun organizeDocument(source: PdfDocumentEntity, operations: List<PageOperation>, outputTitle: String) {
        if (operations.isEmpty()) {
            emitError("Keep at least one page.")
            return
        }
        runTask("Saving organized PDF…") {
            val organized = repository.organizeDocument(source, operations, outputTitle)
            emitInfo("Saved \"${organized.title}\" (${organized.pageCount} pages)")
            openDocument(organized.id)
        }
    }

    fun compressDocument(source: PdfDocumentEntity, quality: Int, scaleFactor: Float, outputTitle: String) {
        runTask("Compressing PDF…") {
            val before = source.fileSizeBytes
            val compressed = repository.compressDocument(source, quality, scaleFactor, outputTitle)
            val savedPct = if (before > 0) {
                (((before - compressed.fileSizeBytes).toDouble() / before) * 100).toInt().coerceAtLeast(0)
            } else 0
            emitInfo("Saved \"${compressed.title}\"${if (savedPct > 0) " • $savedPct% smaller" else ""}")
            openDocument(compressed.id)
        }
    }

    fun exportAnnotatedDocument(source: PdfDocumentEntity, shareAfter: Boolean = false, context: Context? = null) {
        runTask("Exporting PDF with edits…") {
            val exported = repository.exportAnnotatedDocument(source)
            emitInfo("Exported \"${exported.title}\"")
            if (shareAfter && context != null) {
                repository.shareDocument(context, exported)
            }
        }
    }

    fun duplicateDocument(doc: PdfDocumentEntity) {
        runTask("Duplicating…") {
            val copy = repository.duplicateDocument(doc)
            emitInfo("Created \"${copy.title}\"")
        }
    }

    fun toggleStar(doc: PdfDocumentEntity) {
        viewModelScope.launch { repository.toggleStar(doc) }
    }

    fun renameDocument(doc: PdfDocumentEntity, newTitle: String) {
        if (newTitle.isBlank()) return
        viewModelScope.launch {
            repository.renameDocument(doc, newTitle)
            emitInfo("Renamed document")
        }
    }

    fun deleteDocument(doc: PdfDocumentEntity) {
        viewModelScope.launch {
            repository.deleteDocument(doc)
            if (_openDocumentId.value == doc.id) {
                _activeScreen.value = ActiveScreen.Main
                _openDocumentId.value = null
            }
            emitInfo("Deleted \"${doc.title}\"")
        }
    }

    fun updateReadingProgress(docId: Long, pageIndex: Int) {
        viewModelScope.launch { repository.updateReadingProgress(docId, pageIndex) }
    }

    fun toggleBookmark(docId: Long, pageIndex: Int) {
        viewModelScope.launch {
            val added = repository.toggleBookmark(docId, pageIndex)
            emitInfo(if (added) "Bookmarked page ${pageIndex + 1}" else "Bookmark removed")
        }
    }

    fun addAnnotation(
        docId: Long,
        pageIndex: Int,
        type: AnnotationType,
        colorArgb: Long,
        strokeWidth: Float = 0.004f,
        alpha: Float = 1f,
        pointsJson: String = "[]",
        x: Float = 0f,
        y: Float = 0f,
        width: Float = 0f,
        height: Float = 0f,
        textContent: String = "",
        onCreated: (Long) -> Unit = {}
    ) {
        viewModelScope.launch {
            val id = repository.addAnnotation(
                AnnotationEntity(
                    documentId = docId,
                    pageIndex = pageIndex,
                    type = type.name,
                    colorArgb = colorArgb,
                    strokeWidth = strokeWidth,
                    alpha = alpha,
                    pointsJson = pointsJson,
                    x = x,
                    y = y,
                    width = width,
                    height = height,
                    textContent = textContent
                )
            )
            onCreated(id)
        }
    }

    fun updateAnnotation(annotation: AnnotationEntity) {
        viewModelScope.launch { repository.updateAnnotation(annotation) }
    }

    fun deleteAnnotation(docId: Long, annotationId: Long) {
        viewModelScope.launch { repository.deleteAnnotation(docId, annotationId) }
    }

    fun restoreAnnotation(annotation: AnnotationEntity) {
        viewModelScope.launch { repository.addAnnotation(annotation.copy(id = 0)) }
    }

    fun saveSignature(label: String, isTyped: Boolean, typedText: String, colorArgb: Long, strokesJson: String, onSaved: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val id = repository.saveSignature(
                SignatureEntity(
                    label = label.ifBlank { "Signature" },
                    isTyped = isTyped,
                    typedText = typedText,
                    colorArgb = colorArgb,
                    strokesJson = strokesJson
                )
            )
            emitInfo("Signature saved")
            onSaved(id)
        }
    }

    fun deleteSignature(id: Long) {
        viewModelScope.launch {
            repository.deleteSignature(id)
            emitInfo("Signature deleted")
        }
    }

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { repository.setThemeMode(mode) }
    fun setDefaultViewLayout(layout: ViewLayout) = viewModelScope.launch { repository.setDefaultViewLayout(layout) }
    fun setDefaultReadingTheme(theme: ReadingTheme) = viewModelScope.launch { repository.setDefaultReadingTheme(theme) }
    fun setKeepScreenOn(enabled: Boolean) = viewModelScope.launch { repository.setKeepScreenOn(enabled) }
    fun setGridView(isGrid: Boolean) = viewModelScope.launch { repository.setGridView(isGrid) }
    fun setSortOption(option: SortOption) = viewModelScope.launch { repository.setSortOption(option) }

    fun shareDocument(ctx: Context, doc: PdfDocumentEntity) {
        runCatching { repository.shareDocument(ctx, doc) }
            .onFailure { emitError("Could not share document: ${it.message}") }
    }

    fun printDocument(activity: Activity, doc: PdfDocumentEntity) {
        runCatching { repository.printDocument(activity, doc) }
            .onFailure { emitError("Could not start print job: ${it.message}") }
    }

    fun clearThumbnailCache() {
        runTask("Clearing cache…") {
            repository.clearThumbCache()
            emitInfo("Thumbnail cache cleared")
        }
    }

    fun emitInfo(text: String) {
        _messages.tryEmit(UiBannerMessage(text, isError = false))
    }

    fun emitError(text: String) {
        _messages.tryEmit(UiBannerMessage(text, isError = true))
    }

    private fun runTask(label: String, block: suspend () -> Unit) {
        viewModelScope.launch {
            _busyLabel.value = label
            _isBusy.value = true
            try {
                block()
            } catch (e: Throwable) {
                emitError(e.message ?: "Operation failed")
            } finally {
                _isBusy.value = false
            }
        }
    }

    class Factory(private val repository: FolioRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(repository) as T
        }
    }
}
