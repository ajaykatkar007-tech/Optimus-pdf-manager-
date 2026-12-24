package com.example.data.pdf

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.Typeface
import androidx.core.graphics.createBitmap
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream.AppendMode
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDFont
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.font.encoding.WinAnsiEncoding
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class PdfFontFamily(val label: String) {
    SANS("Sans"),
    SERIF("Serif"),
    MONO("Mono")
}

enum class TextAlignMode(val label: String) {
    LEFT("Left"),
    CENTER("Center"),
    RIGHT("Right")
}

/** A contiguous style run within a line (e.g. "Pincode: " regular + "421306" bold). */
data class StyledSpan(
    val text: String,
    val fontFamily: PdfFontFamily,
    val isBold: Boolean,
    val isItalic: Boolean,
    val fontSizePt: Float,
    val textColorArgb: Long,
    val rawFontName: String = "",
    val cleanFontName: String = ""
)

/** A single visual line inside a multi-line editable text box. */
data class ExtractedLine(
    val spans: List<StyledSpan>,
    val normX: Float,
    val normY: Float,
    val normWidth: Float,
    val normHeight: Float,
    val baselineNormY: Float
) {
    val fullText: String get() = spans.joinToString("") { it.text }
    val dominantSpan: StyledSpan get() = spans.maxByOrNull { it.text.trim().length } ?: spans.first()
}

data class EditableTextBlock(
    val id: String,
    val pageIndex: Int,
    val originalLines: List<ExtractedLine>,
    val originalText: String,
    val editedText: String,
    val normX: Float,
    val normY: Float,
    val normWidth: Float,
    val normHeight: Float,
    val baselineNormY: Float,
    val lineStepPt: Float,
    val pageWidthPt: Float,
    val pageHeightPt: Float,
    val fontName: String,
    val originalFontNameRaw: String,
    val originalFontFamily: PdfFontFamily,
    val fontFamily: PdfFontFamily,
    val originalIsBold: Boolean,
    val isBold: Boolean,
    val originalIsItalic: Boolean,
    val isItalic: Boolean,
    val originalFontSizePt: Float,
    val fontSizePt: Float,
    val originalTextColorArgb: Long,
    val textColorArgb: Long,
    val backgroundColorArgb: Long,
    val alignment: TextAlignMode = TextAlignMode.LEFT,
    val hasExplicitFontOverride: Boolean = false,
    val hasExplicitBoldOverride: Boolean = false,
    val hasExplicitItalicOverride: Boolean = false,
    val hasExplicitSizeOverride: Boolean = false,
    val hasExplicitColorOverride: Boolean = false,
    val isNewBlock: Boolean = false,
    val isDeleted: Boolean = false
) {
    val isModified: Boolean
        get() = isNewBlock ||
            isDeleted ||
            editedText != originalText ||
            hasExplicitFontOverride ||
            hasExplicitBoldOverride ||
            hasExplicitItalicOverride ||
            hasExplicitSizeOverride ||
            hasExplicitColorOverride ||
            alignment != TextAlignMode.LEFT

    val originalStyleSummary: String
        get() = buildString {
            append(fontName.ifBlank { originalFontFamily.label })
            if (originalIsBold && !fontName.contains("Bold", ignoreCase = true)) append(" Bold")
            if (originalIsItalic && !fontName.contains("Italic", ignoreCase = true) && !fontName.contains("Oblique", ignoreCase = true)) append(" Italic")
            append(" • ${"%.1f".format(originalFontSizePt)} pt")
        }

    /**
     * Reconstructs per-line rich styled spans for live preview and PDF export.
     * Preserves original mixed bold/regular styling on labels like "Pincode: 421306"
     * and multi-line headings like "INTERNATIONAL COURIER SERVICES".
     */
    fun resolveStyledLines(): List<List<StyledSpan>> {
        val editedLines = editedText.split("\n")
        return editedLines.mapIndexed { idx, lineText ->
            val origLine = originalLines.getOrNull(idx) ?: originalLines.lastOrNull()
            if (origLine == null || isNewBlock) {
                listOf(
                    StyledSpan(
                        text = lineText,
                        fontFamily = fontFamily,
                        isBold = isBold,
                        isItalic = isItalic,
                        fontSizePt = fontSizePt,
                        textColorArgb = textColorArgb,
                        rawFontName = originalFontNameRaw,
                        cleanFontName = fontName
                    )
                )
            } else if (origLine.spans.size <= 1) {
                val base = origLine.spans.firstOrNull()
                listOf(
                    StyledSpan(
                        text = lineText,
                        fontFamily = if (hasExplicitFontOverride) fontFamily else (base?.fontFamily ?: fontFamily),
                        isBold = if (hasExplicitBoldOverride) isBold else (base?.isBold ?: isBold),
                        isItalic = if (hasExplicitItalicOverride) isItalic else (base?.isItalic ?: isItalic),
                        fontSizePt = if (hasExplicitSizeOverride) fontSizePt else (base?.fontSizePt ?: fontSizePt),
                        textColorArgb = if (hasExplicitColorOverride) textColorArgb else (base?.textColorArgb ?: textColorArgb),
                        rawFontName = base?.rawFontName.orEmpty(),
                        cleanFontName = base?.cleanFontName.orEmpty()
                    )
                )
            } else {
                preserveMixedLineSpans(origLine.spans, lineText)
            }
        }
    }

    private fun preserveMixedLineSpans(origSpans: List<StyledSpan>, newLine: String): List<StyledSpan> {
        // Common label/value case: e.g. "Pincode: 421306" -> "Pincode: 411001"
        val origFull = origSpans.joinToString("") { it.text }
        if (newLine == origFull) {
            return origSpans.map { applyOverrides(it) }
        }

        // Preserve leading spans when prefix matches (e.g. "Pincode: ", "Phone: ", "Shipment Type: ")
        val result = mutableListOf<StyledSpan>()
        var cursor = 0
        for (i in origSpans.indices) {
            val sp = origSpans[i]
            val remaining = newLine.substring(cursor.coerceAtMost(newLine.length))
            if (i < origSpans.lastIndex) {
                if (remaining.startsWith(sp.text)) {
                    result.add(applyOverrides(sp))
                    cursor += sp.text.length
                } else {
                    // Check colon/space delimiter match inside this span
                    val colonIdx = sp.text.indexOf(':')
                    val newColonIdx = remaining.indexOf(':')
                    if (colonIdx >= 0 && newColonIdx >= 0) {
                        val prefix = remaining.substring(0, (newColonIdx + 2).coerceAtMost(remaining.length))
                        result.add(applyOverrides(sp.copy(text = prefix)))
                        cursor += prefix.length
                    } else {
                        // Put remaining text into the span proportionally or fall back to last span style
                        val tailStyle = origSpans.last()
                        result.add(applyOverrides(tailStyle.copy(text = remaining)))
                        cursor = newLine.length
                        break
                    }
                }
            } else {
                result.add(applyOverrides(sp.copy(text = remaining)))
                cursor = newLine.length
            }
        }
        return if (result.isEmpty()) listOf(applyOverrides(origSpans.first().copy(text = newLine))) else result
    }

    private fun applyOverrides(sp: StyledSpan): StyledSpan = sp.copy(
        fontFamily = if (hasExplicitFontOverride) fontFamily else sp.fontFamily,
        isBold = if (hasExplicitBoldOverride) isBold else sp.isBold,
        isItalic = if (hasExplicitItalicOverride) isItalic else sp.isItalic,
        fontSizePt = if (hasExplicitSizeOverride) fontSizePt else sp.fontSizePt,
        textColorArgb = if (hasExplicitColorOverride) textColorArgb else sp.textColorArgb
    )
}

object PdfTextEditor {

    suspend fun extractEditableBlocks(
        file: File,
        pageIndex: Int,
        pdfEngine: PdfEngine
    ): List<EditableTextBlock> = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext emptyList()

        val sampledBitmap: Bitmap? = pdfEngine.renderPage(file, pageIndex, 1080)
        val rawLines = mutableListOf<ExtractedLine>()
        var pageW = 595f
        var pageH = 842f

        runCatching {
            PDDocument.load(file).use { doc ->
                if (pageIndex !in 0 until doc.numberOfPages) return@use
                val page = doc.getPage(pageIndex)
                val box = page.cropBox ?: page.mediaBox
                pageW = box.width.coerceAtLeast(1f)
                pageH = box.height.coerceAtLeast(1f)

                val stripper = RichLineStripper(pageW, pageH, sampledBitmap) { line ->
                    rawLines.add(line)
                }
                stripper.sortByPosition = true
                stripper.startPage = pageIndex + 1
                stripper.endPage = pageIndex + 1
                stripper.getText(doc)
            }
        }

        // Enrich spans with sampled ink colors BEFORE grouping paragraphs
        val coloredLines = if (sampledBitmap != null && !sampledBitmap.isRecycled) {
            rawLines.map { line ->
                enrichLineColors(sampledBitmap, line)
            }
        } else {
            rawLines
        }

        // Group lines into clean Acrobat-style paragraph / table-cell blocks
        val groupedBlocks = groupLinesIntoBlocks(
            pageIndex = pageIndex,
            lines = coloredLines,
            pageW = pageW,
            pageH = pageH,
            bitmap = sampledBitmap
        )

        groupedBlocks
    }

    suspend fun applyTextEdits(
        sourceFile: File,
        editsByPage: Map<Int, List<EditableTextBlock>>,
        targetFile: File,
        overwriteSource: Boolean
    ): Pair<File, Int> = withContext(Dispatchers.IO) {
        val tempOut = File(targetFile.parentFile, "${targetFile.nameWithoutExtension}_${System.currentTimeMillis()}.tmp.pdf")
        var pageCount = 0

        try {
            PDDocument.load(sourceFile).use { doc ->
                pageCount = doc.numberOfPages

                editsByPage.forEach { (pageIndex, blocks) ->
                    val modified = blocks.filter { it.isModified }
                    if (modified.isEmpty() || pageIndex !in 0 until doc.numberOfPages) return@forEach

                    val page = doc.getPage(pageIndex)
                    val box = page.cropBox ?: page.mediaBox
                    val pageW = box.width
                    val pageH = box.height

                    PDPageContentStream(doc, page, AppendMode.APPEND, true, true).use { cs ->
                        modified.forEach { block ->
                            // Step 1: Cover original text area carefully without eating table grid lines
                            if (!block.isNewBlock) {
                                val bg = block.backgroundColorArgb.toInt()
                                cs.setNonStrokingColor(Color.red(bg), Color.green(bg), Color.blue(bg))

                                val padX = 0.4f
                                val padTop = 0.3f
                                val padBottom = 0.6f
                                if (block.originalLines.isNotEmpty() && !block.isDeleted) {
                                    // Cover each original line on its OWN rectangle. Covering the
                                    // whole block at once wiped the vertical rules between the
                                    // cells of a table row and shifted the numbers.
                                    block.originalLines.forEach { line ->
                                        val xLeft = (box.lowerLeftX + line.normX * pageW - padX)
                                            .coerceAtLeast(box.lowerLeftX)
                                        val topFromTop = (line.normY * pageH - padTop).coerceAtLeast(0f)
                                        val lineWidth = (line.normWidth * pageW + padX * 2f)
                                            .coerceAtMost(pageW - (xLeft - box.lowerLeftX))
                                        val lineHeight = (line.normHeight * pageH + padTop + padBottom)
                                            .coerceAtLeast(block.fontSizePt * 1.02f)
                                        val rectPdfY = box.lowerLeftY + pageH - (topFromTop + lineHeight)
                                        cs.addRect(
                                            xLeft,
                                            rectPdfY,
                                            lineWidth.coerceAtLeast(1f),
                                            lineHeight.coerceAtLeast(1f)
                                        )
                                        cs.fill()
                                    }
                                } else {
                                    val rectX = (box.lowerLeftX + block.normX * pageW - padX).coerceAtLeast(box.lowerLeftX)
                                    val rectTop = (block.normY * pageH - padTop).coerceAtLeast(0f)
                                    val rectH = (block.normHeight * pageH + padTop + padBottom).coerceAtLeast(block.fontSizePt * 1.1f)
                                    val rectW = (block.normWidth * pageW + padX * 2f).coerceAtMost(pageW - (rectX - box.lowerLeftX))
                                    val rectPdfY = box.lowerLeftY + pageH - (rectTop + rectH)
                                    cs.addRect(rectX, rectPdfY, rectW.coerceAtLeast(1f), rectH.coerceAtLeast(1f))
                                    cs.fill()
                                }
                            }

                            if (block.isDeleted || block.editedText.isEmpty()) return@forEach

                            val styledLines = block.resolveStyledLines()
                            val needsUnicodeBitmap = styledLines.any { spans ->
                                spans.any { sp -> !isWinAnsiEncodable(sp.text) }
                            }

                            if (!needsUnicodeBitmap) {
                                writeRichVectorBlock(doc, cs, page, box, pageW, pageH, block, styledLines)
                            } else if (!writeRichUnicodeVectorBlock(
                                    cs, box, pageW, pageH, block, styledLines
                                )
                            ) {
                                // Nothing could be outlined: fall back to the bitmap.
                                writeRichUnicodeBitmapBlock(doc, cs, box, pageW, pageH, block, styledLines)
                            }
                        }
                    }
                }

                doc.save(tempOut)
            }

            val finalFile = if (overwriteSource) sourceFile else targetFile
            if (tempOut.exists()) {
                if (finalFile.exists() && finalFile.absolutePath == sourceFile.absolutePath) {
                    val backup = File(sourceFile.parentFile, "${sourceFile.name}.bak")
                    sourceFile.copyTo(backup, overwrite = true)
                    if (!tempOut.renameTo(finalFile)) {
                        tempOut.copyTo(finalFile, overwrite = true)
                        tempOut.delete()
                    }
                    backup.delete()
                } else {
                    if (!tempOut.renameTo(finalFile)) {
                        tempOut.copyTo(finalFile, overwrite = true)
                        tempOut.delete()
                    }
                }
            }
            finalFile to pageCount
        } catch (t: Throwable) {
            tempOut.delete()
            throw t
        }
    }

    private fun writeRichVectorBlock(
        doc: PDDocument,
        cs: PDPageContentStream,
        page: PDPage,
        box: PDRectangle,
        pageW: Float,
        pageH: Float,
        block: EditableTextBlock,
        styledLines: List<List<StyledSpan>>
    ) {
        val boxLeftX = box.lowerLeftX + block.normX * pageW
        val boxWidthPt = (block.normWidth * pageW).coerceAtLeast(block.fontSizePt * 2f)
        val firstBaselineTop = if (block.isNewBlock) {
            block.normY * pageH + block.fontSizePt * 0.85f
        } else {
            block.originalLines.firstOrNull()?.baselineNormY?.times(pageH) ?: (block.baselineNormY * pageH)
        }
        val defaultLineStep = block.lineStepPt.coerceAtLeast(block.fontSizePt * 1.18f)

        var currentBaselineTop = firstBaselineTop
        styledLines.forEachIndexed { lineIdx, spans ->
            val origLine = block.originalLines.getOrNull(lineIdx)
            if (origLine != null && !block.isNewBlock && !block.hasExplicitSizeOverride) {
                currentBaselineTop = origLine.baselineNormY * pageH
            } else if (lineIdx > 0) {
                val maxLineFont = spans.maxOfOrNull { it.fontSizePt } ?: block.fontSizePt
                currentBaselineTop += max(defaultLineStep, maxLineFont * 1.2f)
            }

            // Compute total line width for alignment
            val spanWidths = spans.map { sp ->
                val f = resolveFontForSpan(page, sp)
                sp to (if (sp.text.isEmpty() || !canEncodeWithFont(f, sp.text)) 0f
                else runCatching { (f.getStringWidth(sp.text) / 1000f) * sp.fontSizePt }.getOrDefault(0f))
            }
            val totalW = spanWidths.sumOf { it.second.toDouble() }.toFloat()
            var cursorX = when (block.alignment) {
                TextAlignMode.LEFT -> boxLeftX
                TextAlignMode.CENTER -> boxLeftX + (boxWidthPt - totalW) / 2f
                TextAlignMode.RIGHT -> boxLeftX + boxWidthPt - totalW
            }.coerceIn(box.lowerLeftX, box.lowerLeftX + pageW - 4f)

            val pdfY = (box.lowerLeftY + pageH) - currentBaselineTop

            spanWidths.forEach { (sp, sw) ->
                if (sp.text.isEmpty()) return@forEach
                val font = resolveFontForSpan(page, sp)
                if (!canEncodeWithFont(font, sp.text)) {
                    if (!writeRichUnicodeVectorBlock(cs, box, pageW, pageH, block, listOf(listOf(sp)))) {
                        writeRichUnicodeBitmapBlock(doc, cs, box, pageW, pageH, block, listOf(listOf(sp)))
                    }
                    return@forEach
                }
                val fg = sp.textColorArgb.toInt()
                cs.setNonStrokingColor(Color.red(fg), Color.green(fg), Color.blue(fg))
                cs.beginText()
                cs.setFont(font, sp.fontSizePt.coerceIn(4f, 120f))
                cs.newLineAtOffset(cursorX, pdfY)
                cs.showText(sp.text)
                cs.endText()
                cursorX += sw
            }
        }
    }

    /**
     * Draws the shaped text as vector outlines instead of a bitmap, so the edited
     * line stays as sharp as the original at any zoom level. Returns false when
     * there is nothing to draw, and the caller falls back to the bitmap.
     */
    private fun writeRichUnicodeVectorBlock(
        cs: PDPageContentStream,
        box: PDRectangle,
        pageW: Float,
        pageH: Float,
        block: EditableTextBlock,
        styledLines: List<List<StyledSpan>>
    ): Boolean {
        val pxPerPt = 4f
        val baseLineStepPt = block.lineStepPt.coerceAtLeast(block.fontSizePt * 1.25f)
        val boxLeftX = box.lowerLeftX + block.normX * pageW
        val boxWidthPt = (block.normWidth * pageW).coerceAtLeast(block.fontSizePt * 2f)
        val firstBaselineTopPt = if (block.isNewBlock) {
            block.normY * pageH + block.fontSizePt * 0.85f
        } else {
            block.originalLines.firstOrNull()?.baselineNormY?.times(pageH)
                ?: (block.baselineNormY * pageH)
        }

        var baselineTop = firstBaselineTopPt
        var drawn = false

        styledLines.forEachIndexed { lineIdx, spans ->
            val origLine = block.originalLines.getOrNull(lineIdx)
            if (origLine != null && !block.isNewBlock && !block.hasExplicitSizeOverride) {
                baselineTop = origLine.baselineNormY * pageH
            } else if (lineIdx > 0) {
                val maxLineFont = spans.maxOfOrNull { it.fontSizePt } ?: block.fontSizePt
                baselineTop += max(baseLineStepPt, maxLineFont * 1.2f)
            }

            val widthsPx = spans.map { sp -> makePaint(sp, pxPerPt).measureText(sp.text) }
            val totalWidthPt = widthsPx.sum() / pxPerPt
            var cursorX = when (block.alignment) {
                TextAlignMode.LEFT -> boxLeftX
                TextAlignMode.CENTER -> boxLeftX + (boxWidthPt - totalWidthPt) / 2f
                TextAlignMode.RIGHT -> boxLeftX + boxWidthPt - totalWidthPt
            }.coerceIn(box.lowerLeftX, (box.lowerLeftX + pageW - 4f).coerceAtLeast(box.lowerLeftX))

            val baselineY = (box.lowerLeftY + pageH) - baselineTop

            spans.forEachIndexed { spanIdx, span ->
                if (span.text.isNotEmpty()) {
                    val paint = makePaint(span, pxPerPt)
                    val outline = Path()
                    paint.getTextPath(span.text, 0, span.text.length, 0f, 0f, outline)
                    if (!outline.isEmpty) {
                        emitOutline(cs, outline, cursorX, baselineY, pxPerPt, span.textColorArgb.toInt())
                        drawn = true
                    }
                }
                cursorX += widthsPx[spanIdx] / pxPerPt
            }
        }
        return drawn
    }

    /**
     * Walks the glyph outline and writes it into the page as filled vector paths.
     * One fill for the whole string keeps the counters (the hole in "o") open.
     */
    private fun emitOutline(
        cs: PDPageContentStream,
        outline: Path,
        originX: Float,
        baselineY: Float,
        pxPerPt: Float,
        colorArgb: Int
    ) {
        val fill = Color.red(colorArgb) / 255f
        val green = Color.green(colorArgb) / 255f
        val blue = Color.blue(colorArgb) / 255f
        val measure = PathMeasure(outline, false)
        val position = FloatArray(2)
        var wrote = false
        var contour = true

        while (contour) {
            val length = measure.length
            if (length > 0f) {
                val step = (0.9f).coerceAtLeast(length / 600f)
                var distance = 0f
                while (distance <= length) {
                    if (measure.getPosTan(distance, position, null)) {
                        val x = originX + position[0] / pxPerPt
                        val y = baselineY - position[1] / pxPerPt
                        if (!wrote || distance == 0f) {
                            cs.moveTo(x, y)
                            wrote = true
                        } else {
                            cs.lineTo(x, y)
                        }
                    }
                    distance += step
                }
                // Close the contour so the fill is correct.
                if (measure.getPosTan(0f, position, null)) {
                    cs.lineTo(originX + position[0] / pxPerPt, baselineY - position[1] / pxPerPt)
                }
            }
            contour = measure.nextContour()
        }

        if (wrote) {
            cs.setNonStrokingColor(fill, green, blue)
            cs.fill()
        }
    }

    private fun writeRichUnicodeBitmapBlock(
        doc: PDDocument,
        cs: PDPageContentStream,
        box: PDRectangle,
        pageW: Float,
        pageH: Float,
        block: EditableTextBlock,
        styledLines: List<List<StyledSpan>>
    ) {
        val scale = 4f
        val baseLineStepPt = block.lineStepPt.coerceAtLeast(block.fontSizePt * 1.25f)

        val lineHeightsPx = styledLines.map { spans ->
            val maxSize = spans.maxOfOrNull { it.fontSizePt } ?: block.fontSizePt
            max(baseLineStepPt, maxSize * 1.24f) * scale
        }
        val maxLineW = styledLines.maxOfOrNull { spans ->
            spans.sumOf { sp -> makePaint(sp, scale).measureText(sp.text).toDouble() }.toFloat()
        } ?: (block.fontSizePt * scale * 4f)

        val boxWPx = (block.normWidth * pageW) * scale
        val targetW = max(maxLineW + 14f, boxWPx).roundToInt().coerceIn(8, 3400)
        val firstAscent = (styledLines.firstOrNull()?.maxOfOrNull { -makePaint(it, scale).fontMetrics.ascent }
            ?: (block.fontSizePt * scale * 0.85f))
        val lastDescent = (styledLines.lastOrNull()?.maxOfOrNull { makePaint(it, scale).fontMetrics.descent }
            ?: (block.fontSizePt * scale * 0.25f))
        val bodySum = if (lineHeightsPx.size > 1) lineHeightsPx.dropLast(1).sum() else 0f
        val targetH = (firstAscent + bodySum + lastDescent + 10f).roundToInt().coerceIn(8, 3400)

        val bmp = createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.TRANSPARENT)
        val canvas = Canvas(bmp)

        var y = firstAscent
        styledLines.forEachIndexed { idx, spans ->
            val lw = spans.sumOf { sp -> makePaint(sp, scale).measureText(sp.text).toDouble() }.toFloat()
            var x = when (block.alignment) {
                TextAlignMode.LEFT -> 2f
                TextAlignMode.CENTER -> (targetW - lw) / 2f
                TextAlignMode.RIGHT -> (targetW - lw - 2f).coerceAtLeast(0f)
            }
            spans.forEach { sp ->
                val p = makePaint(sp, scale)
                canvas.drawText(sp.text, x, y, p)
                x += p.measureText(sp.text)
            }
            y += lineHeightsPx.getOrElse(idx) { baseLineStepPt * scale }
        }

        val pdImage = LosslessFactory.createFromImage(doc, bmp)
        val drawWidthPt = targetW / scale
        val drawHeightPt = targetH / scale
        val drawX = box.lowerLeftX + block.normX * pageW
        val firstBaselineTopPt = if (block.isNewBlock) {
            block.normY * pageH + block.fontSizePt * 0.85f
        } else {
            block.originalLines.firstOrNull()?.baselineNormY?.times(pageH) ?: (block.baselineNormY * pageH)
        }
        val topPt = firstBaselineTopPt - (firstAscent / scale)
        val pdfY = (box.lowerLeftY + pageH) - (topPt + drawHeightPt)
        // Safety net: never let the replacement spill across the page. If the measured
        // text is bigger than the block it replaces, shrink it to fit.
        val boxWidthPt = (block.normWidth * pageW).coerceAtLeast(1f)
        val boxHeightPt = (block.normHeight * pageH).coerceAtLeast(1f)
        val fit = minOf(
            1f,
            (boxWidthPt * 1.05f) / drawWidthPt.coerceAtLeast(0.01f),
            (boxHeightPt * 1.30f) / drawHeightPt.coerceAtLeast(0.01f)
        )
        val finalWidth = drawWidthPt * fit
        val finalHeight = drawHeightPt * fit
        val finalY = (box.lowerLeftY + pageH) - (topPt + finalHeight)
        cs.drawImage(pdImage, drawX, finalY, finalWidth, finalHeight)
        bmp.recycle()
    }

    private fun makePaint(sp: StyledSpan, scale: Float): Paint {
        val style = when {
            sp.isBold && sp.isItalic -> Typeface.BOLD_ITALIC
            sp.isBold -> Typeface.BOLD
            sp.isItalic -> Typeface.ITALIC
            else -> Typeface.NORMAL
        }
        val base = when (sp.fontFamily) {
            PdfFontFamily.SANS -> Typeface.SANS_SERIF
            PdfFontFamily.SERIF -> Typeface.SERIF
            PdfFontFamily.MONO -> Typeface.MONOSPACE
        }
        return Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = sp.textColorArgb.toInt()
            typeface = Typeface.create(base, style)
            textSize = sp.fontSizePt.coerceIn(4f, 120f) * scale
        }
    }

    private fun resolveFontForSpan(page: PDPage, sp: StyledSpan): PDFont {
        if (sp.rawFontName.isNotBlank() && !isSubsetFont(sp.rawFontName)) {
            val resources = page.resources
            if (resources != null) {
                for (name in resources.fontNames) {
                    val f = runCatching { resources.getFont(name) }.getOrNull() ?: continue
                    if (f.name == sp.rawFontName) return f
                }
            }
        }
        return when (sp.fontFamily) {
            PdfFontFamily.SANS -> when {
                sp.isBold && sp.isItalic -> PDType1Font.HELVETICA_BOLD_OBLIQUE
                sp.isBold -> PDType1Font.HELVETICA_BOLD
                sp.isItalic -> PDType1Font.HELVETICA_OBLIQUE
                else -> PDType1Font.HELVETICA
            }
            PdfFontFamily.SERIF -> when {
                sp.isBold && sp.isItalic -> PDType1Font.TIMES_BOLD_ITALIC
                sp.isBold -> PDType1Font.TIMES_BOLD
                sp.isItalic -> PDType1Font.TIMES_ITALIC
                else -> PDType1Font.TIMES_ROMAN
            }
            PdfFontFamily.MONO -> when {
                sp.isBold && sp.isItalic -> PDType1Font.COURIER_BOLD_OBLIQUE
                sp.isBold -> PDType1Font.COURIER_BOLD
                sp.isItalic -> PDType1Font.COURIER_OBLIQUE
                else -> PDType1Font.COURIER
            }
        }
    }

    private fun isSubsetFont(rawName: String): Boolean {
        return rawName.length > 7 && rawName[6] == '+' && rawName.substring(0, 6).all { it in 'A'..'Z' }
    }

    private fun isWinAnsiEncodable(text: String): Boolean {
        for (ch in text) {
            if (ch == '\r' || ch == '\t') continue
            if (ch.code in 0x20..0x7E) continue
            if (!WinAnsiEncoding.INSTANCE.contains(ch.code)) return false
        }
        return true
    }

    private fun canEncodeWithFont(font: PDFont, text: String): Boolean {
        return try {
            font.encode(text)
            true
        } catch (_: IOException) {
            false
        } catch (_: IllegalArgumentException) {
            false
        }
    }

    private fun groupLinesIntoBlocks(
        pageIndex: Int,
        lines: List<ExtractedLine>,
        pageW: Float,
        pageH: Float,
        bitmap: Bitmap?
    ): List<EditableTextBlock> {
        if (lines.isEmpty()) return emptyList()

        val sorted = lines.sortedWith(compareBy({ it.normY }, { it.normX }))
        val used = BooleanArray(sorted.size)
        val blocks = mutableListOf<EditableTextBlock>()
        var seq = 0

        for (i in sorted.indices) {
            if (used[i]) continue
            used[i] = true
            val group = mutableListOf(sorted[i])

            var growing = true
            while (growing) {
                growing = false
                val tail = group.last()
                val tailRight = tail.normX + tail.normWidth
                val tailBottom = tail.normY + tail.normHeight
                val tailFontPt = tail.dominantSpan.fontSizePt

                // Track current group's left edge and width envelope
                val groupLeft = group.minOf { it.normX }
                val groupRight = group.maxOf { it.normX + it.normWidth }

                var bestCandidate = -1
                var bestGap = Float.MAX_VALUE

                for (j in sorted.indices) {
                    if (used[j]) continue
                    val cand = sorted[j]
                    val candRight = cand.normX + cand.normWidth
                    val candFontPt = cand.dominantSpan.fontSizePt

                    val vertGapPt = (cand.normY - tailBottom) * pageH
                    if (vertGapPt < -tailFontPt * 0.45f) continue
                    // Only group lines within comfortable paragraph spacing (not separate sections/headers)
                    val maxLineGapPt = max(tailFontPt, candFontPt) * 1.15f
                    if (vertGapPt > maxLineGapPt) continue

                    // Check font size similarity (don't merge big titles with body text!)
                    val sizeRatio = max(tailFontPt, candFontPt) / min(tailFontPt, candFontPt).coerceAtLeast(1f)
                    if (sizeRatio > 1.38f) continue

                    // Check horizontal alignment/column overlap (never merge Sender column with Receiver column!)
                    val leftAligned = abs(cand.normX - groupLeft) * pageW < max(tailFontPt * 2.2f, 24f)
                    val centerAligned = abs(((cand.normX + candRight) - (groupLeft + groupRight)) * 0.5f) * pageW < 26f
                    // Permit only a tiny glyph-bound overlap. The previous 1%-of-page
                    // tolerance could bridge a narrow table-cell gap and merge columns.
                    val overlapTolerance = (1.5f / pageW.coerceAtLeast(1f))
                    val overlapsHorizontally =
                        min(groupRight, candRight) > max(groupLeft, cand.normX) - overlapTolerance
                    if (!(overlapsHorizontally && (leftAligned || centerAligned))) continue

                    // Never merge neighbouring cells when a rendered vertical table rule
                    // separates their horizontal envelopes.
                    val horizontalGap = max(groupLeft, cand.normX) - min(groupRight, candRight)
                    if (bitmap != null && horizontalGap >= 0f &&
                        hasVerticalBorderLine(
                            bitmap,
                            min(groupRight, candRight),
                            max(groupLeft, cand.normX),
                            min(group.minOf { it.normY }, cand.normY),
                            max(group.maxOf { it.normY + it.normHeight }, cand.normY + cand.normHeight)
                        )
                    ) continue

                    // CRITICAL: Check bitmap for a drawn horizontal table border line between tail & cand!
                    if (bitmap != null && hasHorizontalBorderLine(bitmap, groupLeft, groupRight, tailBottom, cand.normY)) {
                        continue
                    }

                    // Ensure we pick the closest vertical line directly below
                    if (vertGapPt < bestGap) {
                        bestGap = vertGapPt
                        bestCandidate = j
                    }
                }

                if (bestCandidate >= 0) {
                    used[bestCandidate] = true
                    group.add(sorted[bestCandidate])
                    growing = true
                }
            }

            val minX = group.minOf { it.normX }
            val maxX = group.maxOf { it.normX + it.normWidth }
            val minY = group.minOf { it.normY }
            val maxY = group.maxOf { it.normY + it.normHeight }
            val firstLine = group.first()
            val dom = group.flatMap { it.spans }.maxByOrNull { it.text.trim().length } ?: firstLine.dominantSpan

            val avgStepPt = if (group.size > 1) {
                val diffs = group.zipWithNext { a, b -> (b.baselineNormY - a.baselineNormY) * pageH }
                diffs.filter { it > 4f }.average().toFloat().takeIf { it > 4f } ?: (dom.fontSizePt * 1.24f)
            } else {
                dom.fontSizePt * 1.24f
            }

            val bgArgb = if (bitmap != null && !bitmap.isRecycled) {
                sampleCleanBackgroundColor(bitmap, minX, minY, maxX - minX, maxY - minY)
            } else 0xFFFFFFFFL

            val fullText = group.joinToString("\n") { it.fullText }

            blocks.add(
                EditableTextBlock(
                    id = "p${pageIndex}_blk${seq++}",
                    pageIndex = pageIndex,
                    originalLines = group,
                    originalText = fullText,
                    editedText = fullText,
                    normX = minX,
                    normY = minY,
                    normWidth = (maxX - minX).coerceAtLeast(0.03f),
                    normHeight = (maxY - minY).coerceAtLeast(0.016f),
                    baselineNormY = firstLine.baselineNormY,
                    lineStepPt = avgStepPt,
                    pageWidthPt = pageW,
                    pageHeightPt = pageH,
                    fontName = dom.cleanFontName,
                    originalFontNameRaw = dom.rawFontName,
                    originalFontFamily = dom.fontFamily,
                    fontFamily = dom.fontFamily,
                    originalIsBold = dom.isBold,
                    isBold = dom.isBold,
                    originalIsItalic = dom.isItalic,
                    isItalic = dom.isItalic,
                    originalFontSizePt = dom.fontSizePt,
                    fontSizePt = dom.fontSizePt,
                    originalTextColorArgb = dom.textColorArgb,
                    textColorArgb = dom.textColorArgb,
                    backgroundColorArgb = bgArgb
                )
            )
        }

        return blocks
    }

    /** Detects a continuous vertical table rule between two text-column envelopes. */
    private fun hasVerticalBorderLine(
        bitmap: Bitmap,
        normLeft: Float,
        normRight: Float,
        normTopY: Float,
        normBottomY: Float
    ): Boolean {
        if (bitmap.isRecycled || normRight <= normLeft || normBottomY <= normTopY) return false
        val bw = bitmap.width
        val bh = bitmap.height
        val x0 = (normLeft * bw).roundToInt().coerceIn(0, bw - 1)
        val x1 = (normRight * bw).roundToInt().coerceIn(x0, bw - 1)
        val y0 = (normTopY * bh).roundToInt().coerceIn(0, bh - 1)
        val y1 = (normBottomY * bh).roundToInt().coerceIn(y0 + 1, bh - 1)
        val sampleStep = max(1, (y1 - y0) / 32)

        for (x in x0..x1) {
            var dark = 0
            var total = 0
            for (y in y0..y1 step sampleStep) {
                val pixel = bitmap.getPixel(x, y)
                val luminance = 0.299 * Color.red(pixel) +
                    0.587 * Color.green(pixel) +
                    0.114 * Color.blue(pixel)
                if (luminance < 115) dark++
                total++
            }
            if (total >= 5 && dark.toFloat() / total >= 0.72f) return true
        }
        return false
    }

    /** Detects a dark drawn table rule between two vertically adjacent lines. */
    private fun hasHorizontalBorderLine(
        bitmap: Bitmap,
        normLeft: Float,
        normRight: Float,
        normTopY: Float,
        normBotY: Float
    ): Boolean {
        if (normBotY <= normTopY) return false
        val bw = bitmap.width
        val bh = bitmap.height
        val x0 = (normLeft * bw).roundToInt().coerceIn(0, bw - 2)
        val x1 = (normRight * bw).roundToInt().coerceIn(x0 + 1, bw - 1)
        val y0 = (normTopY * bh).roundToInt().coerceIn(0, bh - 1)
        val y1 = (normBotY * bh).roundToInt().coerceIn(y0, bh - 1)
        val span = (x1 - x0).coerceAtLeast(1)

        for (y in y0..y1) {
            var darkCount = 0
            val step = max(1, span / 28)
            var total = 0
            for (x in x0..x1 step step) {
                val c = bitmap.getPixel(x, y)
                val lum = 0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)
                if (lum < 155) darkCount++
                total++
            }
            if (total > 4 && darkCount.toFloat() / total > 0.65f) {
                return true
            }
        }
        return false
    }

    private fun enrichLineColors(bitmap: Bitmap, line: ExtractedLine): ExtractedLine {
        val bg = sampleCleanBackgroundColor(bitmap, line.normX, line.normY, line.normWidth, line.normHeight).toInt()
        val bgR = Color.red(bg)
        val bgG = Color.green(bg)
        val bgB = Color.blue(bg)
        val bw = bitmap.width
        val bh = bitmap.height
        val x0 = (line.normX * bw).roundToInt().coerceIn(0, bw - 1)
        val y0 = (line.normY * bh).roundToInt().coerceIn(0, bh - 1)
        val x1 = ((line.normX + line.normWidth) * bw).roundToInt().coerceIn(x0 + 1, bw)
        val y1 = ((line.normY + line.normHeight) * bh).roundToInt().coerceIn(y0 + 1, bh)

        val fgSamples = mutableListOf<Pair<Float, Int>>()
        val stepX = max(1, (x1 - x0) / 42)
        val stepY = max(1, (y1 - y0) / 10)
        for (py in y0 until y1 step stepY) {
            for (px in x0 until x1 step stepX) {
                val c = bitmap.getPixel(px, py)
                val dist = hypot(
                    hypot((Color.red(c) - bgR).toDouble(), (Color.green(c) - bgG).toDouble()),
                    (Color.blue(c) - bgB).toDouble()
                ).toFloat()
                if (dist > 45f) fgSamples.add(dist to c)
            }
        }
        val fgColor = if (fgSamples.isNotEmpty()) {
            val top = fgSamples.sortedByDescending { it.first }
            val k = max(1, top.size / 4)
            medianColor(top.take(k).map { it.second })
        } else {
            val lum = 0.299 * bgR + 0.587 * bgG + 0.114 * bgB
            if (lum > 140) Color.parseColor("#1B1C1E") else Color.WHITE
        }
        val fgArgb = (fgColor.toLong() and 0xFFFFFFFFL) or 0xFF000000L
        return line.copy(spans = line.spans.map { it.copy(textColorArgb = fgArgb) })
    }

    private fun sampleCleanBackgroundColor(
        bitmap: Bitmap,
        normX: Float,
        normY: Float,
        normW: Float,
        normH: Float
    ): Long {
        val bw = bitmap.width
        val bh = bitmap.height
        val x0 = (normX * bw).roundToInt().coerceIn(0, bw - 1)
        val y0 = (normY * bh).roundToInt().coerceIn(0, bh - 1)
        val x1 = ((normX + normW) * bw).roundToInt().coerceIn(x0 + 1, bw)
        val y1 = ((normY + normH) * bh).roundToInt().coerceIn(y0 + 1, bh)

        val samples = mutableListOf<Int>()
        val topY = (y0 - 2).coerceAtLeast(0)
        val botY = (y1 + 2).coerceAtMost(bh - 1)
        val stepX = max(1, (x1 - x0) / 14)
        for (sx in x0 until x1 step stepX) {
            samples.add(bitmap.getPixel(sx, topY))
            samples.add(bitmap.getPixel(sx, botY))
        }
        // Prefer lighter pixels if a dark table line grazed one edge
        val nonBorder = samples.filter { c ->
            val lum = 0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)
            lum > 45
        }
        val finalSamples = if (nonBorder.size >= samples.size / 2 && nonBorder.isNotEmpty()) nonBorder else samples
        val bg = if (finalSamples.isEmpty()) Color.WHITE else medianColor(finalSamples)
        return (bg.toLong() and 0xFFFFFFFFL) or 0xFF000000L
    }

    private fun medianColor(colors: List<Int>): Int {
        val rs = colors.map { Color.red(it) }.sorted()
        val gs = colors.map { Color.green(it) }.sorted()
        val bs = colors.map { Color.blue(it) }.sorted()
        val mid = colors.size / 2
        return Color.rgb(rs[mid], gs[mid], bs[mid])
    }

    /**
     * Extracts visual lines while keeping inline style changes (e.g., "Pincode: " regular + "421306" bold)
     * as rich StyledSpan segments inside the same line, and splitting separate table columns.
     */
    private class RichLineStripper(
        private val pageW: Float,
        private val pageH: Float,
        private val pageBitmap: Bitmap?,
        private val onLineReady: (ExtractedLine) -> Unit
    ) : PDFTextStripper() {

        override fun writeString(text: String?, textPositions: MutableList<TextPosition>?) {
            if (textPositions.isNullOrEmpty()) return

            // First split across large column gaps (e.g., Sender vs Receiver columns)
            val columnChunks = mutableListOf<MutableList<TextPosition>>()
            var currentChunk = mutableListOf<TextPosition>()
            for (tp in textPositions) {
                if (tp.unicode.isNullOrEmpty()) continue
                if (currentChunk.isNotEmpty()) {
                    val prev = currentChunk.last()
                    val avgSize = max(prev.fontSizeInPt, tp.fontSizeInPt).coerceAtLeast(6f)
                    val prevRight = prev.xDirAdj + prev.widthDirAdj
                    val gap = tp.xDirAdj - prevRight
                    val vShift = abs(tp.yDirAdj - prev.yDirAdj)
                    val crossesTableColumnRule = gap > 0f &&
                        hasVerticalBorderBetween(prevRight, tp.xDirAdj, prev.yDirAdj, tp.yDirAdj, avgSize)
                    if (crossesTableColumnRule || gap > avgSize * 2.2f || vShift > avgSize * 0.6f) {
                        columnChunks.add(currentChunk)
                        currentChunk = mutableListOf()
                    }
                }
                currentChunk.add(tp)
            }
            if (currentChunk.isNotEmpty()) columnChunks.add(currentChunk)

            for (chunk in columnChunks) {
                val nonBlank = chunk.filter { !it.unicode.isNullOrEmpty() }
                if (nonBlank.isEmpty()) continue
                val fullText = nonBlank.joinToString("") { it.unicode }.trim()
                if (fullText.isBlank()) continue

                // Build contiguous style spans within this line
                val spans = mutableListOf<StyledSpan>()
                val buf = StringBuilder()
                var curMeta: StyleMeta? = null

                fun flushBuf() {
                    val m = curMeta ?: return
                    val s = buf.toString()
                    if (s.isNotEmpty()) {
                        spans.add(
                            StyledSpan(
                                text = s,
                                fontFamily = m.family,
                                isBold = m.isBold,
                                isItalic = m.isItalic,
                                fontSizePt = m.sizePt,
                                textColorArgb = 0xFF1B1C1EL,
                                rawFontName = m.rawName,
                                cleanFontName = m.cleanName
                            )
                        )
                    }
                    buf.clear()
                }

                for (tp in nonBlank) {
                    val m = readStyleMeta(tp)
                    if (curMeta != null && !tp.unicode.isNullOrBlank() && !sameMeta(curMeta!!, m)) {
                        flushBuf()
                        curMeta = m
                    } else if (curMeta == null) {
                        curMeta = m
                    }
                    buf.append(tp.unicode)
                }
                flushBuf()

                // Trim outer whitespace while keeping inner spacing intact
                val trimmedSpans = trimOuterSpans(spans)
                if (trimmedSpans.isEmpty()) continue

                val first = nonBlank.firstOrNull { !it.unicode.isNullOrBlank() } ?: continue
                val last = nonBlank.lastOrNull { !it.unicode.isNullOrBlank() } ?: continue
                // Use the PDF text font size for geometry. heightDir is derived from
                // the font bounding box and transformed graphics matrix; it can be much
                // larger than the visible font size on some PDFs. Using max(fontSizeInPt,
                // heightDir) inflated line boxes and caused white masks to cover nearby rows.
                val dominantSize = nonBlank
                    .filter { !it.unicode.isNullOrBlank() }
                    .map { resolveFontSizePt(it) }
                    .sorted()
                    .let { if (it.isEmpty()) 12f else it[it.size / 2] }

                val minX = first.xDirAdj.coerceIn(0f, pageW)
                val maxX = (last.xDirAdj + last.widthDirAdj).coerceIn(minX + 4f, pageW)
                val baselineY = nonBlank.map { it.yDirAdj }.sorted().let { it[it.size / 2] }
                val ascent = dominantSize * 0.85f
                val descent = dominantSize * 0.25f
                val topY = (baselineY - ascent).coerceIn(0f, pageH - 2f)
                val bottomY = (baselineY + descent).coerceIn(topY + 4f, pageH)

                onLineReady(
                    ExtractedLine(
                        spans = trimmedSpans,
                        normX = (minX / pageW).coerceIn(0f, 0.98f),
                        normY = (topY / pageH).coerceIn(0f, 0.98f),
                        normWidth = ((maxX - minX) / pageW).coerceIn(0.025f, 1f),
                        normHeight = ((bottomY - topY) / pageH).coerceIn(0.012f, 0.25f),
                        baselineNormY = (baselineY / pageH).coerceIn(0.01f, 0.99f)
                    )
                )
            }
        }

        /**
         * Detect a rendered vertical table rule in the horizontal gap between adjacent
         * PDF text positions. This prevents a left-cell label and a neighbouring amount
         * from being emitted as one editable line/block.
         */
        private fun hasVerticalBorderBetween(
            leftPt: Float,
            rightPt: Float,
            leftBaselinePt: Float,
            rightBaselinePt: Float,
            fontSizePt: Float
        ): Boolean {
            val bitmap = pageBitmap ?: return false
            if (bitmap.isRecycled || rightPt <= leftPt) return false

            val scaleX = bitmap.width / pageW.coerceAtLeast(1f)
            val scaleY = bitmap.height / pageH.coerceAtLeast(1f)
            val xStart = (leftPt * scaleX).roundToInt().coerceIn(0, bitmap.width - 1)
            val xEnd = (rightPt * scaleX).roundToInt().coerceIn(xStart, bitmap.width - 1)
            if (xEnd - xStart < 1) return false

            val baseline = ((leftBaselinePt + rightBaselinePt) * 0.5f) * scaleY
            val halfHeight = (fontSizePt * 1.15f * scaleY).coerceAtLeast(3f)
            val yStart = (baseline - halfHeight).roundToInt().coerceIn(0, bitmap.height - 1)
            val yEnd = (baseline + halfHeight * 0.45f).roundToInt().coerceIn(yStart + 1, bitmap.height - 1)
            val sampleStep = max(1, (yEnd - yStart) / 24)

            for (x in xStart..xEnd) {
                var dark = 0
                var total = 0
                for (y in yStart..yEnd step sampleStep) {
                    val pixel = bitmap.getPixel(x, y)
                    val luminance = 0.299 * Color.red(pixel) +
                        0.587 * Color.green(pixel) +
                        0.114 * Color.blue(pixel)
                    if (luminance < 115) dark++
                    total++
                }
                // A table rule is a continuous dark stroke; text glyphs are not.
                if (total >= 5 && dark.toFloat() / total >= 0.72f) return true
            }
            return false
        }

        private data class StyleMeta(
            val rawName: String,
            val cleanName: String,
            val family: PdfFontFamily,
            val isBold: Boolean,
            val isItalic: Boolean,
            val sizePt: Float
        )

        private fun resolveFontSizePt(tp: TextPosition): Float {
            val ptSize = tp.fontSizeInPt
            val heightFallback = tp.heightDir * 1.15f
            return when {
                ptSize.isFinite() && ptSize in 4f..96f -> ptSize
                heightFallback.isFinite() && heightFallback in 4f..96f -> heightFallback
                ptSize.isFinite() -> ptSize.coerceIn(5f, 96f)
                else -> 12f
            }
        }

        private fun readStyleMeta(tp: TextPosition): StyleMeta {
            val rawFontName = tp.font?.name.orEmpty()
            val clean = if (rawFontName.length > 7 && rawFontName[6] == '+') rawFontName.substring(7) else rawFontName
            val desc = tp.font?.fontDescriptor
            val lower = clean.lowercase()
            val family = when {
                lower.contains("courier") || lower.contains("mono") || lower.contains("consolas") || lower.contains("code") -> PdfFontFamily.MONO
                lower.contains("times") || lower.contains("serif") || lower.contains("georgia") || lower.contains("garamond") || lower.contains("cambria") -> PdfFontFamily.SERIF
                else -> PdfFontFamily.SANS
            }
            val isBold = lower.contains("bold") || lower.contains("heavy") || lower.contains("black") ||
                lower.contains("semibold") || lower.contains("demi") ||
                (desc != null && (desc.isForceBold || desc.fontWeight >= 600f))
            val isItalic = lower.contains("italic") || lower.contains("oblique") ||
                (desc != null && desc.isItalic)
            val sz = resolveFontSizePt(tp)
            return StyleMeta(rawFontName, clean, family, isBold, isItalic, sz)
        }

        private fun sameMeta(a: StyleMeta, b: StyleMeta): Boolean {
            return a.family == b.family &&
                a.isBold == b.isBold &&
                a.isItalic == b.isItalic &&
                abs(a.sizePt - b.sizePt) < 1.1f
        }

        private fun trimOuterSpans(list: List<StyledSpan>): List<StyledSpan> {
            val m = list.toMutableList()
            while (m.isNotEmpty() && m.first().text.isBlank()) m.removeAt(0)
            while (m.isNotEmpty() && m.last().text.isBlank()) m.removeAt(m.lastIndex)
            if (m.isEmpty()) return emptyList()
            m[0] = m[0].copy(text = m[0].text.trimStart())
            val last = m.lastIndex
            m[last] = m[last].copy(text = m[last].text.trimEnd())
            return m.filter { it.text.isNotEmpty() }
        }
    }
}
