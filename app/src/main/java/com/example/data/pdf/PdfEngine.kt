package com.example.data.pdf

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.util.LruCache
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.createBitmap
import com.example.R
import com.example.data.model.AnnotationEntity
import com.example.data.model.AnnotationType
import com.example.data.model.PageOperation
import com.example.data.model.PaperSize
import com.example.data.model.PaperStyle
import com.example.data.model.ScanFilter
import com.example.data.model.SignatureEntity
import com.example.util.Formatters
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class PdfEngine(private val context: Context) {

    private val renderMutex = Mutex()
    private val docsDir: File = File(context.filesDir, "documents").apply { mkdirs() }
    private val exportsDir: File = File(context.filesDir, "exports").apply { mkdirs() }
    private val thumbsDir: File = File(context.cacheDir, "thumbs").apply { mkdirs() }

    private val maxCacheKb = (Runtime.getRuntime().maxMemory() / 1024L / 7L)
        .toInt()
        .coerceIn(16_384, 65_536)

    private val bitmapCache = object : LruCache<String, Bitmap>(maxCacheKb) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    fun getDocumentsDir(): File = docsDir

    fun createTargetFile(baseName: String): File {
        val safe = Formatters.sanitizeFileName(baseName)
        var candidate = File(docsDir, "$safe.pdf")
        var idx = 1
        while (candidate.exists()) {
            candidate = File(docsDir, "$safe ($idx).pdf")
            idx++
        }
        return candidate
    }

    fun clearCacheForFile(filePath: String) {
        val prefix = filePath.hashCode().toString()
        bitmapCache.snapshot().keys.filter { it.startsWith("$prefix:") }.forEach {
            bitmapCache.remove(it)
        }
        thumbsDir.listFiles()?.filter { it.name.startsWith("t_${prefix}_") }?.forEach { it.delete() }
    }

    suspend fun getPageCountAndAspectRatios(file: File): Pair<Int, List<Float>> =
        withContext(Dispatchers.IO) {
            renderMutex.withLock {
                if (!file.exists()) return@withLock 0 to emptyList()
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        val ratios = MutableList(renderer.pageCount) { 0.707f }
                        for (i in 0 until renderer.pageCount) {
                            renderer.openPage(i).use { page ->
                                ratios[i] = if (page.height > 0) page.width.toFloat() / page.height.toFloat() else 0.707f
                            }
                        }
                        renderer.pageCount to ratios
                    }
                }
            }
        }

    suspend fun getPageCount(file: File): Int = withContext(Dispatchers.IO) {
        renderMutex.withLock {
            if (!file.exists()) return@withLock 0
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { it.pageCount }
            }
        }
    }

    suspend fun renderPage(
        file: File,
        pageIndex: Int,
        targetWidthPx: Int
    ): Bitmap? = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext null
        val clampedWidth = targetWidthPx.coerceIn(240, 2200)
        val bucketWidth = ((clampedWidth + 63) / 64) * 64
        val key = "${file.absolutePath.hashCode()}:${file.length()}:${file.lastModified()}:$pageIndex:$bucketWidth"
        bitmapCache.get(key)?.let { if (!it.isRecycled) return@withContext it }

        renderMutex.withLock {
            bitmapCache.get(key)?.let { if (!it.isRecycled) return@withLock it }
            runCatching {
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        if (pageIndex < 0 || pageIndex >= renderer.pageCount) return@use null
                        renderer.openPage(pageIndex).use { page ->
                            val scale = bucketWidth.toFloat() / page.width.coerceAtLeast(1)
                            val bmpW = bucketWidth
                            val bmpH = (page.height * scale).roundToInt().coerceIn(1, 3600)
                            val bitmap = createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                            bitmap.eraseColor(Color.WHITE)
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            bitmapCache.put(key, bitmap)
                            bitmap
                        }
                    }
                }
            }.getOrNull()
        }
    }

    suspend fun renderThumbnail(
        file: File,
        pageIndex: Int = 0,
        widthPx: Int = 260
    ): Bitmap? = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext null
        val hash = file.absolutePath.hashCode()
        val thumbFile = File(thumbsDir, "t_${hash}_${file.lastModified()}_${pageIndex}_$widthPx.jpg")
        val memKey = "$hash:thumb:${file.lastModified()}:$pageIndex:$widthPx"
        bitmapCache.get(memKey)?.let { if (!it.isRecycled) return@withContext it }

        if (thumbFile.exists()) {
            BitmapFactory.decodeFile(thumbFile.absolutePath)?.let { bmp ->
                bitmapCache.put(memKey, bmp)
                return@withContext bmp
            }
        }

        val rendered = renderPage(file, pageIndex, widthPx) ?: return@withContext null
        runCatching {
            FileOutputStream(thumbFile).use { out ->
                rendered.compress(Bitmap.CompressFormat.JPEG, 82, out)
            }
        }
        bitmapCache.put(memKey, rendered)
        rendered
    }

    suspend fun importFromUri(uri: Uri, preferredName: String? = null): Pair<File, Int> =
        withContext(Dispatchers.IO) {
            val resolvedName = preferredName
                ?: queryDisplayName(uri)
                ?: "Imported PDF"
            val target = createTargetFile(Formatters.ensurePdfDisplayTitle(resolvedName))
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(target).use { output -> input.copyTo(output) }
            } ?: error("Could not read selected file.")
            val count = getPageCount(target)
            if (count <= 0) {
                target.delete()
                error("This file is not a valid or supported PDF document.")
            }
            target to count
        }

    suspend fun createNotePdf(
        title: String,
        body: String,
        paperSize: PaperSize,
        paperStyle: PaperStyle
    ): Pair<File, Int> = withContext(Dispatchers.IO) {
        val target = createTargetFile(title.ifBlank { "Untitled Note" })
        val pdf = PdfDocument()
        val pageW = paperSize.widthPt
        val pageH = paperSize.heightPt
        val marginX = 48f
        val marginTop = 64f
        val marginBottom = 56f
        val lineHeight = 22f

        val bgPaint = Paint().apply { color = Color.WHITE }
        val gridPaint = Paint().apply {
            color = Color.parseColor("#E6EAF0")
            strokeWidth = 0.8f
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1B1C1E")
            textSize = 22f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val rulePaint = Paint().apply {
            color = Color.parseColor("#D9231F")
            strokeWidth = 2.2f
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2A2D33")
            textSize = 12.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#8A8F98")
            textSize = 9.5f
        }

        val maxTextWidth = pageW - marginX * 2
        val wrappedLines = wrapParagraphs(body, bodyPaint, maxTextWidth)
        val firstPageStartY = marginTop + 56f
        val nextPageStartY = marginTop + 10f
        val firstPageLines = ((pageH - marginBottom - firstPageStartY) / lineHeight).toInt().coerceAtLeast(1)
        val otherPageLines = ((pageH - marginBottom - nextPageStartY) / lineHeight).toInt().coerceAtLeast(1)

        val chunks = mutableListOf<List<String>>()
        if (wrappedLines.isEmpty()) {
            chunks.add(emptyList())
        } else {
            var idx = 0
            chunks.add(wrappedLines.subList(0, min(firstPageLines, wrappedLines.size)))
            idx += firstPageLines
            while (idx < wrappedLines.size) {
                chunks.add(wrappedLines.subList(idx, min(idx + otherPageLines, wrappedLines.size)))
                idx += otherPageLines
            }
        }

        chunks.forEachIndexed { pageIndex, lines ->
            val info = PdfDocument.PageInfo.Builder(pageW, pageH, pageIndex + 1).create()
            val page = pdf.startPage(info)
            val c = page.canvas
            c.drawRect(0f, 0f, pageW.toFloat(), pageH.toFloat(), bgPaint)
            drawPaperPattern(c, pageW, pageH, paperStyle, gridPaint, lineHeight, if (pageIndex == 0) firstPageStartY else nextPageStartY)

            var y = if (pageIndex == 0) {
                c.drawText(title.ifBlank { "Untitled Note" }, marginX, marginTop + 12f, titlePaint)
                c.drawLine(marginX, marginTop + 26f, marginX + 64f, marginTop + 26f, rulePaint)
                firstPageStartY
            } else {
                nextPageStartY
            }

            lines.forEach { line ->
                c.drawText(line, marginX, y, bodyPaint)
                y += lineHeight
            }
            c.drawText("Page ${pageIndex + 1} of ${chunks.size}", pageW - marginX - 68f, pageH - 26f, footerPaint)
            pdf.finishPage(page)
        }

        FileOutputStream(target).use { pdf.writeTo(it) }
        pdf.close()
        target to chunks.size
    }

    suspend fun createPdfFromImages(
        uris: List<Uri>,
        title: String,
        filter: ScanFilter
    ): Pair<File, Int> = withContext(Dispatchers.IO) {
        require(uris.isNotEmpty()) { "Select at least one image." }
        val target = createTargetFile(title.ifBlank { "Scanned Document" })
        val pdf = PdfDocument()
        val pageW = PaperSize.A4.widthPt
        val pageH = PaperSize.A4.heightPt
        var created = 0

        uris.forEachIndexed { index, uri ->
            val rawBitmap = decodeSampledBitmap(uri, 1600, 2200) ?: return@forEachIndexed
            val filtered = applyScanFilter(rawBitmap, filter)
            if (filtered !== rawBitmap) rawBitmap.recycle()

            val info = PdfDocument.PageInfo.Builder(pageW, pageH, created + 1).create()
            val page = pdf.startPage(info)
            val c = page.canvas
            c.drawColor(Color.WHITE)

            val pad = if (filter == ScanFilter.ORIGINAL) 12f else 18f
            val availW = pageW - pad * 2f
            val availH = pageH - pad * 2f
            val scale = min(availW / filtered.width, availH / filtered.height)
            val drawW = filtered.width * scale
            val drawH = filtered.height * scale
            val left = (pageW - drawW) / 2f
            val top = (pageH - drawH) / 2f
            c.drawBitmap(filtered, null, RectF(left, top, left + drawW, top + drawH), Paint(Paint.FILTER_BITMAP_FLAG))
            pdf.finishPage(page)
            filtered.recycle()
            created++
        }

        if (created == 0) {
            pdf.close()
            error("Unable to read selected images.")
        }

        FileOutputStream(target).use { pdf.writeTo(it) }
        pdf.close()
        target to created
    }

    suspend fun mergePdfs(files: List<File>, outputTitle: String): Pair<File, Int> =
        withContext(Dispatchers.IO) {
            require(files.size >= 2) { "Select at least two PDF files to combine." }
            val existing = files.filter { it.exists() }
            require(existing.isNotEmpty()) { "No readable pages found to combine." }

            val target = createTargetFile(outputTitle.ifBlank { "Merged PDF" })
            val lossless = try {
                mergeLossless(existing, target)
            } catch (e: Exception) {
                null
            }
            if (lossless != null && lossless > 0) {
                target to lossless
            } else {
                // Encrypted or damaged source: fall back to rendering the pages.
                mergePdfsRasterised(existing, target)
            }
        }

    /**
     * Copies the pages as they are, so the text stays selectable, searchable and
     * the output file stays small. Returns the page count, or null if nothing
     * could be imported.
     */
    private fun mergeLossless(files: List<File>, target: File): Int? {
        val output = PDDocument()
        try {
            files.forEach { src ->
                PDDocument.load(src).use { doc ->
                    for (page in doc.pages) output.importPage(page)
                }
            }
            if (output.numberOfPages == 0) return null
            output.save(target)
            return output.numberOfPages
        } finally {
            output.close()
        }
    }

    private suspend fun mergePdfsRasterised(
        files: List<File>,
        target: File
    ): Pair<File, Int> =
        withContext(Dispatchers.IO) {
            val pdf = PdfDocument()
            var outPageNumber = 0

            renderMutex.withLock {
                files.forEach { src ->
                    if (!src.exists()) return@forEach
                    ParcelFileDescriptor.open(src, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                        PdfRenderer(pfd).use { renderer ->
                            for (i in 0 until renderer.pageCount) {
                                renderer.openPage(i).use { srcPage ->
                                    val w = srcPage.width
                                    val h = srcPage.height
                                    val renderW = (w * 2).coerceIn(720, 1600)
                                    val renderH = (renderW.toFloat() * h / w).roundToInt().coerceIn(720, 2200)
                                    val bmp = createBitmap(renderW, renderH, Bitmap.Config.ARGB_8888)
                                    bmp.eraseColor(Color.WHITE)
                                    srcPage.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)

                                    outPageNumber++
                                    val outInfo = PdfDocument.PageInfo.Builder(w, h, outPageNumber).create()
                                    val outPage = pdf.startPage(outInfo)
                                    outPage.canvas.drawBitmap(
                                        bmp,
                                        null,
                                        RectF(0f, 0f, w.toFloat(), h.toFloat()),
                                        Paint(Paint.FILTER_BITMAP_FLAG)
                                    )
                                    pdf.finishPage(outPage)
                                    bmp.recycle()
                                }
                            }
                        }
                    }
                }
            }

            if (outPageNumber == 0) {
                pdf.close()
                error("No readable pages found to combine.")
            }

            FileOutputStream(target).use { pdf.writeTo(it) }
            pdf.close()
            target to outPageNumber
        }

    suspend fun organizePdf(
        sourceFile: File,
        operations: List<PageOperation>,
        outputTitle: String
    ): Pair<File, Int> = withContext(Dispatchers.IO) {
        require(operations.isNotEmpty()) { "Keep at least one page." }
        val target = createTargetFile(outputTitle)
        val lossless = try {
            organizeLossless(sourceFile, operations, target)
        } catch (e: Exception) {
            null
        }
        if (lossless != null && lossless > 0) {
            target to lossless
        } else {
            // Encrypted or damaged source: fall back to rendering the pages.
            organizePdfRasterised(sourceFile, operations, target)
        }
    }

    /**
     * Rebuilds the page order and rotation without rasterising, so the text of
     * every kept page survives untouched.
     */
    private fun organizeLossless(
        sourceFile: File,
        operations: List<PageOperation>,
        target: File
    ): Int? {
        PDDocument.load(sourceFile).use { source ->
            val output = PDDocument()
            try {
                var count = 0
                for (op in operations) {
                    if (op.sourcePageIndex !in 0 until source.numberOfPages) continue
                    val page = output.importPage(source.getPage(op.sourcePageIndex))
                    val rotation = ((op.rotationDegrees % 360) + 360) % 360
                    if (rotation != 0) page.rotation = (page.rotation + rotation) % 360
                    count++
                }
                if (count == 0) return null
                output.save(target)
                return count
            } finally {
                output.close()
            }
        }
    }

    private suspend fun organizePdfRasterised(
        sourceFile: File,
        operations: List<PageOperation>,
        target: File
    ): Pair<File, Int> = withContext(Dispatchers.IO) {
        val pdf = PdfDocument()
        var outIndex = 0

        renderMutex.withLock {
            ParcelFileDescriptor.open(sourceFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    operations.forEach { op ->
                        if (op.sourcePageIndex !in 0 until renderer.pageCount) return@forEach
                        renderer.openPage(op.sourcePageIndex).use { srcPage ->
                            val rot = ((op.rotationDegrees % 360) + 360) % 360
                            val swap = rot == 90 || rot == 270
                            val outW = if (swap) srcPage.height else srcPage.width
                            val outH = if (swap) srcPage.width else srcPage.height
                            val renderW = (srcPage.width * 2).coerceIn(720, 1600)
                            val renderH = (renderW.toFloat() * srcPage.height / srcPage.width).roundToInt().coerceIn(720, 2200)
                            val bmp = createBitmap(renderW, renderH, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(Color.WHITE)
                            srcPage.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)

                            outIndex++
                            val pageInfo = PdfDocument.PageInfo.Builder(outW, outH, outIndex).create()
                            val page = pdf.startPage(pageInfo)
                            val canvas = page.canvas
                            canvas.save()
                            when (rot) {
                                90 -> {
                                    canvas.translate(outW.toFloat(), 0f)
                                    canvas.rotate(90f)
                                    canvas.drawBitmap(bmp, null, RectF(0f, 0f, outH.toFloat(), outW.toFloat()), Paint(Paint.FILTER_BITMAP_FLAG))
                                }
                                180 -> {
                                    canvas.translate(outW.toFloat(), outH.toFloat())
                                    canvas.rotate(180f)
                                    canvas.drawBitmap(bmp, null, RectF(0f, 0f, outW.toFloat(), outH.toFloat()), Paint(Paint.FILTER_BITMAP_FLAG))
                                }
                                270 -> {
                                    canvas.translate(0f, outH.toFloat())
                                    canvas.rotate(270f)
                                    canvas.drawBitmap(bmp, null, RectF(0f, 0f, outH.toFloat(), outW.toFloat()), Paint(Paint.FILTER_BITMAP_FLAG))
                                }
                                else -> canvas.drawBitmap(bmp, null, RectF(0f, 0f, outW.toFloat(), outH.toFloat()), Paint(Paint.FILTER_BITMAP_FLAG))
                            }
                            canvas.restore()
                            pdf.finishPage(page)
                            bmp.recycle()
                        }
                    }
                }
            }
        }

        if (outIndex == 0) {
            pdf.close()
            error("No valid pages selected.")
        }

        FileOutputStream(target).use { pdf.writeTo(it) }
        pdf.close()
        target to outIndex
    }

    suspend fun compressPdf(
        sourceFile: File,
        jpegQuality: Int,
        scaleFactor: Float,
        outputTitle: String
    ): Pair<File, Int> = withContext(Dispatchers.IO) {
        val target = createTargetFile(outputTitle)
        // Shrink the pictures and leave the text alone.
        val lossless = try {
            compressLossless(sourceFile, jpegQuality, scaleFactor, target)
        } catch (e: Exception) {
            null
        }
        if (lossless != null && lossless > 0) {
            target to lossless
        } else {
            // Fallback: render the pages. This loses the text, so it is only used
            // when the file cannot be rewritten.
            target.delete()
            compressPdfRasterised(sourceFile, jpegQuality, scaleFactor, outputTitle)
        }
    }

    /**
     * Re-encodes the embedded images and saves the file again. Text, vectors and
     * the page structure stay exactly as they are, so the result is still a real
     * document and not a picture of one.
     */
    private fun compressLossless(
        sourceFile: File,
        jpegQuality: Int,
        scaleFactor: Float,
        target: File
    ): Int? {
        val quality = jpegQuality.coerceIn(25, 95) / 100f
        val downsample = scaleFactor.coerceIn(0.35f, 1f)
        PDDocument.load(sourceFile).use { doc ->
            for (pageIndex in 0 until doc.numberOfPages) {
                val page = doc.getPage(pageIndex)
                val resources = page.resources ?: continue
                for (name in resources.xObjectNames.toList()) {
                    val image = runCatching { resources.getXObject(name) }
                        .getOrNull() as? PDImageXObject ?: continue
                    // JPEG has no alpha channel, so leave masked images untouched.
                    if (image.isStencil) continue
                    if (image.cosObject.getCOSName(COSName.SMASK) != null) continue
                    val bitmap = runCatching { image.image }.getOrNull() ?: continue
                    if (bitmap.width < 64 || bitmap.height < 64) continue

                    val width = (bitmap.width * downsample).roundToInt().coerceAtLeast(32)
                    val height = (bitmap.height * downsample).roundToInt().coerceAtLeast(32)
                    val scaled = if (width == bitmap.width && height == bitmap.height) {
                        bitmap
                    } else {
                        Bitmap.createScaledBitmap(bitmap, width, height, true)
                    }
                    val replacement = runCatching {
                        JPEGFactory.createFromImage(doc, scaled, quality)
                    }.getOrNull()
                    if (scaled !== bitmap) scaled.recycle()
                    if (replacement != null) resources.put(name, replacement)
                }
            }
            doc.save(target)
            return doc.numberOfPages
        }
    }

    private suspend fun compressPdfRasterised(
        sourceFile: File,
        jpegQuality: Int,
        scaleFactor: Float,
        outputTitle: String
    ): Pair<File, Int> = withContext(Dispatchers.IO) {
        val target = createTargetFile(outputTitle)
        val pdf = PdfDocument()
        var pages = 0

        renderMutex.withLock {
            ParcelFileDescriptor.open(sourceFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    for (i in 0 until renderer.pageCount) {
                        renderer.openPage(i).use { srcPage ->
                            val w = srcPage.width
                            val h = srcPage.height
                            val rw = (w * scaleFactor).roundToInt().coerceIn(360, 1400)
                            val rh = (rw.toFloat() * h / w).roundToInt().coerceIn(360, 2000)
                            val bmp = createBitmap(rw, rh, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(Color.WHITE)
                            srcPage.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)

                            val baos = ByteArrayOutputStream()
                            bmp.compress(Bitmap.CompressFormat.JPEG, jpegQuality.coerceIn(25, 95), baos)
                            bmp.recycle()
                            val compressedBytes = baos.toByteArray()
                            val redecoded = BitmapFactory.decodeByteArray(compressedBytes, 0, compressedBytes.size)

                            pages++
                            val pageInfo = PdfDocument.PageInfo.Builder(w, h, pages).create()
                            val outPage = pdf.startPage(pageInfo)
                            if (redecoded != null) {
                                outPage.canvas.drawBitmap(
                                    redecoded,
                                    null,
                                    RectF(0f, 0f, w.toFloat(), h.toFloat()),
                                    Paint(Paint.FILTER_BITMAP_FLAG)
                                )
                                redecoded.recycle()
                            }
                            pdf.finishPage(outPage)
                        }
                    }
                }
            }
        }

        FileOutputStream(target).use { pdf.writeTo(it) }
        pdf.close()
        target to pages
    }

    /**
     * Replaces text in place. The font size, baseline and position of the original
     * run are kept, so the page layout does not shift.
     */
    suspend fun replaceText(
        sourceFile: File,
        find: String,
        replace: String,
        outputTitle: String
    ): Pair<File, Int> = withContext(Dispatchers.IO) {
        val target = createTargetFile(outputTitle)
        val pageCount = getPageCount(sourceFile)
        var replacements = 0
        val editsByPage = LinkedHashMap<Int, List<EditableTextBlock>>()

        for (page in 0 until pageCount) {
            val blocks = PdfTextEditor.extractEditableBlocks(sourceFile, page, this@PdfEngine)
            val changed = blocks.mapNotNull { block ->
                if (!block.originalText.contains(find)) return@mapNotNull null
                replacements += block.originalText.split(find).size - 1
                block.copy(editedText = block.originalText.replace(find, replace))
            }
            if (changed.isNotEmpty()) editsByPage[page] = changed
        }

        if (replacements == 0) {
            error("\"$find\" was not found. Scanned pages need OCR before their text can be edited.")
        }

        PdfTextEditor.applyTextEdits(sourceFile, editsByPage, target, false)
        target to pageCount
    }

    suspend fun exportAnnotatedPdf(
        sourceFile: File,
        annotations: List<AnnotationEntity>,
        signatures: List<SignatureEntity>,
        outputTitle: String
    ): Pair<File, Int> = withContext(Dispatchers.IO) {
        val target = createTargetFile(outputTitle)
        // Draw on the real pages so the text of the document survives.
        val lossless = try {
            exportAnnotatedLossless(sourceFile, annotations, signatures, target)
        } catch (e: Exception) {
            null
        }
        if (lossless != null && lossless > 0) {
            target to lossless
        } else {
            // Fallback for files PDFBox cannot handle: render the pages instead.
            target.delete()
            exportAnnotatedPdfRasterised(sourceFile, annotations, signatures, outputTitle)
        }
    }

    /**
     * Writes the annotations into the existing page content streams, so the text
     * stays selectable and the file stays small.
     */
    private fun exportAnnotatedLossless(
        sourceFile: File,
        annotations: List<AnnotationEntity>,
        signatures: List<SignatureEntity>,
        target: File
    ): Int? {
        val signaturesById = signatures.associateBy { it.id }
        val byPage = annotations.groupBy { it.pageIndex }
        PDDocument.load(sourceFile).use { doc ->
            for (index in 0 until doc.numberOfPages) {
                val pageAnnotations = byPage[index].orEmpty()
                if (pageAnnotations.isEmpty()) continue
                val page = doc.getPage(index)
                val box = page.cropBox ?: page.mediaBox
                PDPageContentStream(
                    doc,
                    page,
                    PDPageContentStream.AppendMode.APPEND,
                    true,
                    true
                ).use { stream ->
                    pageAnnotations.forEach { annotation ->
                        drawAnnotationOnPage(stream, box, annotation, signaturesById)
                    }
                }
            }
            doc.save(target)
            return doc.numberOfPages
        }
    }

    private fun drawAnnotationOnPage(
        stream: PDPageContentStream,
        box: PDRectangle,
        annotation: AnnotationEntity,
        signaturesById: Map<Long, SignatureEntity>
    ) {
        val type = runCatching { AnnotationType.valueOf(annotation.type) }.getOrNull() ?: return
        val pageW = box.width.coerceAtLeast(1f)
        val pageH = box.height.coerceAtLeast(1f)
        val left = box.lowerLeftX
        val bottom = box.lowerLeftY
        val color = annotation.colorArgb.toInt()
        val red = Color.red(color) / 255f
        val green = Color.green(color) / 255f
        val blue = Color.blue(color) / 255f

        fun px(normalized: Float) = left + normalized * pageW
        // Annotation coordinates are top-down; PDF draws from the bottom-left.
        fun py(normalized: Float) = bottom + (1f - normalized) * pageH

        when (type) {
            AnnotationType.HIGHLIGHT, AnnotationType.UNDERLINE, AnnotationType.FREEHAND -> {
                val points = Formatters.decodePoints(annotation.pointsJson)
                if (points.size < 2) return
                stream.setStrokingColor(red, green, blue)
                stream.setLineWidth((annotation.strokeWidth * pageW).coerceAtLeast(1.5f))
                stream.moveTo(px(points.first().x), py(points.first().y))
                for (i in 1 until points.size) {
                    stream.lineTo(px(points[i].x), py(points[i].y))
                }
                stream.stroke()
            }

            AnnotationType.TEXT -> {
                val size = (annotation.height * pageH).coerceIn(10f, 36f)
                stream.setNonStrokingColor(red, green, blue)
                var lineTop = annotation.y
                annotation.textContent.split("\n").forEach { line ->
                    if (line.isNotEmpty() &&
                        runCatching { PDType1Font.HELVETICA.encode(line) }.isSuccess
                    ) {
                        stream.beginText()
                        stream.setFont(PDType1Font.HELVETICA, size)
                        stream.newLineAtOffset(px(annotation.x), py(lineTop) - size)
                        stream.showText(line)
                        stream.endText()
                    }
                    lineTop += (size * 1.25f) / pageH
                }
            }

            AnnotationType.NOTE -> {
                val cx = px(annotation.x)
                val cy = py(annotation.y)
                stream.setNonStrokingColor(0.99f, 0.88f, 0.28f)
                stream.addRect(cx - 11f, cy - 11f, 22f, 22f)
                stream.fill()
                stream.setStrokingColor(0.79f, 0.54f, 0.02f)
                stream.setLineWidth(1.2f)
                stream.addRect(cx - 11f, cy - 11f, 22f, 22f)
                stream.stroke()
            }

            AnnotationType.SIGNATURE -> {
                val boxLeft = px(annotation.x)
                val boxTop = py(annotation.y)
                val boxW = (annotation.width * pageW).coerceAtLeast(80f)
                val boxH = (annotation.height * pageH).coerceAtLeast(36f)
                val signature = annotation.textContent.toLongOrNull()?.let { signaturesById[it] }

                if (signature != null && signature.isTyped) {
                    val sigColor = signature.colorArgb.toInt()
                    stream.setNonStrokingColor(
                        Color.red(sigColor) / 255f,
                        Color.green(sigColor) / 255f,
                        Color.blue(sigColor) / 255f
                    )
                    runCatching {
                        stream.setFont(PDType1Font.HELVETICA_OBLIQUE, boxH * 0.72f)
                        stream.beginText()
                        stream.newLineAtOffset(boxLeft + 4f, boxTop - boxH * 0.72f)
                        stream.showText(signature.typedText)
                        stream.endText()
                    }
                } else {
                    val strokes = Formatters.decodeStrokes(
                        annotation.pointsJson.ifBlank { signature?.strokesJson ?: "[]" }
                    )
                    val sigColor = signature?.colorArgb?.toInt() ?: color
                    stream.setStrokingColor(
                        Color.red(sigColor) / 255f,
                        Color.green(sigColor) / 255f,
                        Color.blue(sigColor) / 255f
                    )
                    stream.setLineWidth(2.2f)
                    strokes.forEach { stroke ->
                        if (stroke.size >= 2) {
                            stream.moveTo(boxLeft + stroke.first().x * boxW, boxTop - stroke.first().y * boxH)
                            for (i in 1 until stroke.size) {
                                stream.lineTo(boxLeft + stroke[i].x * boxW, boxTop - stroke[i].y * boxH)
                            }
                            stream.stroke()
                        }
                    }
                }
            }
        }
    }

    private suspend fun exportAnnotatedPdfRasterised(
        sourceFile: File,
        annotations: List<AnnotationEntity>,
        signatures: List<SignatureEntity>,
        outputTitle: String
    ): Pair<File, Int> = withContext(Dispatchers.IO) {
        val target = createTargetFile(outputTitle)
        val sigMap = signatures.associateBy { it.id }
        val byPage = annotations.groupBy { it.pageIndex }
        val signatureTypeface = runCatching { ResourcesCompat.getFont(context, R.font.caveat) }.getOrNull()
            ?: Typeface.create(Typeface.SERIF, Typeface.ITALIC)
        val pdf = PdfDocument()
        var totalPages = 0

        renderMutex.withLock {
            ParcelFileDescriptor.open(sourceFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    for (i in 0 until renderer.pageCount) {
                        renderer.openPage(i).use { srcPage ->
                            val w = srcPage.width
                            val h = srcPage.height
                            val rw = (w * 2).coerceIn(720, 1600)
                            val rh = (rw.toFloat() * h / w).roundToInt().coerceIn(720, 2200)
                            val bmp = createBitmap(rw, rh, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(Color.WHITE)
                            srcPage.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)

                            totalPages++
                            val pageInfo = PdfDocument.PageInfo.Builder(w, h, totalPages).create()
                            val outPage = pdf.startPage(pageInfo)
                            val canvas = outPage.canvas
                            canvas.drawBitmap(bmp, null, RectF(0f, 0f, w.toFloat(), h.toFloat()), Paint(Paint.FILTER_BITMAP_FLAG))
                            bmp.recycle()

                            val pageAnns = byPage[i].orEmpty()
                            pageAnns.forEach { ann ->
                                drawAnnotationOnPdfCanvas(canvas, w.toFloat(), h.toFloat(), ann, sigMap, signatureTypeface)
                            }
                            pdf.finishPage(outPage)
                        }
                    }
                }
            }
        }

        FileOutputStream(target).use { pdf.writeTo(it) }
        pdf.close()
        target to totalPages
    }

    private fun drawAnnotationOnPdfCanvas(
        canvas: Canvas,
        pageW: Float,
        pageH: Float,
        ann: AnnotationEntity,
        signaturesById: Map<Long, SignatureEntity>,
        signatureTypeface: Typeface
    ) {
        val type = runCatching { AnnotationType.valueOf(ann.type) }.getOrNull() ?: return
        val colorInt = ann.colorArgb.toInt()

        when (type) {
            AnnotationType.HIGHLIGHT, AnnotationType.UNDERLINE, AnnotationType.FREEHAND -> {
                val pts = Formatters.decodePoints(ann.pointsJson)
                if (pts.size < 2) return
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeCap = if (type == AnnotationType.HIGHLIGHT) Paint.Cap.SQUARE else Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                    color = colorInt
                    alpha = (ann.alpha * 255).roundToInt().coerceIn(20, 255)
                    strokeWidth = (ann.strokeWidth * pageW).coerceAtLeast(1.5f)
                }
                val path = Path().apply {
                    moveTo(pts.first().x * pageW, pts.first().y * pageH)
                    for (k in 1 until pts.size) {
                        lineTo(pts[k].x * pageW, pts[k].y * pageH)
                    }
                }
                canvas.drawPath(path, paint)
            }
            AnnotationType.TEXT -> {
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = colorInt
                    textSize = (ann.height * pageH).coerceIn(10f, 36f)
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                }
                val x = ann.x * pageW
                var y = ann.y * pageH + paint.textSize
                ann.textContent.split("\n").forEach { line ->
                    canvas.drawText(line, x, y, paint)
                    y += paint.textSize * 1.25f
                }
            }
            AnnotationType.NOTE -> {
                val cx = ann.x * pageW
                val cy = ann.y * pageH
                val r = 11f
                val bubblePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FDE047") }
                val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#CA8A04")
                    style = Paint.Style.STROKE
                    strokeWidth = 1.2f
                }
                val rect = RectF(cx - r, cy - r, cx + r, cy + r)
                canvas.drawRoundRect(rect, 4f, 4f, bubblePaint)
                canvas.drawRoundRect(rect, 4f, 4f, borderPaint)
                val lineP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#713F12")
                    strokeWidth = 1.4f
                }
                canvas.drawLine(cx - 5f, cy - 3f, cx + 5f, cy - 3f, lineP)
                canvas.drawLine(cx - 5f, cy + 2f, cx + 3f, cy + 2f, lineP)
            }
            AnnotationType.SIGNATURE -> {
                val boxLeft = ann.x * pageW
                val boxTop = ann.y * pageH
                val boxW = (ann.width * pageW).coerceAtLeast(80f)
                val boxH = (ann.height * pageH).coerceAtLeast(36f)
                val sigId = ann.textContent.toLongOrNull()
                val sig = sigId?.let { signaturesById[it] }
                if (sig != null && sig.isTyped) {
                    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = sig.colorArgb.toInt()
                        typeface = signatureTypeface
                        textSize = boxH * 0.72f
                    }
                    canvas.drawText(sig.typedText, boxLeft + 4f, boxTop + boxH * 0.72f, p)
                } else {
                    val strokes = Formatters.decodeStrokes(ann.pointsJson.ifBlank { sig?.strokesJson ?: "[]" })
                    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = sig?.colorArgb?.toInt() ?: colorInt
                        style = Paint.Style.STROKE
                        strokeWidth = 2.6f
                        strokeCap = Paint.Cap.ROUND
                        strokeJoin = Paint.Join.ROUND
                    }
                    strokes.forEach { stroke ->
                        if (stroke.size >= 2) {
                            val path = Path().apply {
                                moveTo(boxLeft + stroke.first().x * boxW, boxTop + stroke.first().y * boxH)
                                for (k in 1 until stroke.size) {
                                    lineTo(boxLeft + stroke[k].x * boxW, boxTop + stroke[k].y * boxH)
                                }
                            }
                            canvas.drawPath(path, p)
                        }
                    }
                }
            }
        }
    }

    fun sharePdf(activityContext: Context, file: File, displayTitle: String) {
        if (!file.exists()) return
        val authority = "${activityContext.packageName}.fileprovider"
        val uri = FileProvider.getUriForFile(activityContext, authority, file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, displayTitle)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        activityContext.startActivity(Intent.createChooser(intent, "Share PDF"))
    }

    fun printPdf(activity: Activity, file: File, displayTitle: String) {
        if (!file.exists()) return
        val printManager = activity.getSystemService(Context.PRINT_SERVICE) as PrintManager
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder("${Formatters.sanitizeFileName(displayTitle)}.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                runCatching {
                    FileInputStream(file).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            val buf = ByteArray(8192)
                            var len: Int
                            while (input.read(buf).also { len = it } > 0) {
                                if (cancellationSignal?.isCanceled == true) {
                                    callback.onWriteCancelled()
                                    return@runCatching
                                }
                                output.write(buf, 0, len)
                            }
                        }
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                }.onFailure {
                    callback.onWriteFailed(it.message)
                }
            }
        }
        printManager.print(displayTitle, adapter, PrintAttributes.Builder().build())
    }

    fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
    }

    private fun decodeSampledBitmap(uri: Uri, reqW: Int, reqH: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        var sample = 1
        while (bounds.outHeight / sample > reqH || bounds.outWidth / sample > reqW) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        }
    }

    private fun applyScanFilter(src: Bitmap, filter: ScanFilter): Bitmap {
        if (filter == ScanFilter.ORIGINAL) return src
        val out = createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val cm = when (filter) {
            ScanFilter.ORIGINAL -> ColorMatrix()
            ScanFilter.ENHANCED -> ColorMatrix(
                floatArrayOf(
                    1.28f, 0f, 0f, 0f, -18f,
                    0f, 1.28f, 0f, 0f, -18f,
                    0f, 0f, 1.28f, 0f, -18f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            ScanFilter.GRAYSCALE -> ColorMatrix().apply { setSaturation(0f) }
            ScanFilter.BLACK_WHITE -> {
                val gray = ColorMatrix().apply { setSaturation(0f) }
                val contrast = ColorMatrix(
                    floatArrayOf(
                        2.1f, 0f, 0f, 0f, -125f,
                        0f, 2.1f, 0f, 0f, -125f,
                        0f, 0f, 2.1f, 0f, -125f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                gray.postConcat(contrast)
                gray
            }
        }
        val paint = Paint().apply { colorFilter = ColorMatrixColorFilter(cm) }
        canvas.drawBitmap(src, 0f, 0f, paint)
        return out
    }

    private fun drawPaperPattern(
        canvas: Canvas,
        pageW: Int,
        pageH: Int,
        style: PaperStyle,
        paint: Paint,
        lineHeight: Float,
        startY: Float
    ) {
        when (style) {
            PaperStyle.BLANK -> Unit
            PaperStyle.LINED -> {
                var y = startY + 5f
                while (y < pageH - 46f) {
                    canvas.drawLine(40f, y, pageW - 40f, y, paint)
                    y += lineHeight
                }
            }
            PaperStyle.GRID -> {
                val step = 22f
                var x = 22f
                while (x < pageW) {
                    canvas.drawLine(x, 22f, x, pageH - 22f, paint)
                    x += step
                }
                var y = 22f
                while (y < pageH) {
                    canvas.drawLine(22f, y, pageW - 22f, y, paint)
                    y += step
                }
            }
        }
    }

    private fun wrapParagraphs(text: String, paint: Paint, maxWidth: Float): List<String> {
        val result = mutableListOf<String>()
        text.split("\n").forEach { para ->
            if (para.isBlank()) {
                result.add("")
            } else {
                val words = para.split(" ")
                var current = ""
                for (w in words) {
                    val candidate = if (current.isEmpty()) w else "$current $w"
                    if (paint.measureText(candidate) <= maxWidth) {
                        current = candidate
                    } else {
                        if (current.isNotEmpty()) result.add(current)
                        current = w
                    }
                }
                if (current.isNotEmpty()) result.add(current)
            }
        }
        return result
    }
}
