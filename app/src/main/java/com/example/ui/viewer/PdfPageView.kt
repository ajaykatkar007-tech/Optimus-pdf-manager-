package com.example.ui.viewer

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AnnotationEntity
import com.example.data.model.AnnotationType
import com.example.data.model.NormPoint
import com.example.data.model.ReadingTheme
import com.example.data.model.SignatureEntity
import com.example.data.model.ViewerTool
import com.example.data.pdf.PdfEngine
import com.example.ui.theme.NoteYellow
import com.example.ui.theme.NoteYellowBorder
import com.example.ui.theme.SignatureFontFamily
import com.example.util.Formatters
import java.io.File
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

fun readingThemeColorFilter(theme: ReadingTheme): ColorFilter? = when (theme) {
    ReadingTheme.LIGHT -> null
    ReadingTheme.SEPIA -> ColorFilter.colorMatrix(
        ColorMatrix(
            floatArrayOf(
                0.96f, 0f, 0f, 0f, 6f,
                0f, 0.90f, 0f, 0f, 2f,
                0f, 0f, 0.78f, 0f, -6f,
                0f, 0f, 0f, 1f, 0f
            )
        )
    )
    ReadingTheme.NIGHT -> ColorFilter.colorMatrix(
        ColorMatrix(
            floatArrayOf(
                -0.88f, 0f, 0f, 0f, 232f,
                0f, -0.88f, 0f, 0f, 232f,
                0f, 0f, -0.85f, 0f, 236f,
                0f, 0f, 0f, 1f, 0f
            )
        )
    )
}

@Composable
fun PdfPageSurface(
    filePath: String,
    pageIndex: Int,
    aspectRatio: Float,
    pdfEngine: PdfEngine,
    readingTheme: ReadingTheme,
    zoomHint: Float,
    annotations: List<AnnotationEntity>,
    signaturesById: Map<Long, SignatureEntity>,
    activeTool: ViewerTool,
    selectedColorArgb: Long,
    strokeWidthNorm: Float,
    onSingleTapRead: () -> Unit,
    onDoubleTapZoom: () -> Unit,
    onStrokeFinished: (AnnotationType, List<NormPoint>) -> Unit,
    onTapPlaceItem: (ViewerTool, NormPoint) -> Unit,
    onTapExistingNote: (AnnotationEntity) -> Unit,
    onEraseAnnotation: (AnnotationEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val safeRatio = aspectRatio.coerceIn(0.4f, 2.2f)
    val density = LocalDensity.current
    var bitmap by remember(filePath, pageIndex) { mutableStateOf<Bitmap?>(null) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(safeRatio)
            .shadow(4.dp, RoundedCornerShape(4.dp))
            .background(if (readingTheme == ReadingTheme.NIGHT) Color(0xFF1A1C20) else Color.White)
    ) {
        val pageWidthPx = with(density) { maxWidth.toPx() }
        val renderWidth = remember(pageWidthPx, zoomHint) {
            val scale = when {
                zoomHint >= 2.2f -> 2.0f
                zoomHint >= 1.3f -> 1.5f
                else -> 1.15f
            }
            (pageWidthPx * scale).roundToInt().coerceIn(720, 2000)
        }

        LaunchedEffect(filePath, pageIndex, renderWidth) {
            val file = File(filePath)
            if (file.exists()) {
                val rendered = pdfEngine.renderPage(file, pageIndex, renderWidth)
                if (rendered != null) bitmap = rendered
            }
        }

        val bmp = bitmap
        if (bmp != null && !bmp.isRecycled) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "PDF page ${pageIndex + 1}",
                contentScale = ContentScale.FillBounds,
                colorFilter = readingThemeColorFilter(readingTheme),
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(28.dp)
                )
            }
        }

        // Active live drawing stroke
        val draftPoints = remember { mutableStateListOf<NormPoint>() }

        // Render saved annotations
        AnnotationOverlay(
            annotations = annotations,
            signaturesById = signaturesById,
            draftPoints = draftPoints,
            activeTool = activeTool,
            selectedColorArgb = selectedColorArgb,
            strokeWidthNorm = strokeWidthNorm,
            modifier = Modifier.fillMaxSize()
        )

        // Overlay text & signature typed labels cleanly with Compose Text
        annotations.forEach { ann ->
            val type = runCatching { AnnotationType.valueOf(ann.type) }.getOrNull() ?: return@forEach
            if (type == AnnotationType.TEXT) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            start = maxWidth * ann.x.coerceIn(0f, 0.92f),
                            top = maxHeight * ann.y.coerceIn(0f, 0.94f)
                        )
                ) {
                    Text(
                        text = ann.textContent,
                        color = Color(ann.colorArgb.toInt()),
                        fontSize = 14.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            } else if (type == AnnotationType.SIGNATURE) {
                val sigId = ann.textContent.toLongOrNull()
                val sig = sigId?.let { signaturesById[it] }
                if (sig != null && sig.isTyped) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(
                                start = maxWidth * ann.x.coerceIn(0f, 0.85f),
                                top = maxHeight * ann.y.coerceIn(0f, 0.92f)
                            )
                    ) {
                        Text(
                            text = sig.typedText,
                            fontFamily = SignatureFontFamily,
                            fontSize = 28.sp,
                            color = Color(sig.colorArgb.toInt())
                        )
                    }
                }
            }
        }

        // Touch interaction layer
        val drawModifier = when (activeTool) {
            ViewerTool.SELECT -> Modifier.pointerInput(annotations, pageIndex) {
                detectTapGestures(
                    onDoubleTap = { onDoubleTapZoom() },
                    onTap = { pos ->
                        val nx = (pos.x / size.width).coerceIn(0f, 1f)
                        val ny = (pos.y / size.height).coerceIn(0f, 1f)
                        val hitNote = findNearestNote(annotations, nx, ny)
                        if (hitNote != null) onTapExistingNote(hitNote) else onSingleTapRead()
                    }
                )
            }
            ViewerTool.HIGHLIGHT, ViewerTool.UNDERLINE, ViewerTool.PEN -> Modifier.pointerInput(
                activeTool,
                selectedColorArgb,
                strokeWidthNorm,
                pageIndex
            ) {
                detectDragGestures(
                    onDragStart = { start ->
                        draftPoints.clear()
                        draftPoints.add(
                            NormPoint(
                                (start.x / size.width).coerceIn(0f, 1f),
                                (start.y / size.height).coerceIn(0f, 1f)
                            )
                        )
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        val nx = (change.position.x / size.width).coerceIn(0f, 1f)
                        val ny = (change.position.y / size.height).coerceIn(0f, 1f)
                        val last = draftPoints.lastOrNull()
                        if (last == null || hypot(nx - last.x, ny - last.y) > 0.004f) {
                            if (activeTool == ViewerTool.HIGHLIGHT || activeTool == ViewerTool.UNDERLINE) {
                                // Keep crisp straight horizontal stroke when highlighting/underlining
                                val startY = draftPoints.first().y
                                val snappedY = if (abs(ny - startY) < 0.045f) startY else ny
                                if (draftPoints.size == 1) draftPoints.add(NormPoint(nx, snappedY))
                                else draftPoints[1] = NormPoint(nx, snappedY)
                            } else {
                                draftPoints.add(NormPoint(nx, ny))
                            }
                        }
                    },
                    onDragEnd = {
                        if (draftPoints.size >= 2) {
                            val type = when (activeTool) {
                                ViewerTool.HIGHLIGHT -> AnnotationType.HIGHLIGHT
                                ViewerTool.UNDERLINE -> AnnotationType.UNDERLINE
                                else -> AnnotationType.FREEHAND
                            }
                            onStrokeFinished(type, draftPoints.toList())
                        }
                        draftPoints.clear()
                    },
                    onDragCancel = { draftPoints.clear() }
                )
            }
            ViewerTool.TEXT, ViewerTool.NOTE, ViewerTool.SIGN -> Modifier.pointerInput(activeTool, annotations, pageIndex) {
                detectTapGestures { pos ->
                    val nx = (pos.x / size.width).coerceIn(0.02f, 0.92f)
                    val ny = (pos.y / size.height).coerceIn(0.02f, 0.94f)
                    if (activeTool == ViewerTool.NOTE) {
                        val hit = findNearestNote(annotations, nx, ny)
                        if (hit != null) {
                            onTapExistingNote(hit)
                            return@detectTapGestures
                        }
                    }
                    onTapPlaceItem(activeTool, NormPoint(nx, ny))
                }
            }
            ViewerTool.ERASER -> Modifier.pointerInput(annotations, pageIndex) {
                detectTapGestures { pos ->
                    val nx = (pos.x / size.width).coerceIn(0f, 1f)
                    val ny = (pos.y / size.height).coerceIn(0f, 1f)
                    val target = findNearestAnnotation(annotations, nx, ny)
                    if (target != null) onEraseAnnotation(target)
                }
            }
        }

        Box(modifier = Modifier.fillMaxSize().then(drawModifier))

        // Tiny subtle page number watermark in bottom corner during editing
        if (activeTool != ViewerTool.SELECT) {
            Surface(
                color = Color.Black.copy(alpha = 0.45f),
                shape = RoundedCornerShape(4.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
            ) {
                Text(
                    text = "p.${pageIndex + 1}",
                    color = Color.White,
                    fontSize = 10.sp,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                )
            }
        }
    }
}

@Composable
private fun AnnotationOverlay(
    annotations: List<AnnotationEntity>,
    signaturesById: Map<Long, SignatureEntity>,
    draftPoints: List<NormPoint>,
    activeTool: ViewerTool,
    selectedColorArgb: Long,
    strokeWidthNorm: Float,
    modifier: Modifier = Modifier
) {
    val decodedPointsById = remember(annotations) {
        annotations.associate { it.id to Formatters.decodePoints(it.pointsJson) }
    }
    val decodedSigStrokesById = remember(annotations, signaturesById) {
        annotations
            .filter { it.type == AnnotationType.SIGNATURE.name }
            .associate { ann ->
                val sigId = ann.textContent.toLongOrNull()
                val sig = sigId?.let { signaturesById[it] }
                ann.id to Formatters.decodeStrokes(ann.pointsJson.ifBlank { sig?.strokesJson ?: "[]" })
            }
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        annotations.forEach { ann ->
            val type = runCatching { AnnotationType.valueOf(ann.type) }.getOrNull() ?: return@forEach
            val color = Color(ann.colorArgb.toInt()).copy(alpha = ann.alpha.coerceIn(0.15f, 1f))
            when (type) {
                AnnotationType.HIGHLIGHT, AnnotationType.UNDERLINE, AnnotationType.FREEHAND -> {
                    val pts = decodedPointsById[ann.id].orEmpty()
                    if (pts.size >= 2) {
                        val path = Path().apply {
                            moveTo(pts.first().x * w, pts.first().y * h)
                            for (i in 1 until pts.size) {
                                lineTo(pts[i].x * w, pts[i].y * h)
                            }
                        }
                        drawPath(
                            path = path,
                            color = color,
                            style = Stroke(
                                width = (ann.strokeWidth * w).coerceAtLeast(2f),
                                cap = if (type == AnnotationType.HIGHLIGHT) StrokeCap.Square else StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                    }
                }
                AnnotationType.NOTE -> {
                    val cx = ann.x * w
                    val cy = ann.y * h
                    val box = 26f
                    drawRoundRect(
                        color = NoteYellow,
                        topLeft = Offset(cx - box / 2, cy - box / 2),
                        size = Size(box, box),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                    drawRoundRect(
                        color = NoteYellowBorder,
                        topLeft = Offset(cx - box / 2, cy - box / 2),
                        size = Size(box, box),
                        cornerRadius = CornerRadius(6f, 6f),
                        style = Stroke(width = 2f)
                    )
                    drawLine(
                        color = Color(0xFF713F12),
                        start = Offset(cx - 7f, cy - 4f),
                        end = Offset(cx + 7f, cy - 4f),
                        strokeWidth = 2f,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = Color(0xFF713F12),
                        start = Offset(cx - 7f, cy + 3f),
                        end = Offset(cx + 4f, cy + 3f),
                        strokeWidth = 2f,
                        cap = StrokeCap.Round
                    )
                }
                AnnotationType.SIGNATURE -> {
                    val sigId = ann.textContent.toLongOrNull()
                    val sig = sigId?.let { signaturesById[it] }
                    if (sig == null || !sig.isTyped) {
                        val strokes = decodedSigStrokesById[ann.id].orEmpty()
                        val bx = ann.x * w
                        val by = ann.y * h
                        val bw = (ann.width * w).coerceAtLeast(90f)
                        val bh = (ann.height * h).coerceAtLeast(42f)
                        val ink = Color((sig?.colorArgb ?: ann.colorArgb).toInt())
                        strokes.forEach { stroke ->
                            if (stroke.size >= 2) {
                                val path = Path().apply {
                                    moveTo(bx + stroke.first().x * bw, by + stroke.first().y * bh)
                                    for (i in 1 until stroke.size) {
                                        lineTo(bx + stroke[i].x * bw, by + stroke[i].y * bh)
                                    }
                                }
                                drawPath(
                                    path = path,
                                    color = ink,
                                    style = Stroke(width = 3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                            }
                        }
                    }
                }
                AnnotationType.TEXT -> Unit
            }
        }

        // Draft stroke while actively drawing
        if (draftPoints.size >= 2) {
            val path = Path().apply {
                moveTo(draftPoints.first().x * w, draftPoints.first().y * h)
                for (i in 1 until draftPoints.size) {
                    lineTo(draftPoints[i].x * w, draftPoints[i].y * h)
                }
            }
            val draftAlpha = if (activeTool == ViewerTool.HIGHLIGHT) 0.38f else 1f
            val draftWidth = when (activeTool) {
                ViewerTool.HIGHLIGHT -> 0.032f
                ViewerTool.UNDERLINE -> 0.0045f
                else -> strokeWidthNorm
            }
            drawPath(
                path = path,
                color = Color(selectedColorArgb.toInt()).copy(alpha = draftAlpha),
                style = Stroke(
                    width = (draftWidth * w).coerceAtLeast(2.5f),
                    cap = if (activeTool == ViewerTool.HIGHLIGHT) StrokeCap.Square else StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }
    }
}

private fun findNearestNote(annotations: List<AnnotationEntity>, nx: Float, ny: Float): AnnotationEntity? {
    return annotations.firstOrNull { ann ->
        ann.type == AnnotationType.NOTE.name && hypot(ann.x - nx, ann.y - ny) < 0.065f
    }
}

private fun findNearestAnnotation(annotations: List<AnnotationEntity>, nx: Float, ny: Float): AnnotationEntity? {
    return annotations.reversed().firstOrNull { ann ->
        when (runCatching { AnnotationType.valueOf(ann.type) }.getOrNull()) {
            AnnotationType.NOTE -> hypot(ann.x - nx, ann.y - ny) < 0.07f
            AnnotationType.TEXT -> nx in (ann.x - 0.03f)..(ann.x + 0.30f) && ny in (ann.y - 0.02f)..(ann.y + 0.08f)
            AnnotationType.SIGNATURE -> nx in (ann.x - 0.02f)..(ann.x + ann.width + 0.02f) && ny in (ann.y - 0.02f)..(ann.y + ann.height + 0.02f)
            AnnotationType.HIGHLIGHT, AnnotationType.UNDERLINE, AnnotationType.FREEHAND -> {
                val pts = Formatters.decodePoints(ann.pointsJson)
                pts.any { hypot(it.x - nx, it.y - ny) < 0.055f } ||
                    (pts.size == 2 && isNearSegment(nx, ny, pts[0], pts[1], 0.045f))
            }
            null -> false
        }
    }
}

private fun isNearSegment(px: Float, py: Float, a: NormPoint, b: NormPoint, threshold: Float): Boolean {
    val dx = b.x - a.x
    val dy = b.y - a.y
    val lenSq = dx * dx + dy * dy
    if (lenSq < 1e-6f) return hypot(px - a.x, py - a.y) < threshold
    val t = (((px - a.x) * dx + (py - a.y) * dy) / lenSq).coerceIn(0f, 1f)
    val projX = a.x + t * dx
    val projY = a.y + t * dy
    return hypot(px - projX, py - projY) < threshold
}
