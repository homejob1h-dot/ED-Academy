package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

private const val TAG = "McqAiExtractor"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_IMAGE_DIMENSION = 2048

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class PageExtractionResult(
    val drafts: List<BulkMcqDraft>,
    val readable: Boolean,
    val unreadableReason: String = "",
)

class McqAiExtractor {

    private val mcqResponseSchema = Schema.obj(
        properties = mapOf(
            "readable" to Schema.boolean(
                description = "True if the page or image contains readable text or MCQ questions; false if blank, blurry, corrupted, or illegible."
            ),
            "unreadableReason" to Schema.string(
                description = "Short explanation if readable is false or if any part of the page could not be read clearly."
            ),
            "questions" to Schema.array(
                description = "All individual multiple choice questions detected on this image or page, in reading order.",
                items = Schema.obj(
                    properties = mapOf(
                        "questionNumber" to Schema.string(
                            description = "Detected question number as written (e.g., 1, 2, ১, ২), or empty if absent."
                        ),
                        "questionText" to Schema.string(
                            description = "Exact question text in its original Bengali and/or English script, without the question number prefix."
                        ),
                        "optionA" to Schema.string(
                            description = "Text for option A or ক, without the label prefix. Empty string if missing."
                        ),
                        "optionB" to Schema.string(
                            description = "Text for option B or খ, without the label prefix. Empty string if missing."
                        ),
                        "optionC" to Schema.string(
                            description = "Text for option C or গ, without the label prefix. Empty string if missing."
                        ),
                        "optionD" to Schema.string(
                            description = "Text for option D or ঘ, without the label prefix. Empty string if missing."
                        ),
                        "correctAnswer" to Schema.string(
                            description = "MUST be one of A, B, C, D ONLY if the correct answer is explicitly marked, circled, ticked, bolded as answer, or printed in an answer key on the page. Otherwise return empty string. NEVER guess or solve the question."
                        ),
                        "answerIsExplicit" to Schema.boolean(
                            description = "True ONLY when the source image/page explicitly shows or marks the correct answer."
                        ),
                        "explanation" to Schema.string(
                            description = "Extracted explanation/solution text if present on the page, otherwise empty string."
                        ),
                        "uncertainNote" to Schema.string(
                            description = "Short warning if any word, option, or answer mark is blurry, cut off, or ambiguous; otherwise empty string."
                        ),
                    ),
                    optionalProperties = listOf(
                        "questionNumber",
                        "correctAnswer",
                        "explanation",
                        "uncertainNote",
                    ),
                ),
            ),
        ),
        optionalProperties = listOf("unreadableReason"),
    )

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = mcqResponseSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = buildConfig(level),
            systemInstruction = content {
                text(
                    """
                    You are a high-precision bilingual Bengali & English OCR extractor for educational Multiple Choice Questions (MCQs).
                    STRICT RULES:
                    1. Transcribe all text faithfully in its original language (Bengali Unicode and/or English). Fix only obvious OCR spacing, never rewrite or translate.
                    2. Extract EVERY individual MCQ visible on the image/page. Do not merge questions.
                    3. Separate the question number, question stem, 4 options (A/ক, B/খ, C/গ, D/ঘ), explicit answer (if present), and explanation (if present).
                    4. CRITICAL: NEVER invent, guess, or solve the correct answer. Set correctAnswer to "A", "B", "C", or "D" and answerIsExplicit to true ONLY if the answer is visibly marked/ticked/underlined/circled or printed in an answer section on the page. Otherwise set correctAnswer to "" and answerIsExplicit to false.
                    5. If the image or page is too blurry, blank, rotated illegibly, or cut off so questions cannot be read reliably, set readable to false and explain why in unreadableReason.
                    6. If a single question has a missing option or partially unreadable text, still extract it and record a concise note in uncertainNote.
                    """.trimIndent(),
                )
            },
        )

    private val primaryModel by lazy {
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary OCR model timed out after ${PRIMARY_TIMEOUT_MS}ms; trying fallback", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary OCR model hit transient failure; trying fallback", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun extractFromImageUri(
        context: Context,
        uri: Uri,
        sourceLabel: String,
    ): PageExtractionResult = withContext(Dispatchers.IO) {
        val bitmap = decodeScaledBitmap(context, uri, MAX_IMAGE_DIMENSION)
            ?: throw IllegalStateException("Could not decode image \"$sourceLabel\". Supported formats: JPG, JPEG, PNG, WEBP.")
        try {
            extractFromBitmap(bitmap, sourceLabel)
        } finally {
            if (!bitmap.isRecycled) bitmap.recycle()
        }
    }

    suspend fun countPdfPages(context: Context, uri: Uri): Int = withContext(Dispatchers.IO) {
        val tempFile = copyUriToTempFile(context, uri, "mcq_count_", ".pdf")
        try {
            ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer -> renderer.pageCount }
            }
        } finally {
            tempFile.delete()
        }
    }

    suspend fun extractFromPdfPage(
        context: Context,
        pdfUri: Uri,
        pageIndex: Int,
        sourceLabel: String,
    ): PageExtractionResult = withContext(Dispatchers.IO) {
        val tempFile = copyUriToTempFile(context, pdfUri, "mcq_page_${pageIndex}_", ".pdf")
        try {
            extractFromPdfFilePage(tempFile, pageIndex, sourceLabel)
        } finally {
            tempFile.delete()
        }
    }

    suspend fun extractAllPdfPages(
        context: Context,
        pdfUri: Uri,
        fileName: String,
        onPagesDiscovered: (Int) -> Unit,
        onPageStatus: (index: Int, status: PageExtractionStatus, result: PageExtractionResult?, errorMsg: String?) -> Unit,
    ): List<BulkMcqDraft> = withContext(Dispatchers.IO) {
        val tempFile = copyUriToTempFile(context, pdfUri, "mcq_pdf_", ".pdf")
        val collected = mutableListOf<BulkMcqDraft>()
        try {
            ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val count = renderer.pageCount
                    onPagesDiscovered(count)
                    for (pageIndex in 0 until count) {
                        currentCoroutineContext().ensureActive()
                        val label = "$fileName · Page ${pageIndex + 1}"
                        onPageStatus(pageIndex, PageExtractionStatus.PROCESSING, null, null)
                        var bitmap: Bitmap? = null
                        try {
                            bitmap = renderPageToBitmap(renderer, pageIndex, MAX_IMAGE_DIMENSION)
                            val result = extractFromBitmap(bitmap, label)
                            if (!result.readable) {
                                val reason = result.unreadableReason.ifBlank { "Page could not be read reliably." }
                                onPageStatus(pageIndex, PageExtractionStatus.FAILED, result, reason)
                            } else if (result.drafts.isEmpty()) {
                                val reason = result.unreadableReason.ifBlank { "No MCQ questions detected on this page." }
                                onPageStatus(pageIndex, PageExtractionStatus.EMPTY, result, reason)
                            } else {
                                collected.addAll(result.drafts)
                                onPageStatus(pageIndex, PageExtractionStatus.SUCCESS, result, null)
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Log.e(TAG, "Failed extracting PDF page ${pageIndex + 1}", e)
                            val msg = friendlyAiError(e)
                            onPageStatus(pageIndex, PageExtractionStatus.FAILED, null, msg)
                        } finally {
                            if (bitmap != null && !bitmap.isRecycled) bitmap.recycle()
                        }
                    }
                }
            }
        } finally {
            tempFile.delete()
        }
        collected
    }

    private suspend fun extractFromPdfFilePage(
        pdfFile: File,
        pageIndex: Int,
        sourceLabel: String,
    ): PageExtractionResult {
        return ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                require(pageIndex in 0 until renderer.pageCount) {
                    "Page ${pageIndex + 1} is out of range (total ${renderer.pageCount} pages)."
                }
                val bitmap = renderPageToBitmap(renderer, pageIndex, MAX_IMAGE_DIMENSION)
                try {
                    extractFromBitmap(bitmap, sourceLabel)
                } finally {
                    if (!bitmap.isRecycled) bitmap.recycle()
                }
            }
        }
    }

    private suspend fun extractFromBitmap(
        bitmap: Bitmap,
        sourceLabel: String,
    ): PageExtractionResult {
        val prompt = content {
            image(bitmap)
            text(
                "Extract every Bengali and/or English MCQ question from this page ($sourceLabel). " +
                    "Do NOT invent or guess answers — leave correctAnswer empty and answerIsExplicit false " +
                    "unless the answer is explicitly marked or printed on the page.",
            )
        }

        val rawJson = runWithFallback { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    sb.append(delta)
                }
            }
            sb.toString()
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("AI OCR returned an empty response for $sourceLabel.")
        }

        return parseExtractionJson(rawJson, sourceLabel)
    }

    internal fun parseExtractionJson(rawJson: String, sourceLabel: String): PageExtractionResult {
        val trimmed = rawJson
            .trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val obj = JSONObject(trimmed)
        val readable = obj.optBoolean("readable", true)
        val unreadableReason = obj.optString("unreadableReason", "").trim()
        val arr = obj.optJSONArray("questions")
        val drafts = mutableListOf<BulkMcqDraft>()

        if (arr != null) {
            for (i in 0 until arr.length()) {
                val qObj = arr.optJSONObject(i) ?: continue
                val qNum = qObj.optString("questionNumber", "").trim()
                val qText = qObj.optString("questionText", "").trim()
                val optA = qObj.optString("optionA", "").trim()
                val optB = qObj.optString("optionB", "").trim()
                val optC = qObj.optString("optionC", "").trim()
                val optD = qObj.optString("optionD", "").trim()
                val rawAns = qObj.optString("correctAnswer", "").trim()
                val answerIsExplicit = qObj.optBoolean("answerIsExplicit", false)
                val explanation = qObj.optString("explanation", "").trim()
                val uncertainNote = qObj.optString("uncertainNote", "").trim()

                if (qText.isBlank() && optA.isBlank() && optB.isBlank() && optC.isBlank() && optD.isBlank()) {
                    continue
                }

                // Never invent an answer: require explicit flag AND clean mapping
                val correctIdx = if (answerIsExplicit && rawAns.isNotBlank()) {
                    McqBulkParser.parseCorrectAnswer(rawAns, listOf(optA, optB, optC, optD))
                } else {
                    null
                }

                val notes = mutableListOf<String>()
                if (uncertainNote.isNotBlank()) notes.add(uncertainNote)
                if (!answerIsExplicit && rawAns.isNotBlank()) {
                    notes.add("Answer not explicitly marked in source")
                }

                drafts.add(
                    BulkMcqDraft(
                        questionNumber = qNum.ifBlank { (i + 1).toString() },
                        questionText = qText,
                        optionA = optA,
                        optionB = optB,
                        optionC = optC,
                        optionD = optD,
                        correctIndex = correctIdx,
                        explanation = explanation,
                        sourceLabel = sourceLabel,
                        sourceNote = notes.joinToString("; "),
                    ),
                )
            }
        }

        return PageExtractionResult(
            drafts = drafts,
            readable = readable,
            unreadableReason = unreadableReason,
        )
    }

    private fun renderPageToBitmap(
        renderer: PdfRenderer,
        pageIndex: Int,
        maxDimension: Int,
    ): Bitmap {
        renderer.openPage(pageIndex).use { page ->
            val maxSide = max(page.width, page.height).coerceAtLeast(1)
            val scale = (maxDimension.toFloat() / maxSide.toFloat()).coerceIn(1.2f, 3.0f)
            val targetW = (page.width * scale).roundToInt().coerceIn(300, maxDimension)
            val targetH = (page.height * scale).roundToInt().coerceIn(300, maxDimension)
            val bitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.WHITE)
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            return bitmap
        }
    }

    private fun decodeScaledBitmap(context: Context, uri: Uri, maxDimension: Int): Bitmap? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        } ?: return null

        val outW = boundsOpts.outWidth
        val outH = boundsOpts.outHeight
        if (outW <= 0 || outH <= 0) return null

        var sampleSize = 1
        while (max(outW / sampleSize, outH / sampleSize) > maxDimension * 1.5f) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val largest = max(decoded.width, decoded.height)
        if (largest <= maxDimension) return decoded

        val scale = maxDimension.toFloat() / largest.toFloat()
        val matrix = Matrix().apply { postScale(scale, scale) }
        val scaled = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        if (scaled !== decoded) decoded.recycle()
        return scaled
    }

    private fun copyUriToTempFile(context: Context, uri: Uri, prefix: String, suffix: String): File {
        val tempFile = File.createTempFile(prefix, suffix, context.cacheDir)
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(tempFile).use { output ->
                input.copyTo(output)
            }
        } ?: run {
            tempFile.delete()
            throw IllegalStateException("Unable to open selected file.")
        }
        return tempFile
    }

    fun resolveDisplayName(context: Context, uri: Uri, fallback: String): String {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                }
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: fallback
    }

    fun friendlyAiError(e: Exception): String {
        val raw = e.message.orEmpty()
        val lower = raw.lowercase()
        return when {
            e is TimeoutCancellationException -> "AI OCR timed out. Please retry this item."
            "app check" in lower || "403" in lower ->
                "App Check attestation failed (HTTP 403). Please verify Firebase AI Logic & App Check setup."
            "429" in lower || "quota" in lower || "rate limit" in lower ->
                "AI rate limit reached. Please wait a moment and retry."
            "503" in lower || "unavailable" in lower || "overloaded" in lower ->
                "AI service temporarily unavailable. Please retry."
            else -> raw.ifBlank { "OCR extraction failed. Please retry." }
        }
    }
}
