package com.example.viewmodel

import android.content.Context
import android.net.Uri
import com.example.data.AdminRepository
import com.example.data.BulkMcqDraft
import com.example.data.BulkMcqSource
import com.example.data.BulkPublishResult
import com.example.data.BulkPublishTarget
import com.example.data.BulkSourceItem
import com.example.data.ExcelColumnMapping
import com.example.data.ExcelSheetData
import com.example.data.McqAiExtractor
import com.example.data.McqBulkParser
import com.example.data.PageExtractionStatus
import com.example.data.QuizItem
import com.example.data.QuizQuestion
import com.example.data.toFriendlyMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

data class BulkMcqUiState(
    val activeSource: BulkMcqSource? = null,
    val sourceItems: List<BulkSourceItem> = emptyList(),
    val activePdfUri: Uri? = null,
    val activePdfName: String = "",
    val drafts: List<BulkMcqDraft> = emptyList(),
    val excelSheet: ExcelSheetData? = null,
    val excelMapping: ExcelColumnMapping = ExcelColumnMapping(),
    val pasteText: String = "",
    val processing: Boolean = false,
    val progressLabel: String = "",
    val errorMessage: String? = null,
    val publishing: Boolean = false,
    val lastPublishResult: BulkPublishResult? = null,
    val existingQuestions: List<QuizQuestion> = emptyList(),
    val targetQuizId: String = "",
)

class BulkMcqController(
    private val repository: AdminRepository,
    private val scope: CoroutineScope,
    private val onFeedback: (String) -> Unit,
    private val extractor: McqAiExtractor = McqAiExtractor(),
) {
    private val _state = MutableStateFlow(BulkMcqUiState())
    val state: StateFlow<BulkMcqUiState> = _state.asStateFlow()

    private var activeJob: Job? = null

    fun openSource(source: BulkMcqSource) {
        _state.update {
            it.copy(
                activeSource = source,
                errorMessage = null,
                lastPublishResult = null,
            )
        }
    }

    fun closeSource() {
        activeJob?.cancel()
        _state.update {
            it.copy(
                activeSource = null,
                processing = false,
                progressLabel = "",
                errorMessage = null,
            )
        }
    }

    fun clearAllDrafts() {
        activeJob?.cancel()
        _state.update {
            BulkMcqUiState(
                activeSource = it.activeSource,
                targetQuizId = it.targetQuizId,
                existingQuestions = it.existingQuestions,
            )
        }
    }

    fun updatePasteText(text: String) {
        _state.update { it.copy(pasteText = text, errorMessage = null) }
    }

    fun dismissError() {
        _state.update { it.copy(errorMessage = null) }
    }

    fun dismissPublishResult() {
        _state.update { it.copy(lastPublishResult = null) }
    }

    fun loadExistingForTarget(quiz: QuizItem?) {
        val quizId = quiz?.id.orEmpty()
        _state.update { it.copy(targetQuizId = quizId) }
        if (quiz == null) {
            _state.update { s ->
                s.copy(
                    existingQuestions = emptyList(),
                    drafts = McqBulkParser.annotateDuplicates(s.drafts, emptyList()),
                )
            }
            return
        }
        scope.launch {
            val existing = repository.getExistingQuizQuestions(quiz.id, quiz.accessType == "paid")
            _state.update { s ->
                if (s.targetQuizId != quiz.id) s
                else s.copy(
                    existingQuestions = existing,
                    drafts = McqBulkParser.annotateDuplicates(s.drafts, existing),
                )
            }
        }
    }

    // --- 1. Bulk Image Upload ---
    fun processImages(context: Context, uris: List<Uri>) {
        if (uris.isEmpty()) return
        activeJob?.cancel()
        val items = uris.mapIndexed { idx, uri ->
            val name = extractor.resolveDisplayName(context, uri, "Image ${idx + 1}")
            BulkSourceItem(index = idx, label = name, imageUri = uri, status = PageExtractionStatus.PENDING)
        }
        _state.update {
            it.copy(
                activeSource = BulkMcqSource.IMAGES,
                sourceItems = items,
                activePdfUri = null,
                activePdfName = "",
                processing = true,
                progressLabel = "Preparing ${items.size} image${if (items.size == 1) "" else "s"}...",
                errorMessage = null,
                lastPublishResult = null,
            )
        }
        activeJob = scope.launch {
            try {
                items.forEachIndexed { idx, item ->
                    val uri = item.imageUri ?: return@forEachIndexed
                    updateSourceItem(item.id) { it.copy(status = PageExtractionStatus.PROCESSING, errorMessage = "") }
                    _state.update {
                        it.copy(progressLabel = "Reading image ${idx + 1} of ${items.size}: ${item.label}")
                    }
                    try {
                        val result = extractor.extractFromImageUri(context, uri, item.label)
                        if (!result.readable) {
                            val reason = result.unreadableReason.ifBlank { "Image text is unreadable." }
                            updateSourceItem(item.id) {
                                it.copy(
                                    status = PageExtractionStatus.FAILED,
                                    errorMessage = reason,
                                    needsManualReview = true,
                                )
                            }
                        } else if (result.drafts.isEmpty()) {
                            updateSourceItem(item.id) {
                                it.copy(
                                    status = PageExtractionStatus.EMPTY,
                                    extractedCount = 0,
                                    errorMessage = result.unreadableReason.ifBlank { "No MCQ questions detected." },
                                    needsManualReview = true,
                                )
                            }
                        } else {
                            appendDrafts(result.drafts)
                            updateSourceItem(item.id) {
                                it.copy(
                                    status = PageExtractionStatus.SUCCESS,
                                    extractedCount = result.drafts.size,
                                    needsManualReview = result.drafts.any { d -> !d.isValidForPublish },
                                )
                            }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        val msg = extractor.friendlyAiError(e)
                        updateSourceItem(item.id) {
                            it.copy(
                                status = PageExtractionStatus.FAILED,
                                errorMessage = msg,
                                needsManualReview = true,
                            )
                        }
                    }
                }
            } finally {
                _state.update { it.copy(processing = false, progressLabel = "") }
            }
        }
    }

    fun retryImageItem(context: Context, item: BulkSourceItem) {
        val uri = item.imageUri ?: return
        if (_state.value.processing) return
        activeJob = scope.launch {
            _state.update {
                it.copy(processing = true, progressLabel = "Retrying ${item.label}...", errorMessage = null)
            }
            updateSourceItem(item.id) { it.copy(status = PageExtractionStatus.PROCESSING, errorMessage = "") }
            try {
                val result = extractor.extractFromImageUri(context, uri, item.label)
                if (!result.readable) {
                    updateSourceItem(item.id) {
                        it.copy(
                            status = PageExtractionStatus.FAILED,
                            errorMessage = result.unreadableReason.ifBlank { "Image still unreadable." },
                            needsManualReview = true,
                        )
                    }
                } else if (result.drafts.isEmpty()) {
                    updateSourceItem(item.id) {
                        it.copy(
                            status = PageExtractionStatus.EMPTY,
                            errorMessage = result.unreadableReason.ifBlank { "No MCQs found." },
                            needsManualReview = true,
                        )
                    }
                } else {
                    appendDrafts(result.drafts)
                    updateSourceItem(item.id) {
                        it.copy(
                            status = PageExtractionStatus.SUCCESS,
                            extractedCount = result.drafts.size,
                            errorMessage = "",
                            needsManualReview = result.drafts.any { d -> !d.isValidForPublish },
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                updateSourceItem(item.id) {
                    it.copy(
                        status = PageExtractionStatus.FAILED,
                        errorMessage = extractor.friendlyAiError(e),
                        needsManualReview = true,
                    )
                }
            } finally {
                _state.update { it.copy(processing = false, progressLabel = "") }
            }
        }
    }

    // --- 2. PDF Upload (page-by-page OCR) ---
    fun processPdf(context: Context, uri: Uri) {
        activeJob?.cancel()
        val fileName = extractor.resolveDisplayName(context, uri, "document.pdf")
        _state.update {
            it.copy(
                activeSource = BulkMcqSource.PDF,
                activePdfUri = uri,
                activePdfName = fileName,
                sourceItems = emptyList(),
                processing = true,
                progressLabel = "Opening PDF \"$fileName\"...",
                errorMessage = null,
                lastPublishResult = null,
            )
        }
        activeJob = scope.launch {
            try {
                extractor.extractAllPdfPages(
                    context = context,
                    pdfUri = uri,
                    fileName = fileName,
                    onPagesDiscovered = { total ->
                        val pages = (0 until total).map { idx ->
                            BulkSourceItem(
                                index = idx,
                                label = "Page ${idx + 1}",
                                pdfPageIndex = idx,
                                status = PageExtractionStatus.PENDING,
                            )
                        }
                        _state.update {
                            it.copy(
                                sourceItems = pages,
                                progressLabel = "Found $total page${if (total == 1) "" else "s"} — starting OCR...",
                            )
                        }
                    },
                    onPageStatus = { idx, status, result, errorMsg ->
                        _state.update { s ->
                            val updatedItems = s.sourceItems.map { item ->
                                if (item.pdfPageIndex == idx) {
                                    item.copy(
                                        status = status,
                                        extractedCount = result?.drafts?.size ?: item.extractedCount,
                                        errorMessage = errorMsg.orEmpty(),
                                        needsManualReview = status == PageExtractionStatus.FAILED ||
                                            status == PageExtractionStatus.EMPTY ||
                                            (result?.drafts?.any { d -> !d.isValidForPublish } == true),
                                    )
                                } else item
                            }
                            val progress = if (status == PageExtractionStatus.PROCESSING) {
                                "Reading page ${idx + 1} of ${s.sourceItems.size}..."
                            } else s.progressLabel
                            val nextDrafts = if (status == PageExtractionStatus.SUCCESS && result != null && result.drafts.isNotEmpty()) {
                                McqBulkParser.annotateDuplicates(s.drafts + result.drafts, s.existingQuestions)
                            } else s.drafts
                            s.copy(
                                sourceItems = updatedItems,
                                progressLabel = progress,
                                drafts = nextDrafts,
                            )
                        }
                    },
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update {
                    it.copy(errorMessage = "Could not process PDF: ${extractor.friendlyAiError(e)}")
                }
            } finally {
                _state.update { it.copy(processing = false, progressLabel = "") }
            }
        }
    }

    fun retryPdfPage(context: Context, item: BulkSourceItem) {
        val pdfUri = _state.value.activePdfUri ?: return
        val pageIdx = item.pdfPageIndex ?: return
        if (_state.value.processing) return
        val fileName = _state.value.activePdfName.ifBlank { "PDF" }
        activeJob = scope.launch {
            _state.update {
                it.copy(processing = true, progressLabel = "Retrying page ${pageIdx + 1}...", errorMessage = null)
            }
            updateSourceItem(item.id) { it.copy(status = PageExtractionStatus.PROCESSING, errorMessage = "") }
            try {
                val result = extractor.extractFromPdfPage(context, pdfUri, pageIdx, "$fileName · Page ${pageIdx + 1}")
                if (!result.readable) {
                    updateSourceItem(item.id) {
                        it.copy(
                            status = PageExtractionStatus.FAILED,
                            errorMessage = result.unreadableReason.ifBlank { "Page could not be read reliably." },
                            needsManualReview = true,
                        )
                    }
                } else if (result.drafts.isEmpty()) {
                    updateSourceItem(item.id) {
                        it.copy(
                            status = PageExtractionStatus.EMPTY,
                            errorMessage = result.unreadableReason.ifBlank { "No MCQ questions detected on this page." },
                            needsManualReview = true,
                        )
                    }
                } else {
                    appendDrafts(result.drafts)
                    updateSourceItem(item.id) {
                        it.copy(
                            status = PageExtractionStatus.SUCCESS,
                            extractedCount = result.drafts.size,
                            errorMessage = "",
                            needsManualReview = result.drafts.any { d -> !d.isValidForPublish },
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                updateSourceItem(item.id) {
                    it.copy(
                        status = PageExtractionStatus.FAILED,
                        errorMessage = extractor.friendlyAiError(e),
                        needsManualReview = true,
                    )
                }
            } finally {
                _state.update { it.copy(processing = false, progressLabel = "") }
            }
        }
    }

    // --- 3. Excel / CSV Upload ---
    fun loadSpreadsheet(context: Context, uri: Uri) {
        scope.launch {
            val fileName = extractor.resolveDisplayName(context, uri, "questions.csv")
            _state.update {
                it.copy(
                    activeSource = BulkMcqSource.EXCEL,
                    processing = true,
                    progressLabel = "Reading \"$fileName\"...",
                    errorMessage = null,
                    lastPublishResult = null,
                )
            }
            try {
                val sheet = withContext(Dispatchers.IO) {
                    val lower = fileName.lowercase(Locale.ROOT)
                    val mime = context.contentResolver.getType(uri).orEmpty().lowercase(Locale.ROOT)
                    val isXlsx = lower.endsWith(".xlsx") || mime.contains("spreadsheetml")
                    val isOldXls = lower.endsWith(".xls") && !lower.endsWith(".xlsx")
                    if (isOldXls) {
                        throw IllegalArgumentException("Legacy .xls binary format is not supported directly. Please save as .xlsx or .csv (UTF-8).")
                    }
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        if (isXlsx) {
                            McqBulkParser.parseXlsx(stream, fileName)
                        } else {
                            McqBulkParser.parseCsv(stream.readBytes(), fileName)
                        }
                    } ?: throw IllegalStateException("Could not open selected spreadsheet.")
                }
                if (sheet.rows.isEmpty()) {
                    _state.update {
                        it.copy(
                            excelSheet = null,
                            errorMessage = "The selected file appears to be empty.",
                        )
                    }
                } else {
                    val guessed = McqBulkParser.guessExcelMapping(sheet.headers)
                    _state.update {
                        it.copy(
                            excelSheet = sheet,
                            excelMapping = guessed,
                            errorMessage = null,
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update {
                    it.copy(errorMessage = e.message ?: "Failed to read spreadsheet.")
                }
            } finally {
                _state.update { it.copy(processing = false, progressLabel = "") }
            }
        }
    }

    fun updateExcelMapping(mapping: ExcelColumnMapping) {
        _state.update { it.copy(excelMapping = mapping) }
    }

    fun importMappedExcelRows() {
        val s = _state.value
        val sheet = s.excelSheet ?: return
        if (!s.excelMapping.isMinimumValid) {
            _state.update {
                it.copy(errorMessage = "Please map Question and Options A, B, C, and D before importing.")
            }
            return
        }
        val mapped = McqBulkParser.mapExcelRowsToDrafts(sheet, s.excelMapping)
        if (mapped.isEmpty()) {
            _state.update { it.copy(errorMessage = "No valid rows found with the selected column mapping.") }
            return
        }
        appendDrafts(mapped)
        onFeedback("Loaded ${mapped.size} row${if (mapped.size == 1) "" else "s"} into review.")
    }

    // --- 4. Bulk Text Paste ---
    fun parsePastedText() {
        val raw = _state.value.pasteText
        if (raw.isBlank()) {
            _state.update { it.copy(errorMessage = "Paste one or more Bengali or English MCQs first.") }
            return
        }
        val parsed = McqBulkParser.parseBulkText(raw, "Paste")
        if (parsed.isEmpty()) {
            _state.update {
                it.copy(errorMessage = "Could not detect any MCQ questions. Check the format example below.")
            }
            return
        }
        appendDrafts(parsed)
        onFeedback("Detected ${parsed.size} MCQ${if (parsed.size == 1) "" else "s"} for review.")
    }

    // --- Common Draft Editing ---
    private fun appendDrafts(newDrafts: List<BulkMcqDraft>) {
        _state.update { s ->
            val annotated = McqBulkParser.annotateDuplicates(s.drafts + newDrafts, s.existingQuestions)
            s.copy(drafts = annotated)
        }
    }

    fun addManualDraft(draft: BulkMcqDraft) {
        appendDrafts(listOf(draft))
    }

    fun updateDraft(updated: BulkMcqDraft) {
        _state.update { s ->
            val list = s.drafts.map { if (it.id == updated.id) updated.copy(publishError = "") else it }
            s.copy(drafts = McqBulkParser.annotateDuplicates(list, s.existingQuestions))
        }
    }

    fun deleteDraft(id: String) {
        _state.update { s ->
            val list = s.drafts.filterNot { it.id == id }
            s.copy(drafts = McqBulkParser.annotateDuplicates(list, s.existingQuestions))
        }
    }

    fun toggleDraftSelected(id: String) {
        _state.update { s ->
            s.copy(drafts = s.drafts.map { if (it.id == id) it.copy(selected = !it.selected) else it })
        }
    }

    fun setAllSelected(selected: Boolean) {
        _state.update { s ->
            s.copy(drafts = s.drafts.map { if (it.published) it else it.copy(selected = selected) })
        }
    }

    // --- Safe Chunked Publishing ---
    fun publishDrafts(
        target: BulkPublishTarget,
        selectedOnly: Boolean,
        skipDuplicates: Boolean = true,
    ) {
        val current = _state.value
        if (current.publishing) return // Prevent double-tap duplicate publishing

        val candidates = current.drafts.filter { !it.published && (!selectedOnly || it.selected) }
        if (candidates.isEmpty()) {
            onFeedback(if (selectedOnly) "No selected MCQs to publish." else "No MCQs available to publish.")
            return
        }

        val publishable = candidates.filter { it.isValidForPublish }
        if (publishable.isEmpty()) {
            _state.update {
                it.copy(errorMessage = "All candidate MCQs require review (missing question, options, or clear answer). Fix them before publishing.")
            }
            return
        }

        scope.launch {
            _state.update { it.copy(publishing = true, errorMessage = null, lastPublishResult = null) }
            try {
                repository.publishBulkQuizQuestions(target, candidates, skipDuplicates)
                    .onSuccess { res ->
                        val failMap = res.failures.toMap()
                        _state.update { s ->
                            val updatedDrafts = s.drafts
                                .filterNot { it.id in res.savedDraftIds }
                                .map { d ->
                                    val err = failMap[d.id]
                                    if (err != null) d.copy(publishError = err) else d
                                }
                            s.copy(
                                drafts = McqBulkParser.annotateDuplicates(updatedDrafts, s.existingQuestions),
                                lastPublishResult = res,
                            )
                        }
                        loadExistingForTarget(target.quiz)
                        onFeedback(res.summaryMessage)
                    }
                    .onFailure { err ->
                        _state.update {
                            it.copy(errorMessage = err.toFriendlyMessage("Bulk publish failed. Your drafts are safely kept."))
                        }
                    }
            } finally {
                _state.update { it.copy(publishing = false) }
            }
        }
    }

    private fun updateSourceItem(id: String, transform: (BulkSourceItem) -> BulkSourceItem) {
        _state.update { s ->
            s.copy(sourceItems = s.sourceItems.map { if (it.id == id) transform(it) else it })
        }
    }
}
