package com.example.data

import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeAndAccessHelpersTest {

    @Test
    fun mergeCourseIds_deduplicatesAndPreservesOrderAndCaps() {
        val merged = AccessControlHelpers.mergeCourseIds(
            singleId = "c2",
            listIds = listOf(" c1 ", "", "c2", "c3", "c1"),
        )
        assertEquals(listOf("c1", "c2", "c3"), merged)

        val oversized = (1..30).map { "course_$it" }
        assertEquals(AccessControlHelpers.MAX_UNLOCK_OPTIONS, AccessControlHelpers.mergeCourseIds("extra", oversized).size)
    }

    @Test
    fun hasAnyCourseAccess_orLogicCoversAllScenarios() {
        val options = listOf("opt1", "opt2", "opt3")

        // Free content always unlocked
        assertTrue(AccessControlHelpers.hasAnyCourseAccess(false, false, options, emptySet()))
        // Admin always unlocked
        assertTrue(AccessControlHelpers.hasAnyCourseAccess(true, true, options, emptySet()))
        // Paid with none enrolled stays locked
        assertFalse(AccessControlHelpers.hasAnyCourseAccess(true, false, options, emptySet()))
        // Paid with unrelated course stays locked
        assertFalse(AccessControlHelpers.hasAnyCourseAccess(true, false, options, setOf("other")))
        // Paid with option 1, 2, or 3 unlocks
        assertTrue(AccessControlHelpers.hasAnyCourseAccess(true, false, options, setOf("opt1")))
        assertTrue(AccessControlHelpers.hasAnyCourseAccess(true, false, options, setOf("opt2")))
        assertTrue(AccessControlHelpers.hasAnyCourseAccess(true, false, options, setOf("opt3")))
        // Multiple owned also unlocks
        assertTrue(AccessControlHelpers.hasAnyCourseAccess(true, false, options, setOf("opt1", "opt3")))
        // Empty eligible list stays locked for non-admin paid content
        assertFalse(AccessControlHelpers.hasAnyCourseAccess(true, false, emptyList(), setOf("opt1")))
    }

    @Test
    fun formatGreeting_usesDynamicFirstNameAndFallback() {
        assertEquals("হ্যালো, Rahim! 👋", AccessControlHelpers.formatGreeting("হ্যালো, {name}! 👋", "Rahim Uddin"))
        assertEquals("হ্যালো, বন্ধু! 👋", AccessControlHelpers.formatGreeting("হ্যালো, {name}! 👋", "   "))
        assertEquals("স্বাগতম!", AccessControlHelpers.formatGreeting("স্বাগতম!", "Noman"))
    }

    @Test
    fun continueLearningBuilder_usesRealDataAndSortsByLatestActivity() {
        val c1 = Course(id = "c1", title = "Physics HSC", coverUrl = "https://img/c1.png")
        val enrActive = Enrollment(
            id = "e1",
            courseId = "c1",
            courseTitle = "Physics HSC",
            progressPercent = 65L,
            status = "active",
            updatedAt = Timestamp(200L, 0),
        )
        val enrPending = Enrollment(
            id = "e2",
            courseId = "c2",
            courseTitle = "Pending Course",
            progressPercent = 10L,
            status = "pending",
            updatedAt = Timestamp(999L, 0),
        )
        val b1 = BookItem(id = "b1", title = "Chemistry PDF", coverUrl = "https://img/b1.png")
        val rs1 = ReadingState(bookId = "b1", lastPage = 30L, totalPages = 100L, updatedAt = Timestamp(500L, 0))
        val q1 = QuizItem(id = "q1", title = "Vector MCQ")
        val qrOld = QuizResult(id = "r1", quizId = "q1", quizTitle = "Vector MCQ", percentage = 40.0, createdAt = Timestamp(100L, 0))
        val qrNew = QuizResult(id = "r2", quizId = "q1", quizTitle = "Vector MCQ", percentage = 85.0, createdAt = Timestamp(800L, 0))

        val items = ContinueLearningBuilder.buildItems(
            courses = listOf(c1),
            enrollments = listOf(enrActive, enrPending),
            books = listOf(b1),
            readingStates = mapOf("b1" to rs1),
            quizzes = listOf(q1),
            quizResults = listOf(qrOld, qrNew),
        )

        assertEquals(3, items.size)
        // Sorted descending by timestampSeconds: q1 (800), b1 (500), c1 (200)
        assertEquals("mcq_q1", items[0].id)
        assertEquals(85, items[0].progressPercent)
        assertEquals("book_b1", items[1].id)
        assertEquals(30, items[1].progressPercent)
        assertEquals("course_c1", items[2].id)
        assertEquals(65, items[2].progressPercent)
    }

    @Test
    fun continueLearningBuilder_returnsEmptyWhenNoRealActivity() {
        val items = ContinueLearningBuilder.buildItems(
            courses = listOf(Course(id = "c1", title = "Math")),
            enrollments = emptyList(),
            books = listOf(BookItem(id = "b1", title = "Guide")),
            readingStates = emptyMap(),
            quizzes = listOf(QuizItem(id = "q1", title = "Test")),
            quizResults = emptyList(),
        )
        assertTrue(items.isEmpty())
    }
}
