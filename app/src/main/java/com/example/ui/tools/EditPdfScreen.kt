package com.example.ui.tools

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Comment
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FormatAlignCenter
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.PdfDocumentEntity
import com.example.data.pdf.EditableTextBlock
import com.example.data.pdf.PdfEngine
import com.example.data.pdf.PdfFontFamily
import com.example.data.pdf.PdfTextEditor
import com.example.data.pdf.TextAlignMode
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.EditorialBlue
import java.io.File
import java.util.UUID
import kotlin.math.roundToInt

private val AcrobatBarDark = Color(0xFF232427)
private val AcrobatCanvasDark = Color(0xFF33353A)
private val AcrobatRailDark = Color(0xFF2B2D31)
private val AcrobatBorderMuted = Color(0xFF7B818C)

private data class EditHistorySnapshot(
    val pageIndex: Int,
    val previousList: List<EditableTextBlock>
)

@Composable
fun EditPdfScreen(
    doc: PdfDocumentEntity,
    pdfEngine: PdfEngine,
    initialPage: Int = 0,
    onBack: () -> Unit,
    onSwitchToAnnotate: () -> Unit = onBack,
    onSwitchToSign: () -> Unit = onBack,
    onSave: (editsByPage: Map<Int, List<EditableTextBlock>>, overwriteOriginal: Boolean, newCopyTitle: String) -> Unit
) {
    val focusManager = LocalFocusManager.current
    var currentPage by remember(doc.id) {
        mutableIntStateOf(initialPage.coerceIn(0, (doc.pageCount - 1).coerceAtLeast(0)))
    }
    var pageBitmap by remember(doc.id, currentPage) { mutableStateOf<Bitmap?>(null) }
    var pageAspect by remember(doc.id, currentPage) { mutableFloatStateOf(0.707f) }
    var isScanningPage by remember(doc.id, currentPage) { mutableStateOf(true) }

    val blocksByPage = remember(doc.id) { mutableStateMapOf<Int, List<EditableTextBlock>>() }
    val undoStack = remember(doc.id) { mutableStateListOf<EditHistorySnapshot>() }
    val redoStack = remember(doc.id) { mutableStateListOf<EditHistorySnapshot>() }

    var selectedBlockId by remember { mutableStateOf<String?>(null) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var showColorStrip by remember { mutableStateOf(false) }

    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }

    val currentBlocks = blocksByPage[currentPage].orEmpty()
    val selectedBlock = remember(currentBlocks, selectedBlockId) {
        currentBlocks.firstOrNull { it.id == selectedBlockId }
    }
    val totalModified = blocksByPage.values.sumOf { list -> list.count { it.isModified } }

    LaunchedEffect(doc.id, doc.filePath, currentPage) {
        isScanningPage = true
        val file = File(doc.filePath)
        val bmp = pdfEngine.renderPage(file, currentPage, 1360)
        pageBitmap = bmp
        if (bmp != null && bmp.height > 0) {
            pageAspect = bmp.width.toFloat() / bmp.height.toFloat()
        }
        if (blocksByPage[currentPage] == null) {
            blocksByPage[currentPage] = PdfTextEditor.extractEditableBlocks(file, currentPage, pdfEngine)
        }
        isScanningPage = false
    }

    fun pushHistoryForCurrentPage() {
        val snap = blocksByPage[currentPage]?.toList() ?: return
        undoStack.add(EditHistorySnapshot(currentPage, snap))
        if (undoStack.size > 40) undoStack.removeAt(0)
        redoStack.clear()
    }

    fun updateBlock(updated: EditableTextBlock, recordHistory: Boolean = false) {
        if (recordHistory) pushHistoryForCurrentPage()
        val list = blocksByPage[currentPage].orEmpty().toMutableList()
        val idx = list.indexOfFirst { it.id == updated.id }
        if (idx >= 0) list[idx] = updated else list.add(updated)
        blocksByPage[currentPage] = list
    }

    fun addNewTextBlock() {
        pushHistoryForCurrentPage()
        val template = currentBlocks.firstOrNull { !it.isNewBlock }
        val newId = "new_${UUID.randomUUID()}"
        val newBlock = EditableTextBlock(
            id = newId,
            pageIndex = currentPage,
            originalLines = emptyList(),
            originalText = "",
            editedText = "Type here",
            normX = 0.14f,
            normY = 0.22f,
            normWidth = 0.56f,
            normHeight = 0.045f,
            baselineNormY = 0.25f,
            lineStepPt = (template?.originalFontSizePt ?: 12f) * 1.24f,
            pageWidthPt = template?.pageWidthPt ?: 595f,
            pageHeightPt = template?.pageHeightPt ?: 842f,
            fontName = template?.fontName ?: "Helvetica",
            originalFontNameRaw = "",
            originalFontFamily = template?.originalFontFamily ?: PdfFontFamily.SANS,
            fontFamily = template?.fontFamily ?: PdfFontFamily.SANS,
            originalIsBold = false,
            isBold = false,
            originalIsItalic = false,
            isItalic = false,
            originalFontSizePt = template?.originalFontSizePt ?: 12f,
            fontSizePt = template?.originalFontSizePt ?: 12f,
            originalTextColorArgb = template?.originalTextColorArgb ?: 0xFF1B1C1EL,
            textColorArgb = template?.originalTextColorArgb ?: 0xFF1B1C1EL,
            backgroundColorArgb = 0xFFFFFFFFL,
            alignment = TextAlignMode.LEFT,
            isNewBlock = true
        )
        val list = currentBlocks.toMutableList()
        list.add(newBlock)
        blocksByPage[currentPage] = list
        selectedBlockId = newId
    }

    fun deleteSelectedBlock() {
        val block = selectedBlock ?: return
        pushHistoryForCurrentPage()
        if (block.isNewBlock) {
            blocksByPage[currentPage] = currentBlocks.filterNot { it.id == block.id }
        } else {
            updateBlock(block.copy(isDeleted = true), recordHistory = false)
        }
        selectedBlockId = null
        focusManager.clearFocus()
    }

    fun undo() {
        val last = undoStack.removeLastOrNull() ?: return
        val cur = blocksByPage[last.pageIndex]?.toList().orEmpty()
        redoStack.add(EditHistorySnapshot(last.pageIndex, cur))
        blocksByPage[last.pageIndex] = last.previousList
        if (currentPage != last.pageIndex) currentPage = last.pageIndex
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        val cur = blocksByPage[next.pageIndex]?.toList().orEmpty()
        undoStack.add(EditHistorySnapshot(next.pageIndex, cur))
        blocksByPage[next.pageIndex] = next.previousList
        if (currentPage != next.pageIndex) currentPage = next.pageIndex
    }

    BackHandler {
        when {
            selectedBlockId != null -> {
                selectedBlockId = null
                showColorStrip = false
                focusManager.clearFocus()
            }
            totalModified > 0 -> showDiscardDialog = true
            else -> onBack()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AcrobatCanvasDark)
            .imePadding()
            .testTag("edit_pdf_screen")
    ) {
        // Acrobat-inspired Dark Charcoal Top Header Bar (matches user screenshot!)
        Surface(
            color = AcrobatBarDark,
            shadowElevation = 4.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        if (totalModified > 0) showDiscardDialog = true else onBack()
                    }
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White
                    )
                }

                // Compact crimson PDF badge matching screenshot's top-left mark
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(CrimsonPrimary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Description,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = doc.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Surface(
                            color = Color.White.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = "PDF",
                                color = Color(0xFFD0D4DC),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Text(
                        text = if (totalModified > 0) "$totalModified edit${if (totalModified == 1) "" else "s"} • Tap Save when ready"
                        else "Tap any text block to edit inline",
                        fontSize = 11.sp,
                        color = if (totalModified > 0) Color(0xFF7CB7FF) else Color(0xFFA0A6B0),
                        maxLines = 1
                    )
                }

                IconButton(onClick = { undo() }, enabled = undoStack.isNotEmpty()) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Undo,
                        contentDescription = "Undo",
                        tint = if (undoStack.isNotEmpty()) Color.White else Color.White.copy(alpha = 0.35f),
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(onClick = { redo() }, enabled = redoStack.isNotEmpty()) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Redo,
                        contentDescription = "Redo",
                        tint = if (redoStack.isNotEmpty()) Color.White else Color.White.copy(alpha = 0.35f),
                        modifier = Modifier.size(20.dp)
                    )
                }

                OutlinedButton(
                    onClick = {
                        selectedBlockId = null
                        focusManager.clearFocus()
                        showSaveDialog = true
                    },
                    enabled = totalModified > 0,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(
                        1.dp,
                        if (totalModified > 0) Color.White else Color.White.copy(alpha = 0.3f)
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = Color.White,
                        disabledContentColor = Color.White.copy(alpha = 0.4f)
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier
                        .padding(start = 2.dp)
                        .testTag("edit_pdf_save_btn")
                ) {
                    Text("Save", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
            }
        }

        // Main Workspace (Dark Slate Canvas + Floating Left Tool Rail + Interactive White PDF Sheet)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(AcrobatCanvasDark)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    if (selectedBlockId != null) {
                        selectedBlockId = null
                        showColorStrip = false
                        focusManager.clearFocus()
                    }
                }
        ) {
            // Zoomable PDF Paper Area
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val next = (zoomScale * zoom).coerceIn(1f, 3.8f)
                            zoomScale = next
                            if (next > 1.03f) {
                                val maxX = size.width * (next - 1f) / 2f
                                val maxY = size.height * (next - 1f) / 2f
                                panX = (panX + pan.x).coerceIn(-maxX, maxX)
                                panY = (panY + pan.y).coerceIn(-maxY, maxY)
                            } else {
                                panX = 0f
                                panY = 0f
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .padding(start = 52.dp, end = 10.dp, top = 12.dp, bottom = 12.dp)
                        .fillMaxWidth()
                        .aspectRatio(pageAspect.coerceIn(0.4f, 2.2f))
                        .graphicsLayer {
                            scaleX = zoomScale
                            scaleY = zoomScale
                            translationX = panX
                            translationY = panY
                        }
                        .shadow(8.dp, RoundedCornerShape(2.dp))
                        .background(Color.White)
                        .pointerInput(currentBlocks) {
                            // Fallback: a tap that misses every box (gaps between lines,
                            // thin text, empty margins) selects the nearest block instead
                            // of doing nothing.
                            detectTapGestures { pos ->
                                if (currentBlocks.isEmpty()) return@detectTapGestures
                                val nx = (pos.x / size.width).coerceIn(0f, 1f)
                                val ny = (pos.y / size.height).coerceIn(0f, 1f)
                                val nearest = currentBlocks.minByOrNull { b ->
                                    val dx = when {
                                        nx < b.normX -> b.normX - nx
                                        nx > b.normX + b.normWidth -> nx - (b.normX + b.normWidth)
                                        else -> 0f
                                    }
                                    val dy = when {
                                        ny < b.normY -> b.normY - ny
                                        ny > b.normY + b.normHeight -> ny - (b.normY + b.normHeight)
                                        else -> 0f
                                    }
                                    dx * dx + dy * dy
                                }
                                if (nearest != null && nearest.id != selectedBlockId) {
                                    pushHistoryForCurrentPage()
                                    selectedBlockId = nearest.id
                                    showColorStrip = false
                                }
                            }
                        }
                ) {
                    val canvasW = maxWidth
                    val canvasH = maxHeight

                    val bmp = pageBitmap
                    if (bmp != null && !bmp.isRecycled) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Editable PDF page ${currentPage + 1}",
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(5f, 4f), 0f) }
                    val pageWidthPt = currentBlocks.firstOrNull { it.pageWidthPt > 0f }?.pageWidthPt ?: 595f
                    val ptToDp = canvasW.value / pageWidthPt

                    currentBlocks.forEach { block ->
                        val isSelected = block.id == selectedBlockId
                        val isMod = block.isModified

                        val bx = (canvasW.value * block.normX).dp
                        val by = (canvasH.value * block.normY).dp
                        // Exactly the size of the text run. The old minimums (30dp x 16dp)
                        // made neighbouring boxes overlap, so a tap landed on whichever
                        // box happened to be drawn last instead of the one under the finger.
                        val bw = (canvasW.value * block.normWidth).dp.coerceAtLeast(4.dp)
                        val bh = (canvasH.value * block.normHeight).dp.coerceAtLeast(6.dp)

                        val effectiveWidth = if (isSelected) (bw + 10.dp) else bw
                        val effectiveHeight = if (isSelected) (bh + 4.dp) else bh

                        Box(
                            modifier = Modifier
                                .offset { IntOffset(bx.roundToPx(), by.roundToPx()) }
                                .size(width = effectiveWidth, height = effectiveHeight)
                                .drawBehind {
                                    // Mask each extracted source line independently.
                                    // A single rectangle for a multi-line block can cover table
                                    // borders, neighbouring rows, and large blank regions.
                                    if ((isMod || isSelected) && !block.isNewBlock) {
                                        val maskColor = Color(block.backgroundColorArgb.toInt())
                                        val blockW = block.normWidth.coerceAtLeast(0.001f)
                                        val blockH = block.normHeight.coerceAtLeast(0.001f)
                                        val padX = 0.35.dp.toPx()
                                        val padY = 0.15.dp.toPx()

                                        if (block.originalLines.isNotEmpty()) {
                                            block.originalLines.forEach { line ->
                                                val left = ((line.normX - block.normX) / blockW) * size.width
                                                val top = ((line.normY - block.normY) / blockH) * size.height
                                                val width = (line.normWidth / blockW) * size.width
                                                val height = (line.normHeight / blockH) * size.height

                                                val maskLeft = (left - padX).coerceIn(0f, size.width)
                                                val maskTop = (top - padY).coerceIn(0f, size.height)
                                                val maskRight = (left + width + padX).coerceIn(maskLeft, size.width)
                                                val maskBottom = (top + height + padY).coerceIn(maskTop, size.height)

                                                if (maskRight > maskLeft && maskBottom > maskTop) {
                                                    drawRect(
                                                        color = maskColor,
                                                        topLeft = Offset(maskLeft, maskTop),
                                                        size = androidx.compose.ui.geometry.Size(
                                                            maskRight - maskLeft,
                                                            maskBottom - maskTop
                                                        )
                                                    )
                                                }
                                            }
                                        } else {
                                            drawRect(color = maskColor)
                                        }
                                    }
                                    // Acrobat-style: the page stays clean until you tap a line.
                                    // Drawing every detected block turned the page into a grid
                                    // of boxes and made it hard to see the text at all.
                                    if (isSelected || isMod || block.isDeleted) {
                                        val strokeColor = when {
                                            isSelected -> EditorialBlue
                                            block.isDeleted -> CrimsonPrimary
                                            else -> Color(0xFF0E8A4F)
                                        }
                                        drawRect(
                                            color = strokeColor,
                                            style = Stroke(
                                                width = if (isSelected) 2.2f else 1.25f,
                                                pathEffect = if (isSelected) null else dashEffect
                                            )
                                        )
                                    }
                                    // Tiny crisp Acrobat selection corner handles when active
                                    if (isSelected) {
                                        val hs = 5f
                                        val corners = listOf(
                                            Offset(0f, 0f),
                                            Offset(size.width, 0f),
                                            Offset(0f, size.height),
                                            Offset(size.width, size.height)
                                        )
                                        corners.forEach { c ->
                                            drawCircle(color = Color.White, radius = hs, center = c)
                                            drawCircle(
                                                color = EditorialBlue,
                                                radius = hs,
                                                center = c,
                                                style = Stroke(width = 1.6f)
                                            )
                                        }
                                    }
                                }
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    if (selectedBlockId != block.id) {
                                        pushHistoryForCurrentPage()
                                        selectedBlockId = block.id
                                        showColorStrip = false
                                    }
                                }
                        ) {
                            if (isSelected && !block.isDeleted) {
                                InlineRichEditableField(
                                    block = block,
                                    ptToDp = ptToDp,
                                    onTextChange = { newText ->
                                        updateBlock(block.copy(editedText = newText), recordHistory = false)
                                    }
                                )
                            } else if (isMod && !block.isDeleted) {
                                RichBlockPreviewText(
                                    block = block,
                                    ptToDp = ptToDp
                                )
                            }
                        }
                    }

                    if (isScanningPage) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.White.copy(alpha = 0.55f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = AcrobatBarDark,
                                shadowElevation = 4.dp
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator(
                                        color = EditorialBlue,
                                        strokeWidth = 2.5.dp,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        "Detecting text blocks & fonts…",
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Sleek Floating Left Mini Tool Rail (exact match to screenshot!)
            Surface(
                color = AcrobatRailDark.copy(alpha = 0.96f),
                shape = RoundedCornerShape(12.dp),
                shadowElevation = 6.dp,
                border = BorderStroke(0.6.dp, Color.White.copy(alpha = 0.1f)),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 6.dp, top = 16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 4.dp, horizontal = 3.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    MiniRailButton(
                        icon = Icons.Filled.NearMe,
                        contentDescription = "Select and edit PDF text",
                        active = true,
                        onClick = { /* Already in inline Edit mode */ }
                    )
                    MiniRailButton(
                        icon = Icons.Filled.TextFields,
                        contentDescription = "Add new text box",
                        active = false,
                        onClick = { addNewTextBlock() }
                    )
                    MiniRailButton(
                        icon = Icons.Filled.Comment,
                        contentDescription = "Comments mode",
                        active = false,
                        onClick = onSwitchToAnnotate
                    )
                    MiniRailButton(
                        icon = Icons.Filled.Edit,
                        contentDescription = "Draw and highlight",
                        active = false,
                        onClick = onSwitchToAnnotate
                    )
                    MiniRailButton(
                        icon = Icons.Filled.Draw,
                        contentDescription = "Fill and Sign",
                        active = false,
                        onClick = onSwitchToSign
                    )
                }
            }

            // Zoom reset badge
            if (zoomScale > 1.18f) {
                Surface(
                    color = AcrobatBarDark.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 12.dp, end = 12.dp)
                        .clickable { zoomScale = 1f; panX = 0f; panY = 0f }
                ) {
                    Text(
                        text = "${(zoomScale * 100).toInt()}% • Reset",
                        color = Color(0xFF7CB7FF),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Contextual Inline Format Bar (shown above keyboard when a text block is selected!)
        AnimatedVisibility(
            visible = selectedBlock != null,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut()
        ) {
            selectedBlock?.let { block ->
                Surface(
                    color = AcrobatBarDark,
                    shadowElevation = 8.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(vertical = 6.dp)
                    ) {
                        // Optional color swatch row
                        AnimatedVisibility(visible = showColorStrip) {
                            val colors = remember(block.originalTextColorArgb) {
                                listOf(
                                    block.originalTextColorArgb,
                                    0xFF1B1C1EL,
                                    0xFFD9231FL,
                                    0xFF1473E6L,
                                    0xFF0E8A4FL,
                                    0xFF7B3FE4L,
                                    0xFFFFFFFFL
                                ).distinct()
                            }
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(colors) { argb ->
                                    val sel = block.textColorArgb == argb
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(Color(argb.toInt()))
                                            .border(
                                                if (sel) 2.dp else 1.dp,
                                                if (sel) EditorialBlue else Color.White.copy(alpha = 0.5f),
                                                CircleShape
                                            )
                                            .clickable {
                                                updateBlock(
                                                    block.copy(
                                                        textColorArgb = argb,
                                                        hasExplicitColorOverride = true
                                                    ),
                                                    recordHistory = true
                                                )
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (sel) {
                                            val lum = Color(argb.toInt()).let {
                                                it.red * 0.299f + it.green * 0.587f + it.blue * 0.114f
                                            }
                                            Icon(
                                                Icons.Filled.Check,
                                                contentDescription = null,
                                                tint = if (lum > 0.6f) Color.Black else Color.White,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Original font match pill + quick action buttons
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (block.isNewBlock) "New text box" else "Original: ${block.originalStyleSummary}",
                                color = Color(0xFF9AC5FF),
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = {
                                    selectedBlockId = null
                                    showColorStrip = false
                                    focusManager.clearFocus()
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                            ) {
                                Text("Done", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }

                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            item {
                                FormatChipButton(
                                    label = block.fontFamily.label,
                                    selected = block.hasExplicitFontOverride,
                                    onClick = {
                                        val next = PdfFontFamily.entries[(block.fontFamily.ordinal + 1) % PdfFontFamily.entries.size]
                                        updateBlock(
                                            block.copy(fontFamily = next, hasExplicitFontOverride = true),
                                            recordHistory = true
                                        )
                                    }
                                )
                            }
                            item {
                                FormatIconButton(
                                    icon = Icons.Filled.FormatBold,
                                    contentDescription = "Bold",
                                    selected = block.isBold,
                                    onClick = {
                                        updateBlock(
                                            block.copy(isBold = !block.isBold, hasExplicitBoldOverride = true),
                                            recordHistory = true
                                        )
                                    }
                                )
                            }
                            item {
                                FormatIconButton(
                                    icon = Icons.Filled.FormatItalic,
                                    contentDescription = "Italic",
                                    selected = block.isItalic,
                                    onClick = {
                                        updateBlock(
                                            block.copy(isItalic = !block.isItalic, hasExplicitItalicOverride = true),
                                            recordHistory = true
                                        )
                                    }
                                )
                            }
                            item {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color.White.copy(alpha = 0.1f))
                                        .padding(horizontal = 2.dp)
                                ) {
                                    IconButton(
                                        onClick = {
                                            updateBlock(
                                                block.copy(
                                                    fontSizePt = (block.fontSizePt - 0.5f).coerceAtLeast(6f),
                                                    hasExplicitSizeOverride = true
                                                ),
                                                recordHistory = true
                                            )
                                        },
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Icon(Icons.Filled.Remove, contentDescription = "Smaller", tint = Color.White, modifier = Modifier.size(16.dp))
                                    }
                                    Text(
                                        text = "${"%.0f".format(block.fontSizePt)}",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    IconButton(
                                        onClick = {
                                            updateBlock(
                                                block.copy(
                                                    fontSizePt = (block.fontSizePt + 0.5f).coerceAtMost(72f),
                                                    hasExplicitSizeOverride = true
                                                ),
                                                recordHistory = true
                                            )
                                        },
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Icon(Icons.Filled.Add, contentDescription = "Larger", tint = Color.White, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                            item {
                                // Color dot trigger
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (showColorStrip) EditorialBlue.copy(alpha = 0.3f) else Color.Transparent)
                                        .clickable { showColorStrip = !showColorStrip },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(Color(block.textColorArgb.toInt()))
                                            .border(1.5.dp, Color.White, CircleShape)
                                    )
                                }
                            }
                            item {
                                val nextAlignIcon = when (block.alignment) {
                                    TextAlignMode.LEFT -> Icons.AutoMirrored.Filled.FormatAlignLeft
                                    TextAlignMode.CENTER -> Icons.Filled.FormatAlignCenter
                                    TextAlignMode.RIGHT -> Icons.AutoMirrored.Filled.FormatAlignRight
                                }
                                FormatIconButton(
                                    icon = nextAlignIcon,
                                    contentDescription = "Text alignment",
                                    selected = block.alignment != TextAlignMode.LEFT,
                                    onClick = {
                                        val next = TextAlignMode.entries[(block.alignment.ordinal + 1) % TextAlignMode.entries.size]
                                        updateBlock(block.copy(alignment = next), recordHistory = true)
                                    }
                                )
                            }
                            if (!block.isNewBlock) {
                                item {
                                    FormatIconButton(
                                        icon = Icons.Filled.RestartAlt,
                                        contentDescription = "Reset text and style",
                                        selected = false,
                                        onClick = {
                                            updateBlock(
                                                block.copy(
                                                    editedText = block.originalText,
                                                    fontFamily = block.originalFontFamily,
                                                    isBold = block.originalIsBold,
                                                    isItalic = block.originalIsItalic,
                                                    fontSizePt = block.originalFontSizePt,
                                                    textColorArgb = block.originalTextColorArgb,
                                                    alignment = TextAlignMode.LEFT,
                                                    hasExplicitFontOverride = false,
                                                    hasExplicitBoldOverride = false,
                                                    hasExplicitItalicOverride = false,
                                                    hasExplicitSizeOverride = false,
                                                    hasExplicitColorOverride = false,
                                                    isDeleted = false
                                                ),
                                                recordHistory = true
                                            )
                                        }
                                    )
                                }
                            }
                            item {
                                FormatIconButton(
                                    icon = Icons.Filled.DeleteOutline,
                                    contentDescription = "Delete block",
                                    selected = false,
                                    tint = Color(0xFFFF7A76),
                                    onClick = { deleteSelectedBlock() }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bottom Page Switcher Bar (shown when no block is actively focused)
        AnimatedVisibility(visible = selectedBlock == null) {
            Surface(
                color = AcrobatBarDark,
                shadowElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { if (currentPage > 0) currentPage-- },
                            enabled = currentPage > 0
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = "Previous page",
                                tint = if (currentPage > 0) Color.White else Color.White.copy(alpha = 0.3f)
                            )
                        }
                        Text(
                            text = "Page ${currentPage + 1} / ${doc.pageCount}",
                            color = Color.White,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        IconButton(
                            onClick = { if (currentPage < doc.pageCount - 1) currentPage++ },
                            enabled = currentPage < doc.pageCount - 1
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Next page",
                                tint = if (currentPage < doc.pageCount - 1) Color.White else Color.White.copy(alpha = 0.3f)
                            )
                        }
                    }

                    Text(
                        text = "${currentBlocks.size} boxes detected",
                        color = Color(0xFFB0B6C2),
                        fontSize = 12.sp
                    )
                }
            }
        }
    }

    if (showSaveDialog) {
        SaveEditedPdfDialog(
            docTitle = doc.title,
            editCount = totalModified,
            onDismiss = { showSaveDialog = false },
            onSaveCopy = { copyName ->
                showSaveDialog = false
                onSave(blocksByPage.toMap(), false, copyName)
            },
            onOverwrite = {
                showSaveDialog = false
                onSave(blocksByPage.toMap(), true, doc.title)
            }
        )
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text("Discard unsaved edits?") },
            text = { Text("You have $totalModified unsaved text change${if (totalModified == 1) "" else "s"} on this PDF.") },
            confirmButton = {
                Button(
                    onClick = { showDiscardDialog = false; onBack() },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary)
                ) {
                    Text("Discard")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) { Text("Keep Editing") }
            }
        )
    }
}

@Composable
private fun InlineRichEditableField(
    block: EditableTextBlock,
    ptToDp: Float,
    onTextChange: (String) -> Unit
) {
    val focusRequester = remember(block.id) { FocusRequester() }
    LaunchedEffect(block.id) {
        runCatching { focusRequester.requestFocus() }
    }

    val composeFamily = when (block.fontFamily) {
        PdfFontFamily.SANS -> FontFamily.SansSerif
        PdfFontFamily.SERIF -> FontFamily.Serif
        PdfFontFamily.MONO -> FontFamily.Monospace
    }
    val baseSizeSp = (block.fontSizePt * ptToDp).coerceIn(6f, 42f).sp
    val lineStepSp = (block.lineStepPt * ptToDp).coerceAtLeast(block.fontSizePt * ptToDp * 1.18f).coerceIn(7f, 52f).sp

    val richTransformation = remember(
        block.editedText,
        block.originalLines,
        block.fontFamily,
        block.isBold,
        block.isItalic,
        block.fontSizePt,
        block.textColorArgb,
        block.hasExplicitFontOverride,
        block.hasExplicitBoldOverride,
        block.hasExplicitItalicOverride,
        block.hasExplicitSizeOverride,
        block.hasExplicitColorOverride,
        ptToDp
    ) {
        VisualTransformation { _ ->
            val annotated = buildRichAnnotatedString(block, ptToDp)
            TransformedText(annotated, OffsetMapping.Identity)
        }
    }

    BasicTextField(
        value = block.editedText,
        onValueChange = onTextChange,
        textStyle = TextStyle(
            color = Color(block.textColorArgb.toInt()),
            fontFamily = composeFamily,
            fontWeight = if (block.isBold) FontWeight.Bold else FontWeight.Normal,
            fontStyle = if (block.isItalic) FontStyle.Italic else FontStyle.Normal,
            fontSize = baseSizeSp,
            lineHeight = lineStepSp,
            textAlign = when (block.alignment) {
                TextAlignMode.LEFT -> TextAlign.Start
                TextAlignMode.CENTER -> TextAlign.Center
                TextAlignMode.RIGHT -> TextAlign.End
            }
        ),
        cursorBrush = SolidColor(EditorialBlue),
        visualTransformation = richTransformation,
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focusRequester)
            .testTag("inline_pdf_editor_field")
    )
}

@Composable
private fun RichBlockPreviewText(
    block: EditableTextBlock,
    ptToDp: Float
) {
    val annotated = remember(block, ptToDp) { buildRichAnnotatedString(block, ptToDp) }
    val lineStepSp = (block.lineStepPt * ptToDp).coerceAtLeast(block.fontSizePt * ptToDp * 1.18f).coerceIn(7f, 52f).sp
    Text(
        text = annotated,
        lineHeight = lineStepSp,
        textAlign = when (block.alignment) {
            TextAlignMode.LEFT -> TextAlign.Start
            TextAlignMode.CENTER -> TextAlign.Center
            TextAlignMode.RIGHT -> TextAlign.End
        },
        modifier = Modifier.fillMaxWidth()
    )
}

private fun buildRichAnnotatedString(block: EditableTextBlock, ptToDp: Float): AnnotatedString {
    val styledLines = block.resolveStyledLines()
    return buildAnnotatedString {
        styledLines.forEachIndexed { lineIdx, spans ->
            if (lineIdx > 0) append("\n")
            spans.forEach { sp ->
                val fam = when (sp.fontFamily) {
                    PdfFontFamily.SANS -> FontFamily.SansSerif
                    PdfFontFamily.SERIF -> FontFamily.Serif
                    PdfFontFamily.MONO -> FontFamily.Monospace
                }
                pushStyle(
                    SpanStyle(
                        color = Color(sp.textColorArgb.toInt()),
                        fontFamily = fam,
                        fontWeight = if (sp.isBold) FontWeight.Bold else FontWeight.Normal,
                        fontStyle = if (sp.isItalic) FontStyle.Italic else FontStyle.Normal,
                        fontSize = (sp.fontSizePt * ptToDp).coerceIn(6f, 42f).sp
                    )
                )
                append(sp.text)
                pop()
            }
        }
    }
}

@Composable
private fun MiniRailButton(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (active) EditorialBlue else Color.Transparent,
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (active) Color.White else Color(0xFFD0D5DD),
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

@Composable
private fun FormatChipButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (selected) EditorialBlue.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.1f),
        border = if (selected) BorderStroke(1.dp, EditorialBlue) else null,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
        )
    }
}

@Composable
private fun FormatIconButton(
    icon: ImageVector,
    contentDescription: String,
    selected: Boolean,
    tint: Color = Color.White,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (selected) EditorialBlue.copy(alpha = 0.38f) else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, EditorialBlue) else null,
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

@Composable
private fun SaveEditedPdfDialog(
    docTitle: String,
    editCount: Int,
    onDismiss: () -> Unit,
    onSaveCopy: (String) -> Unit,
    onOverwrite: () -> Unit
) {
    var copyTitle by remember(docTitle) { mutableStateOf("$docTitle (Edited)") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Save Edited PDF") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Save $editCount text edit${if (editCount == 1) "" else "s"} preserving original fonts, bold/italic styles, colors, and table layout.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = copyTitle,
                    onValueChange = { copyTitle = it },
                    label = { Text("New copy name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSaveCopy(copyTitle.ifBlank { "$docTitle (Edited)" }) },
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary)
            ) {
                Text("Save Copy")
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onOverwrite) { Text("Replace Original") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}
