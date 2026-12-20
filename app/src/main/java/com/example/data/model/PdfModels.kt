package com.example.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "pdf_documents")
data class PdfDocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val filePath: String,
    val pageCount: Int,
    val fileSizeBytes: Long,
    val source: String = DocumentSource.IMPORTED.name,
    val folderName: String = "Documents",
    val isStarred: Boolean = false,
    val lastOpenedPage: Int = 0,
    val lastOpenedAt: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis(),
    val annotationCount: Int = 0,
    val isSigned: Boolean = false
)

@Entity(
    tableName = "pdf_bookmarks",
    foreignKeys = [
        ForeignKey(
            entity = PdfDocumentEntity::class,
            parentColumns = ["id"],
            childColumns = ["documentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("documentId")]
)
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val documentId: Long,
    val pageIndex: Int,
    val label: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "pdf_annotations",
    foreignKeys = [
        ForeignKey(
            entity = PdfDocumentEntity::class,
            parentColumns = ["id"],
            childColumns = ["documentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("documentId"), Index(value = ["documentId", "pageIndex"])]
)
data class AnnotationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val documentId: Long,
    val pageIndex: Int,
    val type: String, // AnnotationType.name
    val colorArgb: Long,
    val strokeWidth: Float = 0.004f, // normalized relative to page width
    val alpha: Float = 1f,
    val pointsJson: String = "[]", // JSON array of [x,y] normalized 0..1
    val x: Float = 0f,
    val y: Float = 0f,
    val width: Float = 0f,
    val height: Float = 0f,
    val textContent: String = "",
    val author: String = "You",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "saved_signatures")
data class SignatureEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val isTyped: Boolean = false,
    val typedText: String = "",
    val colorArgb: Long = 0xFF141820,
    val strokesJson: String = "[]", // JSON array of strokes, each stroke is array of [x,y] in 0..1
    val createdAt: Long = System.currentTimeMillis()
)

data class NormPoint(val x: Float, val y: Float)

data class PageOperation(
    val sourcePageIndex: Int,
    val rotationDegrees: Int = 0
)

enum class DocumentSource(val label: String) {
    SAMPLE("Sample"),
    IMPORTED("Imported"),
    SCANNED("Scanned"),
    CREATED("Created"),
    EXPORTED("Exported")
}

enum class AnnotationType {
    HIGHLIGHT,
    UNDERLINE,
    FREEHAND,
    TEXT,
    NOTE,
    SIGNATURE
}

enum class ViewerTool(val label: String) {
    SELECT("Read"),
    HIGHLIGHT("Highlight"),
    UNDERLINE("Underline"),
    PEN("Draw"),
    TEXT("Text"),
    NOTE("Comment"),
    SIGN("Sign"),
    ERASER("Erase")
}

enum class SortOption(val label: String) {
    RECENT("Last opened"),
    MODIFIED("Date added"),
    NAME_ASC("Name (A–Z)"),
    SIZE_DESC("File size"),
    PAGES_DESC("Page count")
}

enum class LibraryFilter(val label: String) {
    ALL("All files"),
    STARRED("Starred"),
    ANNOTATED("Annotated"),
    SIGNED("Signed"),
    SCANNED("Scanned"),
    CREATED("Created")
}

enum class ThemeMode(val label: String) {
    SYSTEM("System default"),
    LIGHT("Light"),
    DARK("Dark")
}

enum class ReadingTheme(val label: String) {
    LIGHT("Day"),
    SEPIA("Sepia"),
    NIGHT("Night")
}

enum class ViewLayout(val label: String) {
    CONTINUOUS("Continuous"),
    SINGLE_PAGE("Single page")
}

enum class PaperSize(val label: String, val widthPt: Int, val heightPt: Int) {
    A4("A4", 595, 842),
    LETTER("Letter", 612, 792),
    LEGAL("Legal", 612, 1008)
}

enum class PaperStyle(val label: String) {
    BLANK("Clean"),
    LINED("Lined"),
    GRID("Grid")
}

enum class ScanFilter(val label: String) {
    ORIGINAL("Original"),
    ENHANCED("Enhanced"),
    GRAYSCALE("Grayscale"),
    BLACK_WHITE("B&W Crisp")
}
