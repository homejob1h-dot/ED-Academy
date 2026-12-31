package com.example.ui.screens.admin

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.BulkMcqSource
import com.example.data.BulkSourceItem
import com.example.data.ExcelColumnMapping
import com.example.data.ExcelSheetData
import com.example.data.McqBulkParser
import com.example.data.McqSubject
import com.example.data.PageExtractionStatus
import com.example.data.QuizItem
import com.example.ui.components.EdBadge
import com.example.viewmodel.BulkMcqController

@Composable
fun AdminBulkMcqPanel(
    controller: BulkMcqController,
    subjects: List<McqSubject>,
    quizzes: List<QuizItem>,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val state by controller.state.collectAsStateWithLifecycle()
    val source = state.activeSource ?: return

    BackHandler { onBack() }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) controller.processImages(context, uris)
    }

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) controller.processPdf(context, uri)
    }

    val excelPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) controller.loadSpreadsheet(context, uri)
    }

    val templateSaver = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(McqBulkParser.buildSampleTemplateCsv())
                }
            }.onSuccess {
                Toast.makeText(context, "Sample template saved (Excel & Bengali compatible).", Toast.LENGTH_SHORT).show()
            }.onFailure { err ->
                Toast.makeText(context, err.message ?: "Could not save template.", Toast.LENGTH_LONG).show()
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Header bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = onBack,
                modifier = Modifier.testTag("bulk_back_btn"),
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Back")
            }
            Text(
                source.label,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f),
            )
        }

        // Error Banner
        state.errorMessage?.let { err ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFFDECEC),
                border = BorderStroke(1.dp, Color(0xFFB3261E)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                    Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = Color(0xFFB3261E), modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(err, style = MaterialTheme.typography.bodySmall, color = Color(0xFFB3261E), modifier = Modifier.weight(1f))
                    TextButton(onClick = controller::dismissError) { Text("Dismiss") }
                }
            }
        }

        // Active Progress Banner
        if (state.processing) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text(
                            state.progressLabel.ifBlank { "Processing..." },
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    val total = state.sourceItems.size
                    val done = state.sourceItems.count {
                        it.status == PageExtractionStatus.SUCCESS ||
                            it.status == PageExtractionStatus.EMPTY ||
                            it.status == PageExtractionStatus.FAILED
                    }
                    if (total > 0) {
                        LinearProgressIndicator(
                            progress = { (done.toFloat() / total.toFloat()).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            "$done / $total processed",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }

        // Method-specific Controls
        when (source) {
            BulkMcqSource.IMAGES -> {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Image, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Bulk Image Upload (OCR / AI)", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            "Select multiple JPG, JPEG, PNG, or WEBP images. Bengali and English MCQs are extracted automatically using Firebase AI Logic. Unclear answers are marked Review Required and never guessed.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(
                            onClick = {
                                imagePicker.launch(arrayOf("image/jpeg", "image/png", "image/webp"))
                            },
                            enabled = !state.processing,
                            modifier = Modifier.fillMaxWidth().testTag("bulk_pick_images_btn"),
                        ) {
                            Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Select Multiple Images")
                        }
                    }
                }
                if (state.sourceItems.isNotEmpty()) {
                    SourceItemsStatusList(
                        title = "Image Extraction Status (${state.sourceItems.size})",
                        items = state.sourceItems,
                        processing = state.processing,
                        onRetry = { controller.retryImageItem(context, it) },
                    )
                }
            }

            BulkMcqSource.PDF -> {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("PDF Upload (Scanned & Digital)", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            "Processes every page in Bengali and English via OCR/AI. Unreadable or failed pages are explicitly flagged for manual review and can be retried individually.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(
                            onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                            enabled = !state.processing,
                            modifier = Modifier.fillMaxWidth().testTag("bulk_pick_pdf_btn"),
                        ) {
                            Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (state.activePdfName.isNotBlank()) "Choose Another PDF" else "Select PDF File")
                        }
                        if (state.activePdfName.isNotBlank()) {
                            Text(
                                "File: ${state.activePdfName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                if (state.sourceItems.isNotEmpty()) {
                    SourceItemsStatusList(
                        title = "PDF Page Status (${state.sourceItems.size} pages)",
                        items = state.sourceItems,
                        processing = state.processing,
                        onRetry = { controller.retryPdfPage(context, it) },
                    )
                }
            }

            BulkMcqSource.EXCEL -> {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.TableChart, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Excel / CSV Import", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            "Supports .xlsx and UTF-8 .csv files (including Bengali). Review column mapping before importing into the review queue.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    excelPicker.launch(
                                        arrayOf(
                                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                            "text/csv",
                                            "text/comma-separated-values",
                                            "application/csv",
                                            "text/plain",
                                        ),
                                    )
                                },
                                enabled = !state.processing,
                                modifier = Modifier.weight(1f).testTag("bulk_pick_excel_btn"),
                            ) {
                                Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Select File")
                            }
                            OutlinedButton(
                                onClick = { templateSaver.launch("edu_library_mcq_template.csv") },
                                modifier = Modifier.weight(1f).testTag("bulk_download_template_btn"),
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Template")
                            }
                        }
                    }
                }
                state.excelSheet?.let { sheet ->
                    ExcelColumnMappingCard(
                        sheet = sheet,
                        mapping = state.excelMapping,
                        onMappingChanged = controller::updateExcelMapping,
                        onImport = controller::importMappedExcelRows,
                    )
                }
            }

            BulkMcqSource.PASTE -> {
                var showFormatHelp by remember { mutableStateOf(false) }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.ContentPaste, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text("Paste Multiple Questions", style = MaterialTheme.typography.titleMedium)
                            }
                            TextButton(onClick = { showFormatHelp = !showFormatHelp }) {
                                Text(if (showFormatHelp) "Hide Format" else "Format Guide")
                            }
                        }

                        if (showFormatHelp) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    "Bengali example:\n" +
                                        "প্রশ্ন ১: বাংলাদেশের রাজধানী কোনটি?\n" +
                                        "ক) চট্টগ্রাম\nখ) ঢাকা\nগ) খুলনা\nঘ) রাজশাহী\n" +
                                        "সঠিক উত্তর: খ)\n" +
                                        "ব্যাখ্যা: ঢাকা বাংলাদেশের রাজধানী।\n\n" +
                                        "English example:\n" +
                                        "1. What is the SI unit of force?\n" +
                                        "A) Joule\nB) Newton\nC) Watt\nD) Pascal\n" +
                                        "Answer: B\n" +
                                        "Explanation: Force is measured in Newton.",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(10.dp),
                                )
                            }
                        }

                        OutlinedTextField(
                            value = state.pasteText,
                            onValueChange = controller::updatePasteText,
                            label = { Text("Paste Bengali or English MCQs here") },
                            placeholder = { Text("প্রশ্ন ১: ...\nক) ... খ) ... গ) ... ঘ) ...\nসঠিক উত্তর: খ)\nব্যাখ্যা: ...") },
                            minLines = 7,
                            maxLines = 16,
                            modifier = Modifier.fillMaxWidth().testTag("bulk_paste_input"),
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = controller::parsePastedText,
                                enabled = state.pasteText.isNotBlank(),
                                modifier = Modifier.weight(1f).testTag("bulk_parse_paste_btn"),
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Detect MCQs")
                            }
                            OutlinedButton(
                                onClick = { controller.updatePasteText("") },
                                enabled = state.pasteText.isNotBlank(),
                            ) {
                                Text("Clear")
                            }
                        }
                    }
                }
            }
        }

        // Common Review & Publish Queue (shown whenever drafts exist or after a publish summary)
        if (state.drafts.isNotEmpty() || state.lastPublishResult != null) {
            AdminBulkMcqReviewSection(
                drafts = state.drafts,
                subjects = subjects,
                quizzes = quizzes,
                publishing = state.publishing,
                lastPublishResult = state.lastPublishResult,
                onDismissPublishResult = controller::dismissPublishResult,
                onTargetQuizChanged = controller::loadExistingForTarget,
                onAddManualDraft = controller::addManualDraft,
                onUpdateDraft = controller::updateDraft,
                onDeleteDraft = controller::deleteDraft,
                onToggleSelected = controller::toggleDraftSelected,
                onSetAllSelected = controller::setAllSelected,
                onClearAllDrafts = controller::clearAllDrafts,
                onPublish = controller::publishDrafts,
            )
        }
    }
}

@Composable
private fun SourceItemsStatusList(
    title: String,
    items: List<BulkSourceItem>,
    processing: Boolean,
    onRetry: (BulkSourceItem) -> Unit,
) {
    val flaggedCount = items.count { it.status == PageExtractionStatus.FAILED || it.status == PageExtractionStatus.EMPTY }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (flaggedCount > 0) Color(0xFFD99A2B) else MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                if (flaggedCount > 0) {
                    EdBadge("$flaggedCount need review", Color(0xFFFFF4E0), Color(0xFF8A5400))
                }
            }
            items.forEach { item ->
                val icon = when (item.status) {
                    PageExtractionStatus.SUCCESS -> Icons.Rounded.CheckCircle
                    PageExtractionStatus.FAILED -> Icons.Rounded.ErrorOutline
                    PageExtractionStatus.EMPTY -> Icons.Rounded.WarningAmber
                    else -> Icons.Rounded.Image
                }
                val tint = when (item.status) {
                    PageExtractionStatus.SUCCESS -> Color(0xFF1F7A46)
                    PageExtractionStatus.FAILED -> Color(0xFFB3261E)
                    PageExtractionStatus.EMPTY -> Color(0xFF8A5400)
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (item.status == PageExtractionStatus.PROCESSING) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(item.label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                        val detail = when (item.status) {
                            PageExtractionStatus.PENDING -> "Waiting..."
                            PageExtractionStatus.PROCESSING -> "Reading Bengali/English text..."
                            PageExtractionStatus.SUCCESS -> "${item.extractedCount} MCQ${if (item.extractedCount == 1) "" else "s"} extracted"
                            PageExtractionStatus.EMPTY -> item.errorMessage.ifBlank { "No questions detected — review manually" }
                            PageExtractionStatus.FAILED -> item.errorMessage.ifBlank { "Unreadable / failed — retry or add manually" }
                        }
                        Text(detail, style = MaterialTheme.typography.labelSmall, color = tint)
                    }
                    if (!processing && (item.status == PageExtractionStatus.FAILED || item.status == PageExtractionStatus.EMPTY)) {
                        TextButton(onClick = { onRetry(item) }) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Retry", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(2.dp))
                            Text("Retry")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExcelColumnMappingCard(
    sheet: ExcelSheetData,
    mapping: ExcelColumnMapping,
    onMappingChanged: (ExcelColumnMapping) -> Unit,
    onImport: () -> Unit,
) {
    val columnCount = sheet.headers.size
    val dataRowCount = if (mapping.hasHeaderRow) (sheet.rows.size - 1).coerceAtLeast(0) else sheet.rows.size
    val previewRow = if (mapping.hasHeaderRow && sheet.rows.size > 1) sheet.rows[1] else sheet.rows.firstOrNull().orEmpty()

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Column Mapping Review", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "${sheet.fileName} · $dataRowCount data row${if (dataRowCount == 1) "" else "s"} · $columnCount columns",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                EdBadge(
                    text = if (mapping.isMinimumValid) "Ready" else "Map Required",
                    containerColor = if (mapping.isMinimumValid) Color(0xFFE8F5EC) else Color(0xFFFFF4E0),
                    contentColor = if (mapping.isMinimumValid) Color(0xFF1F7A46) else Color(0xFF8A5400),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("First row contains headers", style = MaterialTheme.typography.bodySmall)
                Switch(
                    checked = mapping.hasHeaderRow,
                    onCheckedChange = { onMappingChanged(mapping.copy(hasHeaderRow = it)) },
                )
            }

            ColumnMapRow("Question *", sheet.headers, previewRow, mapping.questionCol) {
                onMappingChanged(mapping.copy(questionCol = it))
            }
            ColumnMapRow("Option A *", sheet.headers, previewRow, mapping.optionACol) {
                onMappingChanged(mapping.copy(optionACol = it))
            }
            ColumnMapRow("Option B *", sheet.headers, previewRow, mapping.optionBCol) {
                onMappingChanged(mapping.copy(optionBCol = it))
            }
            ColumnMapRow("Option C *", sheet.headers, previewRow, mapping.optionCCol) {
                onMappingChanged(mapping.copy(optionCCol = it))
            }
            ColumnMapRow("Option D *", sheet.headers, previewRow, mapping.optionDCol) {
                onMappingChanged(mapping.copy(optionDCol = it))
            }
            ColumnMapRow("Correct Answer", sheet.headers, previewRow, mapping.correctAnswerCol) {
                onMappingChanged(mapping.copy(correctAnswerCol = it))
            }
            ColumnMapRow("Explanation", sheet.headers, previewRow, mapping.explanationCol) {
                onMappingChanged(mapping.copy(explanationCol = it))
            }
            ColumnMapRow("Subject (Optional)", sheet.headers, previewRow, mapping.subjectCol) {
                onMappingChanged(mapping.copy(subjectCol = it))
            }
            ColumnMapRow("Chapter (Optional)", sheet.headers, previewRow, mapping.chapterCol) {
                onMappingChanged(mapping.copy(chapterCol = it))
            }

            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onImport,
                enabled = mapping.isMinimumValid && dataRowCount > 0,
                modifier = Modifier.fillMaxWidth().testTag("bulk_import_excel_btn"),
            ) {
                Text("Load $dataRowCount Rows into Review")
            }
        }
    }
}

@Composable
private fun ColumnMapRow(
    fieldLabel: String,
    headers: List<String>,
    previewRow: List<String>,
    selectedCol: Int,
    onSelect: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        val sampleVal = previewRow.getOrNull(selectedCol)?.take(45).orEmpty()
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(fieldLabel, style = MaterialTheme.typography.labelLarge)
            if (sampleVal.isNotBlank()) {
                Text(
                    "Sample: $sampleVal",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item {
                FilterChip(
                    selected = selectedCol < 0,
                    onClick = { onSelect(-1) },
                    label = { Text("None") },
                )
            }
            items(headers.indices.toList()) { colIdx ->
                val colHeader = headers[colIdx].ifBlank { "Col ${colIdx + 1}" }
                FilterChip(
                    selected = selectedCol == colIdx,
                    onClick = { onSelect(colIdx) },
                    label = { Text(colHeader.take(18)) },
                )
            }
        }
    }
}
