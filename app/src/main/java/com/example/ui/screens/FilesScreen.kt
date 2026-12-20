package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.LibraryFilter
import com.example.data.model.PdfDocumentEntity
import com.example.data.model.SortOption
import com.example.data.pdf.PdfEngine
import com.example.ui.components.AcrobatSearchBar
import com.example.ui.components.DocumentGridCard
import com.example.ui.components.DocumentListRow
import com.example.ui.components.EmptyLibraryCard
import com.example.ui.theme.CrimsonPrimary
import com.example.util.Formatters

@Composable
fun FilesScreen(
    documents: List<PdfDocumentEntity>,
    searchQuery: String,
    activeFilter: LibraryFilter,
    sortOption: SortOption,
    isGridView: Boolean,
    pdfEngine: PdfEngine,
    onSearchChange: (String) -> Unit,
    onFilterChange: (LibraryFilter) -> Unit,
    onSortChange: (SortOption) -> Unit,
    onToggleGridView: () -> Unit,
    onOpenDocument: (PdfDocumentEntity) -> Unit,
    onToggleStar: (PdfDocumentEntity) -> Unit,
    onMoreClick: (PdfDocumentEntity) -> Unit,
    onImportPdf: () -> Unit,
    onMergeSelected: (List<PdfDocumentEntity>) -> Unit,
    onDeleteSelected: (List<PdfDocumentEntity>) -> Unit,
    contentPadding: PaddingValues
) {
    var showSortMenu by remember { mutableStateOf(false) }
    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(setOf<Long>()) }

    val totalSize = remember(documents) { documents.sumOf { it.fileSizeBytes } }

    fun toggleSelection(id: Long) {
        selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = contentPadding.calculateTopPadding())
            .testTag("files_screen")
    ) {
        // Header row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selectionMode) {
                IconButton(onClick = { selectionMode = false; selectedIds = emptySet() }) {
                    Icon(Icons.Filled.Close, contentDescription = "Exit selection")
                }
                Text(
                    text = "${selectedIds.size} selected",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = {
                        selectedIds = if (selectedIds.size == documents.size) emptySet()
                        else documents.map { it.id }.toSet()
                    }
                ) {
                    Text(if (selectedIds.size == documents.size && documents.isNotEmpty()) "None" else "All")
                }
            } else {
                Text(
                    text = "Files",
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { selectionMode = true; selectedIds = emptySet() },
                    modifier = Modifier.testTag("select_mode_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.SelectAll,
                        contentDescription = "Select multiple files",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onToggleGridView,
                    modifier = Modifier.testTag("toggle_grid_btn")
                ) {
                    Icon(
                        imageVector = if (isGridView) Icons.Filled.ViewAgenda else Icons.Filled.GridView,
                        contentDescription = if (isGridView) "List view" else "Grid view",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = { showSortMenu = true },
                    modifier = Modifier.testTag("sort_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Sort,
                        contentDescription = "Sort documents",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    DropdownMenu(
                        expanded = showSortMenu,
                        onDismissRequest = { showSortMenu = false }
                    ) {
                        SortOption.entries.forEach { option ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = option.label,
                                        fontWeight = if (option == sortOption) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                leadingIcon = {
                                    if (option == sortOption) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                },
                                onClick = {
                                    onSortChange(option)
                                    showSortMenu = false
                                }
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(visible = selectionMode && selectedIds.isNotEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = {
                            val chosen = documents.filter { it.id in selectedIds }
                            selectionMode = false
                            selectedIds = emptySet()
                            onMergeSelected(chosen)
                        },
                        enabled = selectedIds.size >= 2,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.MergeType, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Combine (${selectedIds.size})")
                    }
                    Button(
                        onClick = {
                            val chosen = documents.filter { it.id in selectedIds }
                            selectionMode = false
                            selectedIds = emptySet()
                            onDeleteSelected(chosen)
                        },
                        shape = RoundedCornerShape(20.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary)
                    ) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete selected", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // Search input
        AcrobatSearchBar(
            query = searchQuery,
            onQueryChange = onSearchChange,
            placeholder = "Search all files…",
            showBrandMark = false,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
        )

        // Filter chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(LibraryFilter.entries) { filter ->
                val selected = filter == activeFilter
                FilterChip(
                    selected = selected,
                    onClick = { onFilterChange(filter) },
                    label = { Text(filter.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = MaterialTheme.colorScheme.outlineVariant,
                        selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier.testTag("filter_${filter.name.lowercase()}")
                )
            }
        }

        // On-device metadata row
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "On this device  •  ${documents.size} ${if (documents.size == 1) "file" else "files"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = Formatters.formatFileSize(totalSize),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        if (documents.isEmpty()) {
            EmptyLibraryCard(
                title = "No matching documents",
                subtitle = "Change your filter chip or open a PDF file from device storage.",
                actionLabel = "Open PDF",
                onAction = onImportPdf
            )
        } else if (isGridView) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 152.dp),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 8.dp,
                    bottom = contentPadding.calculateBottomPadding() + 92.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(documents, key = { it.id }) { doc ->
                    DocumentGridCard(
                        doc = doc,
                        pdfEngine = pdfEngine,
                        isSelected = doc.id in selectedIds,
                        onOpen = {
                            if (selectionMode) toggleSelection(doc.id) else onOpenDocument(doc)
                        },
                        onToggleStar = { onToggleStar(doc) },
                        onMoreClick = { onMoreClick(doc) }
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 6.dp,
                    bottom = contentPadding.calculateBottomPadding() + 92.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(documents, key = { it.id }) { doc ->
                    DocumentListRow(
                        doc = doc,
                        pdfEngine = pdfEngine,
                        selectionMode = selectionMode,
                        isSelected = doc.id in selectedIds,
                        onOpen = {
                            if (selectionMode) toggleSelection(doc.id) else onOpenDocument(doc)
                        },
                        onToggleStar = { onToggleStar(doc) },
                        onMoreClick = { onMoreClick(doc) }
                    )
                }
            }
        }
    }
}
