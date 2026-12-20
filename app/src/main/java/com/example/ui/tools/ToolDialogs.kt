package com.example.ui.tools

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.PaperSize
import com.example.data.model.PaperStyle
import com.example.data.model.PdfDocumentEntity
import com.example.data.model.ScanFilter
import com.example.data.pdf.PdfEngine
import com.example.ui.components.PdfThumbnail
import com.example.util.Formatters

@Composable
fun CreateNotePdfDialog(
    onDismiss: () -> Unit,
    onCreate: (title: String, body: String, size: PaperSize, style: PaperStyle) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var paperSize by remember { mutableStateOf(PaperSize.A4) }
    var paperStyle by remember { mutableStateOf(PaperStyle.LINED) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create New PDF") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Document title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    label = { Text("Body text (optional)") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Page size", style = MaterialTheme.typography.labelLarge)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    PaperSize.entries.forEachIndexed { i, sz ->
                        SegmentedButton(
                            selected = paperSize == sz,
                            onClick = { paperSize = sz },
                            shape = SegmentedButtonDefaults.itemShape(i, PaperSize.entries.size),
                            label = { Text(sz.label) }
                        )
                    }
                }
                Text("Paper template", style = MaterialTheme.typography.labelLarge)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    PaperStyle.entries.forEachIndexed { i, st ->
                        SegmentedButton(
                            selected = paperStyle == st,
                            onClick = { paperStyle = st },
                            shape = SegmentedButtonDefaults.itemShape(i, PaperStyle.entries.size),
                            label = { Text(st.label) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onCreate(
                        title.ifBlank { "Untitled Document" },
                        body,
                        paperSize,
                        paperStyle
                    )
                }
            ) {
                Text("Create PDF")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun ImagesToPdfDialog(
    imageCount: Int,
    isScanMode: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (title: String, filter: ScanFilter) -> Unit
) {
    var title by remember { mutableStateOf(if (isScanMode) "Scanned Document" else "Image Album") }
    var filter by remember { mutableStateOf(if (isScanMode) ScanFilter.ENHANCED else ScanFilter.ORIGINAL) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isScanMode) "Enhance Scan ($imageCount ${if (imageCount == 1) "page" else "pages"})" else "Images to PDF ($imageCount)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("PDF file name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Image filter", style = MaterialTheme.typography.labelLarge)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ScanFilter.entries.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { f ->
                                val sel = f == filter
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (sel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                    border = if (sel) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { filter = f }
                                ) {
                                    Text(
                                        text = f.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (sel) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(title.ifBlank { "Document" }, filter) }) {
                Text("Create PDF")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun MergePdfsDialog(
    documents: List<PdfDocumentEntity>,
    pdfEngine: PdfEngine,
    onDismiss: () -> Unit,
    onMerge: (List<PdfDocumentEntity>, String) -> Unit
) {
    val selectedOrder = remember { mutableStateListOf<PdfDocumentEntity>() }
    var outputTitle by remember { mutableStateOf("Combined Document") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Combine PDFs") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = outputTitle,
                    onValueChange = { outputTitle = it },
                    label = { Text("Combined file name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "Select 2 or more PDFs (${selectedOrder.size} selected):",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyColumn(
                    modifier = Modifier.heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(documents, key = { it.id }) { doc ->
                        val orderIdx = selectedOrder.indexOfFirst { it.id == doc.id }
                        val selected = orderIdx >= 0
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (selected) selectedOrder.removeAt(orderIdx)
                                    else selectedOrder.add(doc)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (selected) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                    contentDescription = null,
                                    tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                PdfThumbnail(
                                    filePath = doc.filePath,
                                    pdfEngine = pdfEngine,
                                    widthPx = 90,
                                    modifier = Modifier.size(width = 30.dp, height = 38.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (selected) "${orderIdx + 1}. ${doc.title}" else doc.title,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${doc.pageCount} pgs • ${Formatters.formatFileSize(doc.fileSizeBytes)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (selected && selectedOrder.size > 1) {
                                    IconButton(
                                        onClick = {
                                            if (orderIdx > 0) {
                                                val item = selectedOrder.removeAt(orderIdx)
                                                selectedOrder.add(orderIdx - 1, item)
                                            }
                                        },
                                        enabled = orderIdx > 0
                                    ) {
                                        Icon(Icons.Filled.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(16.dp))
                                    }
                                    IconButton(
                                        onClick = {
                                            if (orderIdx < selectedOrder.lastIndex) {
                                                val item = selectedOrder.removeAt(orderIdx)
                                                selectedOrder.add(orderIdx + 1, item)
                                            }
                                        },
                                        enabled = orderIdx < selectedOrder.lastIndex
                                    ) {
                                        Icon(Icons.Filled.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onMerge(selectedOrder.toList(), outputTitle.ifBlank { "Combined PDF" }) },
                enabled = selectedOrder.size >= 2
            ) {
                Text("Combine (${selectedOrder.size})")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun ReplaceTextDialog(
    doc: PdfDocumentEntity,
    onDismiss: () -> Unit,
    onConfirm: (find: String, replace: String) -> Unit
) {
    var find by remember(doc.id) { mutableStateOf("") }
    var replace by remember(doc.id) { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit text in this PDF") },
        text = {
            Column {
                Text(
                    text = "The new text keeps the original position and font size, so the page layout does not shift. The old text stays underneath, so it can still be found by search.",
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = find,
                    onValueChange = { find = it },
                    label = { Text("Text to find") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = replace,
                    onValueChange = { replace = it },
                    label = { Text("Replace with") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(find.trim(), replace) },
                enabled = find.isNotBlank()
            ) { Text("Replace") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun CompressPdfDialog(
    doc: PdfDocumentEntity,
    onDismiss: () -> Unit,
    onCompress: (quality: Int, scaleFactor: Float, outputTitle: String) -> Unit
) {
    val presets = listOf(
        Triple("High Quality", "Slight reduction, crisp text", Pair(80, 1.35f)),
        Triple("Balanced", "Recommended for email sharing", Pair(60, 1.1f)),
        Triple("Smallest Size", "Maximum compression", Pair(38, 0.85f))
    )
    var selectedIdx by remember { mutableStateOf(1) }
    var outputTitle by remember(doc.id) { mutableStateOf("${doc.title} (Compressed)") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Compress PDF") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Current size: ${Formatters.formatFileSize(doc.fileSizeBytes)} (${doc.pageCount} pages)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = outputTitle,
                    onValueChange = { outputTitle = it },
                    label = { Text("Output file name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                presets.forEachIndexed { idx, (label, sub, _) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedIdx = idx }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = selectedIdx == idx, onClick = { selectedIdx = idx })
                        Spacer(modifier = Modifier.width(4.dp))
                        Column {
                            Text(label, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val (q, sc) = presets[selectedIdx].third
                    onCompress(q, sc, outputTitle.ifBlank { "${doc.title} (Compressed)" })
                }
            ) {
                Text("Compress")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun PickDocumentDialog(
    title: String,
    documents: List<PdfDocumentEntity>,
    pdfEngine: PdfEngine,
    onDismiss: () -> Unit,
    onSelect: (PdfDocumentEntity) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            if (documents.isEmpty()) {
                Text("No PDFs available yet. Import or create a PDF first.")
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(documents, key = { it.id }) { doc ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(doc) }
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                PdfThumbnail(
                                    filePath = doc.filePath,
                                    pdfEngine = pdfEngine,
                                    widthPx = 110,
                                    modifier = Modifier.size(width = 36.dp, height = 46.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = doc.title,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${doc.pageCount} pgs • ${Formatters.formatFileSize(doc.fileSizeBytes)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
