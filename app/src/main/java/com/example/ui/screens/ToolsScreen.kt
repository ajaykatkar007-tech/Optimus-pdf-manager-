package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.HistoryEdu
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.ViewModule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.EditorialBlue
import com.example.ui.theme.EditorialBlueSoft
import com.example.ui.theme.ToolAmber
import com.example.ui.theme.ToolAmberSoft
import com.example.ui.theme.ToolEmerald
import com.example.ui.theme.ToolEmeraldSoft
import com.example.ui.theme.ToolPurple
import com.example.ui.theme.ToolPurpleSoft
import com.example.ui.theme.ToolSlate
import com.example.ui.theme.ToolSlateSoft
import com.example.ui.theme.ToolTeal
import com.example.ui.theme.ToolTealSoft

private data class ToolTileData(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val tint: Color,
    val bg: Color,
    val tag: String,
    val onClick: () -> Unit
)

@Composable
fun ToolsScreen(
    onScanToPdf: () -> Unit,
    onImagesToPdf: () -> Unit,
    onCreateNotePdf: () -> Unit,
    onOpenPdfFile: () -> Unit,
    onFillAndSign: () -> Unit,
    onEditPdfText: () -> Unit,
    onManageSignatures: () -> Unit,
    onAnnotatePdf: () -> Unit,
    onMergePdfs: () -> Unit,
    onOrganizePages: () -> Unit,
    onRotatePages: () -> Unit,
    onCompressPdf: () -> Unit,
    onEditText: () -> Unit,
    onPrintPdf: () -> Unit,
    contentPadding: PaddingValues
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("tools_screen"),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 92.dp
        ),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item(key = "tools_header") {
            Column {
                Text(
                    text = "Tools",
                    style = MaterialTheme.typography.headlineMedium
                )
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(136.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_tools_hero),
                            contentDescription = stringResource(R.string.content_desc_tools_hero),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(12.dp)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                                Text(
                                    text = "Complete PDF Toolkit",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Fast on-device editing, signing & conversion",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "group_create") {
            ToolSection(
                title = stringResource(R.string.section_create_import),
                items = listOf(
                    ToolTileData("Scan to PDF", "Capture & enhance pages", Icons.Filled.DocumentScanner, CrimsonPrimary, CrimsonSoft, "tool_scan", onScanToPdf),
                    ToolTileData("Images to PDF", "Combine gallery photos", Icons.Filled.Collections, ToolAmber, ToolAmberSoft, "tool_images", onImagesToPdf),
                    ToolTileData("Create PDF", "Blank, lined or text note", Icons.Filled.AddBox, ToolEmerald, ToolEmeraldSoft, "tool_create", onCreateNotePdf),
                    ToolTileData("Open PDF", "Browse device storage", Icons.Filled.FolderOpen, EditorialBlue, EditorialBlueSoft, "tool_open", onOpenPdfFile)
                )
            )
        }

        item(key = "group_edit") {
            ToolSection(
                title = stringResource(R.string.section_edit_sign),
                items = listOf(
                    ToolTileData("Edit PDF", "Edit text & match fonts", Icons.Filled.EditNote, EditorialBlue, EditorialBlueSoft, "tool_edit_pdf", onEditPdfText),
                    ToolTileData("Fill & Sign", "Stamp signatures on PDF", Icons.Filled.Draw, ToolPurple, ToolPurpleSoft, "tool_fill_sign", onFillAndSign),
                    ToolTileData("Signatures", "Draw & save signatures", Icons.Filled.HistoryEdu, ToolPurple, ToolPurpleSoft, "tool_signatures", onManageSignatures),
                    ToolTileData("Annotate PDF", "Highlight, ink & comments", Icons.Filled.EditNote, CrimsonPrimary, CrimsonSoft, "tool_annotate", onAnnotatePdf)
                )
            )
        }

        item(key = "group_organize") {
            ToolSection(
                title = stringResource(R.string.section_organize),
                items = listOf(
                    ToolTileData("Combine PDFs", "Merge multiple files", Icons.Filled.MergeType, ToolAmber, ToolAmberSoft, "tool_merge", onMergePdfs),
                    ToolTileData("Organize Pages", "Split, extract & reorder", Icons.Filled.ViewModule, ToolEmerald, ToolEmeraldSoft, "tool_organize", onOrganizePages),
                    ToolTileData("Rotate Pages", "Fix sideways scans", Icons.Filled.RotateRight, ToolEmerald, ToolEmeraldSoft, "tool_rotate", onRotatePages)
                )
            )
        }

        item(key = "group_optimize") {
            ToolSection(
                title = stringResource(R.string.section_optimize),
                items = listOf(
                    ToolTileData("Compress PDF", "Reduce document size", Icons.Filled.Compress, ToolTeal, ToolTealSoft, "tool_compress", onCompressPdf),
                    ToolTileData("Edit PDF Text", "Change words, keep the font", Icons.Filled.TextFields, ToolSlate, ToolSlateSoft, "tool_edit_text", onEditText),
                    ToolTileData("Print PDF", "Send to system printer", Icons.Filled.Print, ToolSlate, ToolSlateSoft, "tool_print", onPrintPdf)
                )
            )
        }
    }
}

@Composable
private fun ToolSection(title: String, items: List<ToolTileData>) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
        items.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEach { tile ->
                    ToolCard(tile = tile, modifier = Modifier.weight(1f))
                }
                if (pair.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun ToolCard(tile: ToolTileData, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = tile.onClick)
            .testTag(tile.tag)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = tile.bg,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = tile.icon,
                        contentDescription = tile.title,
                        tint = tile.tint,
                        modifier = Modifier.size(23.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = tile.title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = tile.subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
