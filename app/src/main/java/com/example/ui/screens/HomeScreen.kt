package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.PdfDocumentEntity
import com.example.data.pdf.PdfEngine
import com.example.ui.components.AcrobatSearchBar
import com.example.ui.components.DocumentListRow
import com.example.ui.components.EmptyLibraryCard
import com.example.ui.components.PdfThumbnail
import com.example.ui.components.QuickActionTile
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.EditorialBlue
import com.example.ui.theme.EditorialBlueSoft
import com.example.ui.theme.StarGold
import com.example.ui.theme.ToolAmber
import com.example.ui.theme.ToolAmberSoft
import com.example.ui.theme.ToolEmerald
import com.example.ui.theme.ToolEmeraldSoft
import com.example.util.Formatters

@Composable
fun HomeScreen(
    documents: List<PdfDocumentEntity>,
    searchQuery: String,
    pdfEngine: PdfEngine,
    onSearchChange: (String) -> Unit,
    onOpenDocument: (PdfDocumentEntity) -> Unit,
    onToggleStar: (PdfDocumentEntity) -> Unit,
    onMoreClick: (PdfDocumentEntity) -> Unit,
    onSeeAllFiles: () -> Unit,
    onQuickOpenPdf: () -> Unit,
    onQuickScan: () -> Unit,
    onQuickCreate: () -> Unit,
    onQuickMerge: () -> Unit,
    contentPadding: PaddingValues
) {
    val q = searchQuery.trim().lowercase()
    val recentDocs = remember(documents, q) {
        val base = documents.sortedByDescending { it.lastOpenedAt }
        if (q.isEmpty()) base else base.filter { it.title.lowercase().contains(q) }
    }
    val starredDocs = remember(documents) {
        documents.filter { it.isStarred }.sortedByDescending { it.lastOpenedAt }
    }
    val continueDoc = remember(documents) {
        documents.maxByOrNull { it.lastOpenedAt }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("home_screen"),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 92.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "header_search") {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "${documents.size} ${if (documents.size == 1) "file" else "files"}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                AcrobatSearchBar(
                    query = searchQuery,
                    onQueryChange = onSearchChange,
                    placeholder = stringResource(R.string.search_hint),
                    showBrandMark = true
                )
            }
        }

        if (q.isEmpty()) {
            item(key = "quick_actions") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        QuickActionTile(
                            label = "Scan",
                            icon = Icons.Filled.DocumentScanner,
                            tint = CrimsonPrimary,
                            containerColor = CrimsonSoft,
                            onClick = onQuickScan,
                            testTag = "quick_scan",
                            modifier = Modifier.weight(1f)
                        )
                        QuickActionTile(
                            label = "Open PDF",
                            icon = Icons.Filled.FolderOpen,
                            tint = EditorialBlue,
                            containerColor = EditorialBlueSoft,
                            onClick = onQuickOpenPdf,
                            testTag = "quick_open",
                            modifier = Modifier.weight(1f)
                        )
                        QuickActionTile(
                            label = "Create",
                            icon = Icons.Filled.AddBox,
                            tint = ToolEmerald,
                            containerColor = ToolEmeraldSoft,
                            onClick = onQuickCreate,
                            testTag = "quick_create",
                            modifier = Modifier.weight(1f)
                        )
                        QuickActionTile(
                            label = "Merge",
                            icon = Icons.Filled.MergeType,
                            tint = ToolAmber,
                            containerColor = ToolAmberSoft,
                            onClick = onQuickMerge,
                            testTag = "quick_merge",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (continueDoc != null) {
                item(key = "continue_reading") {
                    ContinueReadingCard(
                        doc = continueDoc,
                        pdfEngine = pdfEngine,
                        onOpen = { onOpenDocument(continueDoc) },
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }

            if (starredDocs.isNotEmpty()) {
                item(key = "starred_header") {
                    SectionHeader(
                        title = stringResource(R.string.section_starred),
                        actionText = if (starredDocs.size > 3) "See all" else null,
                        onAction = onSeeAllFiles
                    )
                }
                item(key = "starred_row") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(starredDocs, key = { "star_${it.id}" }) { doc ->
                            StarredDocCard(
                                doc = doc,
                                pdfEngine = pdfEngine,
                                onClick = { onOpenDocument(doc) }
                            )
                        }
                    }
                }
            }
        }

        item(key = "recent_header") {
            SectionHeader(
                title = if (q.isEmpty()) stringResource(R.string.section_recent) else "Search results (${recentDocs.size})",
                actionText = if (q.isEmpty() && documents.isNotEmpty()) "All files" else null,
                onAction = onSeeAllFiles
            )
        }

        if (recentDocs.isEmpty()) {
            item(key = "empty_recent") {
                EmptyLibraryCard(
                    title = if (q.isEmpty()) stringResource(R.string.empty_library_title) else "No matches for \"$searchQuery\"",
                    subtitle = if (q.isEmpty()) stringResource(R.string.empty_library_subtitle) else "Try a different keyword or browse your Files tab.",
                    actionLabel = if (q.isEmpty()) "Open PDF" else null,
                    onAction = if (q.isEmpty()) onQuickOpenPdf else null
                )
            }
        } else {
            items(recentDocs.take(if (q.isEmpty()) 12 else 50), key = { it.id }) { doc ->
                DocumentListRow(
                    doc = doc,
                    pdfEngine = pdfEngine,
                    onOpen = { onOpenDocument(doc) },
                    onToggleStar = { onToggleStar(doc) },
                    onMoreClick = { onMoreClick(doc) },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }
    }
}

@Composable
private fun ContinueReadingCard(
    doc: PdfDocumentEntity,
    pdfEngine: PdfEngine,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progress = if (doc.pageCount > 0) {
        ((doc.lastOpenedPage + 1).toFloat() / doc.pageCount.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .testTag("continue_reading_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PdfThumbnail(
                filePath = doc.filePath,
                pdfEngine = pdfEngine,
                pageIndex = doc.lastOpenedPage.coerceIn(0, (doc.pageCount - 1).coerceAtLeast(0)),
                widthPx = 220,
                showPdfBadge = true,
                modifier = Modifier.size(width = 64.dp, height = 84.dp)
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "CONTINUE READING",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = doc.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Page ${doc.lastOpenedPage + 1} of ${doc.pageCount}  •  ${Formatters.formatFileSize(doc.fileSizeBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = onOpen,
                    shape = RoundedCornerShape(20.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Resume",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun StarredDocCard(
    doc: PdfDocumentEntity,
    pdfEngine: PdfEngine,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .width(128.dp)
            .clickable(onClick = onClick)
            .testTag("starred_card_${doc.id}")
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            PdfThumbnail(
                filePath = doc.filePath,
                pdfEngine = pdfEngine,
                widthPx = 240,
                showPdfBadge = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.78f)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Star,
                    contentDescription = null,
                    tint = StarGold,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = doc.title,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
            Text(
                text = "${doc.pageCount} pgs • ${Formatters.formatFileSize(doc.fileSizeBytes)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    actionText: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp, top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
        if (actionText != null && onAction != null) {
            TextButton(onClick = onAction) {
                Text(
                    text = actionText,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}
