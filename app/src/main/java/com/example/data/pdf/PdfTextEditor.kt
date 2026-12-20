package com.example.data.pdf

import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.font.PDFont
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import java.io.File
import kotlin.math.abs

/**
 * In-place text replacement.
 *
 * A PDF has no paragraphs: it stores glyphs at coordinates. So "editing" a word
 * means covering the old glyphs with the page background and drawing the new
 * text on the SAME baseline, at the SAME font size and position. Nothing else on
 * the page moves, which is what keeps the layout and the remaining text intact.
 *
 * Known limits, by design of the format:
 *  - the old text is still inside the file (copy/search will still find it);
 *  - the replacement is not re-flowed, so it must not be much longer;
 *  - a glyph that is not in the embedded subset font falls back to Helvetica.
 */
object PdfTextEditor {

    data class Result(val replacements: Int, val pages: Int)

    /** One run of glyphs sharing a baseline, in PDF coordinates (origin bottom-left). */
    private class Run(
        val text: String,
        val left: Float,
        val baseline: Float,
        val width: Float,
        val height: Float,
        val fontSize: Float,
        val font: PDFont?
    )

    fun replaceAll(source: File, target: File, find: String, replace: String): Result {
        require(find.isNotEmpty()) { "Type the text you want to change." }
        PDDocument.load(source).use { document ->
            var total = 0
            for (pageIndex in 0 until document.numberOfPages) {
                val page = document.getPage(pageIndex)
                val pageHeight = page.mediaBox.height
                val runs = collectRuns(document, pageIndex, pageHeight)
                    .filter { it.text.contains(find) }
                if (runs.isEmpty()) continue

                PDPageContentStream(
                    document,
                    page,
                    PDPageContentStream.AppendMode.APPEND,
                    true,
                    true
                ).use { stream ->
                    for (run in runs) {
                        cover(stream, run)
                        draw(stream, run, run.text.replace(find, replace))
                        total++
                    }
                }
            }
            document.save(target)
            return Result(total, document.numberOfPages)
        }
    }

    // ------------------------------------------------------------- reading

    private class Collector : PDFTextStripper() {
        val glyphs = ArrayList<TextPosition>()

        override fun writeString(text: String, textPositions: List<TextPosition>) {
            glyphs.addAll(textPositions)
        }
    }

    private fun collectRuns(
        document: PDDocument,
        pageIndex: Int,
        pageHeight: Float
    ): List<Run> {
        val collector = Collector()
        collector.startPage = pageIndex + 1
        collector.endPage = pageIndex + 1
        collector.sortByPosition = true
        runCatching { collector.getText(document) }

        val glyphs = collector.glyphs
        if (glyphs.isEmpty()) return emptyList()

        val runs = ArrayList<Run>()
        var current = ArrayList<TextPosition>()
        var lastBaseline = Float.NaN
        var lastRight = Float.NaN

        fun flush() {
            if (current.isNotEmpty()) {
                val text = current.joinToString("") { it.unicode ?: "" }
                if (text.isNotBlank()) {
                    val left = current.minOf { it.xDirAdj }
                    val right = current.maxOf { it.xDirAdj + it.widthDirAdj }
                    val size = current.first().fontSizeInPt
                    val height = current.maxOf { it.heightDir }.coerceAtLeast(size)
                    runs.add(
                        Run(
                            text = text,
                            left = left,
                            baseline = pageHeight - current.first().yDirAdj,
                            width = (right - left).coerceAtLeast(1f),
                            height = height,
                            fontSize = size,
                            font = current.first().font
                        )
                    )
                }
            }
            current = ArrayList()
        }

        for (glyph in glyphs) {
            val baseline = glyph.yDirAdj
            val left = glyph.xDirAdj
            val right = left + glyph.widthDirAdj
            val sameLine = !lastBaseline.isNaN() && abs(baseline - lastBaseline) < 2f
            val adjacent = !lastRight.isNaN() && left - lastRight < glyph.fontSizeInPt * 0.35f
            if (current.isNotEmpty() && (!sameLine || !adjacent)) flush()
            current.add(glyph)
            lastBaseline = baseline
            lastRight = right
        }
        flush()
        return runs
    }

    // ------------------------------------------------------------- writing

    private fun cover(stream: PDPageContentStream, run: Run) {
        stream.setNonStrokingColor(1f, 1f, 1f)
        val bottom = run.baseline - run.height * 0.30f
        stream.addRect(run.left - 0.6f, bottom, run.width + 1.2f, run.height * 1.20f)
        stream.fill()
    }

    private fun draw(stream: PDPageContentStream, run: Run, text: String) {
        stream.setNonStrokingColor(0f, 0f, 0f)
        stream.beginText()
        stream.newLineAtOffset(run.left, run.baseline)
        val original = run.font
        val canUseOriginal = original != null && runCatching { original.encode(text) }.isSuccess
        stream.setFont(if (canUseOriginal) original!! else PDType1Font.HELVETICA, run.fontSize)
        stream.showText(text)
        stream.endText()
    }
}
