package com.example

import com.example.data.McqBulkParser
import com.example.data.QuizQuestion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.StandardCharsets

class McqBulkParserTest {

    @Test
    fun parseBulkText_bengaliFormat_extractsQuestionOptionsAnswerAndExplanation() {
        val text = """
            প্রশ্ন ১: বাংলাদেশের রাজধানী কোনটি?
            ক) চট্টগ্রাম
            খ) ঢাকা
            গ) খুলনা
            ঘ) রাজশাহী
            সঠিক উত্তর: খ)
            ব্যাখ্যা: ঢাকা বাংলাদেশের রাজধানী।
        """.trimIndent()

        val result = McqBulkParser.parseBulkText(text)
        assertEquals(1, result.size)
        val q = result.first()
        assertEquals("1", q.questionNumber)
        assertEquals("বাংলাদেশের রাজধানী কোনটি?", q.questionText)
        assertEquals("চট্টগ্রাম", q.optionA)
        assertEquals("ঢাকা", q.optionB)
        assertEquals("খুলনা", q.optionC)
        assertEquals("রাজশাহী", q.optionD)
        assertEquals(1, q.correctIndex)
        assertEquals("ঢাকা বাংলাদেশের রাজধানী।", q.explanation)
        assertTrue(q.isValidForPublish)
    }

    @Test
    fun parseBulkText_inlineEnglishAndBengali_missingAnswerNeverInvented() {
        val text = """
            1. What is the SI unit of force?
            A) Joule B) Newton C) Watt D) Pascal
            Answer: B

            2. Which planet is known as the Red Planet?
            A) Venus
            B) Mars
            C) Jupiter
            D) Saturn
        """.trimIndent()

        val result = McqBulkParser.parseBulkText(text)
        assertEquals(2, result.size)

        assertEquals(1, result[0].correctIndex)
        assertEquals("Newton", result[0].optionB)
        assertTrue(result[0].isValidForPublish)

        assertNull("Missing answer MUST remain null (never invented)", result[1].correctIndex)
        assertFalse(result[1].isValidForPublish)
        assertTrue(result[1].needsReview)
    }

    @Test
    fun parseCorrectAnswer_rejectsAmbiguousMultipleAnswers() {
        assertNull(McqBulkParser.parseCorrectAnswer("A or B"))
        assertNull(McqBulkParser.parseCorrectAnswer("A, C"))
        assertNull(McqBulkParser.parseCorrectAnswer("unknown"))
        assertEquals(2, McqBulkParser.parseCorrectAnswer("গ)"))
        assertEquals(3, McqBulkParser.parseCorrectAnswer("D"))
    }

    @Test
    fun parseCsv_withUtf8BomAndQuotes_andAutoGuessMapping() {
        val bytes = McqBulkParser.buildSampleTemplateCsv()
        val sheet = McqBulkParser.parseCsv(bytes, "sample.csv")
        assertEquals(3, sheet.rows.size)
        val mapping = McqBulkParser.guessExcelMapping(sheet.headers)
        assertTrue(mapping.isMinimumValid)
        val drafts = McqBulkParser.mapExcelRowsToDrafts(sheet, mapping)
        assertEquals(2, drafts.size)
        assertEquals(1, drafts[0].correctIndex)
        assertEquals(1, drafts[1].correctIndex)
        assertEquals("ঢাকা", drafts[1].optionB)
    }

    @Test
    fun annotateDuplicates_detectsBatchAndChapterDuplicates() {
        val existing = listOf(
            QuizQuestion(id = "e1", questionText = "What is the SI unit of force?")
        )
        val drafts = McqBulkParser.parseBulkText(
            """
            1. What is the SI unit of force?
            A) Joule
            B) Newton
            C) Watt
            D) Pascal
            Answer: B

            2. Capital of Japan?
            A) Tokyo
            B) Osaka
            C) Kyoto
            D) Nara
            Answer: A

            3. Capital of Japan
            A) Tokyo
            B) Osaka
            C) Kyoto
            D) Nara
            Answer: A
            """.trimIndent(),
        )
        val annotated = McqBulkParser.annotateDuplicates(drafts, existing)
        assertTrue(annotated[0].isDuplicateInChapter)
        assertFalse(annotated[1].isDuplicateInBatch)
        assertTrue(annotated[2].isDuplicateInBatch)
    }

    @Test
    fun parseCsv_semicolonDelimiterAndMissingAnswer() {
        val csv = "Question;A;B;C;D;Answer\n\"Q1, test?\";One;Two;Three;Four;\n"
        val sheet = McqBulkParser.parseCsv(csv.toByteArray(StandardCharsets.UTF_8), "semi.csv")
        val mapping = McqBulkParser.guessExcelMapping(sheet.headers)
        val drafts = McqBulkParser.mapExcelRowsToDrafts(sheet, mapping)
        assertEquals(1, drafts.size)
        assertEquals("Q1, test?", drafts[0].questionText)
        assertNull(drafts[0].correctIndex)
    }
}
