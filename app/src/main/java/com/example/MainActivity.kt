package com.example

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.PdfDocumentEntity
import com.example.data.model.ThemeMode
import com.example.ui.ActiveScreen
import com.example.ui.AppTab
import com.example.ui.MainViewModel
import com.example.ui.components.BusyOverlay
import com.example.ui.components.DeleteDocumentDialog
import com.example.ui.components.DocumentActionsSheet
import com.example.ui.components.DocumentInfoDialog
import com.example.ui.components.RenameDocumentDialog
import com.example.ui.screens.FilesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MoreScreen
import com.example.ui.screens.ToolsScreen
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.EditorialBlue
import com.example.ui.theme.FolioPdfTheme
import com.example.ui.theme.ToolAmber
import com.example.ui.theme.ToolEmerald
import com.example.ui.tools.CompressPdfDialog
import com.example.ui.tools.CreateNotePdfDialog
import com.example.ui.tools.CreateSignatureDialog
import com.example.ui.tools.EditPdfScreen
import com.example.ui.tools.ImagesToPdfDialog
import com.example.ui.tools.MergePdfsDialog
import com.example.ui.tools.OrganizePagesScreen
import com.example.ui.tools.PickDocumentDialog
import com.example.ui.tools.ReplaceTextDialog
import com.example.ui.tools.SignaturesScreen
import com.example.ui.viewer.PdfViewerScreen
import java.io.File

class MainActivity : ComponentActivity() {

    private lateinit var viewModel: MainViewModel
    private var pendingCameraUri: Uri? = null
    private var pendingImagesCallback: ((List<Uri>) -> Unit)? = null

    private val openPdfLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.importPdfFromUri(uri, openAfter = true)
        }
    }

    private val pickImagesLauncher = registerForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(20)
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            pendingImagesCallback?.invoke(uris)
        }
        pendingImagesCallback = null
    }

    private val takePictureLauncher = registerForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success: Boolean ->
        val uri = pendingCameraUri
        pendingCameraUri = null
        if (success && uri != null) {
            pendingImagesCallback?.invoke(listOf(uri))
        }
        pendingImagesCallback = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as FolioApp
        viewModel = ViewModelProvider(this, MainViewModel.Factory(app.repository))[MainViewModel::class.java]

        handleIncomingIntent(intent)

        setContent {
            val prefs by viewModel.appPrefs.collectAsStateWithLifecycle()
            val darkTheme = when (prefs.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            FolioPdfTheme(darkTheme = darkTheme) {
                FolioPdfAppRoot(
                    viewModel = viewModel,
                    onPickPdf = {
                        runCatching { openPdfLauncher.launch(arrayOf("application/pdf")) }
                            .onFailure { viewModel.emitError("No file picker available.") }
                    },
                    onPickImages = { onPicked ->
                        pendingImagesCallback = onPicked
                        runCatching {
                            pickImagesLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }.onFailure {
                            pendingImagesCallback = null
                            viewModel.emitError("Photo picker unavailable.")
                        }
                    },
                    onLaunchScanCamera = { onCaptured ->
                        pendingImagesCallback = onCaptured
                        runCatching {
                            val dir = File(cacheDir, "scans").apply { mkdirs() }
                            val photo = File(dir, "scan_${System.currentTimeMillis()}.jpg")
                            val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", photo)
                            pendingCameraUri = uri
                            takePictureLauncher.launch(uri)
                        }.onFailure {
                            // Gracefully fall back to Photo Picker if camera app is absent
                            runCatching {
                                pickImagesLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }.onFailure {
                                pendingImagesCallback = null
                                viewModel.emitError("No camera or gallery app found.")
                            }
                        }
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            val uri = intent.data
            if (uri != null) {
                viewModel.importPdfFromUri(uri, openAfter = true)
            }
        }
    }
}

private enum class PendingDocAction(val dialogTitle: String) {
    EDIT_PDF("Select PDF to Edit Text"),
    FILL_SIGN("Select PDF to Fill & Sign"),
    ANNOTATE("Select PDF to Annotate"),
    ORGANIZE("Select PDF to Organize"),
    ROTATE("Select PDF to Rotate"),
    COMPRESS("Select PDF to Compress"),
    EDIT_TEXT("Select PDF to edit text"),
    PRINT("Select PDF to Print")
}

@Composable
private fun FolioPdfAppRoot(
    viewModel: MainViewModel,
    onPickPdf: () -> Unit,
    onPickImages: ((List<Uri>) -> Unit) -> Unit,
    onLaunchScanCamera: ((List<Uri>) -> Unit) -> Unit
) {
    val context = LocalContext.current
    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val activeScreen by viewModel.activeScreen.collectAsStateWithLifecycle()
    val allDocs by viewModel.allDocuments.collectAsStateWithLifecycle()
    val filteredDocs by viewModel.filteredDocuments.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val libraryFilter by viewModel.libraryFilter.collectAsStateWithLifecycle()
    val prefs by viewModel.appPrefs.collectAsStateWithLifecycle()
    val signatures by viewModel.signatures.collectAsStateWithLifecycle()
    val currentDoc by viewModel.currentDocument.collectAsStateWithLifecycle()
    val currentBookmarks by viewModel.currentBookmarks.collectAsStateWithLifecycle()
    val currentAnnotations by viewModel.currentAnnotations.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val busyLabel by viewModel.busyLabel.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg.text)
        }
    }

    // Modal & tool state
    var fabExpanded by remember { mutableStateOf(false) }
    var sheetDoc by remember { mutableStateOf<PdfDocumentEntity?>(null) }
    var renameDoc by remember { mutableStateOf<PdfDocumentEntity?>(null) }
    var deleteDoc by remember { mutableStateOf<PdfDocumentEntity?>(null) }
    var infoDoc by remember { mutableStateOf<PdfDocumentEntity?>(null) }
    var compressDoc by remember { mutableStateOf<PdfDocumentEntity?>(null) }
    var textEditDoc by remember { mutableStateOf<PdfDocumentEntity?>(null) }

    var showCreateNoteDialog by remember { mutableStateOf(false) }
    var showMergeDialog by remember { mutableStateOf(false) }
    var showCreateSignatureDialog by remember { mutableStateOf(false) }
    var pendingImageUris by remember { mutableStateOf<Pair<List<Uri>, Boolean>?>(null) } // uris to isScan
    var pendingDocAction by remember { mutableStateOf<PendingDocAction?>(null) }

    var viewerStartEdit by remember { mutableStateOf(false) }
    var viewerStartSign by remember { mutableStateOf(false) }
    var organizeCameFromViewer by remember { mutableStateOf(false) }
    var editPdfCameFromViewer by remember { mutableStateOf(false) }
    var editPdfInitialPage by remember { mutableStateOf(0) }

    val startScanFlow = {
        fabExpanded = false
        onLaunchScanCamera { uris ->
            pendingImageUris = uris to true
        }
    }
    val startImagesFlow = {
        fabExpanded = false
        onPickImages { uris ->
            pendingImageUris = uris to false
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when (val screen = activeScreen) {
            is ActiveScreen.Viewer -> {
                val doc = currentDoc
                if (doc != null && doc.id == screen.documentId) {
                    PdfViewerScreen(
                        doc = doc,
                        bookmarks = currentBookmarks,
                        annotations = currentAnnotations,
                        signatures = signatures,
                        prefs = prefs,
                        pdfEngine = viewModel.repository.pdfEngine,
                        startInEditMode = viewerStartEdit,
                        startInSignMode = viewerStartSign,
                        onBack = {
                            viewerStartEdit = false
                            viewerStartSign = false
                            viewModel.navigateBackToMain()
                        },
                        onToggleBookmark = { pageIdx -> viewModel.toggleBookmark(doc.id, pageIdx) },
                        onUpdateProgress = { pageIdx -> viewModel.updateReadingProgress(doc.id, pageIdx) },
                        onAddAnnotation = { pIdx, type, color, sw, alpha, pts, x, y, w, h, text, onCreated ->
                            viewModel.addAnnotation(doc.id, pIdx, type, color, sw, alpha, pts, x, y, w, h, text, onCreated)
                        },
                        onUpdateAnnotation = { viewModel.updateAnnotation(it) },
                        onDeleteAnnotation = { annId -> viewModel.deleteAnnotation(doc.id, annId) },
                        onRestoreAnnotation = { viewModel.restoreAnnotation(it) },
                        onOpenCreateSignature = { showCreateSignatureDialog = true },
                        onOpenEditPdf = { pageIdx ->
                            editPdfCameFromViewer = true
                            editPdfInitialPage = pageIdx
                            viewModel.openEditPdfScreen(doc.id)
                        },
                        onOpenOrganize = {
                            organizeCameFromViewer = true
                            viewModel.openOrganizeScreen(doc.id)
                        },
                        onExportAnnotated = { viewModel.exportAnnotatedDocument(doc) },
                        onShare = { viewModel.shareDocument(context, doc) },
                        onPrint = { activity -> viewModel.printDocument(activity, doc) }
                    )
                }
            }

            is ActiveScreen.EditPdf -> {
                val doc = currentDoc
                if (doc != null && doc.id == screen.documentId) {
                    EditPdfScreen(
                        doc = doc,
                        pdfEngine = viewModel.repository.pdfEngine,
                        initialPage = editPdfInitialPage,
                        onBack = { viewModel.backFromEditPdfToViewerOrMain(doc.id, editPdfCameFromViewer) },
                        onSwitchToAnnotate = {
                            viewerStartSign = false
                            viewerStartEdit = true
                            viewModel.openDocument(doc.id)
                        },
                        onSwitchToSign = {
                            viewerStartEdit = false
                            viewerStartSign = true
                            viewModel.openDocument(doc.id)
                        },
                        onSave = { editsByPage, overwrite, copyTitle ->
                            viewModel.savePdfTextEdits(doc, editsByPage, overwrite, copyTitle)
                        }
                    )
                }
            }

            is ActiveScreen.Organize -> {
                val doc = currentDoc
                if (doc != null && doc.id == screen.documentId) {
                    OrganizePagesScreen(
                        doc = doc,
                        pdfEngine = viewModel.repository.pdfEngine,
                        onBack = { viewModel.backFromOrganizeToViewerOrMain(doc.id, organizeCameFromViewer) },
                        onSaveOrganized = { ops, outTitle ->
                            viewModel.organizeDocument(doc, ops, outTitle)
                        }
                    )
                }
            }

            is ActiveScreen.Signatures -> {
                SignaturesScreen(
                    signatures = signatures,
                    onBack = { viewModel.navigateBackToMain() },
                    onCreateSignature = { showCreateSignatureDialog = true },
                    onDeleteSignature = { viewModel.deleteSignature(it) }
                )
            }

            is ActiveScreen.Main -> {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useRail = maxWidth >= 600.dp

                    Row(modifier = Modifier.fillMaxSize()) {
                        if (useRail) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surface
                            ) {
                                Spacer(modifier = Modifier.size(16.dp))
                                AppTab.entries.forEach { tab ->
                                    val selected = activeTab == tab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { viewModel.selectTab(tab) },
                                        icon = { Icon(tabIcon(tab, selected), contentDescription = tab.label) },
                                        label = { Text(tab.label) }
                                    )
                                }
                            }
                        }

                        Scaffold(
                            modifier = Modifier.weight(1f),
                            containerColor = MaterialTheme.colorScheme.background,
                            contentWindowInsets = WindowInsets(0, 0, 0, 0),
                            snackbarHost = {
                                SnackbarHost(snackbarHostState) { data ->
                                    Snackbar(
                                        snackbarData = data,
                                        shape = RoundedCornerShape(12.dp),
                                        containerColor = MaterialTheme.colorScheme.inverseSurface,
                                        contentColor = MaterialTheme.colorScheme.inverseOnSurface
                                    )
                                }
                            },
                            bottomBar = {
                                if (!useRail) {
                                    NavigationBar(
                                        containerColor = MaterialTheme.colorScheme.surface,
                                        tonalElevation = 2.dp
                                    ) {
                                        AppTab.entries.forEach { tab ->
                                            val selected = activeTab == tab
                                            NavigationBarItem(
                                                selected = selected,
                                                onClick = {
                                                    fabExpanded = false
                                                    viewModel.selectTab(tab)
                                                },
                                                icon = {
                                                    Icon(
                                                        imageVector = tabIcon(tab, selected),
                                                        contentDescription = tab.label
                                                    )
                                                },
                                                label = {
                                                    Text(
                                                        text = tab.label,
                                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                    )
                                                },
                                                colors = NavigationBarItemDefaults.colors(
                                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                                ),
                                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                                            )
                                        }
                                    }
                                }
                            },
                            floatingActionButton = {
                                if (activeTab == AppTab.HOME || activeTab == AppTab.FILES) {
                                    FloatingActionButton(
                                        onClick = { fabExpanded = !fabExpanded },
                                        shape = CircleShape,
                                        containerColor = CrimsonPrimary,
                                        contentColor = Color.White,
                                        elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp),
                                        modifier = Modifier.testTag("main_fab")
                                    ) {
                                        Icon(
                                            imageVector = if (fabExpanded) Icons.Filled.Close else Icons.Filled.Add,
                                            contentDescription = stringResource(R.string.content_desc_add),
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                }
                            }
                        ) { scaffoldPadding ->
                            val statusTop = PaddingValues(
                                top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding(),
                                bottom = scaffoldPadding.calculateBottomPadding()
                            )
                            when (activeTab) {
                                AppTab.HOME -> HomeScreen(
                                    documents = allDocs,
                                    searchQuery = searchQuery,
                                    pdfEngine = viewModel.repository.pdfEngine,
                                    onSearchChange = viewModel::updateSearchQuery,
                                    onOpenDocument = {
                                        viewerStartEdit = false
                                        viewerStartSign = false
                                        viewModel.openDocument(it.id)
                                    },
                                    onToggleStar = viewModel::toggleStar,
                                    onMoreClick = { sheetDoc = it },
                                    onSeeAllFiles = { viewModel.selectTab(AppTab.FILES) },
                                    onQuickOpenPdf = onPickPdf,
                                    onQuickScan = startScanFlow,
                                    onQuickCreate = { showCreateNoteDialog = true },
                                    onQuickMerge = { showMergeDialog = true },
                                    contentPadding = statusTop
                                )
                                AppTab.FILES -> FilesScreen(
                                    documents = filteredDocs,
                                    searchQuery = searchQuery,
                                    activeFilter = libraryFilter,
                                    sortOption = prefs.sortOption,
                                    isGridView = prefs.isGridView,
                                    pdfEngine = viewModel.repository.pdfEngine,
                                    onSearchChange = viewModel::updateSearchQuery,
                                    onFilterChange = viewModel::selectLibraryFilter,
                                    onSortChange = viewModel::setSortOption,
                                    onToggleGridView = { viewModel.setGridView(!prefs.isGridView) },
                                    onOpenDocument = {
                                        viewerStartEdit = false
                                        viewerStartSign = false
                                        viewModel.openDocument(it.id)
                                    },
                                    onToggleStar = viewModel::toggleStar,
                                    onMoreClick = { sheetDoc = it },
                                    onImportPdf = onPickPdf,
                                    onMergeSelected = { chosen ->
                                        viewModel.mergeDocuments(chosen, "Combined PDF")
                                    },
                                    onDeleteSelected = { chosen ->
                                        chosen.forEach { viewModel.deleteDocument(it) }
                                    },
                                    contentPadding = statusTop
                                )
                                AppTab.TOOLS -> ToolsScreen(
                                    onScanToPdf = startScanFlow,
                                    onImagesToPdf = startImagesFlow,
                                    onCreateNotePdf = { showCreateNoteDialog = true },
                                    onOpenPdfFile = onPickPdf,
                                    onFillAndSign = { pendingDocAction = PendingDocAction.FILL_SIGN },
                                    onEditPdfText = { pendingDocAction = PendingDocAction.EDIT_PDF },
                                    onManageSignatures = { viewModel.openSignaturesScreen() },
                                    onAnnotatePdf = { pendingDocAction = PendingDocAction.ANNOTATE },
                                    onMergePdfs = { showMergeDialog = true },
                                    onOrganizePages = { pendingDocAction = PendingDocAction.ORGANIZE },
                                    onRotatePages = { pendingDocAction = PendingDocAction.ROTATE },
                                    onCompressPdf = { pendingDocAction = PendingDocAction.COMPRESS },
                                    onEditText = { pendingDocAction = PendingDocAction.EDIT_TEXT },
                                    onPrintPdf = { pendingDocAction = PendingDocAction.PRINT },
                                    contentPadding = statusTop
                                )
                                AppTab.MORE -> MoreScreen(
                                    prefs = prefs,
                                    documentCount = allDocs.size,
                                    signatureCount = signatures.size,
                                    totalStorageBytes = allDocs.sumOf { it.fileSizeBytes },
                                    onManageSignatures = { viewModel.openSignaturesScreen() },
                                    onThemeModeChange = viewModel::setThemeMode,
                                    onViewLayoutChange = viewModel::setDefaultViewLayout,
                                    onReadingThemeChange = viewModel::setDefaultReadingTheme,
                                    onKeepScreenOnChange = viewModel::setKeepScreenOn,
                                    onClearCache = viewModel::clearThumbnailCache,
                                    contentPadding = statusTop
                                )
                            }
                        }
                    }

                    // Expandable Speed-Dial overlay for the crimson + FAB
                    AnimatedVisibility(
                        visible = fabExpanded && activeScreen is ActiveScreen.Main,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.36f))
                                .clickable { fabExpanded = false }
                        )
                    }

                    AnimatedVisibility(
                        visible = fabExpanded && activeScreen is ActiveScreen.Main,
                        enter = scaleIn() + fadeIn(),
                        exit = scaleOut() + fadeOut(),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .navigationBarsPadding()
                            .padding(end = 18.dp, bottom = 160.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            FabMenuItem("Create PDF", Icons.Filled.AddBox, ToolEmerald) {
                                fabExpanded = false
                                showCreateNoteDialog = true
                            }
                            FabMenuItem("Images to PDF", Icons.Filled.Collections, ToolAmber) {
                                startImagesFlow()
                            }
                            FabMenuItem("Scan to PDF", Icons.Filled.DocumentScanner, CrimsonPrimary) {
                                startScanFlow()
                            }
                            FabMenuItem("Open PDF", Icons.Filled.FolderOpen, EditorialBlue) {
                                fabExpanded = false
                                onPickPdf()
                            }
                        }
                    }
                }
            }
        }

        // Document actions sheet & dialogs
        sheetDoc?.let { doc ->
            DocumentActionsSheet(
                doc = doc,
                pdfEngine = viewModel.repository.pdfEngine,
                onDismiss = { sheetDoc = null },
                onToggleStar = { viewModel.toggleStar(doc) },
                onEditPdfText = {
                    editPdfCameFromViewer = false
                    editPdfInitialPage = doc.lastOpenedPage
                    viewModel.openEditPdfScreen(doc.id)
                },
                onRename = { renameDoc = doc },
                onShare = { viewModel.shareDocument(context, doc) },
                onPrint = { (context as? Activity)?.let { viewModel.printDocument(it, doc) } },
                onExportAnnotated = { viewModel.exportAnnotatedDocument(doc) },
                onOrganize = {
                    organizeCameFromViewer = false
                    viewModel.openOrganizeScreen(doc.id)
                },
                onCompress = { compressDoc = doc },
                onDuplicate = { viewModel.duplicateDocument(doc) },
                onInfo = { infoDoc = doc },
                onDelete = { deleteDoc = doc }
            )
        }

        renameDoc?.let { doc ->
            RenameDocumentDialog(
                currentTitle = doc.title,
                onDismiss = { renameDoc = null },
                onConfirm = { newName ->
                    renameDoc = null
                    viewModel.renameDocument(doc, newName)
                }
            )
        }

        deleteDoc?.let { doc ->
            DeleteDocumentDialog(
                docTitle = doc.title,
                onDismiss = { deleteDoc = null },
                onConfirm = {
                    deleteDoc = null
                    viewModel.deleteDocument(doc)
                }
            )
        }

        infoDoc?.let { doc ->
            DocumentInfoDialog(doc = doc, onDismiss = { infoDoc = null })
        }

        compressDoc?.let { doc ->
            CompressPdfDialog(
                doc = doc,
                onDismiss = { compressDoc = null },
                onCompress = { q, sc, outName ->
                    compressDoc = null
                    viewModel.compressDocument(doc, q, sc, outName)
                }
            )
        }

        textEditDoc?.let { doc ->
            ReplaceTextDialog(
                doc = doc,
                onDismiss = { textEditDoc = null },
                onConfirm = { find, replace ->
                    textEditDoc = null
                    viewModel.replaceTextInDocument(doc, find, replace) { message ->
                        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                    }
                }
            )
        }

        if (showCreateNoteDialog) {
            CreateNotePdfDialog(
                onDismiss = { showCreateNoteDialog = false },
                onCreate = { title, body, sz, style ->
                    showCreateNoteDialog = false
                    viewModel.createNotePdf(title, body, sz, style)
                }
            )
        }

        if (showMergeDialog) {
            MergePdfsDialog(
                documents = allDocs,
                pdfEngine = viewModel.repository.pdfEngine,
                onDismiss = { showMergeDialog = false },
                onMerge = { docs, outName ->
                    showMergeDialog = false
                    viewModel.mergeDocuments(docs, outName)
                }
            )
        }

        pendingImageUris?.let { (uris, isScan) ->
            ImagesToPdfDialog(
                imageCount = uris.size,
                isScanMode = isScan,
                onDismiss = { pendingImageUris = null },
                onConfirm = { title, filter ->
                    pendingImageUris = null
                    viewModel.createPdfFromImages(uris, title, filter, isScan)
                }
            )
        }

        pendingDocAction?.let { action ->
            PickDocumentDialog(
                title = action.dialogTitle,
                documents = allDocs,
                pdfEngine = viewModel.repository.pdfEngine,
                onDismiss = { pendingDocAction = null },
                onSelect = { doc ->
                    pendingDocAction = null
                    when (action) {
                        PendingDocAction.EDIT_PDF -> {
                            editPdfCameFromViewer = false
                            editPdfInitialPage = doc.lastOpenedPage
                            viewModel.openEditPdfScreen(doc.id)
                        }
                        PendingDocAction.FILL_SIGN -> {
                            viewerStartEdit = false
                            viewerStartSign = true
                            viewModel.openDocument(doc.id)
                        }
                        PendingDocAction.ANNOTATE -> {
                            viewerStartSign = false
                            viewerStartEdit = true
                            viewModel.openDocument(doc.id)
                        }
                        PendingDocAction.ORGANIZE, PendingDocAction.ROTATE -> {
                            organizeCameFromViewer = false
                            viewModel.openOrganizeScreen(doc.id)
                        }
                        PendingDocAction.COMPRESS -> {
                            compressDoc = doc
                        }
                        PendingDocAction.EDIT_TEXT -> {
                            textEditDoc = doc
                        }
                        PendingDocAction.PRINT -> {
                            (context as? Activity)?.let { viewModel.printDocument(it, doc) }
                        }
                    }
                }
            )
        }

        if (showCreateSignatureDialog) {
            CreateSignatureDialog(
                onDismiss = { showCreateSignatureDialog = false },
                onSave = { label, isTyped, typedText, colorArgb, strokesJson ->
                    showCreateSignatureDialog = false
                    viewModel.saveSignature(label, isTyped, typedText, colorArgb, strokesJson)
                }
            )
        }

        if (isBusy) {
            BusyOverlay(label = busyLabel)
        }
    }
}

@Composable
private fun FabMenuItem(
    label: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(10.dp),
            shadowElevation = 3.dp
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Surface(
            color = tint,
            shape = CircleShape,
            shadowElevation = 4.dp,
            modifier = Modifier.size(48.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(imageVector = icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(22.dp))
            }
        }
    }
}

private fun tabIcon(tab: AppTab, selected: Boolean): ImageVector = when (tab) {
    AppTab.HOME -> if (selected) Icons.Filled.Home else Icons.Outlined.Home
    AppTab.FILES -> if (selected) Icons.Filled.Folder else Icons.Outlined.Folder
    AppTab.TOOLS -> if (selected) Icons.Filled.Build else Icons.Outlined.Build
    AppTab.MORE -> if (selected) Icons.Filled.MoreHoriz else Icons.Outlined.MoreHoriz
}
