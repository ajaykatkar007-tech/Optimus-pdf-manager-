package com.example.ui.tools

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.HistoryEdu
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.NormPoint
import com.example.data.model.SignatureEntity
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.SignatureFontFamily
import com.example.util.Formatters

@Composable
fun SignaturesScreen(
    signatures: List<SignatureEntity>,
    onBack: () -> Unit,
    onCreateSignature: () -> Unit,
    onDeleteSignature: (Long) -> Unit
) {
    BackHandler { onBack() }

    Scaffold(
        topBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Text("Saved Signatures", style = MaterialTheme.typography.titleLarge)
                }
            }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onCreateSignature,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("New Signature") },
                modifier = Modifier.navigationBarsPadding().testTag("new_signature_fab")
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        if (signatures.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Filled.HistoryEdu,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text("No saved signatures", style = MaterialTheme.typography.titleLarge)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Create a handwritten or typed signature once and stamp it onto any PDF with Fill & Sign.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = padding.calculateTopPadding() + 14.dp,
                    bottom = padding.calculateBottomPadding() + 92.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(signatures, key = { it.id }) { sig ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(92.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFFFAFAFC))
                                    .border(0.75.dp, Color(0xFFE6E8EC), RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (sig.isTyped) {
                                    Text(
                                        text = sig.typedText,
                                        fontFamily = SignatureFontFamily,
                                        fontSize = 40.sp,
                                        color = Color(sig.colorArgb.toInt())
                                    )
                                } else {
                                    SignatureStrokePreview(
                                        strokesJson = sig.strokesJson,
                                        colorArgb = sig.colorArgb,
                                        modifier = Modifier.fillMaxSize().padding(12.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = sig.label,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        text = if (sig.isTyped) "Typed cursive • ${Formatters.formatRelativeDate(sig.createdAt)}"
                                        else "Hand-drawn • ${Formatters.formatRelativeDate(sig.createdAt)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { onDeleteSignature(sig.id) }) {
                                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete signature", tint = CrimsonPrimary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SignatureStrokePreview(
    strokesJson: String,
    colorArgb: Long,
    modifier: Modifier = Modifier
) {
    val strokes = remember(strokesJson) { Formatters.decodeStrokes(strokesJson) }
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val color = Color(colorArgb.toInt())
        strokes.forEach { stroke ->
            if (stroke.size >= 2) {
                val path = Path().apply {
                    moveTo(stroke.first().x * w, stroke.first().y * h)
                    for (i in 1 until stroke.size) {
                        lineTo(stroke[i].x * w, stroke[i].y * h)
                    }
                }
                drawPath(
                    path = path,
                    color = color,
                    style = Stroke(width = 4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }
    }
}

@Composable
fun CreateSignatureDialog(
    onDismiss: () -> Unit,
    onSave: (label: String, isTyped: Boolean, typedText: String, colorArgb: Long, strokesJson: String) -> Unit
) {
    var mode by remember { mutableStateOf(0) } // 0 = Draw, 1 = Type
    var label by remember { mutableStateOf("My Signature") }
    var typedName by remember { mutableStateOf("") }
    var inkColor by remember { mutableStateOf(0xFF141820L) }
    val strokes = remember { mutableStateListOf<List<NormPoint>>() }
    var currentStroke by remember { mutableStateOf<List<NormPoint>>(emptyList()) }

    val inkColors = listOf(0xFF141820L, 0xFF1473E6L, 0xFFD9231FL)
    val canSave = if (mode == 0) strokes.isNotEmpty() else typedName.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Signature") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = mode == 0,
                        onClick = { mode = 0 },
                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                        label = { Text("Draw") }
                    )
                    SegmentedButton(
                        selected = mode == 1,
                        onClick = { mode = 1 },
                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                        label = { Text("Type") }
                    )
                }

                // Ink color selector
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Ink:", style = MaterialTheme.typography.labelLarge)
                    inkColors.forEach { argb ->
                        val selected = inkColor == argb
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(argb.toInt()))
                                .border(
                                    if (selected) 2.5.dp else 1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    CircleShape
                                )
                                .clickable { inkColor = argb },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    if (mode == 0 && strokes.isNotEmpty()) {
                        TextButton(onClick = { strokes.clear() }) {
                            Text("Clear")
                        }
                    }
                }

                if (mode == 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White)
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                            .pointerInput(inkColor) {
                                detectDragGestures(
                                    onDragStart = { start ->
                                        currentStroke = listOf(
                                            NormPoint(
                                                (start.x / size.width).coerceIn(0f, 1f),
                                                (start.y / size.height).coerceIn(0f, 1f)
                                            )
                                        )
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        val pt = NormPoint(
                                            (change.position.x / size.width).coerceIn(0f, 1f),
                                            (change.position.y / size.height).coerceIn(0f, 1f)
                                        )
                                        currentStroke = currentStroke + pt
                                    },
                                    onDragEnd = {
                                        if (currentStroke.size >= 2) strokes.add(currentStroke)
                                        currentStroke = emptyList()
                                    },
                                    onDragCancel = { currentStroke = emptyList() }
                                )
                            }
                    ) {
                        if (strokes.isEmpty() && currentStroke.isEmpty()) {
                            Text(
                                "Sign here with your finger",
                                color = Color(0xFF9CA3AF),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.align(Alignment.Center)
                            )
                        }
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val w = size.width
                            val h = size.height
                            val c = Color(inkColor.toInt())
                            val all = strokes + if (currentStroke.isNotEmpty()) listOf(currentStroke) else emptyList()
                            all.forEach { st ->
                                if (st.size >= 2) {
                                    val path = Path().apply {
                                        moveTo(st.first().x * w, st.first().y * h)
                                        for (i in 1 until st.size) lineTo(st[i].x * w, st[i].y * h)
                                    }
                                    drawPath(
                                        path = path,
                                        color = c,
                                        style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = typedName,
                        onValueChange = { typedName = it },
                        label = { Text("Your full name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth().height(90.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = typedName.ifBlank { "Preview" },
                                fontFamily = SignatureFontFamily,
                                fontSize = 38.sp,
                                color = Color(inkColor.toInt()).copy(alpha = if (typedName.isBlank()) 0.35f else 1f)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Label") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val encoded = if (mode == 0) Formatters.encodeStrokes(strokes.toList()) else "[]"
                    onSave(label.ifBlank { "Signature" }, mode == 1, typedName.trim(), inkColor, encoded)
                },
                enabled = canSave
            ) {
                Text("Save Signature")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
