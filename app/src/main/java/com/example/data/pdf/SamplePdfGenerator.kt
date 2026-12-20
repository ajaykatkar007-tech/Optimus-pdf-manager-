package com.example.data.pdf

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

data class SeededDocInfo(
    val title: String,
    val file: File,
    val pageCount: Int,
    val isStarred: Boolean,
    val folder: String
)

object SamplePdfGenerator {

    suspend fun generateStarterPdfs(pdfEngine: PdfEngine): List<SeededDocInfo> =
        withContext(Dispatchers.IO) {
            listOf(
                createWelcomeGuide(pdfEngine),
                createProjectBrief(pdfEngine),
                createAgreementForm(pdfEngine)
            )
        }

    private fun createWelcomeGuide(engine: PdfEngine): SeededDocInfo {
        val file = engine.createTargetFile("Getting Started Guide")
        val pdf = PdfDocument()
        val w = 595
        val h = 842

        // Page 1: Editorial cover
        val p1 = pdf.startPage(PdfDocument.PageInfo.Builder(w, h, 1).create())
        val c1 = p1.canvas
        c1.drawColor(Color.WHITE)

        // Hero crimson header block
        val heroPaint = Paint().apply { color = Color.parseColor("#D9231F") }
        c1.drawRect(0f, 0f, w.toFloat(), 270f, heroPaint)

        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; alpha = 40 }
        c1.drawRoundRect(RectF(48f, 52f, 168f, 80f), 14f, 14f, badgePaint)
        val badgeText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 11f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.08f
        }
        c1.drawText("FOLIO PDF", 72f, 70f, badgeText)

        val h1 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 36f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        c1.drawText("Your Complete", 48f, 148f, h1)
        c1.drawText("PDF Workspace", 48f, 192f, h1)

        val sub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FFE4E2")
            textSize = 14f
        }
        c1.drawText("Read, annotate, sign, scan, merge, and organize — all on your device.", 48f, 232f, sub)

        drawSectionCard(c1, 48f, 320f, w - 48f, 430f, "1. Read Comfortably",
            "Pinch to zoom up to 4x, double-tap to focus on columns, or switch between",
            "continuous vertical scrolling and crisp single-page horizontal flips.",
            "Try Sepia or Night reading mode from the top menu for late-night reading.",
            "#1473E6"
        )
        drawSectionCard(c1, 48f, 456f, w - 48f, 566f, "2. Highlight, Draw & Comment",
            "Tap the Edit button in the viewer to mark up any page with translucent",
            "highlights, underlines, freehand ink, text boxes, or sticky comments.",
            "All edits auto-save immediately and stay aligned at every zoom level.",
            "#D9231F"
        )
        drawSectionCard(c1, 48f, 592f, w - 48f, 702f, "3. Fill & Sign in Seconds",
            "Create handwritten or cursive signatures once, store them locally,",
            "and stamp them onto contracts, agreements, and school forms anywhere.",
            "Export a flattened PDF to share or print with all markups baked in.",
            "#7B3FE4"
        )
        drawFooter(c1, w, h, 1, 3)
        pdf.finishPage(p1)

        // Page 2: Tools Overview
        val p2 = pdf.startPage(PdfDocument.PageInfo.Builder(w, h, 2).create())
        val c2 = p2.canvas
        c2.drawColor(Color.WHITE)
        drawHeaderBar(c2, w, "PDF Tools Reference")

        val rows = listOf(
            Triple("Scan to PDF", "Convert camera shots or gallery photos with Enhanced or B&W crisp filters.", "#D9231F"),
            Triple("Images to PDF", "Pick multiple photos using Android's zero-permission Photo Picker.", "#E66E00"),
            Triple("Combine PDFs", "Select 2 or more PDF files and merge them into a single clean document.", "#1473E6"),
            Triple("Organize Pages", "Rotate 90°, reorder sequence, or extract selected pages into a new PDF.", "#0E8A4F"),
            Triple("Compress PDF", "Reduce PDF file size using balanced or compact export presets.", "#00838F"),
            Triple("Print & Share", "Send documents directly to wireless printers or share via Android sheet.", "#4B5563")
        )
        var ry = 132f
        rows.forEach { (title, desc, hex) ->
            val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor(hex) }
            c2.drawCircle(64f, ry + 12f, 7f, dot)
            val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1B1C1E")
                textSize = 15f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val dp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#5A5F69")
                textSize = 12f
            }
            c2.drawText(title, 86f, ry + 10f, tp)
            c2.drawText(desc, 86f, ry + 32f, dp)
            val div = Paint().apply { color = Color.parseColor("#ECEEF2"); strokeWidth = 1f }
            c2.drawLine(48f, ry + 54f, w - 48f, ry + 54f, div)
            ry += 84f
        }

        val tipBox = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FFF4C2") }
        c2.drawRoundRect(RectF(48f, 650f, w - 48f, 740f), 12f, 12f, tipBox)
        val tipTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#713F12")
            textSize = 13f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val tipBody = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#854D0E")
            textSize = 12f
        }
        c2.drawText("Quick Tip: Try annotating this yellow box!", 68f, 682f, tipTitle)
        c2.drawText("Tap the floating Edit pill, select Highlight or Comment, and mark this page.", 68f, 708f, tipBody)

        drawFooter(c2, w, h, 2, 3)
        pdf.finishPage(p2)

        // Page 3: Shortcuts & Notes area
        val p3 = pdf.startPage(PdfDocument.PageInfo.Builder(w, h, 3).create())
        val c3 = p3.canvas
        c3.drawColor(Color.WHITE)
        drawHeaderBar(c3, w, "Practice & Notes Page")

        val noteLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#5A5F69")
            textSize = 12f
        }
        c3.drawText("Use the Draw, Text, or Fill & Sign tools to practice directly on this sheet:", 48f, 128f, noteLabel)

        val linePaint = Paint().apply { color = Color.parseColor("#E2E5EA"); strokeWidth = 1f }
        var ly = 180f
        while (ly < 610f) {
            c3.drawLine(48f, ly, w - 48f, ly, linePaint)
            ly += 38f
        }

        val sigBox = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F4F5F7") }
        c3.drawRoundRect(RectF(48f, 646f, w - 48f, 748f), 12f, 12f, sigBox)
        c3.drawLine(72f, 718f, 340f, 718f, Paint().apply { color = Color.parseColor("#1B1C1E"); strokeWidth = 1.2f })
        c3.drawText("SIGNATURE SAMPLE AREA", 72f, 736f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#8A8F98"); textSize = 9.5f; letterSpacing = 0.08f
        })
        c3.drawLine(372f, 718f, w - 72f, 718f, Paint().apply { color = Color.parseColor("#1B1C1E"); strokeWidth = 1.2f })
        c3.drawText("DATE", 372f, 736f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#8A8F98"); textSize = 9.5f; letterSpacing = 0.08f
        })

        drawFooter(c3, w, h, 3, 3)
        pdf.finishPage(p3)

        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
        return SeededDocInfo("Getting Started Guide", file, 3, true, "Guides")
    }

    private fun createProjectBrief(engine: PdfEngine): SeededDocInfo {
        val file = engine.createTargetFile("Q4 Product Roadmap")
        val pdf = PdfDocument()
        val w = 595
        val h = 842

        val p1 = pdf.startPage(PdfDocument.PageInfo.Builder(w, h, 1).create())
        val c = p1.canvas
        c.drawColor(Color.WHITE)
        c.drawRect(0f, 0f, 18f, h.toFloat(), Paint().apply { color = Color.parseColor("#1473E6") })

        val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1473E6"); textSize = 11f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.1f
        }
        c.drawText("QUARTERLY BRIEFING  •  Q4", 56f, 82f, label)

        val title = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1B1C1E"); textSize = 30f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        c.drawText("Mobile Workspace Launch", 56f, 128f, title)

        val sub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#5A5F69"); textSize = 13.5f
        }
        c.drawText("Executive summary, delivery milestones, and key success metrics.", 56f, 158f, sub)

        // KPI boxes
        val kpis = listOf(
            Triple("42K", "Active Users", "#E8F2FD"),
            Triple("99.8%", "Reliability", "#E6F6EE"),
            Triple("4.8★", "Store Rating", "#FFF3E5")
        )
        kpis.forEachIndexed { idx, (value, caption, bg) ->
            val left = 56f + idx * 168f
            val rect = RectF(left, 198f, left + 150f, 286f)
            c.drawRoundRect(rect, 12f, 12f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor(bg) })
            c.drawText(value, left + 18f, 242f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1B1C1E"); textSize = 24f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            })
            c.drawText(caption, left + 18f, 266f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#5A5F69"); textSize = 11.5f
            })
        }

        // Milestones table
        c.drawText("Delivery Milestones", 56f, 344f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1B1C1E"); textSize = 16f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        })
        val headerBg = Paint().apply { color = Color.parseColor("#F4F5F7") }
        c.drawRoundRect(RectF(56f, 362f, w - 48f, 396f), 6f, 6f, headerBg)
        val hp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#5A5F69"); textSize = 11f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        c.drawText("MILESTONE", 72f, 383f, hp)
        c.drawText("OWNER", 316f, 383f, hp)
        c.drawText("STATUS", 448f, 383f, hp)

        val milestones = listOf(
            Triple("Design System Refresh", "Product Team", "Complete"),
            Triple("High-Speed PDF Engine", "Core Mobile", "Complete"),
            Triple("Annotation & Ink Layer", "Editor Squad", "In Review"),
            Triple("Fill & Sign Templates", "Trust & Docs", "Scheduled")
        )
        var my = 428f
        milestones.forEach { (name, owner, status) ->
            c.drawText(name, 72f, my, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1B1C1E"); textSize = 12.5f })
            c.drawText(owner, 316f, my, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#5A5F69"); textSize = 12f })
            val sColor = when (status) {
                "Complete" -> "#0E8A4F"
                "In Review" -> "#D96B00"
                else -> "#1473E6"
            }
            c.drawText(status, 448f, my, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor(sColor); textSize = 11.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            })
            c.drawLine(56f, my + 18f, w - 48f, my + 18f, Paint().apply { color = Color.parseColor("#ECEEF2"); strokeWidth = 1f })
            my += 48f
        }

        // Bar chart visual
        c.drawText("Document Processing Volume", 56f, 650f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1B1C1E"); textSize = 15f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        })
        val barHeights = listOf(42f, 62f, 54f, 84f, 96f, 118f)
        val months = listOf("Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
        barHeights.forEachIndexed { idx, bh ->
            val bx = 76f + idx * 78f
            val base = 772f
            val colorHex = if (idx == 5) "#D9231F" else "#1473E6"
            c.drawRoundRect(
                RectF(bx, base - bh, bx + 40f, base),
                6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor(colorHex) }
            )
            c.drawText(months[idx], bx + 8f, base + 18f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#5A5F69"); textSize = 10.5f
            })
        }

        drawFooter(c, w, h, 1, 2)
        pdf.finishPage(p1)

        // Page 2
        val p2 = pdf.startPage(PdfDocument.PageInfo.Builder(w, h, 2).create())
        val c2 = p2.canvas
        c2.drawColor(Color.WHITE)
        c2.drawRect(0f, 0f, 18f, h.toFloat(), Paint().apply { color = Color.parseColor("#1473E6") })
        drawHeaderBar(c2, w, "Next Steps & Action Items", leftOffset = 56f)

        val notes = listOf(
            "• Finalize accessibility contrast audit across all viewer controls.",
            "• Expand thumbnail pre-caching for documents with 50+ pages.",
            "• Run beta review session for multi-document merge workflows.",
            "• Gather team sign-off in the approval section below."
        )
        var ny = 152f
        notes.forEach { n ->
            c2.drawText(n, 56f, ny, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#2A2D33"); textSize = 13f })
            ny += 36f
        }
        drawFooter(c2, w, h, 2, 2)
        pdf.finishPage(p2)

        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
        return SeededDocInfo("Q4 Product Roadmap", file, 2, false, "Work")
    }

    private fun createAgreementForm(engine: PdfEngine): SeededDocInfo {
        val file = engine.createTargetFile("Service Agreement Form")
        val pdf = PdfDocument()
        val w = 595
        val h = 842

        val p = pdf.startPage(PdfDocument.PageInfo.Builder(w, h, 1).create())
        val c = p.canvas
        c.drawColor(Color.WHITE)

        c.drawText("STANDARD SERVICE AGREEMENT", 48f, 74f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D9231F"); textSize = 11f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD); letterSpacing = 0.08f
        })
        c.drawText("Client Engagement & Sign-Off", 48f, 108f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1B1C1E"); textSize = 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        })
        c.drawLine(48f, 128f, w - 48f, 128f, Paint().apply { color = Color.parseColor("#1B1C1E"); strokeWidth = 1.6f })

        val fieldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#5A5F69"); textSize = 10.5f }
        val linePaint = Paint().apply { color = Color.parseColor("#9CA3AF"); strokeWidth = 1f }
        val fields = listOf(
            Triple("Client Full Name", 48f, 184f),
            Triple("Organization / Company", 48f, 248f),
            Triple("Email Address", 48f, 312f),
            Triple("Effective Start Date", 48f, 376f)
        )
        fields.forEach { (label, fx, fy) ->
            c.drawText(label.uppercase(), fx, fy, fieldPaint)
            c.drawLine(fx, fy + 26f, w - 48f, fy + 26f, linePaint)
        }

        val clauseTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1B1C1E"); textSize = 13f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val clauseBody = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#4B5563"); textSize = 11.5f }
        c.drawText("Terms Summary", 48f, 444f, clauseTitle)
        c.drawText("1. Scope of work and deliverables are outlined in the attached project schedule.", 48f, 470f, clauseBody)
        c.drawText("2. Both parties agree to keep shared documents strictly confidential.", 48f, 494f, clauseBody)
        c.drawText("3. Either party may propose amendments via signed written addendum.", 48f, 518f, clauseBody)

        val sigPanel = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F8F9FB") }
        c.drawRoundRect(RectF(48f, 588f, w - 48f, 756f), 12f, 12f, sigPanel)
        c.drawText("Authorized Signature", 70f, 622f, clauseTitle)
        c.drawLine(70f, 706f, 360f, 706f, Paint().apply { color = Color.parseColor("#1B1C1E"); strokeWidth = 1.2f })
        c.drawText("Sign above using Fill & Sign", 70f, 728f, fieldPaint)
        c.drawLine(390f, 706f, w - 70f, 706f, Paint().apply { color = Color.parseColor("#1B1C1E"); strokeWidth = 1.2f })
        c.drawText("Date", 390f, 728f, fieldPaint)

        drawFooter(c, w, h, 1, 1)
        pdf.finishPage(p)

        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
        return SeededDocInfo("Service Agreement Form", file, 1, true, "Forms")
    }

    private fun drawHeaderBar(canvas: Canvas, w: Int, title: String, leftOffset: Float = 48f) {
        canvas.drawText(title, leftOffset, 76f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1B1C1E"); textSize = 22f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        })
        canvas.drawLine(leftOffset, 94f, leftOffset + 56f, 94f, Paint().apply {
            color = Color.parseColor("#D9231F"); strokeWidth = 3f
        })
    }

    private fun drawSectionCard(
        canvas: Canvas,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        title: String,
        line1: String,
        line2: String,
        line3: String,
        accentHex: String
    ) {
        canvas.drawRoundRect(
            RectF(left, top, right, bottom),
            12f, 12f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F7F8FA") }
        )
        canvas.drawRoundRect(
            RectF(left, top, left + 6f, bottom),
            3f, 3f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor(accentHex) }
        )
        canvas.drawText(title, left + 22f, top + 34f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1B1C1E"); textSize = 15f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        })
        val bodyP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#4B5563"); textSize = 11.8f
        }
        canvas.drawText(line1, left + 22f, top + 58f, bodyP)
        canvas.drawText(line2, left + 22f, top + 76f, bodyP)
        canvas.drawText(line3, left + 22f, top + 94f, bodyP)
    }

    private fun drawFooter(canvas: Canvas, w: Int, h: Int, page: Int, total: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#8A8F98"); textSize = 10f }
        canvas.drawText("Folio PDF Starter Document", 48f, h - 28f, p)
        canvas.drawText("Page $page of $total", w - 108f, h - 28f, p)
    }
}
