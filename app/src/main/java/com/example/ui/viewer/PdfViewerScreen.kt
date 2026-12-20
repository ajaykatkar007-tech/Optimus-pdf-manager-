package com.example.ui.viewer

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Comment
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material.icons.filled.ViewDay
import androidx.compose.material.icons.filled.ViewModule
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.AppPrefs
import com.example.data.model.AnnotationEntity
import com.example.data.model.AnnotationType
import com.example.data.model.BookmarkEntity
import com.example.data.model.NormPoint
import com.example.data.model.PdfDocumentEntity
import com.example.data.model.ReadingTheme
import com.example.data.model.SignatureEntity
import com.example.data.model.ViewLayout
import com.example.data.model.ViewerTool
import com.example.data.pdf.PdfEngine
import com.example.ui.components.DocumentInfoDialog
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.DarkViewerCanvas
import com.example.ui.theme.EditorialBlue
import com.example.ui.theme.LightViewerCanvas
import com.example.ui.theme.SignatureFontFamily
import com.example.util.Formatters
import kotlinx.coroutines.launch
import java.io.File

private sealed class UndoAction {
    data class Added(val annotationId: Long, val snapshot: AnnotationEntity) : UndoAction()
    data class Removed(val annotation: AnnotationEntity) : UndoAction()
}

private val inkPalette = listOf(
    0xFFFDE047L, // Yellow highlight
    0xFF4ADE80L, // Green
    0xFFF472B6L, // Pink
    0xFF60A5FAL, // Blue
    0xFFFB923CL, // Orange
    0xFFD9231FL, // Crimson
    0xFF1473E6L, // Cobalt
    0xFF1B1C1EL  // Black
)

@Composable
fun PdfViewerScreen(
    doc: PdfDocumentEntity,
    bookmarks: List<BookmarkEntity>,
    annotations: List<AnnotationEntity>,
    signatures: List<SignatureEntity>,
    prefs: AppPrefs,
    pdfEngine: PdfEngine,
    onBack: () -> Unit,
    onToggleBookmark: (Int) -> Unit,
    onUpdateProgress: (Int) -> Unit,
    onAddAnnotation: (
        pageIndex: Int,
        type: AnnotationType,
        colorArgb: Long,
        strokeWidth: Float,
        alpha: Float,
        pointsJson: String,
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        textContent: String,
        onCreated: (Long) -> Unit
    ) -> Unit,
    onUpdateAnnotation: (AnnotationEntity) -> Unit,
    onDeleteAnnotation: (Long) -> Unit,
    onRestoreAnnotation: (AnnotationEntity) -> Unit,
    onOpenCreateSignature: () -> Unit,
    onOpenEditPdf: (Int) -> Unit,
    onOpenOrganize: () -> Unit,
    onExportAnnotated: () -> Unit,
    onShare: () -> Unit,
    onPrint: (Activity) -> Unit,
    startInEditMode: Boolean = false,
    startInSignMode: Boolean = false
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    DisposableEffect(prefs.keepScreenOn) {
        val prev = view.keepScreenOn
        view.keepScreenOn = prefs.keepScreenOn
        onDispose { view.keepScreenOn = prev }
    }

    var aspectRatios by remember(doc.id, doc.filePath) {
        mutableStateOf(List(doc.pageCount.coerceAtLeast(1)) { 0.707f })
    }
    LaunchedEffect(doc.id, doc.filePath) {
        val (_, ratios) = pdfEngine.getPageCountAndAspectRatios(File(doc.filePath))
        if (ratios.isNotEmpty()) aspectRatios = ratios
    }

    var layoutMode by remember(doc.id) { mutableStateOf(prefs.defaultViewLayout) }
    var readingTheme by remember(doc.id) { mutableStateOf(prefs.defaultReadingTheme) }
    var chromeVisible by remember { mutableStateOf(true) }
    var editMode by remember { mutableStateOf(startInEditMode || startInSignMode) }
    var activeTool by remember {
        mutableStateOf(if (startInSignMode) ViewerTool.SIGN else if (startInEditMode) ViewerTool.HIGHLIGHT else ViewerTool.SELECT)
    }
    var selectedColor by remember { mutableStateOf(0xFFFDE047L) }
    var strokeWidthNorm by remember { mutableFloatStateOf(0.0045f) }
    var activeSignatureId by remember(signatures) { mutableStateOf(signatures.firstOrNull()?.id) }

    var showMoreMenu by remember { mutableStateOf(false) }
    var showThumbnailsSheet by remember { mutableStateOf(false) }
    var showCommentsSheet by remember { mutableStateOf(false) }
    var showGoToDialog by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }
    var pendingTextPlacement by remember { mutableStateOf<Pair<Int, NormPoint>?>(null) }
    var pendingNotePlacement by remember { mutableStateOf<Pair<Int, NormPoint>?>(null) }
    var editingNote by remember { mutableStateOf<AnnotationEntity?>(null) }

    // Zoom state
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

    val undoStack = remember { mutableStateListOf<UndoAction>() }
    val redoStack = remember { mutableStateListOf<UndoAction>() }

    val initialPage = doc.lastOpenedPage.coerceIn(0, (doc.pageCount - 1).coerceAtLeast(0))
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialPage)
    val pagerState = rememberPagerState(initialPage = initialPage) { doc.pageCount.coerceAtLeast(1) }

    var currentPage by remember { mutableIntStateOf(initialPage) }

    val listVisiblePage by remember {
        derivedStateOf { listState.firstVisibleItemIndex.coerceIn(0, (doc.pageCount - 1).coerceAtLeast(0)) }
    }
    LaunchedEffect(layoutMode, listVisiblePage, pagerState.currentPage) {
        val next = if (layoutMode == ViewLayout.CONTINUOUS) listVisiblePage else pagerState.currentPage
        if (next != currentPage) {
            currentPage = next
            onUpdateProgress(next)
        }
    }

    val bookmarkedPages = remember(bookmarks) { bookmarks.map { it.pageIndex }.toSet() }
    val annotationsByPage = remember(annotations) { annotations.groupBy { it.pageIndex } }
    val annotationCounts = remember(annotationsByPage) { annotationsByPage.mapValues { it.value.size } }
    val signaturesById = remember(signatures) { signatures.associateBy { it.id } }

    fun jumpToPage(pageIdx: Int) {
        val target = pageIdx.coerceIn(0, (doc.pageCount - 1).coerceAtLeast(0))
        currentPage = target
        onUpdateProgress(target)
        scope.launch {
            if (layoutMode == ViewLayout.CONTINUOUS) listState.animateScrollToItem(target)
            else pagerState.animateScrollToPage(target)
        }
    }

    fun resetZoom() {
        zoomScale = 1f
        offsetX = 0f
        offsetY = 0f
    }

    fun exitEditMode() {
        editMode = false
        activeTool = ViewerTool.SELECT
    }

    BackHandler {
        when {
            editMode -> exitEditMode()
            zoomScale > 1.05f -> resetZoom()
            else -> onBack()
        }
    }

    val viewerCanvasColor = if (readingTheme == ReadingTheme.NIGHT) DarkViewerCanvas else LightViewerCanvas

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(viewerCanvasColor)
            .testTag("pdf_viewer_screen")
    ) {
        // Main PDF viewport with multi-touch zoom when in Read mode
        val transformModifier = if (activeTool == ViewerTool.SELECT) {
            Modifier.pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val newScale = (zoomScale * zoom).coerceIn(1f, 4f)
                    zoomScale = newScale
                    if (newScale > 1.01f) {
                        val maxX = (size.width * (newScale - 1f)) / 2f
                        val maxY = (size.height * (newScale - 1f)) / 2f
                        offsetX = (offsetX + pan.x).coerceIn(-maxX, maxX)
                        offsetY = (offsetY + pan.y).coerceIn(-maxY, maxY)
                    } else {
                        offsetX = 0f
                        offsetY = 0f
                    }
                }
            }
        } else Modifier

        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(transformModifier)
                .graphicsLayer {
                    scaleX = zoomScale
                    scaleY = zoomScale
                    translationX = offsetX
                    translationY = offsetY
                }
        ) {
            val handlePageStroke: (Int, AnnotationType, List<NormPoint>) -> Unit = { pIdx, type, pts ->
                val color = if (type == AnnotationType.HIGHLIGHT) selectedColor else selectedColor
                val width = when (type) {
                    AnnotationType.HIGHLIGHT -> 0.032f
                    AnnotationType.UNDERLINE -> 0.0045f
                    else -> strokeWidthNorm
                }
                val alpha = if (type == AnnotationType.HIGHLIGHT) 0.38f else 1f
                val json = Formatters.encodePoints(pts)
                val snap = AnnotationEntity(
                    documentId = doc.id,
                    pageIndex = pIdx,
                    type = type.name,
                    colorArgb = color,
                    strokeWidth = width,
                    alpha = alpha,
                    pointsJson = json
                )
                onAddAnnotation(pIdx, type, color, width, alpha, json, 0f, 0f, 0f, 0f, "") { newId ->
                    undoStack.add(UndoAction.Added(newId, snap.copy(id = newId)))
                    redoStack.clear()
                }
            }

            val handlePlaceItem: (Int, ViewerTool, NormPoint) -> Unit = { pIdx, tool, pt ->
                when (tool) {
                    ViewerTool.TEXT -> pendingTextPlacement = pIdx to pt
                    ViewerTool.NOTE -> pendingNotePlacement = pIdx to pt
                    ViewerTool.SIGN -> {
                        val sig = signatures.find { it.id == activeSignatureId } ?: signatures.firstOrNull()
                        if (sig == null) {
                            onOpenCreateSignature()
                        } else {
                            val wNorm = 0.28f
                            val hNorm = 0.085f
                            val sx = (pt.x - wNorm / 2f).coerceIn(0.02f, 1f - wNorm - 0.02f)
                            val sy = (pt.y - hNorm / 2f).coerceIn(0.02f, 1f - hNorm - 0.02f)
                            val snap = AnnotationEntity(
                                documentId = doc.id,
                                pageIndex = pIdx,
                                type = AnnotationType.SIGNATURE.name,
                                colorArgb = sig.colorArgb,
                                pointsJson = sig.strokesJson,
                                x = sx,
                                y = sy,
                                width = wNorm,
                                height = hNorm,
                                textContent = sig.id.toString()
                            )
                            onAddAnnotation(
                                pIdx,
                                AnnotationType.SIGNATURE,
                                sig.colorArgb,
                                0.004f,
                                1f,
                                sig.strokesJson,
                                sx,
                                sy,
                                wNorm,
                                hNorm,
                                sig.id.toString()
                            ) { id ->
                                undoStack.add(UndoAction.Added(id, snap.copy(id = id)))
                                redoStack.clear()
                            }
                        }
                    }
                    else -> Unit
                }
            }

            if (layoutMode == ViewLayout.CONTINUOUS) {
                LazyColumn(
                    state = listState,
                    userScrollEnabled = activeTool == ViewerTool.SELECT && zoomScale <= 1.05f,
                    contentPadding = PaddingValues(
                        start = 10.dp,
                        end = 10.dp,
                        top = 74.dp,
                        bottom = if (editMode) 180.dp else 110.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(doc.pageCount, key = { it }) { pageIdx ->
                        PdfPageSurface(
                            filePath = doc.filePath,
                            pageIndex = pageIdx,
                            aspectRatio = aspectRatios.getOrElse(pageIdx) { 0.707f },
                            pdfEngine = pdfEngine,
                            readingTheme = readingTheme,
                            zoomHint = zoomScale,
                            annotations = annotationsByPage[pageIdx].orEmpty(),
                            signaturesById = signaturesById,
                            activeTool = activeTool,
                            selectedColorArgb = selectedColor,
                            strokeWidthNorm = strokeWidthNorm,
                            onSingleTapRead = { chromeVisible = !chromeVisible },
                            onDoubleTapZoom = {
                                if (zoomScale > 1.15f) resetZoom() else zoomScale = 2.2f
                            },
                            onStrokeFinished = { type, pts -> handlePageStroke(pageIdx, type, pts) },
                            onTapPlaceItem = { tool, pt -> handlePlaceItem(pageIdx, tool, pt) },
                            onTapExistingNote = { editingNote = it },
                            onEraseAnnotation = { target ->
                                undoStack.add(UndoAction.Removed(target))
                                redoStack.clear()
                                onDeleteAnnotation(target.id)
                            }
                        )
                    }
                }
            } else {
                HorizontalPager(
                    state = pagerState,
                    userScrollEnabled = activeTool == ViewerTool.SELECT && zoomScale <= 1.05f,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 74.dp),
                    pageSpacing = 12.dp,
                    modifier = Modifier.fillMaxSize()
                ) { pageIdx ->
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        PdfPageSurface(
                            filePath = doc.filePath,
                            pageIndex = pageIdx,
                            aspectRatio = aspectRatios.getOrElse(pageIdx) { 0.707f },
                            pdfEngine = pdfEngine,
                            readingTheme = readingTheme,
                            zoomHint = zoomScale,
                            annotations = annotationsByPage[pageIdx].orEmpty(),
                            signaturesById = signaturesById,
                            activeTool = activeTool,
                            selectedColorArgb = selectedColor,
                            strokeWidthNorm = strokeWidthNorm,
                            onSingleTapRead = { chromeVisible = !chromeVisible },
                            onDoubleTapZoom = {
                                if (zoomScale > 1.15f) resetZoom() else zoomScale = 2.2f
                            },
                            onStrokeFinished = { type, pts -> handlePageStroke(pageIdx, type, pts) },
                            onTapPlaceItem = { tool, pt -> handlePlaceItem(pageIdx, tool, pt) },
                            onTapExistingNote = { editingNote = it },
                            onEraseAnnotation = { target ->
                                undoStack.add(UndoAction.Removed(target))
                                redoStack.clear()
                                onDeleteAnnotation(target.id)
                            }
                        )
                    }
                }
            }
        }

        // Top Bar
        AnimatedVisibility(
            visible = chromeVisible || editMode,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                shadowElevation = 3.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { if (editMode) exitEditMode() else onBack() }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.content_desc_back)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = doc.title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (editMode) "Editing • ${activeTool.label}" else "Page ${currentPage + 1} of ${doc.pageCount}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (editMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (editMode) {
                        IconButton(
                            onClick = {
                                val action = undoStack.removeLastOrNull() ?: return@IconButton
                                redoStack.add(action)
                                when (action) {
                                    is UndoAction.Added -> onDeleteAnnotation(action.annotationId)
                                    is UndoAction.Removed -> onRestoreAnnotation(action.annotation)
                                }
                            },
                            enabled = undoStack.isNotEmpty()
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = stringResource(R.string.content_desc_undo))
                        }
                        IconButton(
                            onClick = {
                                val action = redoStack.removeLastOrNull() ?: return@IconButton
                                undoStack.add(action)
                                when (action) {
                                    is UndoAction.Added -> onRestoreAnnotation(action.snapshot)
                                    is UndoAction.Removed -> onDeleteAnnotation(action.annotation.id)
                                }
                            },
                            enabled = redoStack.isNotEmpty()
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = stringResource(R.string.content_desc_redo))
                        }
                        TextButton(onClick = { exitEditMode() }) {
                            Text("Done", fontWeight = FontWeight.Bold)
                        }
                    } else {
                        IconButton(
                            onClick = { showCommentsSheet = true },
                            modifier = Modifier.testTag("viewer_comments_btn")
                        ) {
                            val badgeTotal = annotations.size + bookmarks.size
                            if (badgeTotal > 0) {
                                BadgedBox(badge = {
                                    Badge { Text("$badgeTotal", fontSize = 9.sp) }
                                }) {
                                    Icon(Icons.Filled.Comment, contentDescription = stringResource(R.string.content_desc_comments), modifier = Modifier.size(21.dp))
                                }
                            } else {
                                Icon(Icons.Filled.Comment, contentDescription = stringResource(R.string.content_desc_comments), modifier = Modifier.size(21.dp))
                            }
                        }
                        IconButton(
                            onClick = { onToggleBookmark(currentPage) },
                            modifier = Modifier.testTag("viewer_bookmark_btn")
                        ) {
                            val isBm = currentPage in bookmarkedPages
                            Icon(
                                imageVector = if (isBm) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = stringResource(R.string.content_desc_bookmark),
                                tint = if (isBm) CrimsonPrimary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { showMoreMenu = true },
                                modifier = Modifier.testTag("viewer_more_btn")
                            ) {
                                Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.content_desc_more))
                            }
                            DropdownMenu(
                                expanded = showMoreMenu,
                                onDismissRequest = { showMoreMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(if (layoutMode == ViewLayout.CONTINUOUS) "Switch to Single Page" else "Switch to Continuous") },
                                    leadingIcon = {
                                        Icon(
                                            if (layoutMode == ViewLayout.CONTINUOUS) Icons.Filled.ViewCarousel else Icons.Filled.ViewDay,
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        layoutMode = if (layoutMode == ViewLayout.CONTINUOUS) ViewLayout.SINGLE_PAGE else ViewLayout.CONTINUOUS
                                        showMoreMenu = false
                                    }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            when (readingTheme) {
                                                ReadingTheme.LIGHT -> "Paper: Sepia"
                                                ReadingTheme.SEPIA -> "Paper: Night Inverted"
                                                ReadingTheme.NIGHT -> "Paper: Day White"
                                            }
                                        )
                                    },
                                    leadingIcon = { Icon(Icons.Filled.DarkMode, contentDescription = null) },
                                    onClick = {
                                        readingTheme = when (readingTheme) {
                                            ReadingTheme.LIGHT -> ReadingTheme.SEPIA
                                            ReadingTheme.SEPIA -> ReadingTheme.NIGHT
                                            ReadingTheme.NIGHT -> ReadingTheme.LIGHT
                                        }
                                        showMoreMenu = false
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Page Thumbnails") },
                                    leadingIcon = { Icon(Icons.Filled.ViewModule, contentDescription = null) },
                                    onClick = { showMoreMenu = false; showThumbnailsSheet = true }
                                )
                                DropdownMenuItem(
                                    text = { Text("Edit PDF Text & Fonts") },
                                    leadingIcon = { Icon(Icons.Filled.TextFields, contentDescription = null, tint = EditorialBlue) },
                                    onClick = { showMoreMenu = false; onOpenEditPdf(currentPage) }
                                )
                                DropdownMenuItem(
                                    text = { Text("Organize / Rotate Pages") },
                                    leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                                    onClick = { showMoreMenu = false; onOpenOrganize() }
                                )
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("Export PDF with Edits") },
                                    leadingIcon = { Icon(Icons.Filled.FileDownload, contentDescription = null) },
                                    onClick = { showMoreMenu = false; onExportAnnotated() }
                                )
                                DropdownMenuItem(
                                    text = { Text("Share PDF") },
                                    leadingIcon = { Icon(Icons.Filled.Share, contentDescription = null) },
                                    onClick = { showMoreMenu = false; onShare() }
                                )
                                DropdownMenuItem(
                                    text = { Text("Print") },
                                    leadingIcon = { Icon(Icons.Filled.Print, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        (context as? Activity)?.let { onPrint(it) }
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Properties") },
                                    leadingIcon = { Icon(Icons.Filled.Info, contentDescription = null) },
                                    onClick = { showMoreMenu = false; showInfoDialog = true }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Page indicator pill (tappable to jump!)
        AnimatedVisibility(
            visible = chromeVisible && !editMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(start = 16.dp, bottom = 22.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.86f),
                shape = RoundedCornerShape(20.dp),
                shadowElevation = 3.dp,
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { showGoToDialog = true }
                    .testTag("viewer_page_pill")
            ) {
                Text(
                    text = "${currentPage + 1} / ${doc.pageCount}",
                    color = MaterialTheme.colorScheme.inverseOnSurface,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                )
            }
        }

        // Floating Zoom Reset pill when zoomed in
        AnimatedVisibility(
            visible = zoomScale > 1.2f && !editMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 66.dp, end = 14.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                shape = RoundedCornerShape(20.dp),
                shadowElevation = 3.dp,
                modifier = Modifier.clickable { resetZoom() }
            ) {
                Text(
                    text = "${(zoomScale * 100).toInt()}% • Reset",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        // Acrobat-style Floating Action Pill (Read mode)
        AnimatedVisibility(
            visible = chromeVisible && !editMode,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(end = 16.dp, bottom = 14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 6.dp,
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = { showThumbnailsSheet = true },
                        modifier = Modifier.testTag("viewer_grid_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ViewModule,
                            contentDescription = stringResource(R.string.content_desc_thumbnails),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { onOpenEditPdf(currentPage) },
                        modifier = Modifier.testTag("viewer_edit_pdf_text_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.TextFields,
                            contentDescription = "Edit PDF text",
                            tint = EditorialBlue
                        )
                    }
                    IconButton(
                        onClick = {
                            editMode = true
                            activeTool = ViewerTool.SIGN
                            if (signatures.isEmpty()) onOpenCreateSignature()
                        },
                        modifier = Modifier.testTag("viewer_sign_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Draw,
                            contentDescription = "Fill & Sign",
                            tint = MaterialTheme.colorScheme.tertiary
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = CrimsonPrimary,
                        modifier = Modifier
                            .padding(end = 2.dp)
                            .clip(CircleShape)
                            .clickable {
                                editMode = true
                                activeTool = ViewerTool.HIGHLIGHT
                                selectedColor = 0xFFFDE047L
                            }
                            .testTag("viewer_edit_fab")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = "Annotate", tint = Color.White, modifier = Modifier.size(18.dp))
                            Text("Edit", color = Color.White, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        // Annotation Toolbar Dock (Edit mode)
        AnimatedVisibility(
            visible = editMode,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 8.dp,
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(top = 10.dp, bottom = 10.dp)
                ) {
                    // Contextual palette or signature picker row
                    when (activeTool) {
                        ViewerTool.HIGHLIGHT, ViewerTool.UNDERLINE, ViewerTool.PEN, ViewerTool.TEXT -> {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(bottom = 10.dp)
                            ) {
                                items(inkPalette) { argb ->
                                    val isSel = selectedColor == argb
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(Color(argb.toInt()))
                                            .border(
                                                width = if (isSel) 2.5.dp else 1.dp,
                                                color = if (isSel) MaterialTheme.colorScheme.onSurface else Color.Black.copy(alpha = 0.15f),
                                                shape = CircleShape
                                            )
                                            .clickable { selectedColor = argb },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isSel) {
                                            Icon(
                                                Icons.Filled.Check,
                                                contentDescription = "Selected color",
                                                tint = if (argb == 0xFFFDE047L || argb == 0xFF4ADE80L) Color.Black else Color.White,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                                if (activeTool == ViewerTool.PEN) {
                                    item {
                                        Spacer(modifier = Modifier.width(6.dp))
                                    }
                                    val widths = listOf(0.0028f to "Thin", 0.0048f to "Med", 0.009f to "Bold")
                                    items(widths) { (wVal, wLabel) ->
                                        val isSel = strokeWidthNorm == wVal
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = if (isSel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                            modifier = Modifier.clickable { strokeWidthNorm = wVal }
                                        ) {
                                            Text(
                                                wLabel,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = if (isSel) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        ViewerTool.SIGN -> {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(bottom = 10.dp)
                            ) {
                                item {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier.clickable { onOpenCreateSignature() }
                                    ) {
                                        Text(
                                            "+ New",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                                        )
                                    }
                                }
                                items(signatures, key = { it.id }) { sig ->
                                    val isSel = sig.id == activeSignatureId
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(
                                            if (isSel) 2.dp else 1.dp,
                                            if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                        ),
                                        modifier = Modifier.clickable { activeSignatureId = sig.id }
                                    ) {
                                        Text(
                                            text = if (sig.isTyped) sig.typedText else sig.label,
                                            fontFamily = if (sig.isTyped) SignatureFontFamily else MaterialTheme.typography.labelLarge.fontFamily,
                                            fontSize = if (sig.isTyped) 18.sp else 13.sp,
                                            color = Color(sig.colorArgb.toInt()),
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                        )
                                    }
                                }
                            }
                        }
                        ViewerTool.NOTE -> {
                            Text(
                                "Tap anywhere on the page to place or edit a sticky note",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                            )
                        }
                        ViewerTool.ERASER -> {
                            Text(
                                "Tap any highlight, stroke, text, note, or signature to erase",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                            )
                        }
                        ViewerTool.SELECT -> Unit
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(6.dp))

                    val tools = listOf(
                        Triple(ViewerTool.SELECT, Icons.Filled.PanTool, "Pan"),
                        Triple(ViewerTool.HIGHLIGHT, Icons.Filled.Highlight, "Highlight"),
                        Triple(ViewerTool.UNDERLINE, Icons.Filled.FormatUnderlined, "Underline"),
                        Triple(ViewerTool.PEN, Icons.Filled.Edit, "Draw"),
                        Triple(ViewerTool.TEXT, Icons.Filled.TextFields, "Text"),
                        Triple(ViewerTool.NOTE, Icons.Filled.Comment, "Note"),
                        Triple(ViewerTool.SIGN, Icons.Filled.Draw, "Sign"),
                        Triple(ViewerTool.ERASER, Icons.Filled.AutoFixHigh, "Erase")
                    )

                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(tools) { (tool, icon, label) ->
                            val selected = activeTool == tool
                            ToolDockItem(
                                icon = icon,
                                label = label,
                                selected = selected,
                                onClick = {
                                    activeTool = tool
                                    when (tool) {
                                        ViewerTool.HIGHLIGHT -> if (selectedColor == 0xFF1B1C1EL) selectedColor = 0xFFFDE047L
                                        ViewerTool.UNDERLINE -> if (selectedColor == 0xFFFDE047L) selectedColor = 0xFFD9231FL
                                        ViewerTool.PEN, ViewerTool.TEXT -> if (selectedColor == 0xFFFDE047L) selectedColor = 0xFF1473E6L
                                        else -> Unit
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    // Dialogs & sheets
    if (showThumbnailsSheet) {
        PageThumbnailsSheet(
            doc = doc,
            pdfEngine = pdfEngine,
            currentPage = currentPage,
            bookmarkedPages = bookmarkedPages,
            annotationCounts = annotationCounts,
            onSelectPage = { jumpToPage(it) },
            onOpenOrganize = onOpenOrganize,
            onDismiss = { showThumbnailsSheet = false }
        )
    }
    if (showCommentsSheet) {
        CommentsAndBookmarksSheet(
            bookmarks = bookmarks,
            annotations = annotations,
            onJumpToPage = { jumpToPage(it) },
            onDeleteBookmark = { onToggleBookmark(it) },
            onDeleteAnnotation = { onDeleteAnnotation(it.id) },
            onDismiss = { showCommentsSheet = false }
        )
    }
    if (showGoToDialog) {
        GoToPageDialog(
            pageCount = doc.pageCount,
            currentPage = currentPage,
            onDismiss = { showGoToDialog = false },
            onJump = { showGoToDialog = false; jumpToPage(it) }
        )
    }
    if (showInfoDialog) {
        DocumentInfoDialog(doc = doc, onDismiss = { showInfoDialog = false })
    }
    pendingTextPlacement?.let { (pIdx, pt) ->
        TextAnnotationDialog(
            title = "Add Text to Page ${pIdx + 1}",
            label = "Text content",
            onDismiss = { pendingTextPlacement = null },
            onConfirm = { txt ->
                pendingTextPlacement = null
                onAddAnnotation(
                    pIdx, AnnotationType.TEXT, selectedColor, 0.004f, 1f, "[]",
                    pt.x, pt.y, 0.3f, 0.025f, txt
                ) { id ->
                    undoStack.add(
                        UndoAction.Added(
                            id,
                            AnnotationEntity(id, doc.id, pIdx, AnnotationType.TEXT.name, selectedColor, x = pt.x, y = pt.y, width = 0.3f, height = 0.025f, textContent = txt)
                        )
                    )
                    redoStack.clear()
                }
            }
        )
    }
    pendingNotePlacement?.let { (pIdx, pt) ->
        TextAnnotationDialog(
            title = "Add Comment",
            label = "Write your note…",
            onDismiss = { pendingNotePlacement = null },
            onConfirm = { txt ->
                pendingNotePlacement = null
                onAddAnnotation(
                    pIdx, AnnotationType.NOTE, 0xFFFDE047L, 0.004f, 1f, "[]",
                    pt.x, pt.y, 0.05f, 0.05f, txt
                ) { id ->
                    undoStack.add(
                        UndoAction.Added(
                            id,
                            AnnotationEntity(id, doc.id, pIdx, AnnotationType.NOTE.name, 0xFFFDE047L, x = pt.x, y = pt.y, width = 0.05f, height = 0.05f, textContent = txt)
                        )
                    )
                    redoStack.clear()
                }
            }
        )
    }
    editingNote?.let { note ->
        TextAnnotationDialog(
            title = "Comment (Page ${note.pageIndex + 1})",
            label = "Comment text",
            initialText = note.textContent,
            onDismiss = { editingNote = null },
            onDelete = {
                editingNote = null
                undoStack.add(UndoAction.Removed(note))
                onDeleteAnnotation(note.id)
            },
            onConfirm = { updated ->
                editingNote = null
                onUpdateAnnotation(note.copy(textContent = updated))
            }
        )
    }
}

@Composable
private fun ToolDockItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val bg = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
    val tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(21.dp))
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium),
            color = tint,
            maxLines = 1
        )
    }
}
