package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ViewModule
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.PdfDocumentEntity
import com.example.data.pdf.PdfEngine
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.StarGold
import com.example.util.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentActionsSheet(
    doc: PdfDocumentEntity,
    pdfEngine: PdfEngine,
    onDismiss: () -> Unit,
    onToggleStar: () -> Unit,
    onEditPdfText: () -> Unit,
    onRename: () -> Unit,
    onShare: () -> Unit,
    onPrint: () -> Unit,
    onExportAnnotated: () -> Unit,
    onOrganize: () -> Unit,
    onCompress: () -> Unit,
    onDuplicate: () -> Unit,
    onInfo: () -> Unit,
    onDelete: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(bottom = 16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PdfThumbnail(
                    filePath = doc.filePath,
                    pdfEngine = pdfEngine,
                    widthPx = 140,
                    showPdfBadge = true,
                    modifier = Modifier.size(width = 44.dp, height = 56.dp)
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = doc.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${doc.pageCount} ${if (doc.pageCount == 1) "page" else "pages"}  •  ${Formatters.formatFileSize(doc.fileSizeBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(6.dp))

            SheetActionItem(
                icon = if (doc.isStarred) Icons.Filled.Star else Icons.Outlined.StarBorder,
                iconTint = if (doc.isStarred) StarGold else MaterialTheme.colorScheme.onSurfaceVariant,
                label = if (doc.isStarred) "Remove from Starred" else "Add to Starred",
                onClick = { onToggleStar(); onDismiss() }
            )
            SheetActionItem(
                icon = Icons.Filled.DriveFileRenameOutline,
                iconTint = MaterialTheme.colorScheme.secondary,
                label = "Edit PDF text & fonts"
            ) {
                onDismiss(); onEditPdfText()
            }
            SheetActionItem(Icons.Filled.Share, MaterialTheme.colorScheme.onSurfaceVariant, "Share PDF") {
                onDismiss(); onShare()
            }
            SheetActionItem(Icons.Filled.Print, MaterialTheme.colorScheme.onSurfaceVariant, "Print document") {
                onDismiss(); onPrint()
            }
            if (doc.annotationCount > 0 || doc.isSigned) {
                SheetActionItem(Icons.Filled.FileDownload, MaterialTheme.colorScheme.secondary, "Export flattened copy with edits") {
                    onDismiss(); onExportAnnotated()
                }
            }
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 6.dp, horizontal = 20.dp),
                color = MaterialTheme.colorScheme.outlineVariant
            )
            SheetActionItem(Icons.Filled.ViewModule, MaterialTheme.colorScheme.onSurfaceVariant, "Organize / Extract / Rotate pages") {
                onDismiss(); onOrganize()
            }
            SheetActionItem(Icons.Filled.Compress, MaterialTheme.colorScheme.onSurfaceVariant, "Compress PDF size") {
                onDismiss(); onCompress()
            }
            SheetActionItem(Icons.Filled.DriveFileRenameOutline, MaterialTheme.colorScheme.onSurfaceVariant, "Rename") {
                onDismiss(); onRename()
            }
            SheetActionItem(Icons.Filled.ContentCopy, MaterialTheme.colorScheme.onSurfaceVariant, "Duplicate") {
                onDismiss(); onDuplicate()
            }
            SheetActionItem(Icons.Filled.Info, MaterialTheme.colorScheme.onSurfaceVariant, "Document properties") {
                onDismiss(); onInfo()
            }
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 6.dp, horizontal = 20.dp),
                color = MaterialTheme.colorScheme.outlineVariant
            )
            SheetActionItem(
                icon = Icons.Filled.DeleteOutline,
                iconTint = CrimsonPrimary,
                label = "Delete from device",
                labelColor = CrimsonPrimary
            ) {
                onDismiss(); onDelete()
            }
        }
    }
}

@Composable
private fun SheetActionItem(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    labelColor: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(18.dp))
        Text(text = label, style = MaterialTheme.typography.bodyLarge, color = labelColor)
    }
}

@Composable
fun RenameDocumentDialog(
    currentTitle: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var text by remember(currentTitle) { mutableStateOf(currentTitle) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename Document") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                label = { Text("Document name") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rename_input")
            )
        },
        confirmButton = {
            Button(
                onClick = { if (text.isNotBlank()) onConfirm(text.trim()) },
                enabled = text.isNotBlank()
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun DeleteDocumentDialog(
    docTitle: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete Document?") },
        text = {
            Text("\"$docTitle\" and its saved annotations and bookmarks will be permanently removed from this app.")
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary)
            ) {
                Text("Delete")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun DocumentInfoDialog(
    doc: PdfDocumentEntity,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Document Properties") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                InfoRow("Name", doc.title)
                InfoRow("Format", "PDF Document")
                InfoRow("Pages", doc.pageCount.toString())
                InfoRow("File size", Formatters.formatFileSize(doc.fileSizeBytes))
                InfoRow("Folder", doc.folderName)
                InfoRow("Source", doc.source.lowercase().replaceFirstChar { it.uppercase() })
                InfoRow("Edits", "${doc.annotationCount} annotations")
                InfoRow("Signed", if (doc.isSigned) "Yes" else "No")
                InfoRow("Added", Formatters.formatRelativeDate(doc.createdAt))
                InfoRow("Last opened", Formatters.formatRelativeDate(doc.lastOpenedAt))
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
