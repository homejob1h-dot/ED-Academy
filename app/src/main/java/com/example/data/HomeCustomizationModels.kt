package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class QuickActionConfig(
    val id: String = "notes",
    val enabled: Boolean = true,
    val label: String = "Notes",
    val bgColorHex: String = "#E3F2FD",
    val iconColorHex: String = "#1565C0",
    val textColorHex: String = "#102A43",
    val orderIndex: Long = 0L,
)

@Keep
@IgnoreExtraProperties
data class HomeCustomizationConfig(
    @DocumentId val id: String = "main",
    // Header & Personalized Greeting
    val greetingTemplate: String = "হ্যালো, {name}! 👋",
    val greetingSubtitle: String = "আজকে কোন বিষয়টি শিখতে চাও?",
    val greetingFontSizeSp: Long = 22L,
    val greetingColorHex: String = "#111A14",
    val subtitleColorHex: String = "#5E6D63",
    val showAvatar: Boolean = true,
    val avatarSizeDp: Long = 38L,
    // Search Bar
    val searchHeightDp: Long = 46L,
    val searchPlaceholder: String = "Search courses, books, notes, MCQ...",
    val searchIconMode: String = "filter", // "filter" or "voice"
    val searchBgColorHex: String = "#FFFFFF",
    val searchIconColorHex: String = "#1E7F47",
    // Quick Action Buttons (independent per button)
    val quickNotesEnabled: Boolean = true,
    val quickNotesLabel: String = "Notes",
    val quickNotesBgHex: String = "#E3F2FD",
    val quickNotesIconHex: String = "#1565C0",
    val quickNotesTextHex: String = "#102A43",
    val quickNotesOrder: Long = 0L,
    val quickMcqEnabled: Boolean = true,
    val quickMcqLabel: String = "MCQ",
    val quickMcqBgHex: String = "#FFF3E0",
    val quickMcqIconHex: String = "#E65100",
    val quickMcqTextHex: String = "#4E2600",
    val quickMcqOrder: Long = 1L,
    val quickLibraryEnabled: Boolean = true,
    val quickLibraryLabel: String = "Library",
    val quickLibraryBgHex: String = "#E8F5E9",
    val quickLibraryIconHex: String = "#2E7D32",
    val quickLibraryTextHex: String = "#1B3B1E",
    val quickLibraryOrder: Long = 2L,
    val quickDailyQuizEnabled: Boolean = false,
    val quickDailyQuizLabel: String = "Daily Quiz",
    val quickDailyQuizBgHex: String = "#F3E5F5",
    val quickDailyQuizIconHex: String = "#6A1B9A",
    val quickDailyQuizTextHex: String = "#38006B",
    val quickDailyQuizOrder: Long = 3L,
    // Continue Learning Section
    val continueEnabled: Boolean = true,
    val continueTitle: String = "Continue Learning",
    val continueSubtitle: String = "যেখানে শেষ করেছিলেন",
    val continueShowEmptyState: Boolean = false,
    val continueBgColorHex: String = "#FFFFFF",
    val continueTextColorHex: String = "#111A14",
    val continueSubtitleColorHex: String = "#5E6D63",
    val continueCardStyle: String = "card", // "card", "soft", "outlined"
    val continueProgressColorHex: String = "#1E7F47",
    val continueButtonText: String = "আবার শুরু করুন",
    val continueButtonBgHex: String = "#1E7F47",
    val continueButtonTextHex: String = "#FFFFFF",
    // Book & Course Cards (Home Page Only)
    val cardSectionTitle: String = "",
    val cardSectionVisible: Boolean = true,
    val cardBgColorHex: String = "#FFFFFF",
    val cardTextColorHex: String = "#111A14",
    val cardPriceColorHex: String = "#1E7F47",
    val cardOriginalPriceColorHex: String = "#8A948E",
    val cardShowRating: Boolean = true,
    val cardShowReviewCount: Boolean = true,
    // Bottom Navigation Bar
    val navLabelSizeSp: Long = 11L,
    val navLabelBold: Boolean = true,
    val navLabelColorHex: String = "#111A14",
    val navActiveBgColorHex: String = "#DDF1E4",
    val navActiveIconColorHex: String = "#176036",
    // Publishing Metadata
    val status: String = "published",
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val updatedBy: String = "",
) {
    fun quickActionsOrdered(): List<QuickActionConfig> = listOf(
        QuickActionConfig(
            id = "notes",
            enabled = quickNotesEnabled,
            label = quickNotesLabel.ifBlank { "Notes" },
            bgColorHex = quickNotesBgHex,
            iconColorHex = quickNotesIconHex,
            textColorHex = quickNotesTextHex,
            orderIndex = quickNotesOrder,
        ),
        QuickActionConfig(
            id = "mcq",
            enabled = quickMcqEnabled,
            label = quickMcqLabel.ifBlank { "MCQ" },
            bgColorHex = quickMcqBgHex,
            iconColorHex = quickMcqIconHex,
            textColorHex = quickMcqTextHex,
            orderIndex = quickMcqOrder,
        ),
        QuickActionConfig(
            id = "library",
            enabled = quickLibraryEnabled,
            label = quickLibraryLabel.ifBlank { "Library" },
            bgColorHex = quickLibraryBgHex,
            iconColorHex = quickLibraryIconHex,
            textColorHex = quickLibraryTextHex,
            orderIndex = quickLibraryOrder,
        ),
        QuickActionConfig(
            id = "daily_quiz",
            enabled = quickDailyQuizEnabled,
            label = quickDailyQuizLabel.ifBlank { "Daily Quiz" },
            bgColorHex = quickDailyQuizBgHex,
            iconColorHex = quickDailyQuizIconHex,
            textColorHex = quickDailyQuizTextHex,
            orderIndex = quickDailyQuizOrder,
        ),
    ).sortedBy { it.orderIndex }
}

/**
 * Pure helpers for dynamic greeting, real continue-learning ranking, and OR-based unlock checks.
 */
object AccessControlHelpers {
    const val MAX_UNLOCK_OPTIONS = 20

    fun mergeCourseIds(singleId: String, listIds: List<String>): List<String> =
        (listIds + singleId)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(MAX_UNLOCK_OPTIONS)

    fun hasAnyCourseAccess(
        isPaid: Boolean,
        isAdmin: Boolean,
        eligibleCourseIds: List<String>,
        activeEnrolledCourseIds: Set<String>,
    ): Boolean {
        if (!isPaid || isAdmin) return true
        if (eligibleCourseIds.isEmpty()) return false
        return eligibleCourseIds.any { it in activeEnrolledCourseIds }
    }

    fun formatGreeting(template: String, fullName: String): String {
        val firstName = fullName.trim().substringBefore(" ").ifBlank { "বন্ধু" }
        val safeTemplate = template.trim().ifBlank { "হ্যালো, {name}! 👋" }
        return if (safeTemplate.contains("{name}")) {
            safeTemplate.replace("{name}", firstName)
        } else {
            safeTemplate
        }
    }
}

data class ContinueLearningItem(
    val id: String,
    val contentType: String, // "course", "book", "mcq"
    val contentTypeLabel: String,
    val title: String,
    val thumbnailUrl: String,
    val progressPercent: Int,
    val timestampSeconds: Long,
    val course: Course? = null,
    val book: BookItem? = null,
    val quiz: QuizItem? = null,
)

object ContinueLearningBuilder {
    fun buildItems(
        courses: List<Course>,
        enrollments: List<Enrollment>,
        books: List<BookItem>,
        readingStates: Map<String, ReadingState>,
        quizzes: List<QuizItem>,
        quizResults: List<QuizResult>,
        maxItems: Int = 5,
    ): List<ContinueLearningItem> {
        val items = mutableListOf<ContinueLearningItem>()

        // Active enrolled courses
        val courseById = courses.associateBy { it.id }
        enrollments
            .filter { it.status == "active" }
            .forEach { enr ->
                val course = courseById[enr.courseId] ?: return@forEach
                val ts = (enr.updatedAt?.seconds ?: enr.createdAt?.seconds ?: 0L)
                items.add(
                    ContinueLearningItem(
                        id = "course_${course.id}",
                        contentType = "course",
                        contentTypeLabel = "Course",
                        title = course.title,
                        thumbnailUrl = course.coverUrl,
                        progressPercent = enr.progressPercent.toInt().coerceIn(0, 100),
                        timestampSeconds = ts,
                        course = course,
                    )
                )
            }

        // Last opened PDF books with real reading progress
        val bookById = books.associateBy { it.id }
        readingStates.values.forEach { state ->
            val book = bookById[state.bookId] ?: return@forEach
            val total = state.totalPages.coerceAtLeast(1L)
            val pct = ((state.lastPage.coerceAtLeast(1L) * 100L) / total).toInt().coerceIn(0, 100)
            items.add(
                ContinueLearningItem(
                    id = "book_${book.id}",
                    contentType = "book",
                    contentTypeLabel = "PDF Book",
                    title = book.title,
                    thumbnailUrl = book.coverUrl,
                    progressPercent = pct,
                    timestampSeconds = state.updatedAt?.seconds ?: 0L,
                    book = book,
                )
            )
        }

        // Most recent MCQ attempt per quiz with real percentage
        val quizById = quizzes.associateBy { it.id }
        quizResults
            .groupBy { it.quizId }
            .forEach { (quizId, attempts) ->
                val latest = attempts.maxByOrNull { it.createdAt?.seconds ?: 0L } ?: return@forEach
                val quiz = quizById[quizId]
                items.add(
                    ContinueLearningItem(
                        id = "mcq_$quizId",
                        contentType = "mcq",
                        contentTypeLabel = "MCQ",
                        title = quiz?.title ?: latest.quizTitle,
                        thumbnailUrl = "",
                        progressPercent = latest.percentage.toInt().coerceIn(0, 100),
                        timestampSeconds = latest.createdAt?.seconds ?: 0L,
                        quiz = quiz,
                    )
                )
            }

        return items
            .sortedByDescending { it.timestampSeconds }
            .take(maxItems.coerceAtLeast(1))
    }
}
