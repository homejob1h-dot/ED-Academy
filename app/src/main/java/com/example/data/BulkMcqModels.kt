package com.example.data

import android.net.Uri
import java.util.UUID

enum class BulkMcqSource(val label: String) {
    IMAGES("Upload Images"),
    PDF("Upload PDF"),
    EXCEL("Upload Excel"),
    PASTE("Paste Multiple Questions"),
}

enum class PageExtractionStatus {
    PENDING,
    PROCESSING,
    SUCCESS,
    EMPTY,
    FAILED,
}

data class BulkSourceItem(
    val id: String = UUID.randomUUID().toString(),
    val index: Int,
    val label: String,
    val imageUri: Uri? = null,
    val pdfPageIndex: Int? = null,
    val status: PageExtractionStatus = PageExtractionStatus.PENDING,
    val extractedCount: Int = 0,
    val errorMessage: String = "",
    val needsManualReview: Boolean = false,
)

data class BulkMcqDraft(
    val id: String = UUID.randomUUID().toString(),
    val questionNumber: String = "",
    val questionText: String = "",
    val optionA: String = "",
    val optionB: String = "",
    val optionC: String = "",
    val optionD: String = "",
    val correctIndex: Int? = null, // null = Review Required (never invented)
    val explanation: String = "",
    val marks: Long = 1L,
    val sourceLabel: String = "",
    val suggestedSubject: String = "",
    val suggestedChapter: String = "",
    val sourceNote: String = "",
    val isDuplicateInBatch: Boolean = false,
    val isDuplicateInChapter: Boolean = false,
    val selected: Boolean = true,
    val published: Boolean = false,
    val publishError: String = "",
) {
    val options: List<String>
        get() = listOf(optionA, optionB, optionC, optionD)

    val hasAllOptions: Boolean
        get() = optionA.isNotBlank() && optionB.isNotBlank() && optionC.isNotBlank() && optionD.isNotBlank()

    val isValidForPublish: Boolean
        get() = questionText.isNotBlank() && hasAllOptions && (correctIndex in 0..3)

    val isDuplicate: Boolean
        get() = isDuplicateInBatch || isDuplicateInChapter

    val reviewReasons: List<String>
        get() = buildList {
            if (questionText.isBlank()) add("Missing question text")
            val missingOpts = listOf("A" to optionA, "B" to optionB, "C" to optionC, "D" to optionD)
                .filter { it.second.isBlank() }
                .map { it.first }
            if (missingOpts.isNotEmpty()) add("Missing option ${missingOpts.joinToString(", ")}")
            if (correctIndex !in 0..3) add("Answer unclear / missing")
            if (isDuplicateInChapter) add("Already exists in chapter")
            else if (isDuplicateInBatch) add("Duplicate in batch")
            if (sourceNote.isNotBlank()) add(sourceNote)
            if (publishError.isNotBlank()) add("Publish failed: $publishError")
        }

    val needsReview: Boolean
        get() = !isValidForPublish || isDuplicate || sourceNote.isNotBlank() || publishError.isNotBlank()
}

data class ExcelSheetData(
    val fileName: String,
    val headers: List<String>,
    val rows: List<List<String>>,
)

data class ExcelColumnMapping(
    val questionCol: Int = -1,
    val optionACol: Int = -1,
    val optionBCol: Int = -1,
    val optionCCol: Int = -1,
    val optionDCol: Int = -1,
    val correctAnswerCol: Int = -1,
    val explanationCol: Int = -1,
    val subjectCol: Int = -1,
    val chapterCol: Int = -1,
    val hasHeaderRow: Boolean = true,
) {
    val isMinimumValid: Boolean
        get() = questionCol >= 0 && optionACol >= 0 && optionBCol >= 0 && optionCCol >= 0 && optionDCol >= 0
}

data class BulkPublishTarget(
    val quiz: QuizItem,
    val topic: String = "",
    val className: String = "",
    val difficulty: String = "",
)

data class BulkPublishResult(
    val savedCount: Int,
    val failedCount: Int,
    val skippedDuplicateCount: Int,
    val skippedInvalidCount: Int,
    val savedDraftIds: Set<String>,
    val failures: List<Pair<String, String>>,
    val summaryMessage: String,
)
