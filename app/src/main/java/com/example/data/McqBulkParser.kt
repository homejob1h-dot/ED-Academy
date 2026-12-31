package com.example.data

import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.zip.ZipInputStream

object McqBulkParser {

    private val BENGALI_DIGITS = mapOf(
        '০' to '0', '১' to '1', '২' to '2', '৩' to '3', '৪' to '4',
        '৫' to '5', '৬' to '6', '৭' to '7', '৮' to '8', '৯' to '9',
    )

    private val QUESTION_PREFIX_REGEX = Regex(
        """^\s*(?:(?:প্রশ্ন|Question|Ques|Q)\.?\s*[-:]?\s*([0-9০-৯]+)\s*[:.)।\-]|([0-9০-৯]+)\s*[.)।]\s+|(?:প্রশ্ন|Question)\s*[:\-]\s*)(.*)$""",
        setOf(RegexOption.IGNORE_CASE),
    )

    private val ANSWER_LINE_REGEX = Regex(
        """^\s*(?:সঠিক\s*উত্তর|উত্তর|Correct\s*Answer|Answer|Ans|Correct)\s*[:=\-।.]?\s*(.*)$""",
        setOf(RegexOption.IGNORE_CASE),
    )

    private val EXPLANATION_LINE_REGEX = Regex(
        """^\s*(?:ব্যাখ্যা|সমাধান|Explanation|Solution|Exp|Hint|Note)\s*[:=\-।.]?\s*(.*)$""",
        setOf(RegexOption.IGNORE_CASE),
    )

    private val OPTION_START_REGEX = Regex(
        """^\s*[\[(]?\s*(ক|খ|গ|ঘ|A|B|C|D)\s*[)\].।:\-]\s*(.*)$""",
        setOf(RegexOption.IGNORE_CASE),
    )

    private val INLINE_OPTION_MARKER_REGEX = Regex(
        """(?:^|\s)[\[(]?(ক|খ|গ|ঘ|[A-D])[)\].।]\s+""",
        setOf(RegexOption.IGNORE_CASE),
    )

    private val STRIP_LEADING_NUMBER_REGEX = Regex(
        """^\s*(?:(?:প্রশ্ন|Question|Ques|Q)\.?\s*[-:]?\s*[0-9০-৯]+\s*[:.)।\-]?\s*|[0-9০-৯]+\s*[.)।]\s*)""",
        setOf(RegexOption.IGNORE_CASE),
    )

    fun toAsciiDigits(text: String): String = buildString(text.length) {
        for (ch in text) append(BENGALI_DIGITS[ch] ?: ch)
    }

    fun normalizeForDuplicate(text: String): String {
        return toAsciiDigits(text)
            .replace(STRIP_LEADING_NUMBER_REGEX, "")
            .lowercase(Locale.ROOT)
            .replace(Regex("""[.,!?;:'"“”‘’`()\[\]{}।\-–—_/\\]+"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    /**
     * Strictly maps an explicit answer indicator to 0..3.
     * Returns null when missing, unclear, or ambiguous (never invents an answer).
     */
    fun parseCorrectAnswer(raw: String, options: List<String> = emptyList()): Int? {
        val cleaned = raw.trim()
        if (cleaned.isEmpty()) return null

        // Check exact normalized letter / Bengali label / numeric token at the start
        val stripped = cleaned
            .replace(Regex("""^(?:option|opt|অপশন|উত্তর|ans|answer)\s*[:\-]?\s*""", RegexOption.IGNORE_CASE), "")
            .trim()
        val tokenMatch = Regex("""^[\[(]?\s*(ক|খ|গ|ঘ|[a-dA-D]|[1-4১-৪])\s*[)\].।:\-]?(?:\s|$)""")
            .find(stripped)
        if (tokenMatch != null) {
            val token = toAsciiDigits(tokenMatch.groupValues[1]).lowercase(Locale.ROOT)
            val rest = stripped.removePrefix(tokenMatch.value).trim()
            val letterIdx = when (token) {
                "a", "ক", "1" -> 0
                "b", "খ", "2" -> 1
                "c", "গ", "3" -> 2
                "d", "ঘ", "4" -> 3
                else -> null
            }
            if (letterIdx != null) {
                // Reject ambiguous multiple answers like "A or B" or "A, C"
                val hasMultiAnswer = Regex("""^(?:,|/|&|\band\b|\bor\b|এবং|বা|অথবা)\s*[\[(]?(?:ক|খ|গ|ঘ|[a-dA-D]|[1-4১-৪])""", RegexOption.IGNORE_CASE)
                    .containsMatchIn(rest)
                if (hasMultiAnswer) return null
                // If trailing text exists, verify it isn't conflicting with a different option
                if (rest.isNotEmpty() && options.size == 4) {
                    val normRest = normalizeForDuplicate(rest)
                    val matchedOptIdx = options.indexOfFirst {
                        val n = normalizeForDuplicate(it)
                        n.isNotEmpty() && n == normRest
                    }
                    if (matchedOptIdx in 0..3 && matchedOptIdx != letterIdx) return null
                }
                return letterIdx
            }
        }

        // Fallback: exact unique match against one of the 4 option texts
        if (options.size == 4) {
            val normRaw = normalizeForDuplicate(stripped)
            if (normRaw.isNotEmpty()) {
                val matches = options.mapIndexedNotNull { idx, opt ->
                    if (normalizeForDuplicate(opt) == normRaw) idx else null
                }
                if (matches.size == 1) return matches.first()
            }
        }

        return null
    }

    private fun optionLabelToIndex(label: String): Int? = when (label.lowercase(Locale.ROOT)) {
        "a", "ক" -> 0
        "b", "খ" -> 1
        "c", "গ" -> 2
        "d", "ঘ" -> 3
        else -> null
    }

    /**
     * Parses bulk pasted Bengali & English MCQ text into reviewable BulkMcqDraft records.
     * Supports multiline options, inline options (e.g., "ক) ... খ) ... গ) ... ঘ) ..."),
     * Bengali/English answer and explanation markers.
     */
    fun parseBulkText(rawText: String, sourceLabel: String = "Paste"): List<BulkMcqDraft> {
        val normalized = rawText
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .replace("\uFEFF", "")
        if (normalized.isBlank()) return emptyList()

        val drafts = mutableListOf<BulkMcqDraft>()

        var currentNum = ""
        var currentQuestion = StringBuilder()
        val currentOptions = arrayOf(StringBuilder(), StringBuilder(), StringBuilder(), StringBuilder())
        var currentRawAnswer = ""
        var currentExplanation = StringBuilder()
        var currentMode = "none" // none, question, opt0..3, explanation
        var hasContent = false

        fun flush() {
            val qText = currentQuestion.toString().trim()
            val opts = currentOptions.map { it.toString().trim() }
            if (!hasContent || (qText.isBlank() && opts.all { it.isBlank() })) {
                currentNum = ""
                currentQuestion = StringBuilder()
                currentOptions.forEach { it.clear() }
                currentRawAnswer = ""
                currentExplanation = StringBuilder()
                currentMode = "none"
                hasContent = false
                return
            }
            val parsedAns = parseCorrectAnswer(currentRawAnswer, opts)
            val note = when {
                currentRawAnswer.isNotBlank() && parsedAns == null -> "Unclear answer: \"$currentRawAnswer\""
                else -> ""
            }
            drafts.add(
                BulkMcqDraft(
                    questionNumber = currentNum.ifBlank { (drafts.size + 1).toString() },
                    questionText = qText,
                    optionA = opts[0],
                    optionB = opts[1],
                    optionC = opts[2],
                    optionD = opts[3],
                    correctIndex = parsedAns,
                    explanation = currentExplanation.toString().trim(),
                    sourceLabel = sourceLabel,
                    sourceNote = note,
                ),
            )
            currentNum = ""
            currentQuestion = StringBuilder()
            currentOptions.forEach { it.clear() }
            currentRawAnswer = ""
            currentExplanation = StringBuilder()
            currentMode = "none"
            hasContent = false
        }

        fun tryParseInlineOptions(line: String): Boolean {
            val matches = INLINE_OPTION_MARKER_REGEX.findAll(line).toList()
            if (matches.size < 2) return false
            val labels = matches.mapNotNull { optionLabelToIndex(it.groupValues[1]) }
            if (labels.size < 2 || labels.distinct().size < 2) return false

            val prefix = line.substring(0, matches.first().range.first).trim()
            if (prefix.isNotEmpty() && currentMode == "question") {
                if (currentQuestion.isNotEmpty()) currentQuestion.append(' ')
                currentQuestion.append(prefix)
            }
            for (i in matches.indices) {
                val idx = optionLabelToIndex(matches[i].groupValues[1]) ?: continue
                val start = matches[i].range.last + 1
                val end = if (i + 1 < matches.size) matches[i + 1].range.first else line.length
                val value = line.substring(start, end).trim()
                if (currentOptions[idx].isNotEmpty()) currentOptions[idx].append(' ')
                currentOptions[idx].append(value)
                currentMode = "opt$idx"
                hasContent = true
            }
            return true
        }

        val lines = normalized.lines()
        for (rawLine in lines) {
            val line = rawLine.trim()
            if (line.isEmpty()) {
                // Blank line after answer/explanation or complete 4-option block separates questions cleanly
                if (hasContent && (currentMode == "explanation" || currentRawAnswer.isNotBlank() || currentOptions.all { it.isNotBlank() })) {
                    flush()
                }
                continue
            }

            // Answer line
            val ansMatch = ANSWER_LINE_REGEX.matchEntire(line)
            if (ansMatch != null && hasContent) {
                currentRawAnswer = ansMatch.groupValues[1].trim()
                currentMode = "answer"
                continue
            }

            // Explanation line
            val expMatch = EXPLANATION_LINE_REGEX.matchEntire(line)
            if (expMatch != null && hasContent) {
                if (currentExplanation.isNotEmpty()) currentExplanation.append('\n')
                currentExplanation.append(expMatch.groupValues[1].trim())
                currentMode = "explanation"
                continue
            }

            // Explicit question start
            val qMatch = QUESTION_PREFIX_REGEX.matchEntire(line)
            if (qMatch != null) {
                // Flush previous question if it already had options/answer/explanation
                if (hasContent && (currentOptions.any { it.isNotBlank() } || currentRawAnswer.isNotBlank() || currentExplanation.isNotBlank())) {
                    flush()
                } else if (hasContent && currentQuestion.isNotBlank()) {
                    // Two numbered questions back-to-back
                    flush()
                }
                val num = qMatch.groupValues[1].ifBlank { qMatch.groupValues[2] }
                val body = qMatch.groupValues[3].trim()
                currentNum = toAsciiDigits(num)
                currentQuestion.append(body)
                currentMode = "question"
                hasContent = true
                // Check if inline options appear on the same line after the question text
                if (body.isNotEmpty()) {
                    val inlineMatches = INLINE_OPTION_MARKER_REGEX.findAll(body).toList()
                    if (inlineMatches.size >= 2) {
                        currentQuestion.clear()
                        currentQuestion.append(body.substring(0, inlineMatches.first().range.first).trim())
                        tryParseInlineOptions(body.substring(inlineMatches.first().range.first))
                    }
                }
                continue
            }

            // Check for multiple inline options on a single line
            if (tryParseInlineOptions(line)) {
                continue
            }

            // Single option line
            val optMatch = OPTION_START_REGEX.matchEntire(line)
            if (optMatch != null && hasContent) {
                val idx = optionLabelToIndex(optMatch.groupValues[1])
                if (idx != null) {
                    val value = optMatch.groupValues[2].trim()
                    if (currentOptions[idx].isNotEmpty()) currentOptions[idx].append(' ')
                    currentOptions[idx].append(value)
                    currentMode = "opt$idx"
                    continue
                }
            }

            // Continuation line
            if (!hasContent) {
                currentQuestion.append(line)
                currentMode = "question"
                hasContent = true
            } else {
                when {
                    currentMode == "explanation" -> {
                        if (currentExplanation.isNotEmpty()) currentExplanation.append('\n')
                        currentExplanation.append(line)
                    }
                    currentMode.startsWith("opt") -> {
                        val idx = currentMode.removePrefix("opt").toIntOrNull()
                        if (idx != null && idx in 0..3) {
                            if (currentOptions[idx].isNotEmpty()) currentOptions[idx].append(' ')
                            currentOptions[idx].append(line)
                        }
                    }
                    currentMode == "answer" -> {
                        // A non-empty line right after an answer without marker may be a new unnumbered question
                        flush()
                        currentQuestion.append(line)
                        currentMode = "question"
                        hasContent = true
                    }
                    else -> {
                        if (currentQuestion.isNotEmpty()) currentQuestion.append(' ')
                        currentQuestion.append(line)
                    }
                }
            }
        }
        flush()
        return drafts
    }

    /**
     * Parses CSV (UTF-8 / UTF-8 BOM, RFC-4180 quoted values, auto-delimiter).
     */
    fun parseCsv(bytes: ByteArray, fileName: String): ExcelSheetData {
        var text = String(bytes, StandardCharsets.UTF_8)
        if (text.startsWith('\uFEFF')) text = text.substring(1)
        val delimiter = detectCsvDelimiter(text)
        val allRows = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < text.length && text[i + 1] == '"') {
                        field.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    field.append(ch)
                }
            } else {
                when (ch) {
                    '"' -> inQuotes = true
                    delimiter -> {
                        currentRow.add(field.toString().trim())
                        field.clear()
                    }
                    '\n', '\r' -> {
                        if (ch == '\r' && i + 1 < text.length && text[i + 1] == '\n') i++
                        currentRow.add(field.toString().trim())
                        field.clear()
                        if (currentRow.any { it.isNotBlank() }) {
                            allRows.add(currentRow.toList())
                        }
                        currentRow.clear()
                    }
                    else -> field.append(ch)
                }
            }
            i++
        }
        if (field.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(field.toString().trim())
            if (currentRow.any { it.isNotBlank() }) {
                allRows.add(currentRow.toList())
            }
        }
        if (allRows.isEmpty()) return ExcelSheetData(fileName, emptyList(), emptyList())
        val maxCols = allRows.maxOf { it.size }
        val normalizedRows = allRows.map { row ->
            if (row.size < maxCols) row + List(maxCols - row.size) { "" } else row
        }
        return ExcelSheetData(
            fileName = fileName,
            headers = normalizedRows.first(),
            rows = normalizedRows,
        )
    }

    private fun detectCsvDelimiter(text: String): Char {
        var inQuotes = false
        var commas = 0
        var semis = 0
        var tabs = 0
        for (ch in text) {
            if (ch == '"') inQuotes = !inQuotes
            else if (!inQuotes) {
                when (ch) {
                    ',' -> commas++
                    ';' -> semis++
                    '\t' -> tabs++
                    '\n', '\r' -> break
                }
            }
        }
        return when {
            tabs > commas && tabs >= semis -> '\t'
            semis > commas -> ';'
            else -> ','
        }
    }

    /**
     * Lightweight pure-Kotlin XLSX reader using ZipInputStream + XmlPullParser.
     * Supports sharedStrings, inlineStr, booleans, formulas/numbers, and sparse column refs (e.g., C2).
     */
    fun parseXlsx(inputStream: InputStream, fileName: String): ExcelSheetData {
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(inputStream).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                val name = entry.name.replace('\\', '/').trimStart('/')
                if (!entry.isDirectory && (
                        name.equals("xl/sharedStrings.xml", ignoreCase = true) ||
                            name.equals("xl/workbook.xml", ignoreCase = true) ||
                            name.equals("xl/_rels/workbook.xml.rels", ignoreCase = true) ||
                            name.startsWith("xl/worksheets/", ignoreCase = true)
                        )
                ) {
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(8192)
                    var read = zip.read(buf)
                    var total = 0
                    while (read != -1 && total < 25 * 1024 * 1024) {
                        out.write(buf, 0, read)
                        total += read
                        read = zip.read(buf)
                    }
                    entries[name.lowercase(Locale.ROOT)] = out.toByteArray()
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }

        val sharedStrings = entries["xl/sharedstrings.xml"]?.let(::parseSharedStrings).orEmpty()
        val firstSheetKey = resolveFirstWorksheetKey(entries)
            ?: entries.keys.filter { it.startsWith("xl/worksheets/") && it.endsWith(".xml") }.sorted().firstOrNull()
            ?: return ExcelSheetData(fileName, emptyList(), emptyList())

        val sheetBytes = entries[firstSheetKey] ?: return ExcelSheetData(fileName, emptyList(), emptyList())
        val rawRows = parseWorksheetRows(sheetBytes, sharedStrings)
        val nonEmptyRows = rawRows.filter { row -> row.any { it.isNotBlank() } }
        if (nonEmptyRows.isEmpty()) return ExcelSheetData(fileName, emptyList(), emptyList())

        val maxCols = nonEmptyRows.maxOf { it.size }.coerceAtLeast(1)
        val normalized = nonEmptyRows.map { row ->
            if (row.size < maxCols) row + List(maxCols - row.size) { "" } else row
        }
        return ExcelSheetData(
            fileName = fileName,
            headers = normalized.first(),
            rows = normalized,
        )
    }

    private fun resolveFirstWorksheetKey(entries: Map<String, ByteArray>): String? {
        val wbBytes = entries["xl/workbook.xml"] ?: return null
        val relsBytes = entries["xl/_rels/workbook.xml.rels"] ?: return null
        var firstRid: String? = null
        runCatching {
            val parser = Xml.newPullParser()
            parser.setInput(ByteArrayInputStream(wbBytes), "UTF-8")
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && parser.name.substringAfter(':') == "sheet") {
                    for (i in 0 until parser.attributeCount) {
                        val attrName = parser.getAttributeName(i)
                        if (attrName == "r:id" || attrName == "id") {
                            firstRid = parser.getAttributeValue(i)
                            break
                        }
                    }
                    if (!firstRid.isNullOrBlank()) break
                }
                event = parser.next()
            }
        }
        val rid = firstRid ?: return null
        var target: String? = null
        runCatching {
            val parser = Xml.newPullParser()
            parser.setInput(ByteArrayInputStream(relsBytes), "UTF-8")
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && parser.name.substringAfter(':') == "Relationship") {
                    if (parser.getAttributeValue(null, "Id") == rid) {
                        target = parser.getAttributeValue(null, "Target")
                        break
                    }
                }
                event = parser.next()
            }
        }
        val resolved = target?.trimStart('/') ?: return null
        val normalized = if (resolved.startsWith("xl/", ignoreCase = true)) resolved else "xl/$resolved"
        return normalized.lowercase(Locale.ROOT).takeIf { entries.containsKey(it) }
    }

    private fun parseSharedStrings(bytes: ByteArray): List<String> {
        val strings = mutableListOf<String>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")
        var inSi = false
        var inText = false
        val current = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val local = parser.name.substringAfter(':')
                    if (local == "si") {
                        inSi = true
                        current.clear()
                    } else if (inSi && local == "t") {
                        inText = true
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inSi && inText) current.append(parser.text.orEmpty())
                }
                XmlPullParser.END_TAG -> {
                    val local = parser.name.substringAfter(':')
                    if (local == "t") inText = false
                    else if (local == "si") {
                        strings.add(current.toString())
                        inSi = false
                    }
                }
            }
            event = parser.next()
        }
        return strings
    }

    private fun parseWorksheetRows(bytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")

        var currentRow = mutableListOf<String>()
        var inCell = false
        var cellType = ""
        var cellColIdx = -1
        var inValue = false
        var inInlineText = false
        val cellText = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val local = parser.name.substringAfter(':')
                    when (local) {
                        "row" -> currentRow = mutableListOf()
                        "c" -> {
                            inCell = true
                            cellType = parser.getAttributeValue(null, "t").orEmpty()
                            val cellRef = parser.getAttributeValue(null, "r").orEmpty()
                            cellColIdx = if (cellRef.isNotBlank()) columnIndexFromRef(cellRef) else currentRow.size
                            cellText.clear()
                        }
                        "v" -> if (inCell) inValue = true
                        "t" -> if (inCell && cellType == "inlineStr") inInlineText = true
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inValue || inInlineText) cellText.append(parser.text.orEmpty())
                }
                XmlPullParser.END_TAG -> {
                    val local = parser.name.substringAfter(':')
                    when (local) {
                        "v" -> inValue = false
                        "t" -> inInlineText = false
                        "c" -> {
                            if (inCell) {
                                val raw = cellText.toString().trim()
                                val decoded = when (cellType) {
                                    "s" -> raw.toIntOrNull()?.let { sharedStrings.getOrNull(it) }.orEmpty()
                                    "b" -> if (raw == "1") "TRUE" else "FALSE"
                                    else -> raw
                                }.trim()
                                if (cellColIdx >= 0) {
                                    while (currentRow.size <= cellColIdx) currentRow.add("")
                                    currentRow[cellColIdx] = decoded
                                }
                            }
                            inCell = false
                        }
                        "row" -> rows.add(currentRow.toList())
                    }
                }
            }
            event = parser.next()
        }
        return rows
    }

    private fun columnIndexFromRef(ref: String): Int {
        var col = 0
        for (ch in ref) {
            if (ch in 'A'..'Z') col = col * 26 + (ch - 'A' + 1)
            else if (ch in 'a'..'z') col = col * 26 + (ch - 'a' + 1)
            else break
        }
        return (col - 1).coerceAtLeast(0)
    }

    fun guessExcelMapping(headers: List<String>): ExcelColumnMapping {
        fun findIndex(vararg candidates: String): Int {
            return headers.indexOfFirst { h ->
                val norm = h.trim().lowercase(Locale.ROOT)
                candidates.any { cand -> norm == cand || norm.contains(cand) }
            }
        }
        val qIdx = findIndex("question", "প্রশ্ন", "mcq", "stem")
        val aIdx = headers.indexOfFirst { h ->
            val n = h.trim().lowercase(Locale.ROOT)
            n == "a" || n == "ক" || n.contains("option a") || n.contains("opt a") || n.contains("option_a") || n.contains("option 1")
        }
        val bIdx = headers.indexOfFirst { h ->
            val n = h.trim().lowercase(Locale.ROOT)
            n == "b" || n == "খ" || n.contains("option b") || n.contains("opt b") || n.contains("option_b") || n.contains("option 2")
        }
        val cIdx = headers.indexOfFirst { h ->
            val n = h.trim().lowercase(Locale.ROOT)
            n == "c" || n == "গ" || n.contains("option c") || n.contains("opt c") || n.contains("option_c") || n.contains("option 3")
        }
        val dIdx = headers.indexOfFirst { h ->
            val n = h.trim().lowercase(Locale.ROOT)
            n == "d" || n == "ঘ" || n.contains("option d") || n.contains("opt d") || n.contains("option_d") || n.contains("option 4")
        }
        val ansIdx = findIndex("correct", "answer", "ans", "সঠিক", "উত্তর")
        val expIdx = findIndex("explanation", "exp", "solution", "ব্যাখ্যা", "সমাধান")
        val subjIdx = findIndex("subject", "বিষয়", "বিষয়")
        val chIdx = findIndex("chapter", "অধ্যায়", "অধ্যায়", "topic")

        // Fallback positional guess when headers look like typical 7-column template
        val hasAnyMatch = listOf(qIdx, aIdx, bIdx, cIdx, dIdx).any { it >= 0 }
        return if (hasAnyMatch) {
            ExcelColumnMapping(
                questionCol = qIdx,
                optionACol = aIdx,
                optionBCol = bIdx,
                optionCCol = cIdx,
                optionDCol = dIdx,
                correctAnswerCol = ansIdx,
                explanationCol = expIdx,
                subjectCol = subjIdx,
                chapterCol = chIdx,
                hasHeaderRow = true,
            )
        } else {
            ExcelColumnMapping(
                questionCol = if (headers.isNotEmpty()) 0 else -1,
                optionACol = if (headers.size > 1) 1 else -1,
                optionBCol = if (headers.size > 2) 2 else -1,
                optionCCol = if (headers.size > 3) 3 else -1,
                optionDCol = if (headers.size > 4) 4 else -1,
                correctAnswerCol = if (headers.size > 5) 5 else -1,
                explanationCol = if (headers.size > 6) 6 else -1,
                subjectCol = if (headers.size > 7) 7 else -1,
                chapterCol = if (headers.size > 8) 8 else -1,
                hasHeaderRow = true,
            )
        }
    }

    fun mapExcelRowsToDrafts(sheet: ExcelSheetData, mapping: ExcelColumnMapping): List<BulkMcqDraft> {
        val dataRows = if (mapping.hasHeaderRow && sheet.rows.isNotEmpty()) {
            sheet.rows.drop(1)
        } else {
            sheet.rows
        }
        return dataRows.mapIndexedNotNull { idx, row ->
            fun cell(col: Int): String = if (col in row.indices) row[col].trim() else ""
            val q = cell(mapping.questionCol)
            val a = cell(mapping.optionACol)
            val b = cell(mapping.optionBCol)
            val c = cell(mapping.optionCCol)
            val d = cell(mapping.optionDCol)
            val rawAns = cell(mapping.correctAnswerCol)
            val exp = cell(mapping.explanationCol)
            val subj = cell(mapping.subjectCol)
            val ch = cell(mapping.chapterCol)

            if (q.isBlank() && a.isBlank() && b.isBlank() && c.isBlank() && d.isBlank()) {
                return@mapIndexedNotNull null
            }

            val parsedAns = parseCorrectAnswer(rawAns, listOf(a, b, c, d))
            val note = if (rawAns.isNotBlank() && parsedAns == null) {
                "Invalid answer value: \"$rawAns\""
            } else ""

            val rowNum = if (mapping.hasHeaderRow) idx + 2 else idx + 1
            BulkMcqDraft(
                questionNumber = (idx + 1).toString(),
                questionText = q,
                optionA = a,
                optionB = b,
                optionC = c,
                optionD = d,
                correctIndex = parsedAns,
                explanation = exp,
                sourceLabel = "${sheet.fileName} (Row $rowNum)",
                suggestedSubject = subj,
                suggestedChapter = ch,
                sourceNote = note,
            )
        }
    }

    /**
     * Generates an Excel-compatible UTF-8 with BOM CSV sample template supporting Bengali & English.
     */
    fun buildSampleTemplateCsv(): ByteArray {
        val csv = buildString {
            append('\uFEFF')
            appendLine("Question,Option A,Option B,Option C,Option D,Correct Answer,Explanation,Subject,Chapter")
            appendLine("\"What is the SI unit of force?\",\"Joule\",\"Newton\",\"Watt\",\"Pascal\",\"B\",\"Force is measured in Newton (N).\",\"Physics\",\"Motion\"")
            appendLine("\"বাংলাদেশের রাজধানী কোনটি?\",\"চট্টগ্রাম\",\"ঢাকা\",\"খুলনা\",\"রাজশাহী\",\"খ\",\"ঢাকা বাংলাদেশের রাজধানী।\",\"সাধারণ জ্ঞান\",\"বাংলাদেশ\"")
        }
        return csv.toByteArray(StandardCharsets.UTF_8)
    }

    /**
     * Marks duplicates within the draft batch and against existing chapter questions.
     */
    fun annotateDuplicates(
        drafts: List<BulkMcqDraft>,
        existingQuestions: List<QuizQuestion>,
    ): List<BulkMcqDraft> {
        val existingSet = existingQuestions
            .map { normalizeForDuplicate(it.questionText) }
            .filter { it.isNotEmpty() }
            .toSet()

        val seenInBatch = mutableSetOf<String>()
        return drafts.map { draft ->
            val norm = normalizeForDuplicate(draft.questionText)
            val dupChapter = norm.isNotEmpty() && norm in existingSet
            val dupBatch = norm.isNotEmpty() && !seenInBatch.add(norm)
            draft.copy(
                isDuplicateInChapter = dupChapter,
                isDuplicateInBatch = dupBatch,
            )
        }
    }
}
